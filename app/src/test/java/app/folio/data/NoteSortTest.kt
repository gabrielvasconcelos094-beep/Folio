package app.folio.data

import app.folio.model.Note
import app.folio.model.NoteKind
import app.folio.model.SortMode
import com.google.common.truth.Truth.assertThat
import org.junit.Test

/** Testa NoteRepository.sort(), uma função estática pura (sem banco de dados). */
class NoteSortTest {

    private fun note(id: String, title: String, createdAt: Long, updatedAt: Long, pinned: Boolean = false) = Note(
        id = id, folderId = null, title = title, colorKey = null, kind = NoteKind.PERMANENT,
        expiresAt = null, pinned = pinned, archived = false, createdAt = createdAt, updatedAt = updatedAt,
        deletedAt = null, trashBatchId = null, trashReason = null, preview = "", revision = 1,
    )

    @Test
    fun `sort by modified puts most recently updated first`() {
        val a = note("a", "A", 1, 10)
        val b = note("b", "B", 1, 30)
        val c = note("c", "C", 1, 20)
        val sorted = NoteRepository.sort(listOf(a, b, c), SortMode.MODIFIED)
        assertThat(sorted.map { it.id }).containsExactly("b", "c", "a").inOrder()
    }

    @Test
    fun `sort by created puts most recently created first`() {
        val a = note("a", "A", 10, 999)
        val b = note("b", "B", 30, 1)
        val sorted = NoteRepository.sort(listOf(a, b), SortMode.CREATED)
        assertThat(sorted.map { it.id }).containsExactly("b", "a").inOrder()
    }

    @Test
    fun `sort by title is alphabetical and locale aware for accents`() {
        val a = note("a", "Árvore", 0, 0)
        val b = note("b", "Banana", 0, 0)
        val c = note("c", "abacate", 0, 0)
        val sorted = NoteRepository.sort(listOf(a, b, c), SortMode.TITLE)
        // Ordem alfabética ignorando caixa e tratando acentos de forma natural (pt-BR):
        // abacate, Árvore, Banana.
        assertThat(sorted.map { it.id }).containsExactly("c", "a", "b").inOrder()
    }

    @Test
    fun `pinned notes always come first regardless of sort mode`() {
        val old = note("old", "Z", 1, 1, pinned = true)
        val recent = note("recent", "A", 100, 100, pinned = false)
        val sorted = NoteRepository.sort(listOf(recent, old), SortMode.MODIFIED)
        assertThat(sorted.first().id).isEqualTo("old")
    }

    @Test
    fun `untitled notes sort to the end when sorting by title`() {
        val untitled = note("u", "", 0, 0)
        val titled = note("t", "Abacaxi", 0, 0)
        val sorted = NoteRepository.sort(listOf(untitled, titled), SortMode.TITLE)
        assertThat(sorted.map { it.id }).containsExactly("t", "u").inOrder()
    }
}
