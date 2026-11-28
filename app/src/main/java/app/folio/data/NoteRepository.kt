package app.folio.data

import androidx.room.withTransaction
import app.folio.core.Clock
import app.folio.core.DAY_MS
import app.folio.core.Ids
import app.folio.core.TextNormalizer
import app.folio.data.db.BlockEntity
import app.folio.data.db.FolioDatabase
import app.folio.data.db.NoteEntity
import app.folio.model.Block
import app.folio.model.BlockCodec
import app.folio.model.BlockHit
import app.folio.model.BlockType
import app.folio.model.Note
import app.folio.model.NoteKind
import app.folio.model.NoteText
import app.folio.model.SortMode
import app.folio.model.StarredBlock
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.text.Collator
import java.util.Locale

data class NoteHit(val note: Note, val snippet: String, val archived: Boolean)

data class SearchResults(
    val query: String,
    val blocks: List<BlockHit>,
    val notes: List<NoteHit>,
) {
    val isEmpty get() = blocks.isEmpty() && notes.isEmpty()
}

class NoteRepository(private val db: FolioDatabase, private val clock: Clock) {
    private val notes = db.notes()
    private val blocks = db.blocks()

    // ---------- Observação ----------

    fun observeNote(id: String): Flow<Note?> = notes.observe(id).map { it?.toModel() }
    fun observeBlocks(noteId: String): Flow<List<Block>> = blocks.observeForNote(noteId).map { l -> l.map { it.toModel() } }
    fun observeInFolder(folderId: String?): Flow<List<Note>> = notes.observeInFolder(folderId).map { l -> l.map { it.toModel() } }
    fun observePinned(): Flow<List<Note>> = notes.observePinned().map { l -> l.map { it.toModel() } }
    fun observeRecent(limit: Int = 30): Flow<List<Note>> = notes.observeRecent(limit).map { l -> l.map { it.toModel() } }
    fun observeArchived(): Flow<List<Note>> = notes.observeArchived().map { l -> l.map { it.toModel() } }
    fun observeTemporary(): Flow<List<Note>> = notes.observeTemporary().map { l -> l.map { it.toModel() } }
    fun observeFolderCounts(): Flow<Map<String, Int>> = notes.observeFolderCounts().map { l -> l.associate { it.folderId to it.count } }
    fun observeUnfiledCount() = notes.observeUnfiledCount()
    fun observeArchivedCount() = notes.observeArchivedCount()
    fun observeTrashedCount() = notes.observeTrashedCount()

    fun observeStarred(): Flow<List<StarredBlock>> = blocks.observeStarred().map { rows ->
        rows.map { r -> StarredBlock(r.toBlock(), r.noteId, app.folio.model.displayTitle(r.noteTitle, r.notePreview)) }
    }

    suspend fun getStarred(): List<StarredBlock> = blocks.getStarred().map { r ->
        StarredBlock(r.toBlock(), r.noteId, app.folio.model.displayTitle(r.noteTitle, r.notePreview))
    }

    suspend fun getNote(id: String): Note? = notes.get(id)?.toModel()
    suspend fun getBlocks(noteId: String): List<Block> = blocks.forNote(noteId).map { it.toModel() }
    suspend fun getBlock(id: String): Block? = blocks.get(id)?.toModel()
    suspend fun getNoteIdForBlock(blockId: String): String? = blocks.get(blockId)?.noteId

    // ---------- Criação e edição ----------

    suspend fun createNote(
        folderId: String?,
        kind: NoteKind,
        tempDays: Int,
        title: String = "",
        initialBlocks: List<Block> = emptyList(),
    ): String {
        val now = clock.now()
        val id = Ids.newId(now)
        val blocksToSave = initialBlocks.ifEmpty { listOf(Block(Ids.newId(now), BlockType.PARAGRAPH)) }
        val entity = NoteEntity(
            id = id,
            folderId = if (kind == NoteKind.TEMPORARY) null else folderId,
            title = title,
            searchTitle = TextNormalizer.normalize(title),
            colorKey = null,
            kind = kind.key,
            expiresAt = if (kind == NoteKind.TEMPORARY && tempDays > 0) now + tempDays * DAY_MS else null,
            pinned = false,
            archived = false,
            createdAt = now,
            updatedAt = now,
            deletedAt = null,
            trashBatchId = null,
            trashReason = null,
            preview = NoteText.preview(blocksToSave),
            revision = 1,
        )
        db.withTransaction {
            notes.upsert(entity)
            blocks.insertAll(blocksToSave.mapIndexed { i, b -> b.toEntity(id, i, now) })
        }
        return id
    }

    /**
     * Grava título e blocos de uma nota como uma unidade (transação única).
     * Só altera o carimbo de modificação dos blocos que realmente mudaram.
     */
    suspend fun saveContent(noteId: String, title: String, newBlocks: List<Block>) {
        val now = clock.now()
        db.withTransaction {
            val note = notes.get(noteId) ?: return@withTransaction
            val existing = blocks.forNote(noteId).associateBy { it.id }
            val entities = newBlocks.mapIndexed { i, b ->
                val candidate = b.toEntity(noteId, i, now)
                val old = existing[b.id]
                when {
                    old == null -> candidate.copy(createdAt = now, updatedAt = now)
                    old.type == candidate.type && old.payload == candidate.payload && old.starred == candidate.starred ->
                        candidate.copy(createdAt = old.createdAt, updatedAt = old.updatedAt)
                    else -> candidate.copy(createdAt = old.createdAt, updatedAt = now)
                }
            }
            val changed = note.title != title ||
                entities.size != existing.size ||
                entities.any { e -> existing[e.id]?.let { it.position != e.position || it.payload != e.payload || it.type != e.type || it.starred != e.starred } ?: true }
            if (!changed) return@withTransaction
            blocks.deleteForNoteExcept(noteId, entities.map { it.id })
            blocks.upsertAll(entities)
            notes.upsert(
                note.copy(
                    title = title,
                    searchTitle = TextNormalizer.normalize(title),
                    preview = NoteText.preview(newBlocks),
                    updatedAt = now,
                    revision = note.revision + 1,
                ),
            )
        }
    }

    private suspend fun updateNotes(ids: Collection<String>, bump: Boolean = false, f: (NoteEntity) -> NoteEntity) {
        if (ids.isEmpty()) return
        val now = clock.now()
        db.withTransaction {
            ids.chunked(500).forEach { chunk ->
                notes.getMany(chunk).forEach { n ->
                    val updated = f(n)
                    if (updated != n) {
                        notes.upsert(
                            updated.copy(
                                revision = n.revision + 1,
                                updatedAt = if (bump) now else updated.updatedAt,
                            ),
                        )
                    }
                }
            }
        }
    }

    suspend fun setTitle(id: String, title: String) =
        updateNotes(listOf(id), bump = true) { it.copy(title = title, searchTitle = TextNormalizer.normalize(title)) }

    suspend fun setPinned(ids: Collection<String>, pinned: Boolean) = updateNotes(ids) { it.copy(pinned = pinned) }

    suspend fun setArchived(ids: Collection<String>, archived: Boolean) =
        updateNotes(ids) { if (it.kind == NoteKind.TEMPORARY.key) it else it.copy(archived = archived, pinned = if (archived) false else it.pinned) }

    suspend fun setColor(ids: Collection<String>, colorKey: String?) = updateNotes(ids) { it.copy(colorKey = colorKey) }

    /** Move notas permanentes para uma pasta (ou para "Sem pasta" quando null). */
    suspend fun moveToFolder(ids: Collection<String>, folderId: String?) =
        updateNotes(ids, bump = true) { if (it.kind == NoteKind.TEMPORARY.key) it else it.copy(folderId = folderId) }

    suspend fun extendExpiry(ids: Collection<String>, days: Int) {
        val now = clock.now()
        updateNotes(ids, bump = true) { n ->
            if (n.kind != NoteKind.TEMPORARY.key) n
            else n.copy(expiresAt = maxOf(n.expiresAt ?: now, now) + days * DAY_MS)
        }
    }

    suspend fun setNoExpiry(ids: Collection<String>) =
        updateNotes(ids, bump = true) { n -> if (n.kind != NoteKind.TEMPORARY.key) n else n.copy(expiresAt = null) }

    suspend fun setExpiryInDays(ids: Collection<String>, days: Int) {
        val now = clock.now()
        updateNotes(ids, bump = true) { n -> if (n.kind != NoteKind.TEMPORARY.key) n else n.copy(expiresAt = now + days * DAY_MS) }
    }

    /** Temporária -> permanente: zera o prazo na mesma transação e coloca na pasta escolhida. */
    suspend fun makePermanent(ids: Collection<String>, folderId: String?) =
        updateNotes(ids, bump = true) { n ->
            n.copy(kind = NoteKind.PERMANENT.key, expiresAt = null, folderId = folderId)
        }

    /** Permanente -> temporária: sai da pasta, ganha prazo a partir de agora. */
    suspend fun makeTemporary(ids: Collection<String>, days: Int) {
        val now = clock.now()
        updateNotes(ids, bump = true) { n ->
            n.copy(
                kind = NoteKind.TEMPORARY.key, folderId = null, archived = false, pinned = false,
                expiresAt = if (days > 0) now + days * DAY_MS else null,
            )
        }
    }

    suspend fun duplicate(id: String): String? {
        val now = clock.now()
        val note = notes.get(id) ?: return null
        val src = blocks.forNote(id)
        val newId = Ids.newId(now)
        db.withTransaction {
            notes.upsert(
                note.copy(
                    id = newId,
                    title = if (note.title.isBlank()) "" else "${note.title} (cópia)",
                    searchTitle = TextNormalizer.normalize(if (note.title.isBlank()) "" else "${note.title} (cópia)"),
                    pinned = false,
                    createdAt = now, updatedAt = now, revision = 1,
                    deletedAt = null, trashBatchId = null, trashReason = null,
                    expiresAt = note.expiresAt?.let { if (note.kind == NoteKind.TEMPORARY.key) maxOf(it, now + DAY_MS) else null },
                ),
            )
            blocks.insertAll(
                src.map { b -> b.copy(id = Ids.newId(now), noteId = newId, starred = false, createdAt = now, updatedAt = now) },
            )
        }
        return newId
    }

    suspend fun setStarred(blockId: String, starred: Boolean) {
        val now = clock.now()
        db.withTransaction {
            val b = blocks.get(blockId) ?: return@withTransaction
            blocks.setStarred(blockId, starred, now)
            notes.get(b.noteId)?.let { notes.upsert(it.copy(revision = it.revision + 1)) }
        }
    }

    suspend fun setTodoChecked(blockId: String, checked: Boolean) {
        val now = clock.now()
        db.withTransaction {
            val e = blocks.get(blockId) ?: return@withTransaction
            val b = e.toModel()
            if (b.type != BlockType.TODO) return@withTransaction
            val nb = b.copy(checked = checked)
            blocks.updatePayload(blockId, BlockCodec.encodePayload(nb), e.searchText, now)
            notes.get(e.noteId)?.let { notes.upsert(it.copy(updatedAt = now, revision = it.revision + 1)) }
        }
    }

    /** Remove definitivamente uma nota recém-criada que ficou vazia (nunca teve conteúdo). */
    suspend fun discardIfEmpty(id: String): Boolean {
        val note = notes.get(id) ?: return false
        val bl = blocks.forNote(id).map { it.toModel() }
        val empty = note.title.isBlank() && bl.all { it.isEmpty }
        if (empty) notes.deleteByIds(listOf(id))
        return empty
    }

    // ---------- Busca ----------

    suspend fun search(raw: String): SearchResults {
        val tokens = TextNormalizer.normalize(raw).split(Regex("\\s+")).filter { it.isNotBlank() }
        if (tokens.isEmpty()) return SearchResults(raw, emptyList(), emptyList())
        val key = escapeLike(tokens.maxBy { it.length })
        val blockRows = blocks.search(key)
        val titleNotes = notes.searchTitles(key)
        val candidateIds = (blockRows.map { it.noteId } + titleNotes.map { it.id }).distinct()
        if (candidateIds.isEmpty()) return SearchResults(raw, emptyList(), emptyList())

        val noteMap = candidateIds.chunked(500).flatMap { notes.getMany(it) }
            .filter { it.deletedAt == null }.associateBy { it.id }
        val blocksByNote: Map<String, List<BlockEntity>> =
            candidateIds.chunked(500).flatMap { blocks.forNotes(it) }.groupBy { it.noteId }

        val blockHits = mutableListOf<BlockHit>()
        val noteHits = mutableListOf<NoteHit>()
        for (id in candidateIds) {
            val n = noteMap[id] ?: continue
            val bl = blocksByNote[id].orEmpty()
            val hay = buildString {
                append(n.searchTitle)
                bl.forEach { append('\n').append(it.searchText) }
            }
            if (!tokens.all { hay.contains(it) }) continue
            val model = n.toModel()
            val firstMatch = bl.firstOrNull { b -> tokens.any { b.searchText.contains(it) } }?.toModel()
            val snippet = firstMatch?.let { if (it.type == BlockType.LINK) it.url else it.text }?.take(200) ?: n.preview.take(200)
            noteHits += NoteHit(model, snippet, n.archived)
            for (b in bl) {
                if (b.type != BlockType.COPYABLE.key && b.type != BlockType.CODE.key) continue
                val local = n.searchTitle + "\n" + b.searchText
                if (tokens.all { local.contains(it) } && tokens.any { b.searchText.contains(it) }) {
                    blockHits += BlockHit(b.toModel(), n.id, app.folio.model.displayTitle(n.title, n.preview), model.kind)
                }
            }
        }
        val sortedNotes = noteHits.sortedWith(
            compareByDescending<NoteHit> { h -> tokens.all { h.note.title.let(TextNormalizer::normalize).contains(it) } }
                .thenByDescending { it.note.updatedAt },
        )
        return SearchResults(raw, blockHits.take(60), sortedNotes.take(100))
    }

    companion object {
        private val collator: Collator = Collator.getInstance(Locale.forLanguageTag("pt-BR")).apply { strength = Collator.PRIMARY }

        fun sort(list: List<Note>, mode: SortMode, pinnedFirst: Boolean = true): List<Note> {
            val base: Comparator<Note> = when (mode) {
                SortMode.MODIFIED -> compareByDescending { it.updatedAt }
                SortMode.CREATED -> compareByDescending { it.createdAt }
                SortMode.TITLE -> Comparator { a, b ->
                    collator.compare(
                        app.folio.model.displayTitle(a.title, a.preview).ifBlank { "￿" },
                        app.folio.model.displayTitle(b.title, b.preview).ifBlank { "￿" },
                    )
                }
            }
            return if (pinnedFirst) list.sortedWith(compareByDescending<Note> { it.pinned }.then(base)) else list.sortedWith(base)
        }
    }
}
