package app.folio.data

import app.folio.model.Folder
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class FolderTreeTest {

    private fun folder(id: String, parent: String?) = Folder(
        id = id, parentId = parent, name = id, colorKey = "sage", iconKey = "folder", position = 0,
        createdAt = 0, updatedAt = 0, deletedAt = null, trashBatchId = null,
    )

    @Test
    fun `depth of root is 1`() {
        val a = folder("a", null)
        assertThat(FolderTree.depth("a", mapOf("a" to a))).isEqualTo(1)
    }

    @Test
    fun `depth counts through ancestors`() {
        val a = folder("a", null); val b = folder("b", "a"); val c = folder("c", "b")
        val byId = listOf(a, b, c).associateBy { it.id }
        assertThat(FolderTree.depth("c", byId)).isEqualTo(3)
    }

    @Test
    fun `descendants returns all nested children`() {
        val a = folder("a", null); val b = folder("b", "a"); val c = folder("c", "b"); val d = folder("d", "a")
        val all = listOf(a, b, c, d)
        val desc = FolderTree.descendants("a", all)
        assertThat(desc.map { it.id }).containsExactly("b", "c", "d")
    }

    @Test
    fun `normalize breaks cycles by moving to root`() {
        val a = folder("a", "b") // ciclo: a -> b -> a
        val b = folder("b", "a")
        val fixed = FolderTree.normalize(listOf(a, b))
        val byId = fixed.associateBy { it.id }
        // Pelo menos um dos dois deve ter sido movido para a raiz para quebrar o ciclo.
        assertThat(byId["a"]!!.parentId == null || byId["b"]!!.parentId == null).isTrue()
    }

    @Test
    fun `normalize sends orphaned parent reference to root`() {
        val a = folder("a", "pai-inexistente")
        val fixed = FolderTree.normalize(listOf(a))
        assertThat(fixed.first().parentId).isNull()
    }

    @Test
    fun `normalize enforces max folder depth by reparenting`() {
        // Cadeia de 5 níveis; o limite é MAX_FOLDER_DEPTH (3).
        val chain = (1..5).map { i -> folder("f$i", if (i == 1) null else "f${i - 1}") }
        val fixed = FolderTree.normalize(chain)
        val byId = fixed.associateBy { it.id }
        for (f in fixed) {
            assertThat(FolderTree.depth(f.id, byId)).isAtMost(app.folio.model.MAX_FOLDER_DEPTH)
        }
    }

    @Test
    fun `path returns ancestors in order from root to folder`() {
        val a = folder("a", null); val b = folder("b", "a"); val c = folder("c", "b")
        val byId = listOf(a, b, c).associateBy { it.id }
        val path = FolderTree.path("c", byId)
        assertThat(path.map { it.id }).containsExactly("a", "b", "c").inOrder()
    }

    @Test
    fun `height of leaf folder is 1`() {
        val a = folder("a", null)
        assertThat(FolderTree.height("a", listOf(a))).isEqualTo(1)
    }

    @Test
    fun `height counts the tallest branch`() {
        val a = folder("a", null); val b = folder("b", "a"); val c = folder("c", "b")
        assertThat(FolderTree.height("a", listOf(a, b, c))).isEqualTo(3)
    }
}
