package app.folio.model

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class MarkdownImportTest {
    private var counter = 0
    private fun ids() = "id-${counter++}"

    @Test
    fun `paragraph without structure yields single block`() {
        val blocks = MarkdownImport.parse("Apenas um texto simples.", ::ids)
        assertThat(blocks).hasSize(1)
        assertThat(blocks[0].type).isEqualTo(BlockType.PARAGRAPH)
    }

    @Test
    fun `heading lines become heading blocks`() {
        val blocks = MarkdownImport.parse("# Titulo\nTexto normal", ::ids)
        assertThat(blocks[0].type).isEqualTo(BlockType.HEADING)
        assertThat(blocks[0].text).isEqualTo("Titulo")
        assertThat(blocks[1].type).isEqualTo(BlockType.PARAGRAPH)
    }

    @Test
    fun `fenced block without language becomes copyable`() {
        val input = "```\nconteudo do prompt\n```"
        val blocks = MarkdownImport.parse(input, ::ids)
        assertThat(blocks).hasSize(1)
        assertThat(blocks[0].type).isEqualTo(BlockType.COPYABLE)
        assertThat(blocks[0].text).isEqualTo("conteudo do prompt")
    }

    @Test
    fun `fenced block with language becomes code`() {
        val input = "```kotlin\nval x = 1\n```"
        val blocks = MarkdownImport.parse(input, ::ids)
        assertThat(blocks).hasSize(1)
        assertThat(blocks[0].type).isEqualTo(BlockType.CODE)
        assertThat(blocks[0].language).isEqualTo("kotlin")
    }

    @Test
    fun `bold line right before fence becomes the block label`() {
        val input = "**Meu rotulo**\n```\nconteudo\n```"
        val blocks = MarkdownImport.parse(input, ::ids)
        assertThat(blocks).hasSize(1)
        assertThat(blocks[0].label).isEqualTo("Meu rotulo")
    }

    @Test
    fun `bullet list items are parsed individually`() {
        val input = "- um\n- dois\n- tres"
        val blocks = MarkdownImport.parse(input, ::ids)
        assertThat(blocks).hasSize(3)
        assertThat(blocks.all { it.type == BlockType.BULLET }).isTrue()
        assertThat(blocks.map { it.text }).containsExactly("um", "dois", "tres").inOrder()
    }

    @Test
    fun `checked and unchecked todo markers are recognized`() {
        val input = "- [ ] fazer\n- [x] feito"
        val blocks = MarkdownImport.parse(input, ::ids)
        assertThat(blocks[0].type).isEqualTo(BlockType.TODO)
        assertThat(blocks[0].checked).isFalse()
        assertThat(blocks[1].checked).isTrue()
    }

    @Test
    fun `indented list items increase indent level`() {
        val input = "- pai\n  - filho"
        val blocks = MarkdownImport.parse(input, ::ids)
        assertThat(blocks[0].indent).isEqualTo(0)
        assertThat(blocks[1].indent).isEqualTo(1)
    }

    @Test
    fun `quote lines become a single quote block`() {
        val input = "> linha um\n> linha dois"
        val blocks = MarkdownImport.parse(input, ::ids)
        assertThat(blocks).hasSize(1)
        assertThat(blocks[0].type).isEqualTo(BlockType.QUOTE)
        assertThat(blocks[0].text).isEqualTo("linha um\nlinha dois")
    }

    @Test
    fun `markdown link is parsed as link block`() {
        val blocks = MarkdownImport.parse("[Exemplo](https://example.com)", ::ids)
        assertThat(blocks[0].type).isEqualTo(BlockType.LINK)
        assertThat(blocks[0].text).isEqualTo("Exemplo")
        assertThat(blocks[0].url).isEqualTo("https://example.com")
    }

    @Test
    fun `bare url on its own line becomes link block`() {
        val blocks = MarkdownImport.parse("https://example.com/path", ::ids)
        assertThat(blocks[0].type).isEqualTo(BlockType.LINK)
        assertThat(blocks[0].url).isEqualTo("https://example.com/path")
    }

    @Test
    fun `divider line becomes divider block`() {
        val blocks = MarkdownImport.parse("texto antes\n---\ntexto depois", ::ids)
        assertThat(blocks.map { it.type }).containsExactly(BlockType.PARAGRAPH, BlockType.DIVIDER, BlockType.PARAGRAPH).inOrder()
    }

    @Test
    fun `unterminated fence still captures content without crashing`() {
        val input = "```\nconteudo sem fechar"
        val blocks = MarkdownImport.parse(input, ::ids)
        assertThat(blocks).hasSize(1)
        assertThat(blocks[0].text).isEqualTo("conteudo sem fechar")
    }

    @Test
    fun `looksStructured requires a newline`() {
        assertThat(MarkdownImport.looksStructured("uma linha so")).isFalse()
        assertThat(MarkdownImport.looksStructured("linha um\nlinha dois")).isTrue()
    }
}
