package app.folio.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject

/**
 * Conteúdo de um bloco serializado como JSON. Independente do esquema do banco:
 * é o mesmo formato usado dentro dos arquivos de backup.
 */
@Serializable
data class BlockPayload(
    @SerialName("text") val text: String = "",
    @SerialName("label") val label: String = "",
    @SerialName("language") val language: String = "",
    @SerialName("url") val url: String = "",
    @SerialName("checked") val checked: Boolean = false,
    @SerialName("indent") val indent: Int = 0,
    @SerialName("sensitive") val sensitive: Boolean = false,
)

object BlockCodec {
    val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = false
        explicitNulls = false
    }

    fun typeKey(block: Block): String =
        if (block.type == BlockType.UNKNOWN) block.rawType ?: BlockType.UNKNOWN.key else block.type.key

    fun encodePayload(block: Block): String {
        if (block.type == BlockType.UNKNOWN) return block.rawPayload ?: "{}"
        val p = when (block.type) {
            BlockType.DIVIDER -> BlockPayload()
            BlockType.COPYABLE -> BlockPayload(text = block.text, label = block.label, sensitive = block.sensitive)
            BlockType.CODE -> BlockPayload(text = block.text, language = block.language, label = block.label)
            BlockType.LINK -> BlockPayload(text = block.text, url = block.url)
            BlockType.TODO -> BlockPayload(text = block.text, checked = block.checked, indent = block.indent)
            BlockType.BULLET, BlockType.NUMBERED -> BlockPayload(text = block.text, indent = block.indent)
            else -> BlockPayload(text = block.text)
        }
        return json.encodeToString(BlockPayload.serializer(), p)
    }

    fun decode(
        id: String,
        typeKey: String,
        payload: String,
        starred: Boolean,
        createdAt: Long = 0,
        updatedAt: Long = 0,
    ): Block {
        val type = BlockType.fromKey(typeKey)
        if (type == BlockType.UNKNOWN) {
            val text = runCatching {
                (json.parseToJsonElement(payload).jsonObject["text"] as? JsonPrimitive)?.contentOrNull
            }.getOrNull() ?: ""
            return Block(
                id = id, type = BlockType.UNKNOWN, text = text, starred = starred,
                rawType = typeKey, rawPayload = payload, createdAt = createdAt, updatedAt = updatedAt,
            )
        }
        val p = runCatching { json.decodeFromString(BlockPayload.serializer(), payload) }.getOrElse { BlockPayload() }
        return Block(
            id = id,
            type = type,
            text = p.text,
            label = p.label,
            language = p.language,
            url = p.url,
            checked = p.checked,
            indent = p.indent.coerceIn(0, MAX_INDENT),
            starred = starred && type == BlockType.COPYABLE || starred && type == BlockType.CODE,
            sensitive = p.sensitive,
            createdAt = createdAt,
            updatedAt = updatedAt,
        )
    }

    fun payloadToJsonObject(payload: String): JsonObject =
        runCatching { json.parseToJsonElement(payload).jsonObject }.getOrElse { JsonObject(emptyMap()) }

    /** Texto indexado pela busca. */
    fun searchableText(block: Block): String = buildString {
        append(block.text)
        if (block.label.isNotBlank()) append(' ').append(block.label)
        if (block.url.isNotBlank()) append(' ').append(block.url)
        if (block.language.isNotBlank()) append(' ').append(block.language)
    }
}
