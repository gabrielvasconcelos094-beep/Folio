package app.folio.ui.editor

import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import app.folio.model.Block
import app.folio.model.BlockType
import com.google.common.truth.Truth.assertThat
import org.junit.Test

/**
 * Testes de EditorLogic como função pura: nenhuma dependência de Android.
 * Cobrem exatamente o comportamento mais arriscado do projeto (seção H do plano):
 * Enter, Backspace no início do bloco e atalhos de Markdown, com o sentinela
 * que contorna o comportamento inconsistente de teclados virtuais.
 */
class EditorLogicTest {

    private fun paragraph(text: String) = Block(id = nextId(), type = BlockType.PARAGRAPH, text = text)
    private var counter = 0
    private fun nextId() = "b${counter++}"

    private fun valueAfterTyping(original: String, cursor: Int, inserted: String): TextFieldValue {
        // Simula o TextFieldValue que o teclado entregaria após digitar `inserted` na posição `cursor`.
        val newText = original.substring(0, cursor) + inserted + original.substring(cursor)
        return EditorLogic.fieldValue(newText, cursor + inserted.length)
    }

    @Test
    fun `fieldValue adds sentinel prefix and offsets cursor`() {
        val v = EditorLogic.fieldValue("abc", 2)
        assertThat(v.text).isEqualTo(SENTINEL + "abc")
        assertThat(v.selection).isEqualTo(TextRange(3))
        assertThat(EditorLogic.contentOf(v)).isEqualTo("abc")
        assertThat(EditorLogic.cursorOf(v)).isEqualTo(2)
    }

    @Test
    fun `enter in middle of paragraph splits into two blocks`() {
        val b = paragraph("hello world")
        val items = EditorLogic.items(listOf(b))
        val result = EditorLogic.enter(items, 0, before = "hello", after = " world")
        assertThat(result.items).hasSize(2)
        assertThat(EditorLogic.contentOf(result.items[0].value)).isEqualTo("hello")
        assertThat(EditorLogic.contentOf(result.items[1].value)).isEqualTo(" world")
        assertThat(result.focus?.blockId).isEqualTo(result.items[1].id)
        assertThat(result.structural).isTrue()
    }

    @Test
    fun `enter at start of block with text creates empty block above`() {
        val b = paragraph("existing text")
        val items = EditorLogic.items(listOf(b))
        val result = EditorLogic.enter(items, 0, before = "", after = "existing text")
        assertThat(result.items).hasSize(2)
        assertThat(EditorLogic.contentOf(result.items[0].value)).isEqualTo("")
        assertThat(EditorLogic.contentOf(result.items[1].value)).isEqualTo("existing text")
        // O foco permanece no bloco original (agora na segunda posição), não no novo bloco vazio.
        assertThat(result.focus?.blockId).isEqualTo(b.id)
    }

    @Test
    fun `enter on empty list item exits the list`() {
        val b = Block(id = "x", type = BlockType.BULLET, text = "")
        val items = EditorLogic.items(listOf(b))
        val result = EditorLogic.enter(items, 0, before = "", after = "")
        assertThat(result.items).hasSize(1)
        assertThat(result.items[0].type).isEqualTo(BlockType.PARAGRAPH)
    }

    @Test
    fun `enter on empty indented list item decreases indent instead of exiting`() {
        val b = Block(id = "x", type = BlockType.BULLET, text = "", indent = 1)
        val items = EditorLogic.items(listOf(b))
        val result = EditorLogic.enter(items, 0, before = "", after = "")
        assertThat(result.items).hasSize(1)
        assertThat(result.items[0].type).isEqualTo(BlockType.BULLET)
        assertThat(result.items[0].block.indent).isEqualTo(0)
    }

    @Test
    fun `backspace at start merges paragraph into previous plain block`() {
        val prev = paragraph("primeiro")
        val cur = paragraph("segundo")
        val items = EditorLogic.items(listOf(prev, cur))
        val result = EditorLogic.backspaceAtStart(items, 1)
        assertThat(result.items).hasSize(1)
        assertThat(EditorLogic.contentOf(result.items[0].value)).isEqualTo("primeirosegundo")
        assertThat(result.focus?.cursor).isEqualTo("primeiro".length)
    }

    @Test
    fun `backspace at start of first block does nothing structural`() {
        val b = paragraph("conteudo")
        val items = EditorLogic.items(listOf(b))
        val result = EditorLogic.backspaceAtStart(items, 0)
        assertThat(result.items).hasSize(1)
        assertThat(result.structural).isFalse()
    }

    @Test
    fun `backspace at start of heading converts to paragraph`() {
        val b = Block(id = "h", type = BlockType.HEADING, text = "Titulo")
        val items = EditorLogic.items(listOf(b))
        val result = EditorLogic.backspaceAtStart(items, 0)
        assertThat(result.items[0].type).isEqualTo(BlockType.PARAGRAPH)
        assertThat(EditorLogic.contentOf(result.items[0].value)).isEqualTo("Titulo")
    }

    @Test
    fun `backspace at start of indented list item decreases indent`() {
        val b = Block(id = "x", type = BlockType.BULLET, text = "item", indent = 2)
        val items = EditorLogic.items(listOf(b))
        val result = EditorLogic.backspaceAtStart(items, 0)
        assertThat(result.items[0].block.indent).isEqualTo(1)
        assertThat(result.items[0].type).isEqualTo(BlockType.BULLET)
    }

    @Test
    fun `backspace at start of empty copyable block removes it`() {
        val prev = paragraph("antes")
        val empty = Block(id = "c", type = BlockType.COPYABLE, text = "")
        val items = EditorLogic.items(listOf(prev, empty))
        val result = EditorLogic.backspaceAtStart(items, 1)
        assertThat(result.items).hasSize(1)
        assertThat(result.items[0].id).isEqualTo(prev.id)
    }

    @Test
    fun `backspace at start of non-empty copyable block does not remove it`() {
        val prev = paragraph("antes")
        val filled = Block(id = "c", type = BlockType.COPYABLE, text = "prompt importante")
        val items = EditorLogic.items(listOf(prev, filled))
        val result = EditorLogic.backspaceAtStart(items, 1)
        assertThat(result.items).hasSize(2)
    }

    @Test
    fun `onValueChange detects backspace at start via sentinel removal`() {
        // Dois blocos: o Backspace no início do segundo, com o cursor ali, deve se fundir
        // com o primeiro — exercitando a detecção via sentinela dentro de onValueChange
        // (e não backspaceAtStart diretamente, que já é testado em outro caso).
        val first = paragraph("primeiro")
        val second = paragraph("segundo")
        val items = listOf(EditorLogic.item(first), EditorLogic.item(second, cursor = 0))
        val withSentinel = items[1].value
        // Simula o teclado removendo o caractere anterior ao cursor (o sentinela) quando
        // o usuário aperta Backspace com o cursor na posição 0 visível.
        val afterBackspace = TextFieldValue(withSentinel.text.removePrefix(SENTINEL.toString()), TextRange(0))
        val result = EditorLogic.onValueChange(items, 1, afterBackspace)
        assertThat(result.structural).isTrue()
        assertThat(result.items).hasSize(1)
        assertThat(EditorLogic.contentOf(result.items[0].value)).isEqualTo("primeirosegundo")
    }

    @Test
    fun `markdown heading shortcut converts paragraph to heading`() {
        val b = paragraph("")
        val items = EditorLogic.items(listOf(b))
        val typed = valueAfterTyping("", 0, "# ")
        val result = EditorLogic.onValueChange(items, 0, typed)
        assertThat(result.items[0].type).isEqualTo(BlockType.HEADING)
        assertThat(EditorLogic.contentOf(result.items[0].value)).isEqualTo("")
    }

    @Test
    fun `markdown bullet shortcut converts paragraph to bullet with remaining text`() {
        // O atalho só dispara quando o gatilho é digitado (não quando um texto maior é
        // inserido de uma vez, como num colar) — por isso o teste digita em duas etapas,
        // como um teclado real faria: primeiro o gatilho "- ", depois o resto do texto.
        val b = paragraph("")
        val items = EditorLogic.items(listOf(b))
        val afterTrigger = valueAfterTyping("", 0, "- ")
        val afterShortcut = EditorLogic.onValueChange(items, 0, afterTrigger)
        assertThat(afterShortcut.items[0].type).isEqualTo(BlockType.BULLET)

        val afterText = valueAfterTyping(EditorLogic.contentOf(afterShortcut.items[0].value), 0, "primeiro item")
        val result = EditorLogic.onValueChange(afterShortcut.items, 0, afterText)
        assertThat(result.items[0].type).isEqualTo(BlockType.BULLET)
        assertThat(EditorLogic.contentOf(result.items[0].value)).isEqualTo("primeiro item")
    }

    @Test
    fun `markdown todo shortcut converts paragraph to todo`() {
        val b = paragraph("")
        val items = EditorLogic.items(listOf(b))
        val typed = valueAfterTyping("", 0, "[] ")
        val result = EditorLogic.onValueChange(items, 0, typed)
        assertThat(result.items[0].type).isEqualTo(BlockType.TODO)
        assertThat(result.items[0].block.checked).isFalse()
    }

    @Test
    fun `markdown shortcut does not trigger mid-word`() {
        val b = paragraph("já tenho texto")
        val items = EditorLogic.items(listOf(b))
        // Inserir "- " no MEIO de um texto existente não deve disparar o atalho,
        // pois o gatilho só vale para o início do bloco.
        val typed = valueAfterTyping("já tenho texto", 14, " - mais")
        val result = EditorLogic.onValueChange(items, 0, typed)
        assertThat(result.items[0].type).isEqualTo(BlockType.PARAGRAPH)
    }

    @Test
    fun `pasting multiline text splits into structured blocks`() {
        val b = paragraph("")
        val items = EditorLogic.items(listOf(b))
        val pasted = "# Titulo colado\nparagrafo colado"
        val result = EditorLogic.pasteMultiline(items, 0, before = "", pasted = pasted, after = "")
        assertThat(result.items.map { it.type }).containsExactly(BlockType.HEADING, BlockType.PARAGRAPH).inOrder()
    }

    @Test
    fun `convert copyable to paragraph clears starred flag`() {
        val b = Block(id = "c", type = BlockType.COPYABLE, text = "x", starred = true)
        val items = EditorLogic.items(listOf(b))
        val result = EditorLogic.convert(items, 0, BlockType.PARAGRAPH)
        assertThat(result.items[0].block.starred).isFalse()
    }

    @Test
    fun `delete removes block and leaves at least one paragraph`() {
        val b = paragraph("unico")
        val items = EditorLogic.items(listOf(b))
        val result = EditorLogic.delete(items, 0)
        assertThat(result.items).hasSize(1)
        assertThat(result.items[0].type).isEqualTo(BlockType.PARAGRAPH)
        assertThat(EditorLogic.contentOf(result.items[0].value)).isEqualTo("")
    }

    @Test
    fun `duplicate inserts a copy right after original with new id`() {
        val b = paragraph("original")
        val items = EditorLogic.items(listOf(b))
        val result = EditorLogic.duplicate(items, 0)
        assertThat(result.items).hasSize(2)
        assertThat(result.items[1].id).isNotEqualTo(b.id)
        assertThat(EditorLogic.contentOf(result.items[1].value)).isEqualTo("original")
    }

    @Test
    fun `move reorders blocks by index`() {
        val a = paragraph("a"); val bb = paragraph("b"); val c = paragraph("c")
        val items = EditorLogic.items(listOf(a, bb, c))
        val result = EditorLogic.move(items, 0, 2)
        assertThat(result.items.map { it.id }).containsExactly(bb.id, c.id, a.id).inOrder()
    }

    @Test
    fun `indent is capped by previous item indent plus one`() {
        val first = Block(id = "1", type = BlockType.BULLET, text = "a", indent = 0)
        val second = Block(id = "2", type = BlockType.BULLET, text = "b", indent = 0)
        val items = EditorLogic.items(listOf(first, second))
        val onceIndented = EditorLogic.indent(items, 1, +1)
        assertThat(onceIndented.items[1].block.indent).isEqualTo(1)
        // Tentar indentar de novo sem que o item anterior tenha profundidade suficiente não avança.
        val twiceIndented = EditorLogic.indent(onceIndented.items, 1, +1)
        assertThat(twiceIndented.items[1].block.indent).isEqualTo(1)
    }

    @Test
    fun `insertBlock converts empty trailing paragraph instead of adding a new one`() {
        val b = paragraph("")
        val items = EditorLogic.items(listOf(b))
        val result = EditorLogic.insertBlock(items, 0, BlockType.CODE)
        assertThat(result.items).hasSize(1)
        assertThat(result.items[0].type).isEqualTo(BlockType.CODE)
    }

    @Test
    fun `insertBlock divider ensures a paragraph follows`() {
        val b = paragraph("conteudo")
        val items = EditorLogic.items(listOf(b))
        val result = EditorLogic.insertBlock(items, 0, BlockType.DIVIDER)
        assertThat(result.items.map { it.type }).containsExactly(BlockType.PARAGRAPH, BlockType.DIVIDER, BlockType.PARAGRAPH).inOrder()
    }

    @Test
    fun `undo history restores previous snapshot`() {
        val history = UndoHistory()
        val s1 = UndoHistory.Snapshot("titulo1", listOf(paragraph("v1")))
        val s2 = UndoHistory.Snapshot("titulo2", listOf(paragraph("v2")))
        history.record(s1)
        assertThat(history.canUndo).isTrue()
        val restored = history.undo(s2)
        assertThat(restored).isEqualTo(s1)
        assertThat(history.canRedo).isTrue()
        val redone = history.redo(s1)
        assertThat(redone).isEqualTo(s2)
    }

    @Test
    fun `undo history does not duplicate identical consecutive snapshots`() {
        val history = UndoHistory()
        val s1 = UndoHistory.Snapshot("t", listOf(paragraph("x")))
        history.record(s1)
        history.record(s1)
        assertThat(history.canUndo).isTrue()
        history.undo(s1)
        assertThat(history.canUndo).isFalse()
    }
}
