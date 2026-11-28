package app.folio.core

import java.security.SecureRandom
import java.text.Normalizer
import java.util.Locale

/** Fonte de tempo injetável: toda regra que depende de "agora" usa isto (testável). */
fun interface Clock {
    fun now(): Long

    companion object {
        val System = Clock { java.lang.System.currentTimeMillis() }
    }
}

const val DAY_MS: Long = 24L * 60 * 60 * 1000

/** Gerador de UUID v7 (ordenável por tempo). */
object Ids {
    private val random = SecureRandom()

    fun newId(now: Long = System.currentTimeMillis()): String {
        val bytes = ByteArray(16)
        random.nextBytes(bytes)
        bytes[0] = (now ushr 40).toByte()
        bytes[1] = (now ushr 32).toByte()
        bytes[2] = (now ushr 24).toByte()
        bytes[3] = (now ushr 16).toByte()
        bytes[4] = (now ushr 8).toByte()
        bytes[5] = now.toByte()
        bytes[6] = ((bytes[6].toInt() and 0x0F) or 0x70).toByte()
        bytes[8] = ((bytes[8].toInt() and 0x3F) or 0x80).toByte()
        val hex = bytes.joinToString("") { "%02x".format(it) }
        return "${hex.substring(0, 8)}-${hex.substring(8, 12)}-${hex.substring(12, 16)}-" +
            "${hex.substring(16, 20)}-${hex.substring(20)}"
    }
}

/** Normalização para busca: minúsculas e sem acentos ("Café" -> "cafe"). */
object TextNormalizer {
    private val marks = "\\p{Mn}+".toRegex()

    fun normalize(text: String): String =
        Normalizer.normalize(text, Normalizer.Form.NFD)
            .replace(marks, "")
            .lowercase(Locale.ROOT)
}

object TextStats {
    private val wordRegex = "[\\p{L}\\p{N}_'’-]+".toRegex()

    fun words(text: String): Int = wordRegex.findAll(text).count()
    fun chars(text: String): Int = text.codePointCount(0, text.length)
}
