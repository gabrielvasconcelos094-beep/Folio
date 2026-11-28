package app.folio.ui.capture

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.folio.AppContainer
import app.folio.model.Block
import app.folio.model.MarkdownImport
import app.folio.model.NoteKind
import kotlinx.coroutines.launch

/** Transforma um texto recebido de outro app (ação SEND) numa nota nova. */
class ShareCaptureViewModel(private val container: AppContainer) : ViewModel() {
    fun saveAsNote(text: String, asTemporary: Boolean, onDone: (String) -> Unit) = viewModelScope.launch {
        val blocks: List<Block> = if (MarkdownImport.looksStructured(text)) MarkdownImport.parse(text) else listOf(
            Block(app.folio.core.Ids.newId(), app.folio.model.BlockType.PARAGRAPH, text = text),
        )
        val id = container.notes.createNote(
            folderId = null,
            kind = if (asTemporary) NoteKind.TEMPORARY else NoteKind.PERMANENT,
            tempDays = if (asTemporary) container.settings.current().tempDefaultDays else 0,
            initialBlocks = blocks.ifEmpty { listOf(Block(app.folio.core.Ids.newId(), app.folio.model.BlockType.PARAGRAPH, text = text)) },
        )
        onDone(id)
    }
}
