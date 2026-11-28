package app.folio.backup

import androidx.room.withTransaction
import app.folio.core.Clock
import app.folio.core.TextNormalizer
import app.folio.data.FolderTree
import app.folio.data.SettingsRepository
import app.folio.data.db.BlockEntity
import app.folio.data.db.CopyHistoryEntity
import app.folio.data.db.FolderEntity
import app.folio.data.db.FolioDatabase
import app.folio.data.db.NoteEntity
import app.folio.data.toModel
import app.folio.model.BlockCodec
import app.folio.model.Folder
import app.folio.model.NoteKind
import app.folio.model.NoteText
import kotlinx.serialization.json.JsonObject
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

data class AppInfo(val versionName: String, val versionCode: Int, val device: String)

sealed interface ParseResult {
    data class Valid(
        val manifest: BackupManifest,
        val data: BackupData,
        val warnings: List<String>,
    ) : ParseResult

    data class Invalid(val reason: String) : ParseResult
}

enum class RestoreMode { REPLACE, MERGE }

data class RestorePreview(
    val manifest: BackupManifest,
    val warnings: List<String>,
    val localNotes: Int,
    val localFolders: Int,
    val notesNew: Int,
    val notesUpdated: Int,
    val notesKeptLocal: Int,
    val notesSame: Int,
    val foldersNew: Int,
    val foldersUpdated: Int,
    val temporaryNotes: Int,
    val trashedNotes: Int,
)

data class RestoreReport(
    val mode: RestoreMode,
    val safetyPoint: File?,
    val notesWritten: Int,
    val foldersWritten: Int,
    val blocksWritten: Int,
)

data class SafetyPoint(val file: File, val createdAt: Long, val counts: BackupCounts, val reason: String)

class BackupManager(
    private val db: FolioDatabase,
    private val settings: SettingsRepository,
    private val clock: Clock,
    private val safetyDir: File,
    private val appInfo: AppInfo,
) {

    // ------------------------------------------------------------------ Exportação

    /** Captura todos os dados numa transação (fotografia consistente). */
    suspend fun snapshot(includeSettings: Boolean = true): BackupData {
        val (folders, notes, blocks, copies) = db.withTransaction {
            Quad(db.folders().getAll(), db.notes().getAll(), db.blocks().getAll(), db.copyHistory().getAll())
        }
        return BackupData(
            folders = folders.map {
                BackupFolder(it.id, it.parentId, it.name, it.colorKey, it.iconKey, it.position, it.createdAt, it.updatedAt, it.deletedAt, it.trashBatchId)
            },
            notes = notes.map {
                BackupNote(
                    it.id, it.folderId, it.title, it.colorKey, it.kind, it.expiresAt, it.pinned, it.archived,
                    it.createdAt, it.updatedAt, it.deletedAt, it.trashBatchId, it.trashReason, it.revision,
                )
            },
            blocks = blocks.map {
                BackupBlock(it.id, it.noteId, it.position, it.type, BlockCodec.payloadToJsonObject(it.payload), it.starred, it.createdAt, it.updatedAt)
            },
            copyHistory = copies.map { BackupCopy(it.id, it.text, it.label, it.noteId, it.copiedAt) },
            settings = if (includeSettings) settings.current().copy(lastMaintenanceAt = 0, lastBackupAt = 0) else null,
        )
    }

    fun encode(data: BackupData): Pair<ByteArray, BackupManifest> {
        val dataBytes = BackupFormat.json.encodeToString(BackupData.serializer(), data).toByteArray(Charsets.UTF_8)
        val manifest = BackupManifest(
            appVersionName = appInfo.versionName,
            appVersionCode = appInfo.versionCode,
            databaseSchemaVersion = db.openHelper.readableDatabase.version,
            createdAt = clock.now(),
            device = appInfo.device,
            counts = BackupCounts(data.folders.size, data.notes.size, data.blocks.size, data.copyHistory.size),
            files = mapOf(BackupFormat.DATA to sha256(dataBytes)),
        )
        val manifestBytes = BackupFormat.json.encodeToString(BackupManifest.serializer(), manifest).toByteArray(Charsets.UTF_8)
        val bos = ByteArrayOutputStream()
        ZipOutputStream(bos).use { zip ->
            zip.putNextEntry(ZipEntry(BackupFormat.MANIFEST)); zip.write(manifestBytes); zip.closeEntry()
            zip.putNextEntry(ZipEntry(BackupFormat.DATA)); zip.write(dataBytes); zip.closeEntry()
        }
        return bos.toByteArray() to manifest
    }

    /** Gera o backup e já o valida lendo-o de volta antes de entregá-lo. */
    suspend fun createBackupBytes(): Pair<ByteArray, BackupManifest> {
        val (bytes, manifest) = encode(snapshot())
        val check = parse(bytes)
        require(check is ParseResult.Valid) { "Falha ao validar o backup gerado: ${(check as ParseResult.Invalid).reason}" }
        return bytes to manifest
    }

    fun suggestedFileName(now: Long = clock.now()): String =
        "folio-backup-" + SimpleDateFormat("yyyy-MM-dd-HHmmss", Locale.ROOT).format(Date(now)) + "." + BackupFormat.EXTENSION

    // ------------------------------------------------------------------ Leitura e validação

    fun parse(bytes: ByteArray): ParseResult {
        val entries = HashMap<String, ByteArray>()
        try {
            ZipInputStream(ByteArrayInputStream(bytes)).use { zip ->
                while (true) {
                    val e = zip.nextEntry ?: break
                    if (e.isDirectory) continue
                    val name = e.name
                    if (name != BackupFormat.MANIFEST && name != BackupFormat.DATA) continue
                    val out = ByteArrayOutputStream()
                    val buf = ByteArray(64 * 1024)
                    var total = 0L
                    while (true) {
                        val n = zip.read(buf)
                        if (n < 0) break
                        total += n
                        if (total > BackupFormat.MAX_ENTRY_BYTES) return ParseResult.Invalid("O arquivo é grande demais para ser um backup do Folio.")
                        out.write(buf, 0, n)
                    }
                    entries[name] = out.toByteArray()
                }
            }
        } catch (e: Exception) {
            return ParseResult.Invalid("O arquivo não é um backup válido do Folio (não foi possível abrir o pacote).")
        }
        val manifestBytes = entries[BackupFormat.MANIFEST] ?: return ParseResult.Invalid("Arquivo sem manifesto: não é um backup do Folio.")
        val dataBytes = entries[BackupFormat.DATA] ?: return ParseResult.Invalid("O backup está incompleto (faltam os dados).")
        val manifest = runCatching { BackupFormat.json.decodeFromString(BackupManifest.serializer(), manifestBytes.toString(Charsets.UTF_8)) }
            .getOrElse { return ParseResult.Invalid("O manifesto do backup está corrompido.") }
        if (manifest.format != BackupFormat.FORMAT_ID) return ParseResult.Invalid("Este arquivo não é um backup do Folio.")
        if (manifest.formatVersion > BackupFormat.CURRENT_VERSION) {
            return ParseResult.Invalid("Este backup foi criado por uma versão mais nova do Folio. Atualize o aplicativo para restaurá-lo.")
        }
        if (manifest.formatVersion < 1) return ParseResult.Invalid("Versão de backup desconhecida.")
        val expected = manifest.files[BackupFormat.DATA]
        if (expected == null || !expected.equals(sha256(dataBytes), ignoreCase = true)) {
            return ParseResult.Invalid("Falha na verificação de integridade: os dados do backup estão corrompidos ou foram alterados.")
        }
        val raw = runCatching { BackupFormat.json.decodeFromString(BackupData.serializer(), dataBytes.toString(Charsets.UTF_8)) }
            .getOrElse { return ParseResult.Invalid("Os dados do backup não puderam ser lidos (JSON inválido).") }
        val c = manifest.counts
        if (c.notes != raw.notes.size || c.folders != raw.folders.size || c.blocks != raw.blocks.size) {
            return ParseResult.Invalid("As contagens do backup não conferem com o manifesto: o arquivo está inconsistente.")
        }
        val (clean, warnings) = sanitize(raw)
        return ParseResult.Valid(manifest, clean, warnings)
    }

    /** Corrige problemas de integridade referencial sem descartar conteúdo do usuário. */
    internal fun sanitize(raw: BackupData): Pair<BackupData, List<String>> = sanitizeBackupData(raw)

    /** Lê apenas o manifesto (barato), para listar pontos de segurança. */
    fun readManifest(bytes: ByteArray): BackupManifest? = runCatching {
        ZipInputStream(ByteArrayInputStream(bytes)).use { zip ->
            while (true) {
                val e = zip.nextEntry ?: break
                if (e.name == BackupFormat.MANIFEST) {
                    return@runCatching BackupFormat.json.decodeFromString(BackupManifest.serializer(), zip.readBytes().toString(Charsets.UTF_8))
                }
            }
            null
        }
    }.getOrNull()

    // ------------------------------------------------------------------ Prévia

    suspend fun preview(valid: ParseResult.Valid): RestorePreview {
        val localNotes = db.notes().getAll().associateBy { it.id }
        val localFolders = db.folders().getAll().associateBy { it.id }
        var new = 0; var upd = 0; var keep = 0; var same = 0
        for (n in valid.data.notes) {
            val l = localNotes[n.id]
            when {
                l == null -> new++
                n.updatedAt == l.updatedAt && n.revision == l.revision -> same++
                isNewer(n.updatedAt, n.revision, l.updatedAt, l.revision) -> upd++
                else -> keep++
            }
        }
        var fNew = 0; var fUpd = 0
        for (f in valid.data.folders) {
            val l = localFolders[f.id]
            if (l == null) fNew++ else if (f.updatedAt > l.updatedAt) fUpd++
        }
        return RestorePreview(
            manifest = valid.manifest,
            warnings = valid.warnings,
            localNotes = localNotes.values.count { it.deletedAt == null },
            localFolders = localFolders.values.count { it.deletedAt == null },
            notesNew = new, notesUpdated = upd, notesKeptLocal = keep, notesSame = same,
            foldersNew = fNew, foldersUpdated = fUpd,
            temporaryNotes = valid.data.notes.count { it.kind == NoteKind.TEMPORARY.key && it.deletedAt == null },
            trashedNotes = valid.data.notes.count { it.deletedAt != null },
        )
    }

    private fun isNewer(aUpdated: Long, aRev: Int, bUpdated: Long, bRev: Int) =
        aUpdated > bUpdated || (aUpdated == bUpdated && aRev > bRev)

    // ------------------------------------------------------------------ Restauração

    /**
     * Restaura um backup validado. SEMPRE cria um ponto de segurança local antes e executa
     * tudo numa única transação: ou restaura por inteiro, ou nada muda.
     */
    suspend fun restore(valid: ParseResult.Valid, mode: RestoreMode, restoreSettings: Boolean = true): RestoreReport {
        val safety = createSafetyPoint(if (mode == RestoreMode.REPLACE) "antes-de-substituir" else "antes-de-mesclar")
        val data = valid.data
        val now = clock.now()
        var notesWritten = 0; var foldersWritten = 0; var blocksWritten = 0
        db.withTransaction {
            val blocksByNote = data.blocks.groupBy { it.noteId }
            when (mode) {
                RestoreMode.REPLACE -> {
                    db.blocks().deleteAll()
                    db.notes().deleteAll()
                    db.folders().deleteAll()
                    db.copyHistory().clear()
                    db.folders().upsertAll(data.folders.map { it.toEntity() })
                    db.notes().upsertAll(data.notes.map { it.toEntity(blocksByNote[it.id].orEmpty()) })
                    db.blocks().insertAll(data.blocks.map { it.toEntity(now) })
                    db.copyHistory().insertAllIgnore(data.copyHistory.map { CopyHistoryEntity(it.id, it.text, it.label, it.noteId, it.copiedAt) })
                    notesWritten = data.notes.size; foldersWritten = data.folders.size; blocksWritten = data.blocks.size
                }
                RestoreMode.MERGE -> {
                    val localFolders = db.folders().getAll().associateBy { it.id }
                    for (f in data.folders) {
                        val l = localFolders[f.id]
                        if (l == null || f.updatedAt > l.updatedAt) {
                            db.folders().upsert(f.toEntity()); foldersWritten++
                        }
                    }
                    val localNotes = db.notes().getAll().associateBy { it.id }
                    for (n in data.notes) {
                        val l = localNotes[n.id]
                        if (l == null || isNewer(n.updatedAt, n.revision, l.updatedAt, l.revision)) {
                            val bl = blocksByNote[n.id].orEmpty()
                            db.notes().upsert(n.toEntity(bl))
                            db.blocks().deleteForNote(n.id)
                            db.blocks().insertAll(bl.map { it.toEntity(now) })
                            notesWritten++; blocksWritten += bl.size
                        }
                    }
                    db.copyHistory().insertAllIgnore(data.copyHistory.map { CopyHistoryEntity(it.id, it.text, it.label, it.noteId, it.copiedAt) })
                    // Ajustes de integridade sobre o resultado combinado.
                    val all = db.folders().getAll().map { it.toModel() }
                    val fixed = FolderTree.normalize(all)
                    fixed.zip(all).filter { (a, b) -> a.parentId != b.parentId }.forEach { (a, _) ->
                        db.folders().upsert(
                            FolderEntity(a.id, a.parentId, a.name, a.colorKey, a.iconKey, a.position, a.createdAt, now, a.deletedAt, a.trashBatchId),
                        )
                    }
                    val folderIds = all.map { it.id }.toSet()
                    db.notes().getAll().filter { it.folderId != null && (it.folderId !in folderIds || it.kind == NoteKind.TEMPORARY.key) }
                        .forEach { db.notes().upsert(it.copy(folderId = null)) }
                }
            }
        }
        if (restoreSettings && mode == RestoreMode.REPLACE) data.settings?.let { settings.applyFromBackup(it) }
        return RestoreReport(mode, safety, notesWritten, foldersWritten, blocksWritten)
    }

    // ------------------------------------------------------------------ Pontos de segurança

    suspend fun createSafetyPoint(reason: String): File {
        safetyDir.mkdirs()
        val (bytes, _) = encode(snapshot())
        val stamp = SimpleDateFormat("yyyyMMdd-HHmmss-SSS", Locale.ROOT).format(Date(clock.now()))
        val file = uniqueFile("seguranca-$stamp-$reason")
        val tmp = File(safetyDir, file.name + ".tmp")
        tmp.writeBytes(bytes)
        if (!tmp.renameTo(file)) { tmp.copyTo(file, overwrite = false); tmp.delete() }
        pruneSafetyPoints()
        return file
    }

    private fun uniqueFile(base: String): File {
        var f = File(safetyDir, "$base.${BackupFormat.EXTENSION}")
        var i = 1
        while (f.exists()) f = File(safetyDir, "$base-${i++}.${BackupFormat.EXTENSION}")
        return f
    }

    fun listSafetyPoints(): List<SafetyPoint> =
        safetyDir.listFiles { f -> f.isFile && f.name.endsWith(".${BackupFormat.EXTENSION}") }.orEmpty()
            .mapNotNull { f ->
                val m = readManifest(f.readBytes()) ?: return@mapNotNull null
                val reason = f.nameWithoutExtension.substringAfter("seguranca-").drop(20).trim('-').replace('-', ' ')
                SafetyPoint(f, m.createdAt, m.counts, reason)
            }
            .sortedByDescending { it.createdAt }

    private fun pruneSafetyPoints() {
        val files = safetyDir.listFiles { f -> f.isFile && f.name.endsWith(".${BackupFormat.EXTENSION}") }.orEmpty()
            .sortedByDescending { it.lastModified() }
        files.drop(MAX_SAFETY_POINTS).forEach { it.delete() }
    }

    fun deleteSafetyPoint(point: SafetyPoint) { point.file.delete() }

    companion object {
        const val MAX_SAFETY_POINTS = 10

        fun sha256(bytes: ByteArray): String =
            MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
    }
}

/**
 * Corrige problemas de integridade referencial de um backup bruto (pastas duplicadas,
 * ciclos, referências a pastas ou notas inexistentes) sem descartar conteúdo do
 * usuário. Função pura: não depende do banco de dados, o que a torna testável
 * isoladamente.
 */
internal fun sanitizeBackupData(raw: BackupData): Pair<BackupData, List<String>> {
    val warnings = mutableListOf<String>()
    val folders = raw.folders.distinctBy { it.id }
    if (folders.size != raw.folders.size) warnings += "Pastas duplicadas foram unificadas."
    val folderModels = folders.map { it.toFolderModel() }
    val normalized = FolderTree.normalize(folderModels)
    val moved = normalized.zip(folderModels).count { (a, b) -> a.parentId != b.parentId }
    if (moved > 0) warnings += "$moved pasta(s) foram reposicionadas para respeitar a hierarquia."
    val fixedFolders = folders.zip(normalized).map { (f, n) -> f.copy(parentId = n.parentId) }
    val folderIds = fixedFolders.map { it.id }.toSet()

    val notes = raw.notes.distinctBy { it.id }.map { n ->
        val kind = if (n.kind == NoteKind.TEMPORARY.key) n.kind else NoteKind.PERMANENT.key
        val folderId = if (kind == NoteKind.TEMPORARY.key) null else n.folderId?.takeIf { it in folderIds }
        n.copy(kind = kind, folderId = folderId)
    }
    val orphanFolderRefs = raw.notes.count { it.folderId != null && it.folderId !in folderIds && it.kind != NoteKind.TEMPORARY.key }
    if (orphanFolderRefs > 0) warnings += "$orphanFolderRefs nota(s) apontavam para pastas inexistentes e irão para \"Sem pasta\"."
    val noteIds = notes.map { it.id }.toSet()
    val blocks = raw.blocks.distinctBy { it.id }.filter { it.noteId in noteIds }
    val orphanBlocks = raw.blocks.distinctBy { it.id }.size - blocks.size
    if (orphanBlocks > 0) warnings += "$orphanBlocks bloco(s) sem nota correspondente foram ignorados."
    return raw.copy(folders = fixedFolders, notes = notes, blocks = blocks, copyHistory = raw.copyHistory.distinctBy { it.id }) to warnings
}

private data class Quad<A, B, C, D>(val a: A, val b: B, val c: C, val d: D)

private fun BackupFolder.toFolderModel() = Folder(id, parentId, name, colorKey, iconKey, position, createdAt, updatedAt, deletedAt, trashBatchId)

private fun BackupFolder.toEntity() = FolderEntity(id, parentId, name, colorKey, iconKey, position, createdAt, updatedAt, deletedAt, trashBatchId)

private fun BackupBlock.toEntity(now: Long): BlockEntity {
    val payloadString = BlockCodec.json.encodeToString(JsonObject.serializer(), payload)
    val model = BlockCodec.decode(id, type, payloadString, starred)
    return BlockEntity(
        id = id, noteId = noteId, position = position, type = type, payload = payloadString,
        searchText = TextNormalizer.normalize(BlockCodec.searchableText(model)),
        starred = starred, createdAt = if (createdAt == 0L) now else createdAt, updatedAt = if (updatedAt == 0L) now else updatedAt,
    )
}

private fun BackupNote.toEntity(blocks: List<BackupBlock>): NoteEntity {
    val models = blocks.sortedBy { it.position }.map {
        BlockCodec.decode(it.id, it.type, BlockCodec.json.encodeToString(JsonObject.serializer(), it.payload), it.starred)
    }
    return NoteEntity(
        id = id, folderId = folderId, title = title, searchTitle = TextNormalizer.normalize(title), colorKey = colorKey,
        kind = kind, expiresAt = expiresAt, pinned = pinned, archived = archived, createdAt = createdAt,
        updatedAt = updatedAt, deletedAt = deletedAt, trashBatchId = trashBatchId, trashReason = trashReason,
        preview = NoteText.preview(models), revision = revision,
    )
}
