package app.folio.model

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class NoteTextTest {

    private fun block(type: BlockType, text: String = "", label: String = "", checked: Boolean = false, indent: Int = 0, url: String = "") =
        Block(id = "id-${(0..999999).random()}", type = type, text = text, label = label, checked = checked, indent = indent, url = url)

    @Test
    fun `markdown wraps copyable in fence`() {
        val b = block(BlockType.COPYABLE, text = "hello world", label = "Prompt")
        val md = NoteText.blockToMarkdown(b)
        assertThat(md).contains("```")
        assertThat(md).contains("hello world")
        assertThat(md).contains("Prompt")
    }

    @Test
    fun `markdown code block includes language`() {
        val b = Block("id", BlockType.CODE, text = "val x = 1", language = "kotlin")
        val md = NoteText.blockToMarkdown(b)
        assertThat(md).contains("```kotlin")
        assertThat(md).contains("val x = 1")
    }

    @Test
    fun `fence escapes when text contains backticks`() {
        val b = block(BlockType.COPYABLE, text = "here is ```code``` inline")
        val md = NoteText.blockToMarkdown(b)
        // A cerca usada deve ser maior que a maior sequência de backticks do texto.
        assertThat(md.lines().first()).isEqualTo("````")
    }

    @Test
    fun `numbered list restarts per contiguous run`() {
        val items = listOf(
            block(BlockType.NUMBERED, text = "um"),
            block(BlockType.NUMBERED, text = "dois"),
            block(BlockType.BULLET, text = "intermediario"),
            block(BlockType.NUMBERED, text = "um de novo"),
        )
        val md = NoteText.blocksToMarkdown(items)
        assertThat(md).contains("1. um")
        assertThat(md).contains("2. dois")
        assertThat(md).contains("1. um de novo")
    }

    @Test
    fun `nested numbered list restarts per indent level`() {
        val items = listOf(
            block(BlockType.NUMBERED, text = "a", indent = 0),
            block(BlockType.NUMBERED, text = "a-1", indent = 1),
            block(BlockType.NUMBERED, text = "a-2", indent = 1),
            block(BlockType.NUMBERED, text = "b", indent = 0),
        )
        val nums = NoteText.numbering(items)
        assertThat(nums).containsExactly(1, 1, 2, 2).inOrder()
    }

    @Test
    fun `todo checked renders checkbox state`() {
        val checked = block(BlockType.TODO, text = "feito", checked = true)
        val unchecked = block(BlockType.TODO, text = "a fazer", checked = false)
        assertThat(NoteText.blockToMarkdown(checked)).contains("[x]")
        assertThat(NoteText.blockToMarkdown(unchecked)).contains("[ ]")
    }

    @Test
    fun `link with text produces markdown link`() {
        val b = block(BlockType.LINK, text = "Site", url = "https://example.com")
        assertThat(NoteText.blockToMarkdown(b)).isEqualTo("[Site](https://example.com)")
    }

    @Test
    fun `link without text produces bare autolink`() {
        val b = block(BlockType.LINK, url = "https://example.com")
        assertThat(NoteText.blockToMarkdown(b)).isEqualTo("<https://example.com>")
    }

    @Test
    fun `plain text format has no markdown fences`() {
        val blocks = listOf(block(BlockType.COPYABLE, text = "segredo", label = "Rotulo"))
        val plain = NoteText.toPlainText("Titulo", blocks)
        assertThat(plain).doesNotContain("```")
        assertThat(plain).contains("segredo")
    }

    @Test
    fun `preview skips dividers and empty blocks`() {
        val blocks = listOf(
            block(BlockType.PARAGRAPH, text = ""),
            Block("d", BlockType.DIVIDER),
            block(BlockType.PARAGRAPH, text = "primeiro conteudo real"),
        )
        val preview = NoteText.preview(blocks)
        assertThat(preview).isEqualTo("primeiro conteudo real")
    }

    @Test
    fun `allText aggregates title and block text and labels`() {
        val blocks = listOf(block(BlockType.COPYABLE, text = "conteudo", label = "rotulo"))
        val all = NoteText.allText("Meu Titulo", blocks)
        assertThat(all).contains("Meu Titulo")
        assertThat(all).contains("conteudo")
        assertThat(all).contains("rotulo")
    }
}
