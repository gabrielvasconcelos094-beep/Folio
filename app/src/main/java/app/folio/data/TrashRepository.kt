package app.folio.data

import androidx.room.withTransaction
import app.folio.core.Clock
import app.folio.core.DAY_MS
import app.folio.core.Ids
import app.folio.data.db.FolioDatabase
import app.folio.model.Folder
import app.folio.model.Note
import app.folio.model.NoteKind
import app.folio.model.TrashReason
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

sealed interface TrashEntry {
    val deletedAt: Long

    data class NoteItem(val note: Note) : TrashEntry {
        override val deletedAt get() = note.deletedAt ?: 0
    }

    data class FolderItem(val folder: Folder, val subfolders: Int, val notes: Int) : TrashEntry {
        override val deletedAt get() = folder.deletedAt ?: 0
    }
}

class TrashRepository(
    private val db: FolioDatabase,
    private val clock: Clock,
    private val tempDefaultDays: suspend () -> Int,
) {
    private val notes = db.notes()
    private val folders = db.folders()

    /**
     * Itens de topo da lixeira: notas excluídas individualmente e pastas excluídas
     * (cujo conteúdo é restaurado junto, como uma unidade).
     */
    fun observeEntries(): Flow<List<TrashEntry>> =
        combine(folders.observeTrashed(), notes.observeTrashed()) { fs, ns ->
            val fModels = fs.map { it.toModel() }
            val byId = fModels.associateBy { it.id }
            val folderEntries = fModels
                .filter { f -> val p = f.parentId?.let(byId::get); p == null || p.trashBatchId != f.trashBatchId }
                .map { f ->
                    TrashEntry.FolderItem(
                        f,
                        subfolders = fModels.count { it.trashBatchId == f.trashBatchId && it.id != f.id },
                        notes = ns.count { it.trashBatchId == f.trashBatchId },
                    )
                }
            val noteEntries = ns.filter { it.trashReason != TrashReason.FOLDER.key || it.trashBatchId == null }
                .map { TrashEntry.NoteItem(it.toModel()) }
            (folderEntries + noteEntries).sortedByDescending { it.deletedAt }
        }

    suspend fun trashNotes(ids: Collection<String>, reason: TrashReason = TrashReason.USER) {
        if (ids.isEmpty()) return
        val now = clock.now()
        db.withTransaction {
            ids.chunked(500).forEach { chunk ->
                notes.getMany(chunk).filter { it.deletedAt == null }.forEach { n ->
                    notes.upsert(
                        n.copy(
                            deletedAt = now, trashBatchId = Ids.newId(now), trashReason = reason.key,
                            updatedAt = now, revision = n.revision + 1,
                        ),
                    )
                }
            }
        }
    }

    /** Envia a pasta, suas subpastas e todas as notas delas para a lixeira, como um lote. */
    suspend fun trashFolder(folderId: String) {
        val now = clock.now()
        db.withTransaction {
            val all = folders.getActive().map { it.toModel() }
            val root = all.firstOrNull { it.id == folderId } ?: return@withTransaction
            val batch = Ids.newId(now)
            val group = listOf(root) + FolderTree.descendants(folderId, all)
            folders.upsertAll(group.map { it.toEntity().copy(deletedAt = now, trashBatchId = batch, updatedAt = now) })
            notes.getActiveInFolders(group.map { it.id }).forEach { n ->
                notes.upsert(
                    n.copy(
                        deletedAt = now, trashBatchId = batch, trashReason = TrashReason.FOLDER.key,
                        updatedAt = now, revision = n.revision + 1,
                    ),
                )
            }
        }
    }

    suspend fun restore(entry: TrashEntry) = when (entry) {
        is TrashEntry.NoteItem -> restoreNote(entry.note.id)
        is TrashEntry.FolderItem -> restoreFolderBatch(entry.folder.trashBatchId ?: "")
    }

    suspend fun restoreNote(id: String) {
        val now = clock.now()
        val days = tempDefaultDays()
        db.withTransaction {
            val n = notes.get(id) ?: return@withTransaction
            if (n.deletedAt == null) return@withTransaction
            val folder = n.folderId?.let { folders.get(it) }
            val folderOk = folder != null && folder.deletedAt == null
            val isTemp = n.kind == NoteKind.TEMPORARY.key
            // Uma temporária vencida ganha um novo prazo; senão expiraria de novo imediatamente.
            val expires = if (isTemp && n.expiresAt != null && n.expiresAt <= now) now + maxOf(days, 1) * DAY_MS else n.expiresAt
            notes.upsert(
                n.copy(
                    deletedAt = null, trashBatchId = null, trashReason = null,
                    folderId = if (folderOk) n.folderId else null,
                    expiresAt = expires, updatedAt = now, revision = n.revision + 1,
                ),
            )
        }
    }

    suspend fun restoreFolderBatch(batch: String) {
        if (batch.isEmpty()) return
        val now = clock.now()
        db.withTransaction {
            val group = folders.getByBatch(batch).map { it.toModel() }
            val ids = group.map { it.id }.toSet()
            for (f in group) {
                val parent = f.parentId?.let { folders.get(it) }
                val parentOk = f.parentId == null || f.parentId in ids || (parent != null && parent.deletedAt == null)
                folders.upsert(
                    f.toEntity().copy(
                        deletedAt = null, trashBatchId = null, updatedAt = now,
                        parentId = if (parentOk) f.parentId else null,
                    ),
                )
            }
            // Garante o limite de níveis caso o pai tenha mudado.
            val active = folders.getActive().map { it.toModel() }
            val fixed = FolderTree.normalize(active)
            fixed.zip(active).filter { (a, b) -> a.parentId != b.parentId }.forEach { (a, _) -> folders.upsert(a.toEntity()) }
            notes.getByBatch(batch).forEach { n ->
                notes.upsert(n.copy(deletedAt = null, trashBatchId = null, trashReason = null, updatedAt = now, revision = n.revision + 1))
            }
        }
    }

    suspend fun deleteForever(entry: TrashEntry) = db.withTransaction {
        when (entry) {
            is TrashEntry.NoteItem -> notes.deleteByIds(listOf(entry.note.id))
            is TrashEntry.FolderItem -> {
                val batch = entry.folder.trashBatchId
                if (batch != null) {
                    notes.deleteByIds(notes.getByBatch(batch).map { it.id })
                    folders.deleteByIds(folders.getByBatch(batch).map { it.id })
                } else {
                    folders.deleteByIds(listOf(entry.folder.id))
                }
            }
        }
    }

    suspend fun emptyTrash(): Int = db.withTransaction {
        val ns = notes.getTrashedBefore(Long.MAX_VALUE)
        notes.deleteByIds(ns.map { it.id })
        val fs = folders.getAll().filter { it.deletedAt != null }
        folders.deleteByIds(fs.map { it.id })
        ns.size + fs.size
    }

    /** Exclusão definitiva do que está na lixeira há mais tempo que a retenção. */
    suspend fun purgeOlderThan(before: Long): Int = db.withTransaction {
        val ns = notes.getTrashedBefore(before)
        notes.deleteByIds(ns.map { it.id })
        val fs = folders.getAll().filter { it.deletedAt != null && it.deletedAt <= before }
        // Não remove a pasta se alguma nota do mesmo lote ainda estiver na lixeira (mais recente).
        val removable = fs.filter { f -> f.trashBatchId == null || notes.getByBatch(f.trashBatchId).isEmpty() }
        folders.deleteByIds(removable.map { it.id })
        ns.size
    }

    suspend fun countPurgeable(before: Long): Int = notes.getTrashedBefore(before).size
}
