package app.folio.ui.editor

import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import app.folio.core.Ids
import app.folio.model.Block
import app.folio.model.BlockType
import app.folio.model.MAX_INDENT
import app.folio.model.MarkdownImport

/**
 * Caractere sentinela invisível no início de cada campo de texto de bloco.
 *
 * Teclados virtuais nem sempre enviam o evento de Backspace quando o cursor está no
 * início do campo (ou o campo está vazio). Com o sentinela, apagar "antes do início"
 * é uma mudança real de texto, detectável de forma confiável em qualquer teclado.
 * O sentinela nunca é gravado: existe apenas no valor exibido do campo.
 */
const val SENTINEL = '​'

/** Item do editor: o bloco + o valor do campo de texto principal (com sentinela). */
data class EditorItem(val block: Block, val value: TextFieldValue) {
    val id get() = block.id
    val type get() = block.type
}

data class FocusTarget(val blockId: String, val cursor: Int, val field: FocusField = FocusField.TEXT)

enum class FocusField { TEXT, LABEL, URL }

data class EditResult(
    val items: List<EditorItem>,
    val focus: FocusTarget? = null,
    /** Mudança estrutural (bloco criado, removido, convertido...): grava ponto de desfazer. */
    val structural: Boolean = false,
)

object EditorLogic {

    fun fieldValue(text: String, cursor: Int = text.length): TextFieldValue {
        val c = cursor.coerceIn(0, text.length)
        return TextFieldValue(SENTINEL + text, TextRange(c + 1))
    }

    fun item(block: Block, cursor: Int = block.text.length) = EditorItem(block, fieldValue(block.text, cursor))

    fun items(blocks: List<Block>): List<EditorItem> = blocks.map { item(it) }

    fun contentOf(value: TextFieldValue): String = value.text.removePrefix(SENTINEL.toString())

    fun cursorOf(value: TextFieldValue): Int = (value.selection.start - 1).coerceAtLeast(0)

    fun newBlock(type: BlockType, text: String = "", indent: Int = 0): Block =
        Block(Ids.newId(), type, text = text, indent = if (type.isListItem) indent else 0)

    /** Blocos a gravar (texto sincronizado com os campos). */
    fun blocks(items: List<EditorItem>): List<Block> = items.map { it.block.copy(text = contentOf(it.value)) }

    // ------------------------------------------------------------------ Edição de texto

    fun onValueChange(items: List<EditorItem>, index: Int, incoming: TextFieldValue): EditResult {
        val cur = items.getOrNull(index) ?: return EditResult(items)
        val old = cur.value
        var new = incoming

        // 1. Sentinela removido.
        if (!new.text.startsWith(SENTINEL)) {
            val wasBackspaceAtStart = old.selection.collapsed && old.selection.start <= 1 &&
                new.text == old.text.drop(1)
            if (wasBackspaceAtStart) return backspaceAtStart(items, index)
            new = restoreSentinel(new)
        }
        // 2. O cursor nunca fica antes do sentinela.
        new = clampSelection(new)

        if (new.text == old.text) {
            return EditResult(items.replaceAt(index, cur.copy(value = new)))
        }

        val prefix = commonPrefix(old.text, new.text)
        val suffix = commonSuffix(old.text, new.text, prefix)
        val inserted = new.text.substring(prefix, new.text.length - suffix)

        // 3. Enter / colagem com várias linhas.
        if (cur.type.splitsOnEnter && inserted.contains('\n')) {
            val before = new.text.substring(1, prefix)
            val after = new.text.substring(new.text.length - suffix)
            return if (inserted == "\n") enter(items, index, before, after)
            else pasteMultiline(items, index, before, inserted, after)
        }

        // 4. Atalhos Markdown no início de um parágrafo.
        if (cur.type == BlockType.PARAGRAPH && prefix <= 4) {
            shortcut(items, index, contentOf(new))?.let { return it }
        }

        val updated = cur.copy(value = new, block = cur.block.copy(text = contentOf(new)))
        return EditResult(items.replaceAt(index, updated))
    }

    private fun restoreSentinel(v: TextFieldValue): TextFieldValue {
        val comp = v.composition?.let { TextRange(it.start + 1, it.end + 1) }
        return TextFieldValue(SENTINEL + v.text, TextRange(v.selection.start + 1, v.selection.end + 1), comp)
    }

    private fun clampSelection(v: TextFieldValue): TextFieldValue {
        val s = v.selection
        if (s.start >= 1 && s.end >= 1) return v
        return v.copy(selection = TextRange(maxOf(1, s.start), maxOf(1, s.end)))
    }

    private fun commonPrefix(a: String, b: String): Int {
        val n = minOf(a.length, b.length)
        var i = 0
        while (i < n && a[i] == b[i]) i++
        return i
    }

    private fun commonSuffix(a: String, b: String, prefix: Int): Int {
        val n = minOf(a.length, b.length) - prefix
        var i = 0
        while (i < n && a[a.length - 1 - i] == b[b.length - 1 - i]) i++
        return i
    }

    fun enter(items: List<EditorItem>, index: Int, before: String, after: String): EditResult {
        val cur = items[index]
        val type = cur.type
        // Enter num item de lista vazio sai da lista.
        if (type.isListItem && before.isEmpty() && after.isEmpty()) {
            if (cur.block.indent > 0) {
                val b = cur.block.copy(indent = cur.block.indent - 1, text = "")
                return EditResult(items.replaceAt(index, item(b, 0)), FocusTarget(b.id, 0), structural = true)
            }
            val b = cur.block.copy(type = BlockType.PARAGRAPH, text = "", indent = 0, checked = false)
            return EditResult(items.replaceAt(index, item(b, 0)), FocusTarget(b.id, 0), structural = true)
        }
        val nextType = when {
            type.isListItem -> type
            else -> BlockType.PARAGRAPH
        }
        // Enter no início de um bloco com texto: cria um bloco vazio ACIMA, preservando o tipo do atual.
        if (before.isEmpty() && after.isNotEmpty()) {
            val above = newBlock(if (type.isListItem) type else BlockType.PARAGRAPH, indent = cur.block.indent)
            val curFixed = cur.copy(value = fieldValue(after, 0), block = cur.block.copy(text = after))
            val list = items.toMutableList()
            list[index] = curFixed
            list.add(index, item(above))
            return EditResult(list, FocusTarget(cur.id, 0), structural = true)
        }
        val curB = cur.block.copy(text = before)
        val nb = newBlock(nextType, after, indent = cur.block.indent)
        val list = items.toMutableList()
        list[index] = item(curB)
        list.add(index + 1, item(nb, 0))
        return EditResult(list, FocusTarget(nb.id, 0), structural = true)
    }

    fun pasteMultiline(items: List<EditorItem>, index: Int, before: String, pasted: String, after: String): EditResult {
        val cur = items[index]
        val parsed = MarkdownImport.parse(pasted).filter { !it.isEmpty || it.type == BlockType.DIVIDER }
        if (parsed.isEmpty()) {
            val text = before + after
            return EditResult(items.replaceAt(index, item(cur.block.copy(text = text), before.length)))
        }
        val list = items.toMutableList()
        val newOnes = mutableListOf<EditorItem>()
        var replaceCurrent = false
        if (before.isEmpty() && cur.type == BlockType.PARAGRAPH) {
            replaceCurrent = true
        } else {
            list[index] = item(cur.block.copy(text = before))
        }
        parsed.forEach { newOnes += item(it) }
        if (after.isNotEmpty()) newOnes += item(newBlock(BlockType.PARAGRAPH, after), 0)
        if (replaceCurrent) {
            list.removeAt(index)
            list.addAll(index, newOnes)
        } else {
            list.addAll(index + 1, newOnes)
        }
        val last = newOnes.last()
        val focus = if (last.type.hasText) FocusTarget(last.id, if (after.isNotEmpty()) 0 else last.block.text.length) else null
        return EditResult(list, focus, structural = true)
    }

    private val shortcuts: List<Pair<String, BlockType>> = listOf(
        "### " to BlockType.SUBHEADING,
        "## " to BlockType.SUBHEADING,
        "# " to BlockType.HEADING,
        "- [ ] " to BlockType.TODO,
        "[ ] " to BlockType.TODO,
        "[] " to BlockType.TODO,
        "- " to BlockType.BULLET,
        "* " to BlockType.BULLET,
        "• " to BlockType.BULLET,
        "1. " to BlockType.NUMBERED,
        "1) " to BlockType.NUMBERED,
        "> " to BlockType.QUOTE,
        "```" to BlockType.CODE,
        "---" to BlockType.DIVIDER,
    )

    private fun shortcut(items: List<EditorItem>, index: Int, content: String): EditResult? {
        val cur = items[index]
        val oldContent = contentOf(cur.value)
        for ((trigger, type) in shortcuts) {
            if (content.startsWith(trigger) && !oldContent.startsWith(trigger) && content.length - oldContent.length in 1..trigger.length) {
                val rest = content.removePrefix(trigger)
                if (type == BlockType.DIVIDER) {
                    if (rest.isNotEmpty()) return null
                    val list = items.toMutableList()
                    val divider = cur.block.copy(type = BlockType.DIVIDER, text = "")
                    list[index] = item(divider)
                    val next = items.getOrNull(index + 1)
                    return if (next != null && next.type.hasText && next.block.text.isEmpty()) {
                        EditResult(list, FocusTarget(next.id, 0), structural = true)
                    } else {
                        val p = newBlock(BlockType.PARAGRAPH)
                        list.add(index + 1, item(p))
                        EditResult(list, FocusTarget(p.id, 0), structural = true)
                    }
                }
                val converted = cur.block.copy(type = type, text = rest, checked = false)
                return EditResult(items.replaceAt(index, item(converted, 0)), FocusTarget(converted.id, 0), structural = true)
            }
        }
        return null
    }

    // ------------------------------------------------------------------ Backspace no início

    fun backspaceAtStart(items: List<EditorItem>, index: Int): EditResult {
        val cur = items[index]
        val b = cur.block
        val text = contentOf(cur.value)
        when {
            b.type.isListItem && b.indent > 0 -> {
                val nb = b.copy(indent = b.indent - 1, text = text)
                return EditResult(items.replaceAt(index, item(nb, 0)), FocusTarget(b.id, 0), structural = true)
            }
            b.type.isListItem || b.type == BlockType.HEADING || b.type == BlockType.SUBHEADING || b.type == BlockType.QUOTE -> {
                val nb = b.copy(type = BlockType.PARAGRAPH, indent = 0, checked = false, text = text)
                return EditResult(items.replaceAt(index, item(nb, 0)), FocusTarget(b.id, 0), structural = true)
            }
            b.type == BlockType.PARAGRAPH -> {
                if (index == 0) return EditResult(items.replaceAt(index, cur.copy(value = fieldValue(text, 0))))
                val prev = items[index - 1]
                return when {
                    prev.type == BlockType.DIVIDER -> {
                        val list = items.toMutableList(); list.removeAt(index - 1)
                        EditResult(list, FocusTarget(b.id, 0), structural = true)
                    }
                    prev.type.isPlainTextual -> {
                        val prevText = contentOf(prev.value)
                        val merged = prev.block.copy(text = prevText + text)
                        val list = items.toMutableList()
                        list[index - 1] = item(merged, prevText.length)
                        list.removeAt(index)
                        EditResult(list, FocusTarget(prev.id, prevText.length), structural = true)
                    }
                    else -> {
                        if (text.isEmpty()) {
                            val list = items.toMutableList(); list.removeAt(index)
                            EditResult(list, focusEnd(prev), structural = true)
                        } else {
                            EditResult(items.replaceAt(index, cur.copy(value = fieldValue(text, 0))), focusEnd(prev))
                        }
                    }
                }
            }
            else -> {
                // Copiável, código, link: só remove se estiver vazio (proteção contra perda acidental).
                if (b.isEmpty && text.isEmpty() && items.size > 1) {
                    val list = items.toMutableList(); list.removeAt(index)
                    val target = list.getOrNull(index - 1) ?: list.getOrNull(index)
                    return EditResult(list, target?.let { focusEnd(it) }, structural = true)
                }
                return EditResult(items.replaceAt(index, cur.copy(value = fieldValue(text, 0))))
            }
        }
    }

    private fun focusEnd(it: EditorItem): FocusTarget? =
        if (it.type.hasText) FocusTarget(it.id, contentOf(it.value).length) else null

    // ------------------------------------------------------------------ Operações estruturais

    /** Insere um bloco após [index]. Se o bloco atual é um parágrafo vazio, converte-o. */
    fun insertBlock(items: List<EditorItem>, index: Int?, type: BlockType): EditResult {
        val list = items.toMutableList()
        val cur = index?.let { items.getOrNull(it) }
        if (cur != null && cur.type == BlockType.PARAGRAPH && contentOf(cur.value).isEmpty() && type != BlockType.DIVIDER) {
            val b = cur.block.copy(type = type)
            list[index] = item(b, 0)
            return EditResult(list, FocusTarget(b.id, 0, if (type == BlockType.LINK) FocusField.URL else FocusField.TEXT), structural = true)
        }
        val at = if (index == null) list.size else index + 1
        val nb = newBlock(type, indent = if (cur != null && cur.type.isListItem && type.isListItem) cur.block.indent else 0)
        list.add(at, item(nb, 0))
        if (type == BlockType.DIVIDER) {
            val next = list.getOrNull(at + 1)
            if (next == null || !next.type.hasText) {
                val p = newBlock(BlockType.PARAGRAPH)
                list.add(at + 1, item(p))
                return EditResult(list, FocusTarget(p.id, 0), structural = true)
            }
            return EditResult(list, FocusTarget(next.id, 0), structural = true)
        }
        return EditResult(list, FocusTarget(nb.id, 0, if (type == BlockType.LINK) FocusField.URL else FocusField.TEXT), structural = true)
    }

    fun convert(items: List<EditorItem>, index: Int, type: BlockType): EditResult {
        val cur = items.getOrNull(index) ?: return EditResult(items)
        if (cur.type == type) return EditResult(items)
        val text = contentOf(cur.value)
        if (type == BlockType.DIVIDER) {
            if (text.isNotBlank()) return EditResult(items)
            return insertBlock(items.replaceAt(index, item(cur.block.copy(type = BlockType.DIVIDER, text = ""))), index, BlockType.PARAGRAPH)
                .let { r -> r.copy(items = r.items, structural = true) }
        }
        val b = cur.block.copy(
            type = type,
            text = text,
            indent = if (type.isListItem) cur.block.indent else 0,
            checked = if (type == BlockType.TODO) cur.block.checked else false,
            starred = if (type == BlockType.COPYABLE || type == BlockType.CODE) cur.block.starred else false,
        )
        val cursor = cursorOf(cur.value).coerceAtMost(text.length)
        return EditResult(items.replaceAt(index, item(b, cursor)), FocusTarget(b.id, cursor), structural = true)
    }

    fun delete(items: List<EditorItem>, index: Int): EditResult {
        if (index !in items.indices) return EditResult(items)
        val list = items.toMutableList()
        list.removeAt(index)
        if (list.isEmpty()) list += item(newBlock(BlockType.PARAGRAPH))
        val target = list.getOrNull(index - 1) ?: list.getOrNull(index)
        return EditResult(list, target?.let { focusEnd(it) }, structural = true)
    }

    fun duplicate(items: List<EditorItem>, index: Int): EditResult {
        val cur = items.getOrNull(index) ?: return EditResult(items)
        val copy = cur.block.copy(id = Ids.newId(), text = contentOf(cur.value), starred = false, createdAt = 0, updatedAt = 0)
        val list = items.toMutableList()
        list.add(index + 1, item(copy))
        return EditResult(list, null, structural = true)
    }

    fun move(items: List<EditorItem>, from: Int, to: Int): EditResult {
        if (from !in items.indices || to !in items.indices || from == to) return EditResult(items)
        val list = items.toMutableList()
        val x = list.removeAt(from)
        list.add(to, x)
        return EditResult(list, null, structural = true)
    }

    fun indent(items: List<EditorItem>, index: Int, delta: Int): EditResult {
        val cur = items.getOrNull(index) ?: return EditResult(items)
        if (!cur.type.isListItem) return EditResult(items)
        val prevIndent = items.getOrNull(index - 1)?.takeIf { it.type.isListItem }?.block?.indent ?: -1
        val max = minOf(MAX_INDENT, prevIndent + 1)
        val ni = (cur.block.indent + delta).coerceIn(0, maxOf(0, max))
        if (ni == cur.block.indent) return EditResult(items)
        return EditResult(items.replaceAt(index, cur.copy(block = cur.block.copy(indent = ni))), structural = true)
    }

    fun update(items: List<EditorItem>, index: Int, f: (Block) -> Block): EditResult {
        val cur = items.getOrNull(index) ?: return EditResult(items)
        val nb = f(cur.block.copy(text = contentOf(cur.value)))
        val value = if (nb.text != contentOf(cur.value)) fieldValue(nb.text) else cur.value
        return EditResult(items.replaceAt(index, EditorItem(nb, value)), structural = true)
    }

    /** Garante que a nota tenha onde digitar ao final (ex.: depois de um bloco de código). */
    fun ensureTrailingParagraph(items: List<EditorItem>): List<EditorItem> {
        val last = items.lastOrNull()
        return if (last == null || !(last.type == BlockType.PARAGRAPH)) items + item(newBlock(BlockType.PARAGRAPH)) else items
    }
}

private fun <T> List<T>.replaceAt(i: Int, v: T): List<T> = toMutableList().also { it[i] = v }

/** Histórico de desfazer/refazer baseado em fotografias do documento. */
class UndoHistory(private val limit: Int = 100) {
    private val undo = ArrayDeque<Snapshot>()
    private val redo = ArrayDeque<Snapshot>()
    private var lastTextEditAt = 0L
    private var lastTextBlock: String? = null

    data class Snapshot(val title: String, val blocks: List<Block>)

    val canUndo get() = undo.isNotEmpty()
    val canRedo get() = redo.isNotEmpty()

    fun record(s: Snapshot) {
        if (undo.lastOrNull() == s) return
        undo.addLast(s)
        while (undo.size > limit) undo.removeFirst()
        redo.clear()
    }

    /** Registra um ponto antes de uma edição de texto, agrupando digitação contínua. */
    fun recordTyping(s: Snapshot, blockId: String, now: Long) {
        if (blockId != lastTextBlock || now - lastTextEditAt > 1200) record(s)
        lastTextBlock = blockId
        lastTextEditAt = now
    }

    fun breakTypingGroup() { lastTextBlock = null }

    fun undo(current: Snapshot): Snapshot? {
        val s = undo.removeLastOrNull() ?: return null
        redo.addLast(current)
        breakTypingGroup()
        return s
    }

    fun redo(current: Snapshot): Snapshot? {
        val s = redo.removeLastOrNull() ?: return null
        undo.addLast(current)
        breakTypingGroup()
        return s
    }
}
