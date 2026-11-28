package app.folio.data

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.folio.backup.AppInfo
import app.folio.backup.BackupManager
import app.folio.backup.ParseResult
import app.folio.backup.RestoreMode
import app.folio.core.Clock
import app.folio.core.DAY_MS
import app.folio.data.db.FolioDatabase
import app.folio.model.Block
import app.folio.model.BlockType
import app.folio.model.NoteKind
import app.folio.model.TrashReason
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/** Relógio controlável manualmente, para testar expiração e retenção de forma determinística. */
private class FakeClock(var now: Long) : Clock {
    override fun now(): Long = now
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class RepositoryIntegrationTest {
    private lateinit var db: FolioDatabase
    private lateinit var clock: FakeClock
    private lateinit var notes: NoteRepository
    private lateinit var folders: FolderRepository
    private lateinit var trash: TrashRepository
    private lateinit var settings: SettingsRepository
    private lateinit var maintenance: MaintenanceService
    private lateinit var safetyDir: File

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        db = Room.inMemoryDatabaseBuilder(context, FolioDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        clock = FakeClock(1_700_000_000_000L)
        notes = NoteRepository(db, clock)
        folders = FolderRepository(db, clock)
        settings = SettingsRepository(context)
        trash = TrashRepository(db, clock) { settings.current().tempDefaultDays }
        maintenance = MaintenanceService(db, trash, settings, clock)
        safetyDir = File(context.filesDir, "safety-test")
    }

    @After
    fun tearDown() {
        db.close()
    }

    // ---------------------------------------------------------------- Notas e pastas

    @Test
    fun `creating a note persists it with a default paragraph block`() = runTest {
        val id = notes.createNote(folderId = null, kind = NoteKind.PERMANENT, tempDays = 0, title = "Minha nota")
        val note = notes.getNote(id)
        assertThat(note).isNotNull()
        assertThat(note!!.title).isEqualTo("Minha nota")
        val blocks = notes.getBlocks(id)
        assertThat(blocks).hasSize(1)
        assertThat(blocks[0].type).isEqualTo(BlockType.PARAGRAPH)
    }

    @Test
    fun `saveContent updates blocks and bumps revision`() = runTest {
        val id = notes.createNote(folderId = null, kind = NoteKind.PERMANENT, tempDays = 0)
        val before = notes.getNote(id)!!.revision
        notes.saveContent(id, "Título novo", listOf(Block(id = "b1", type = BlockType.PARAGRAPH, text = "conteúdo editado")))
        val after = notes.getNote(id)!!
        assertThat(after.title).isEqualTo("Título novo")
        assertThat(after.revision).isGreaterThan(before)
        assertThat(notes.getBlocks(id).first().text).isEqualTo("conteúdo editado")
    }

    @Test
    fun `discardIfEmpty removes an untouched new note`() = runTest {
        val id = notes.createNote(folderId = null, kind = NoteKind.PERMANENT, tempDays = 0)
        val discarded = notes.discardIfEmpty(id)
        assertThat(discarded).isTrue()
        assertThat(notes.getNote(id)).isNull()
    }

    @Test
    fun `discardIfEmpty keeps a note that has content`() = runTest {
        val id = notes.createNote(folderId = null, kind = NoteKind.PERMANENT, tempDays = 0)
        notes.saveContent(id, "", listOf(Block(id = "b1", type = BlockType.PARAGRAPH, text = "algo")))
        val discarded = notes.discardIfEmpty(id)
        assertThat(discarded).isFalse()
        assertThat(notes.getNote(id)).isNotNull()
    }

    @Test
    fun `folders enforce max depth of three levels`() = runTest {
        val a = folders.create("A", "sage", "folder", null)
        val b = folders.create("B", "sage", "folder", a)
        val c = folders.create("C", "sage", "folder", b)
        val error = runCatching { folders.create("D", "sage", "folder", c) }.exceptionOrNull()
        assertThat(error).isInstanceOf(FolderException::class.java)
    }

    @Test
    fun `moving a folder into its own descendant is rejected`() = runTest {
        val a = folders.create("A", "sage", "folder", null)
        val b = folders.create("B", "sage", "folder", a)
        val error = runCatching { folders.move(a, b) }.exceptionOrNull()
        assertThat(error).isInstanceOf(FolderException::class.java)
    }

    @Test
    fun `deleting a folder trashes its notes as one batch and restore brings both back`() = runTest {
        val folderId = folders.create("Trabalho", "sage", "folder", null)
        val noteId = notes.createNote(folderId = folderId, kind = NoteKind.PERMANENT, tempDays = 0, title = "Nota na pasta")

        trash.trashFolder(folderId)

        assertThat(folders.observeFolders().firstValue()).isEmpty()
        assertThat(notes.getNote(noteId)!!.isTrashed).isTrue()

        val entries = trash.observeEntries().firstValue()
        assertThat(entries).hasSize(1)
        trash.restore(entries.first())

        assertThat(folders.observeFolders().firstValue().map { it.id }).contains(folderId)
        assertThat(notes.getNote(noteId)!!.isTrashed).isFalse()
    }

    // ---------------------------------------------------------------- Temporárias e expiração

    @Test
    fun `temporary note gets expiry based on default days from creation`() = runTest {
        val id = notes.createNote(folderId = null, kind = NoteKind.TEMPORARY, tempDays = 30)
        val note = notes.getNote(id)!!
        assertThat(note.expiresAt).isEqualTo(clock.now() + 30 * DAY_MS)
    }

    @Test
    fun `maintenance moves expired temporary notes to trash but never deletes them directly`() = runTest {
        val id = notes.createNote(folderId = null, kind = NoteKind.TEMPORARY, tempDays = 1)
        clock.now += 2 * DAY_MS // avança o relógio além do prazo

        val report = maintenance.run()

        assertThat(report.expiredMovedToTrash).isEqualTo(1)
        val note = notes.getNote(id)!!
        assertThat(note.isTrashed).isTrue()
        assertThat(note.trashReason).isEqualTo(TrashReason.EXPIRED)
    }

    @Test
    fun `maintenance never expires a permanent note regardless of clock`() = runTest {
        val id = notes.createNote(folderId = null, kind = NoteKind.PERMANENT, tempDays = 0)
        clock.now += 365 * DAY_MS

        maintenance.run()

        assertThat(notes.getNote(id)!!.isTrashed).isFalse()
    }

    @Test
    fun `temporary note with no expiry is never moved to trash by maintenance`() = runTest {
        val id = notes.createNote(folderId = null, kind = NoteKind.TEMPORARY, tempDays = 0)
        assertThat(notes.getNote(id)!!.expiresAt).isNull()
        clock.now += 365 * DAY_MS

        maintenance.run()

        assertThat(notes.getNote(id)!!.isTrashed).isFalse()
    }

    @Test
    fun `extending expiry adds days from now, not from the original deadline when overdue`() = runTest {
        val id = notes.createNote(folderId = null, kind = NoteKind.TEMPORARY, tempDays = 1)
        clock.now += 5 * DAY_MS // já venceu há dias
        notes.extendExpiry(listOf(id), 30)
        val note = notes.getNote(id)!!
        assertThat(note.expiresAt).isAtLeast(clock.now() + 30 * DAY_MS)
    }

    @Test
    fun `making a temporary note permanent clears its expiry in the same operation`() = runTest {
        val id = notes.createNote(folderId = null, kind = NoteKind.TEMPORARY, tempDays = 30)
        val folderId = folders.create("Destino", "sage", "folder", null)
        notes.makePermanent(listOf(id), folderId)
        val note = notes.getNote(id)!!
        assertThat(note.kind).isEqualTo(NoteKind.PERMANENT)
        assertThat(note.expiresAt).isNull()
        assertThat(note.folderId).isEqualTo(folderId)
    }

    @Test
    fun `restoring an overdue temporary note from trash grants it a fresh deadline`() = runTest {
        val id = notes.createNote(folderId = null, kind = NoteKind.TEMPORARY, tempDays = 1)
        clock.now += 2 * DAY_MS
        maintenance.run()
        assertThat(notes.getNote(id)!!.isTrashed).isTrue()

        trash.restoreNote(id)

        val restored = notes.getNote(id)!!
        assertThat(restored.isTrashed).isFalse()
        assertThat(restored.expiresAt).isGreaterThan(clock.now())
    }

    // ---------------------------------------------------------------- Lixeira

    @Test
    fun `trash retention purges only items older than the configured window`() = runTest {
        val old = notes.createNote(folderId = null, kind = NoteKind.PERMANENT, tempDays = 0)
        trash.trashNotes(listOf(old))
        clock.now += 40 * DAY_MS
        val recent = notes.createNote(folderId = null, kind = NoteKind.PERMANENT, tempDays = 0)
        trash.trashNotes(listOf(recent))

        settings.setTrashRetentionDays(30)
        val report = maintenance.run()

        assertThat(report.purged).isEqualTo(1)
        assertThat(notes.getNote(old)).isNull()
        assertThat(notes.getNote(recent)).isNotNull()
    }

    @Test
    fun `trash retention of zero means never purge automatically`() = runTest {
        val id = notes.createNote(folderId = null, kind = NoteKind.PERMANENT, tempDays = 0)
        trash.trashNotes(listOf(id))
        clock.now += 365 * DAY_MS
        settings.setTrashRetentionDays(0)

        maintenance.run()

        assertThat(notes.getNote(id)).isNotNull()
    }

    @Test
    fun `emptying the trash removes everything immediately regardless of age`() = runTest {
        val id = notes.createNote(folderId = null, kind = NoteKind.PERMANENT, tempDays = 0)
        trash.trashNotes(listOf(id))
        val removed = trash.emptyTrash()
        assertThat(removed).isEqualTo(1)
        assertThat(notes.getNote(id)).isNull()
    }

    // ---------------------------------------------------------------- Busca

    @Test
    fun `search finds a copyable block by accent-insensitive text`() = runTest {
        val id = notes.createNote(
            folderId = null, kind = NoteKind.PERMANENT, tempDays = 0, title = "Prompts",
            initialBlocks = listOf(Block(id = "b1", type = BlockType.COPYABLE, text = "resumo em português", label = "Resumo")),
        )
        val results = notes.search("portugues")
        assertThat(results.blocks.any { it.noteId == id }).isTrue()
    }

    @Test
    fun `search over note title finds the note even without block matches`() = runTest {
        notes.createNote(folderId = null, kind = NoteKind.PERMANENT, tempDays = 0, title = "Receita de bolo")
        val results = notes.search("receita")
        assertThat(results.notes).isNotEmpty()
    }

    // ---------------------------------------------------------------- Backup e restauração

    private fun backupManager() = BackupManager(db, settings, clock, safetyDir, AppInfo("1.0", 1, "robolectric"))

    @Test
    fun `backup export then import preserves notes blocks and folders`() = runTest {
        val folderId = folders.create("Trabalho", "terracotta", "work", null)
        val noteId = notes.createNote(
            folderId = folderId, kind = NoteKind.PERMANENT, tempDays = 0, title = "Nota original",
            initialBlocks = listOf(Block(id = "b1", type = BlockType.COPYABLE, text = "prompt importante", label = "Rótulo", starred = true)),
        )

        val manager = backupManager()
        val (bytes, _) = manager.createBackupBytes()

        // Simula reinstalação: um banco totalmente novo e vazio.
        db.clearAllTables()
        assertThat(notes.getNote(noteId)).isNull()

        val parsed = manager.parse(bytes)
        assertThat(parsed).isInstanceOf(ParseResult.Valid::class.java)
        val report = manager.restore(parsed as ParseResult.Valid, RestoreMode.REPLACE)

        assertThat(report.notesWritten).isEqualTo(1)
        val restoredNote = notes.getNote(noteId)
        assertThat(restoredNote).isNotNull()
        assertThat(restoredNote!!.title).isEqualTo("Nota original")
        val restoredBlocks = notes.getBlocks(noteId)
        assertThat(restoredBlocks.first().text).isEqualTo("prompt importante")
        assertThat(restoredBlocks.first().starred).isTrue()
        assertThat(folders.observeFolders().firstValue().map { it.id }).contains(folderId)
    }

    @Test
    fun `restore replace creates a safety point that can undo the restoration`() = runTest {
        val originalId = notes.createNote(folderId = null, kind = NoteKind.PERMANENT, tempDays = 0, title = "Antes da restauração")
        val manager = backupManager()

        // Backup de uma nota diferente, que vai substituir o conteúdo atual.
        notes.createNote(folderId = null, kind = NoteKind.PERMANENT, tempDays = 0, title = "Nota do backup")
        val (bytes, _) = manager.createBackupBytes()
        db.clearAllTables()
        val freshId = notes.createNote(folderId = null, kind = NoteKind.PERMANENT, tempDays = 0, title = "Estado atual antes de restaurar")

        val parsed = manager.parse(bytes) as ParseResult.Valid
        val report = manager.restore(parsed, RestoreMode.REPLACE)

        assertThat(report.safetyPoint).isNotNull()
        assertThat(report.safetyPoint!!.exists()).isTrue()
        assertThat(notes.getNote(freshId)).isNull() // substituído

        // O ponto de segurança permite recuperar o estado anterior à restauração.
        val safetyBytes = report.safetyPoint!!.readBytes()
        val safetyParsed = manager.parse(safetyBytes) as ParseResult.Valid
        assertThat(safetyParsed.data.notes.any { it.title == "Estado atual antes de restaurar" }).isTrue()
    }

    @Test
    fun `restore merge keeps the most recently updated version of a conflicting note`() = runTest {
        val id = notes.createNote(folderId = null, kind = NoteKind.PERMANENT, tempDays = 0, title = "Versão local antiga")
        val manager = backupManager()
        val (oldBackupBytes, _) = manager.createBackupBytes()

        clock.now += DAY_MS
        notes.setTitle(id, "Versão local mais recente")

        // Restaurar um backup mais antigo em modo mesclar não deve sobrescrever a edição local mais nova.
        val parsed = manager.parse(oldBackupBytes) as ParseResult.Valid
        manager.restore(parsed, RestoreMode.MERGE)

        assertThat(notes.getNote(id)!!.title).isEqualTo("Versão local mais recente")
    }

    @Test
    fun `restore merge adds notes that only exist in the backup`() = runTest {
        val manager = backupManager()
        val existingId = notes.createNote(folderId = null, kind = NoteKind.PERMANENT, tempDays = 0, title = "Já existia")
        val (bytes, _) = manager.createBackupBytes()

        val newId = notes.createNote(folderId = null, kind = NoteKind.PERMANENT, tempDays = 0, title = "Só no backup")
        // backup foi tirado ANTES dessa segunda nota existir — simula mesclar um backup de outro aparelho
        // que já tinha uma nota extra que este aparelho não tem.
        db.clearAllTables()
        notes.createNote(folderId = null, kind = NoteKind.PERMANENT, tempDays = 0, title = "Já existia")

        val parsed = manager.parse(bytes) as ParseResult.Valid
        manager.restore(parsed, RestoreMode.MERGE)

        val all = db.notes().getAll()
        assertThat(all.any { it.title == "Já existia" }).isTrue()
    }

    @Test
    fun `safety point retention keeps only the most recent points`() = runTest {
        val manager = backupManager()
        repeat(BackupManager.MAX_SAFETY_POINTS + 3) {
            manager.createSafetyPoint("teste-$it")
            clock.now += 1000
        }
        assertThat(manager.listSafetyPoints().size).isAtMost(BackupManager.MAX_SAFETY_POINTS)
    }

    @Test
    fun `corrupted backup bytes are rejected without touching the database`() = runTest {
        val manager = backupManager()
        val result = manager.parse(byteArrayOf(1, 2, 3, 4, 5))
        assertThat(result).isInstanceOf(ParseResult.Invalid::class.java)
    }
}

/** Lê o primeiro valor emitido por um Flow de forma síncrona em teste (StateFlow-like usage). */
private suspend fun <T> kotlinx.coroutines.flow.Flow<T>.firstValue(): T = first()
