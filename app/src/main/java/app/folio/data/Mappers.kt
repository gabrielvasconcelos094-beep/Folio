package app.folio.data

import app.folio.core.TextNormalizer
import app.folio.data.db.BlockEntity
import app.folio.data.db.BlockWithNoteRow
import app.folio.data.db.FolderEntity
import app.folio.data.db.NoteEntity
import app.folio.model.Block
import app.folio.model.BlockCodec
import app.folio.model.Folder
import app.folio.model.Note
import app.folio.model.NoteKind
import app.folio.model.TrashReason

fun NoteEntity.toModel() = Note(
    id = id, folderId = folderId, title = title, colorKey = colorKey, kind = NoteKind.fromKey(kind),
    expiresAt = expiresAt, pinned = pinned, archived = archived, createdAt = createdAt, updatedAt = updatedAt,
    deletedAt = deletedAt, trashBatchId = trashBatchId, trashReason = TrashReason.fromKey(trashReason),
    preview = preview, revision = revision,
)

fun FolderEntity.toModel() = Folder(
    id = id, parentId = parentId, name = name, colorKey = colorKey, iconKey = iconKey, position = position,
    createdAt = createdAt, updatedAt = updatedAt, deletedAt = deletedAt, trashBatchId = trashBatchId,
)

fun Folder.toEntity() = FolderEntity(
    id = id, parentId = parentId, name = name, colorKey = colorKey, iconKey = iconKey, position = position,
    createdAt = createdAt, updatedAt = updatedAt, deletedAt = deletedAt, trashBatchId = trashBatchId,
)

fun BlockEntity.toModel(): Block = BlockCodec.decode(id, type, payload, starred, createdAt, updatedAt)

fun BlockWithNoteRow.toBlock(): Block = BlockCodec.decode(id, type, payload, starred, createdAt, updatedAt)

fun Block.toEntity(noteId: String, position: Int, now: Long): BlockEntity = BlockEntity(
    id = id,
    noteId = noteId,
    position = position,
    type = BlockCodec.typeKey(this),
    payload = BlockCodec.encodePayload(this),
    searchText = TextNormalizer.normalize(BlockCodec.searchableText(this)),
    starred = starred,
    createdAt = if (createdAt == 0L) now else createdAt,
    updatedAt = if (updatedAt == 0L) now else updatedAt,
)

/** Escapa curingas do LIKE ('%', '_' e a própria barra). */
fun escapeLike(q: String): String =
    q.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_")
