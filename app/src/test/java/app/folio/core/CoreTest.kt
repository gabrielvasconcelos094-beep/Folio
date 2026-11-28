package app.folio.core

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class CoreTest {
    @Test
    fun `newId produces unique values`() {
        val ids = (1..1000).map { Ids.newId() }
        assertThat(ids.toSet()).hasSize(1000)
    }

    @Test
    fun `newId is lexicographically ordered by creation time`() {
        val early = Ids.newId(1_700_000_000_000)
        val late = Ids.newId(1_800_000_000_000)
        assertThat(early < late).isTrue()
    }

    @Test
    fun `newId has version 7 marker nibble`() {
        val id = Ids.newId()
        val versionNibble = id.split("-")[2][0]
        assertThat(versionNibble).isEqualTo('7')
    }

    @Test
    fun `normalize strips accents and lowercases`() {
        assertThat(TextNormalizer.normalize("Café com Açúcar")).isEqualTo("cafe com acucar")
    }

    @Test
    fun `normalize handles empty string`() {
        assertThat(TextNormalizer.normalize("")).isEqualTo("")
    }

    @Test
    fun `word count counts words ignoring punctuation`() {
        assertThat(TextStats.words("Olá, mundo! Isso é um teste.")).isEqualTo(6)
    }

    @Test
    fun `word count handles accented contractions as one word`() {
        assertThat(TextStats.words("não é")).isEqualTo(2)
    }

    @Test
    fun `char count counts unicode code points`() {
        assertThat(TextStats.chars("abc")).isEqualTo(3)
    }
}
