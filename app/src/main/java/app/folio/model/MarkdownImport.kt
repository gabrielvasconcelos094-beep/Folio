package app.folio.model

import app.folio.core.Ids

/**
 * Converte texto colado (Markdown ou texto simples com várias linhas) em blocos.
 * Cercas ``` sem linguagem viram blocos copiáveis; com linguagem viram código.
 */
object MarkdownImport {
    private val heading = Regex("^(#{1,6})\\s+(.*)$")
    private val todo = Regex("^(\\s*)[-*+]\\s+\\[([ xX])]\\s?(.*)$")
    private val bullet = Regex("^(\\s*)[-*+•]\\s+(.*)$")
    private val numbered = Regex("^(\\s*)\\d{1,4}[.)]\\s+(.*)$")
    private val quote = Regex("^>\\s?(.*)$")
    private val divider = Regex("^(\\s*[-*_]\\s*){3,}$")
    private val fenceStart = Regex("^(`{3,}|~{3,})\\s*([\\w#+.-]*)\\s*$")
    private val mdLink = Regex("^\\[([^\\]]*)]\\((\\S+)\\)$")
    private val bareUrl = Regex("^<?(https?://\\S+|www\\.\\S+)>?$", RegexOption.IGNORE_CASE)

    fun parse(input: String, idGen: () -> String = { Ids.newId() }): List<Block> {
        val lines = input.replace("\r\n", "\n").replace('\r', '\n').split('\n')
        val out = mutableListOf<Block>()
        val para = mutableListOf<String>()
        val quoteLines = mutableListOf<String>()

        fun flushPara() {
            if (para.isNotEmpty()) {
                out += Block(idGen(), BlockType.PARAGRAPH, text = para.joinToString("\n").trim())
                para.clear()
            }
        }
        fun flushQuote() {
            if (quoteLines.isNotEmpty()) {
                out += Block(idGen(), BlockType.QUOTE, text = quoteLines.joinToString("\n").trim())
                quoteLines.clear()
            }
        }
        fun indentOf(ws: String): Int {
            val spaces = ws.replace("\t", "    ").length
            return (spaces / 2).coerceIn(0, MAX_INDENT)
        }

        var i = 0
        while (i < lines.size) {
            val raw = lines[i]
            val line = raw.trimEnd()
            val fm = fenceStart.matchEntire(line.trim())
            if (fm != null) {
                flushPara(); flushQuote()
                val fenceChars = fm.groupValues[1]
                val lang = fm.groupValues[2]
                val body = mutableListOf<String>()
                i++
                while (i < lines.size && !lines[i].trim().startsWith(fenceChars)) {
                    body += lines[i]
                    i++
                }
                i++ // pula a cerca de fechamento (ou o fim)
                val text = body.joinToString("\n")
                val lastLabel = out.lastOrNull()
                    ?.takeIf { it.type == BlockType.PARAGRAPH && it.text.startsWith("**") && it.text.endsWith("**") && !it.text.contains('\n') }
                val label = lastLabel?.text?.removeSurrounding("**")?.trim() ?: ""
                if (lastLabel != null) out.removeAt(out.lastIndex)
                out += if (lang.isBlank() || lang.equals("text", true) || lang.equals("prompt", true)) {
                    Block(idGen(), BlockType.COPYABLE, text = text, label = label)
                } else {
                    Block(idGen(), BlockType.CODE, text = text, language = lang, label = label)
                }
                continue
            }
            if (line.isBlank()) {
                flushPara(); flushQuote(); i++; continue
            }
            val qm = quote.matchEntire(line.trimStart())
            if (qm != null) {
                flushPara()
                quoteLines += qm.groupValues[1]
                i++; continue
            } else flushQuote()

            val trimmed = line.trim()
            when {
                divider.matches(trimmed) && !trimmed.contains(Regex("[^-*_\\s]")) -> {
                    flushPara(); out += Block(idGen(), BlockType.DIVIDER)
                }
                heading.matches(trimmed) -> {
                    flushPara()
                    val m = heading.matchEntire(trimmed)!!
                    val level = m.groupValues[1].length
                    out += Block(idGen(), if (level <= 2) BlockType.HEADING else BlockType.SUBHEADING, text = m.groupValues[2].trim())
                }
                todo.matches(line) -> {
                    flushPara()
                    val m = todo.matchEntire(line)!!
                    out += Block(
                        idGen(), BlockType.TODO, text = m.groupValues[3],
                        checked = m.groupValues[2].isNotBlank(), indent = indentOf(m.groupValues[1]),
                    )
                }
                bullet.matches(line) -> {
                    flushPara()
                    val m = bullet.matchEntire(line)!!
                    out += Block(idGen(), BlockType.BULLET, text = m.groupValues[2], indent = indentOf(m.groupValues[1]))
                }
                numbered.matches(line) -> {
                    flushPara()
                    val m = numbered.matchEntire(line)!!
                    out += Block(idGen(), BlockType.NUMBERED, text = m.groupValues[2], indent = indentOf(m.groupValues[1]))
                }
                mdLink.matches(trimmed) && para.isEmpty() -> {
                    flushPara()
                    val m = mdLink.matchEntire(trimmed)!!
                    out += Block(idGen(), BlockType.LINK, text = m.groupValues[1], url = m.groupValues[2])
                }
                bareUrl.matches(trimmed) && para.isEmpty() -> {
                    val url = bareUrl.matchEntire(trimmed)!!.groupValues[1]
                    out += Block(idGen(), BlockType.LINK, url = url)
                }
                else -> para += line
            }
            i++
        }
        flushPara(); flushQuote()
        return out
    }

    /** Verdadeiro quando o texto tem estrutura suficiente para valer a pena virar vários blocos. */
    fun looksStructured(text: String): Boolean = text.contains('\n')
}

/** Variáveis em prompts: {{tema}}, {{ idioma }}. */
object PromptVariables {
    private val regex = Regex("\\{\\{\\s*([^{}\\n]{1,40}?)\\s*\\}\\}")

    fun find(text: String): List<String> =
        regex.findAll(text).map { it.groupValues[1].trim() }.filter { it.isNotEmpty() }.distinct().toList()

    fun fill(text: String, values: Map<String, String>): String =
        regex.replace(text) { m ->
            val key = m.groupValues[1].trim()
            values[key]?.takeIf { it.isNotEmpty() } ?: m.value
        }
}
