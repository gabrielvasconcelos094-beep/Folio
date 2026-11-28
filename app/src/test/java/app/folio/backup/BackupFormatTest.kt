package app.folio.backup

import app.folio.model.NoteKind
import com.google.common.truth.Truth.assertThat
import org.junit.Test

/**
 * Testes da sanitização de um backup bruto: uma função pura, sem dependência de
 * banco de dados. Os testes de ponta a ponta (criptografia/zip/checksum e
 * restauração real) estão em BackupManagerIntegrationTest, que usa Room em memória.
 */
class BackupFormatTest {

    @Test
    fun `sanitize deduplicates folders by id`() {
        val dup = BackupFolder(id = "f1", name = "Pasta")
        val raw = BackupData(folders = listOf(dup, dup.copy(name = "Pasta duplicada")))
        val (clean, warnings) = sanitizeBackupData(raw)
        assertThat(clean.folders).hasSize(1)
        assertThat(warnings).isNotEmpty()
    }

    @Test
    fun `sanitize drops blocks referencing missing notes`() {
        val raw = BackupData(
            notes = listOf(BackupNote(id = "n1")),
            blocks = listOf(
                BackupBlock(id = "b1", noteId = "n1", position = 0, type = "paragraph"),
                BackupBlock(id = "b2", noteId = "nota-inexistente", position = 0, type = "paragraph"),
            ),
        )
        val (clean, warnings) = sanitizeBackupData(raw)
        assertThat(clean.blocks.map { it.id }).containsExactly("b1")
        assertThat(warnings.any { it.contains("sem nota") }).isTrue()
    }

    @Test
    fun `sanitize clears folder reference for temporary notes`() {
        val raw = BackupData(
            folders = listOf(BackupFolder(id = "f1", name = "Pasta")),
            notes = listOf(BackupNote(id = "n1", folderId = "f1", kind = NoteKind.TEMPORARY.key)),
        )
        val (clean, _) = sanitizeBackupData(raw)
        assertThat(clean.notes.first().folderId).isNull()
    }

    @Test
    fun `sanitize routes notes with dangling folder reference to unfiled`() {
        val raw = BackupData(notes = listOf(BackupNote(id = "n1", folderId = "pasta-que-nao-existe")))
        val (clean, warnings) = sanitizeBackupData(raw)
        assertThat(clean.notes.first().folderId).isNull()
        assertThat(warnings.any { it.contains("pasta") }).isTrue()
    }

    @Test
    fun `sanitize deduplicates copy history`() {
        val entry = BackupCopy(id = "c1", text = "x")
        val raw = BackupData(copyHistory = listOf(entry, entry))
        val (clean, _) = sanitizeBackupData(raw)
        assertThat(clean.copyHistory).hasSize(1)
    }

    @Test
    fun `sanitize breaks folder cycles`() {
        val a = BackupFolder(id = "a", name = "a", parentId = "b")
        val b = BackupFolder(id = "b", name = "b", parentId = "a")
        val raw = BackupData(folders = listOf(a, b))
        val (clean, _) = sanitizeBackupData(raw)
        val byId = clean.folders.associateBy { it.id }
        assertThat(byId["a"]!!.parentId == null || byId["b"]!!.parentId == null).isTrue()
    }

    @Test
    fun `sha256 is deterministic and 64 hex chars`() {
        val a = BackupManager.sha256("conteudo".toByteArray())
        val b = BackupManager.sha256("conteudo".toByteArray())
        assertThat(a).isEqualTo(b)
        assertThat(a).hasLength(64)
        assertThat(a).matches("[0-9a-f]{64}")
    }

    @Test
    fun `sha256 differs for different content`() {
        val a = BackupManager.sha256("um".toByteArray())
        val b = BackupManager.sha256("dois".toByteArray())
        assertThat(a).isNotEqualTo(b)
    }
}

private fun BackupFolder(id: String, name: String, parentId: String? = null) =
    app.folio.backup.BackupFolder(id = id, name = name, parentId = parentId)

private fun BackupNote(id: String, folderId: String? = null, kind: String = NoteKind.PERMANENT.key) =
    app.folio.backup.BackupNote(id = id, folderId = folderId, kind = kind)
