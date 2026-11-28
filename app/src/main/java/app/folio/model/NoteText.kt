package app.folio.model

/** Conversão de notas e blocos para texto (cópia, compartilhamento, exportação). */
object NoteText {

    fun toMarkdown(title: String, blocks: List<Block>): String {
        val parts = mutableListOf<String>()
        if (title.isNotBlank()) parts += "# ${title.trim()}"
        parts += blocksToMarkdown(blocks)
        return parts.filter { it.isNotEmpty() }.joinToString("\n\n").trimEnd() + "\n"
    }

    fun toPlainText(title: String, blocks: List<Block>): String {
        val parts = mutableListOf<String>()
        if (title.isNotBlank()) parts += title.trim()
        parts += blocksToPlain(blocks)
        return parts.filter { it.isNotEmpty() }.joinToString("\n\n").trimEnd() + "\n"
    }

    fun format(title: String, blocks: List<Block>, format: CopyFormat) =
        if (format == CopyFormat.MARKDOWN) toMarkdown(title, blocks) else toPlainText(title, blocks)

    /** Agrupa itens de lista consecutivos para que fiquem separados por uma única quebra de linha. */
    private fun groups(blocks: List<Block>): List<List<Block>> {
        val out = mutableListOf<MutableList<Block>>()
        for (b in blocks) {
            val last = out.lastOrNull()
            if (b.type.isListItem && last != null && last.last().type.isListItem) last += b
            else out += mutableListOf(b)
        }
        return out
    }

    fun blocksToMarkdown(blocks: List<Block>): String =
        groups(blocks).map { group ->
            if (group.first().type.isListItem) listToMarkdown(group)
            else blockToMarkdown(group.first())
        }.filter { it.isNotEmpty() }.joinToString("\n\n")

    fun blocksToPlain(blocks: List<Block>): String =
        groups(blocks).map { group ->
            if (group.first().type.isListItem) listToPlain(group)
            else blockToPlain(group.first())
        }.filter { it.isNotEmpty() }.joinToString("\n\n")

    private fun fence(text: String): String {
        var f = "```"
        while (text.contains(f)) f += "`"
        return f
    }

    fun blockToMarkdown(b: Block): String = when (b.type) {
        BlockType.PARAGRAPH -> b.text
        BlockType.HEADING -> "## ${b.text}"
        BlockType.SUBHEADING -> "### ${b.text}"
        BlockType.COPYABLE -> {
            val f = fence(b.text)
            (if (b.label.isNotBlank()) "**${b.label}**\n" else "") + "$f\n${b.text}\n$f"
        }
        BlockType.CODE -> {
            val f = fence(b.text)
            (if (b.label.isNotBlank()) "**${b.label}**\n" else "") + "$f${b.language}\n${b.text}\n$f"
        }
        BlockType.QUOTE -> b.text.lines().joinToString("\n") { "> $it" }
        BlockType.LINK -> when {
            b.url.isBlank() -> b.text
            b.text.isBlank() || b.text == b.url -> "<${b.url}>"
            else -> "[${b.text}](${b.url})"
        }
        BlockType.DIVIDER -> "---"
        BlockType.BULLET, BlockType.NUMBERED, BlockType.TODO -> listToMarkdown(listOf(b))
        BlockType.UNKNOWN -> b.text
    }

    fun blockToPlain(b: Block): String = when (b.type) {
        BlockType.PARAGRAPH, BlockType.HEADING, BlockType.SUBHEADING -> b.text
        BlockType.COPYABLE, BlockType.CODE -> if (b.label.isNotBlank()) "${b.label}\n${b.text}" else b.text
        BlockType.QUOTE -> "“${b.text}”"
        BlockType.LINK -> when {
            b.url.isBlank() -> b.text
            b.text.isBlank() || b.text == b.url -> b.url
            else -> "${b.text}: ${b.url}"
        }
        BlockType.DIVIDER -> "———"
        BlockType.BULLET, BlockType.NUMBERED, BlockType.TODO -> listToPlain(listOf(b))
        BlockType.UNKNOWN -> b.text
    }

    /** Numeração de listas numeradas, reiniciada por nível e por sequência. */
    internal fun numbering(items: List<Block>): List<Int> {
        val counters = IntArray(MAX_INDENT + 1)
        val lastType = arrayOfNulls<BlockType>(MAX_INDENT + 1)
        return items.map { b ->
            val i = b.indent.coerceIn(0, MAX_INDENT)
            for (k in i + 1..MAX_INDENT) {
                counters[k] = 0
                lastType[k] = null
            }
            if (b.type == BlockType.NUMBERED) {
                counters[i] = if (lastType[i] == BlockType.NUMBERED) counters[i] + 1 else 1
            }
            lastType[i] = b.type
            counters[i]
        }
    }

    private fun listToMarkdown(items: List<Block>): String {
        val nums = numbering(items)
        return items.mapIndexed { idx, b ->
            val pad = "  ".repeat(b.indent.coerceIn(0, MAX_INDENT))
            val marker = when (b.type) {
                BlockType.NUMBERED -> "${nums[idx]}."
                BlockType.TODO -> if (b.checked) "- [x]" else "- [ ]"
                else -> "-"
            }
            "$pad$marker ${b.text}"
        }.joinToString("\n")
    }

    private fun listToPlain(items: List<Block>): String {
        val nums = numbering(items)
        return items.mapIndexed { idx, b ->
            val pad = "   ".repeat(b.indent.coerceIn(0, MAX_INDENT))
            val marker = when (b.type) {
                BlockType.NUMBERED -> "${nums[idx]}."
                BlockType.TODO -> if (b.checked) "☑" else "☐"
                else -> "•"
            }
            "$pad$marker ${b.text}"
        }.joinToString("\n")
    }

    /** Pré-visualização curta para listas de notas. */
    fun preview(blocks: List<Block>, max: Int = 240): String {
        val sb = StringBuilder()
        for (b in blocks) {
            val t = when (b.type) {
                BlockType.DIVIDER -> continue
                BlockType.LINK -> b.text.ifBlank { b.url }
                BlockType.COPYABLE, BlockType.CODE -> b.label.ifBlank { b.text }
                else -> b.text
            }.trim()
            if (t.isEmpty()) continue
            if (sb.isNotEmpty()) sb.append('\n')
            sb.append(t)
            if (sb.length >= max) break
        }
        return sb.take(max).toString()
    }

    /** Todo o texto da nota para contagem de palavras. */
    fun allText(title: String, blocks: List<Block>): String =
        (listOf(title) + blocks.map { listOf(it.label, it.text).filter(String::isNotBlank).joinToString("\n") })
            .filter { it.isNotBlank() }.joinToString("\n")
}
