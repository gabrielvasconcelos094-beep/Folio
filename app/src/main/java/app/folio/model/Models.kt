package app.folio.model

/** Tipos de bloco. A chave é o que é gravado no banco e no backup: nunca renomeie uma chave. */
enum class BlockType(val key: String) {
    PARAGRAPH("paragraph"),
    HEADING("heading"),
    SUBHEADING("subheading"),
    COPYABLE("copyable"),
    CODE("code"),
    BULLET("bullet"),
    NUMBERED("numbered"),
    TODO("todo"),
    QUOTE("quote"),
    LINK("link"),
    DIVIDER("divider"),

    /** Tipo desconhecido (ex.: backup criado por versão futura). Preservado intacto. */
    UNKNOWN("unknown");

    val hasText: Boolean get() = this != DIVIDER
    val isListItem: Boolean get() = this == BULLET || this == NUMBERED || this == TODO

    /** Enter divide o bloco (em vez de inserir quebra de linha). */
    val splitsOnEnter: Boolean
        get() = this == PARAGRAPH || this == HEADING || this == SUBHEADING || isListItem || this == QUOTE

    /** Blocos que podem ser fundidos com o anterior via Backspace. */
    val isPlainTextual: Boolean
        get() = this == PARAGRAPH || this == HEADING || this == SUBHEADING || isListItem || this == QUOTE

    companion object {
        fun fromKey(key: String): BlockType = entries.firstOrNull { it.key == key && it != UNKNOWN } ?: UNKNOWN
    }
}

const val MAX_INDENT = 2

/**
 * Um bloco de conteúdo. Modelo plano: campos irrelevantes para o tipo ficam vazios,
 * o que permite converter um bloco de tipo sem perder texto.
 */
data class Block(
    val id: String,
    val type: BlockType,
    val text: String = "",
    val label: String = "",
    val language: String = "",
    val url: String = "",
    val checked: Boolean = false,
    val indent: Int = 0,
    val starred: Boolean = false,
    val sensitive: Boolean = false,
    /** Para UNKNOWN: chave de tipo original e payload original. */
    val rawType: String? = null,
    val rawPayload: String? = null,
    val createdAt: Long = 0,
    val updatedAt: Long = 0,
) {
    val isEmpty: Boolean
        get() = when (type) {
            BlockType.DIVIDER -> false
            BlockType.LINK -> text.isBlank() && url.isBlank()
            BlockType.UNKNOWN -> false
            else -> text.isBlank() && label.isBlank()
        }

    /** Conteúdo copiável deste bloco (o que vai para a área de transferência). */
    val copyText: String
        get() = when (type) {
            BlockType.LINK -> url.ifBlank { text }
            else -> text
        }
}

enum class NoteKind(val key: String) {
    PERMANENT("permanent"),
    TEMPORARY("temporary");

    companion object {
        fun fromKey(key: String) = entries.firstOrNull { it.key == key } ?: PERMANENT
    }
}

enum class TrashReason(val key: String) {
    USER("user"),
    EXPIRED("expired"),
    FOLDER("folder");

    companion object {
        fun fromKey(key: String?) = entries.firstOrNull { it.key == key }
    }
}

data class Note(
    val id: String,
    val folderId: String?,
    val title: String,
    val colorKey: String?,
    val kind: NoteKind,
    val expiresAt: Long?,
    val pinned: Boolean,
    val archived: Boolean,
    val createdAt: Long,
    val updatedAt: Long,
    val deletedAt: Long?,
    val trashBatchId: String?,
    val trashReason: TrashReason?,
    val preview: String,
    val revision: Int,
) {
    val isTemporary get() = kind == NoteKind.TEMPORARY
    val isTrashed get() = deletedAt != null
}

data class Folder(
    val id: String,
    val parentId: String?,
    val name: String,
    val colorKey: String,
    val iconKey: String,
    val position: Int,
    val createdAt: Long,
    val updatedAt: Long,
    val deletedAt: Long?,
    val trashBatchId: String?,
)

const val MAX_FOLDER_DEPTH = 3

enum class SortMode { MODIFIED, CREATED, TITLE }

enum class CopyFormat { MARKDOWN, PLAIN }

/** Resultado de busca no nível do bloco. */
data class BlockHit(
    val block: Block,
    val noteId: String,
    val noteTitle: String,
    val noteKind: NoteKind,
)

data class StarredBlock(
    val block: Block,
    val noteId: String,
    val noteTitle: String,
)

/** Título exibido: título explícito, senão a primeira linha do conteúdo. */
fun displayTitle(title: String, preview: String): String {
    if (title.isNotBlank()) return title.trim()
    val first = preview.lineSequence().map { it.trim() }.firstOrNull { it.isNotEmpty() }
    return first?.take(80) ?: ""
}
