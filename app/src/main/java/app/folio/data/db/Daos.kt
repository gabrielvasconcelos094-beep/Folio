package app.folio.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface FolderDao {
    @Query("SELECT * FROM folders WHERE deleted_at IS NULL ORDER BY position, name COLLATE NOCASE")
    fun observeActive(): Flow<List<FolderEntity>>

    @Query("SELECT * FROM folders WHERE deleted_at IS NULL")
    suspend fun getActive(): List<FolderEntity>

    @Query("SELECT * FROM folders")
    suspend fun getAll(): List<FolderEntity>

    @Query("SELECT * FROM folders WHERE deleted_at IS NOT NULL ORDER BY deleted_at DESC")
    fun observeTrashed(): Flow<List<FolderEntity>>

    @Query("SELECT * FROM folders WHERE id = :id")
    suspend fun get(id: String): FolderEntity?

    @Query("SELECT * FROM folders WHERE id = :id")
    fun observe(id: String): Flow<FolderEntity?>

    @Upsert
    suspend fun upsert(folder: FolderEntity)

    @Upsert
    suspend fun upsertAll(folders: List<FolderEntity>)

    @Query("SELECT * FROM folders WHERE trash_batch_id = :batch")
    suspend fun getByBatch(batch: String): List<FolderEntity>

    @Query("DELETE FROM folders WHERE id IN (:ids)")
    suspend fun deleteByIds(ids: List<String>)

    @Query("DELETE FROM folders")
    suspend fun deleteAll()

    @Query("SELECT COALESCE(MAX(position), -1) FROM folders WHERE parent_id IS :parentId")
    suspend fun maxPosition(parentId: String?): Int
}

@Dao
interface NoteDao {
    @Query("SELECT * FROM notes WHERE id = :id")
    suspend fun get(id: String): NoteEntity?

    @Query("SELECT * FROM notes WHERE id = :id")
    fun observe(id: String): Flow<NoteEntity?>

    @Query("SELECT * FROM notes WHERE id IN (:ids)")
    suspend fun getMany(ids: List<String>): List<NoteEntity>

    @Query("SELECT * FROM notes")
    suspend fun getAll(): List<NoteEntity>

    @Query(
        "SELECT * FROM notes WHERE deleted_at IS NULL AND kind = 'permanent' AND is_archived = 0 " +
            "AND folder_id IS :folderId",
    )
    fun observeInFolder(folderId: String?): Flow<List<NoteEntity>>

    @Query("SELECT * FROM notes WHERE deleted_at IS NULL AND kind = 'permanent' AND is_archived = 0 AND is_pinned = 1 ORDER BY updated_at DESC")
    fun observePinned(): Flow<List<NoteEntity>>

    @Query(
        "SELECT * FROM notes WHERE deleted_at IS NULL AND kind = 'permanent' AND is_archived = 0 " +
            "ORDER BY updated_at DESC LIMIT :limit",
    )
    fun observeRecent(limit: Int): Flow<List<NoteEntity>>

    @Query("SELECT * FROM notes WHERE deleted_at IS NULL AND is_archived = 1")
    fun observeArchived(): Flow<List<NoteEntity>>

    @Query("SELECT * FROM notes WHERE deleted_at IS NULL AND kind = 'temporary'")
    fun observeTemporary(): Flow<List<NoteEntity>>

    @Query("SELECT * FROM notes WHERE deleted_at IS NOT NULL ORDER BY deleted_at DESC")
    fun observeTrashed(): Flow<List<NoteEntity>>

    @Query(
        "SELECT folder_id, COUNT(*) AS count FROM notes WHERE deleted_at IS NULL AND kind = 'permanent' " +
            "AND is_archived = 0 AND folder_id IS NOT NULL GROUP BY folder_id",
    )
    fun observeFolderCounts(): Flow<List<FolderCountRow>>

    @Query("SELECT COUNT(*) FROM notes WHERE deleted_at IS NULL AND kind = 'permanent' AND is_archived = 0 AND folder_id IS NULL")
    fun observeUnfiledCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM notes WHERE deleted_at IS NULL AND is_archived = 1")
    fun observeArchivedCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM notes WHERE deleted_at IS NOT NULL")
    fun observeTrashedCount(): Flow<Int>

    @Query("SELECT * FROM notes WHERE deleted_at IS NULL AND folder_id IN (:folderIds)")
    suspend fun getActiveInFolders(folderIds: List<String>): List<NoteEntity>

    @Query("SELECT * FROM notes WHERE trash_batch_id = :batch")
    suspend fun getByBatch(batch: String): List<NoteEntity>

    /** Regra de expiração: SOMENTE notas temporárias, com prazo vencido e ainda não excluídas. */
    @Query(
        "SELECT * FROM notes WHERE kind = 'temporary' AND expires_at IS NOT NULL " +
            "AND expires_at <= :now AND deleted_at IS NULL",
    )
    suspend fun getExpiredTemporary(now: Long): List<NoteEntity>

    @Query("SELECT * FROM notes WHERE deleted_at IS NOT NULL AND deleted_at <= :before")
    suspend fun getTrashedBefore(before: Long): List<NoteEntity>

    @Query("SELECT * FROM notes WHERE deleted_at IS NULL AND (search_title LIKE '%' || :q || '%' ESCAPE '\\') ORDER BY updated_at DESC LIMIT 100")
    suspend fun searchTitles(q: String): List<NoteEntity>

    @Upsert
    suspend fun upsert(note: NoteEntity)

    @Upsert
    suspend fun upsertAll(notes: List<NoteEntity>)

    @Query("DELETE FROM notes WHERE id IN (:ids)")
    suspend fun deleteByIds(ids: List<String>)

    @Query("DELETE FROM notes")
    suspend fun deleteAll()
}

@Dao
interface BlockDao {
    @Query("SELECT * FROM blocks WHERE note_id = :noteId ORDER BY position")
    suspend fun forNote(noteId: String): List<BlockEntity>

    @Query("SELECT * FROM blocks WHERE note_id = :noteId ORDER BY position")
    fun observeForNote(noteId: String): Flow<List<BlockEntity>>

    @Query("SELECT * FROM blocks WHERE note_id IN (:noteIds) ORDER BY note_id, position")
    suspend fun forNotes(noteIds: List<String>): List<BlockEntity>

    @Query("SELECT * FROM blocks")
    suspend fun getAll(): List<BlockEntity>

    @Query("SELECT * FROM blocks WHERE id = :id")
    suspend fun get(id: String): BlockEntity?

    @Query(
        "SELECT b.id, b.note_id, b.position, b.type, b.payload, b.is_starred, b.created_at, b.updated_at, " +
            "n.title AS note_title, n.preview AS note_preview, n.kind AS note_kind " +
            "FROM blocks b JOIN notes n ON n.id = b.note_id " +
            "WHERE b.is_starred = 1 AND n.deleted_at IS NULL ORDER BY b.updated_at DESC",
    )
    fun observeStarred(): Flow<List<BlockWithNoteRow>>

    @Query(
        "SELECT b.id, b.note_id, b.position, b.type, b.payload, b.is_starred, b.created_at, b.updated_at, " +
            "n.title AS note_title, n.preview AS note_preview, n.kind AS note_kind " +
            "FROM blocks b JOIN notes n ON n.id = b.note_id " +
            "WHERE b.is_starred = 1 AND n.deleted_at IS NULL ORDER BY b.updated_at DESC",
    )
    suspend fun getStarred(): List<BlockWithNoteRow>

    @Query(
        "SELECT b.id, b.note_id, b.position, b.type, b.payload, b.is_starred, b.created_at, b.updated_at, " +
            "n.title AS note_title, n.preview AS note_preview, n.kind AS note_kind " +
            "FROM blocks b JOIN notes n ON n.id = b.note_id " +
            "WHERE n.deleted_at IS NULL AND b.search_text LIKE '%' || :q || '%' ESCAPE '\\' " +
            "ORDER BY n.updated_at DESC, b.position LIMIT 300",
    )
    suspend fun search(q: String): List<BlockWithNoteRow>

    @Upsert
    suspend fun upsertAll(blocks: List<BlockEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(blocks: List<BlockEntity>)

    @Query("DELETE FROM blocks WHERE note_id = :noteId AND id NOT IN (:keep)")
    suspend fun deleteForNoteExcept(noteId: String, keep: List<String>)

    @Query("DELETE FROM blocks WHERE note_id = :noteId")
    suspend fun deleteForNote(noteId: String)

    @Query("UPDATE blocks SET is_starred = :starred, updated_at = :now WHERE id = :id")
    suspend fun setStarred(id: String, starred: Boolean, now: Long)

    @Query("UPDATE blocks SET payload = :payload, search_text = :searchText, updated_at = :now WHERE id = :id")
    suspend fun updatePayload(id: String, payload: String, searchText: String, now: Long)

    @Query("DELETE FROM blocks")
    suspend fun deleteAll()
}

@Dao
interface CopyHistoryDao {
    @Query("SELECT * FROM copy_history ORDER BY copied_at DESC LIMIT 100")
    fun observe(): Flow<List<CopyHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: CopyHistoryEntity)

    @Query("DELETE FROM copy_history WHERE id NOT IN (SELECT id FROM copy_history ORDER BY copied_at DESC LIMIT :keep)")
    suspend fun trim(keep: Int)

    @Query("DELETE FROM copy_history WHERE text = :text")
    suspend fun deleteText(text: String)

    @Query("DELETE FROM copy_history WHERE id = :id")
    suspend fun delete(id: String)

    @Query("DELETE FROM copy_history")
    suspend fun clear()

    @Query("SELECT * FROM copy_history ORDER BY copied_at DESC")
    suspend fun getAll(): List<CopyHistoryEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAllIgnore(items: List<CopyHistoryEntity>)
}
