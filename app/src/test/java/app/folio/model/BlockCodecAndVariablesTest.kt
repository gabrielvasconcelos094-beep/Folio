package app.folio.model

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class BlockCodecAndVariablesTest {

    @Test
    fun `encode then decode copyable block round trips`() {
        val original = Block(id = "1", type = BlockType.COPYABLE, text = "conteudo", label = "rotulo", sensitive = true)
        val typeKey = BlockCodec.typeKey(original)
        val payload = BlockCodec.encodePayload(original)
        val decoded = BlockCodec.decode("1", typeKey, payload, starred = false)
        assertThat(decoded.text).isEqualTo("conteudo")
        assertThat(decoded.label).isEqualTo("rotulo")
        assertThat(decoded.sensitive).isTrue()
    }

    @Test
    fun `encode then decode code block preserves language`() {
        val original = Block(id = "2", type = BlockType.CODE, text = "val x = 1", language = "kotlin")
        val payload = BlockCodec.encodePayload(original)
        val decoded = BlockCodec.decode("2", BlockCodec.typeKey(original), payload, starred = false)
        assertThat(decoded.language).isEqualTo("kotlin")
        assertThat(decoded.type).isEqualTo(BlockType.CODE)
    }

    @Test
    fun `unknown type key preserves raw payload for forward compatibility`() {
        val futurePayload = """{"text":"algo do futuro","novoCampo":42}"""
        val decoded = BlockCodec.decode("3", "tipo_futuro_desconhecido", futurePayload, starred = false)
        assertThat(decoded.type).isEqualTo(BlockType.UNKNOWN)
        assertThat(decoded.rawType).isEqualTo("tipo_futuro_desconhecido")
        assertThat(decoded.rawPayload).isEqualTo(futurePayload)
        assertThat(decoded.text).isEqualTo("algo do futuro")

        // Reencodar um bloco UNKNOWN deve devolver exatamente o payload original, sem perder dados.
        assertThat(BlockCodec.encodePayload(decoded)).isEqualTo(futurePayload)
        assertThat(BlockCodec.typeKey(decoded)).isEqualTo("tipo_futuro_desconhecido")
    }

    @Test
    fun `malformed payload falls back to empty block instead of crashing`() {
        val decoded = BlockCodec.decode("4", BlockType.PARAGRAPH.key, "{ nao é json válido", starred = false)
        assertThat(decoded.text).isEqualTo("")
    }

    @Test
    fun `indent is clamped to valid range on decode`() {
        val payload = """{"text":"item","indent":99}"""
        val decoded = BlockCodec.decode("5", BlockType.BULLET.key, payload, starred = false)
        assertThat(decoded.indent).isEqualTo(MAX_INDENT)
    }
}

class PromptVariablesTest {
    @Test
    fun `find extracts variable names`() {
        val vars = PromptVariables.find("Escreva sobre {{tema}} em {{idioma}}.")
        assertThat(vars).containsExactly("tema", "idioma").inOrder()
    }

    @Test
    fun `find trims whitespace inside braces`() {
        val vars = PromptVariables.find("{{ tema }}")
        assertThat(vars).containsExactly("tema")
    }

    @Test
    fun `find deduplicates repeated variables`() {
        val vars = PromptVariables.find("{{tema}} e de novo {{tema}}")
        assertThat(vars).containsExactly("tema")
    }

    @Test
    fun `fill replaces provided values and keeps unset variables untouched`() {
        val result = PromptVariables.fill("Sobre {{tema}} em {{idioma}}.", mapOf("tema" to "gatos"))
        assertThat(result).isEqualTo("Sobre gatos em {{idioma}}.")
    }

    @Test
    fun `fill ignores blank replacement values`() {
        val result = PromptVariables.fill("{{tema}}", mapOf("tema" to ""))
        assertThat(result).isEqualTo("{{tema}}")
    }
}
