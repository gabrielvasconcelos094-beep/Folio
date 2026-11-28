package app.folio.data.db

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "folders",
    indices = [Index("parent_id"), Index("deleted_at"), Index("trash_batch_id")],
)
data class FolderEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "parent_id") val parentId: String?,
    val name: String,
    @ColumnInfo(name = "color_key") val colorKey: String,
    @ColumnInfo(name = "icon_key") val iconKey: String,
    val position: Int,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
    @ColumnInfo(name = "deleted_at") val deletedAt: Long?,
    @ColumnInfo(name = "trash_batch_id") val trashBatchId: String?,
)

@Entity(
    tableName = "notes",
    indices = [
        Index("folder_id"), Index("kind"), Index("deleted_at"), Index("updated_at"),
        Index("trash_batch_id"), Index("expires_at"),
    ],
)
data class NoteEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "folder_id") val folderId: String?,
    val title: String,
    @ColumnInfo(name = "search_title") val searchTitle: String,
    @ColumnInfo(name = "color_key") val colorKey: String?,
    val kind: String,
    @ColumnInfo(name = "expires_at") val expiresAt: Long?,
    @ColumnInfo(name = "is_pinned") val pinned: Boolean,
    @ColumnInfo(name = "is_archived") val archived: Boolean,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
    @ColumnInfo(name = "deleted_at") val deletedAt: Long?,
    @ColumnInfo(name = "trash_batch_id") val trashBatchId: String?,
    @ColumnInfo(name = "trash_reason") val trashReason: String?,
    val preview: String,
    val revision: Int,
)

@Entity(
    tableName = "blocks",
    foreignKeys = [
        ForeignKey(
            entity = NoteEntity::class,
            parentColumns = ["id"],
            childColumns = ["note_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("note_id"), Index("is_starred")],
)
data class BlockEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "note_id") val noteId: String,
    val position: Int,
    val type: String,
    val payload: String,
    @ColumnInfo(name = "search_text") val searchText: String,
    @ColumnInfo(name = "is_starred") val starred: Boolean,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
)

@Entity(tableName = "copy_history", indices = [Index("copied_at")])
data class CopyHistoryEntity(
    @PrimaryKey val id: String,
    val text: String,
    val label: String,
    @ColumnInfo(name = "note_id") val noteId: String?,
    @ColumnInfo(name = "copied_at") val copiedAt: Long,
)

/** Linha de resultado: bloco + dados mínimos da nota. */
data class BlockWithNoteRow(
    val id: String,
    @ColumnInfo(name = "note_id") val noteId: String,
    val position: Int,
    val type: String,
    val payload: String,
    @ColumnInfo(name = "is_starred") val starred: Boolean,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
    @ColumnInfo(name = "note_title") val noteTitle: String,
    @ColumnInfo(name = "note_preview") val notePreview: String,
    @ColumnInfo(name = "note_kind") val noteKind: String,
)

data class FolderCountRow(
    @ColumnInfo(name = "folder_id") val folderId: String,
    val count: Int,
)
