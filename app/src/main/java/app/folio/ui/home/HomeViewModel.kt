package app.folio.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.folio.AppContainer
import app.folio.model.CopyFormat
import app.folio.model.Note
import app.folio.model.NoteKind
import app.folio.model.StarredBlock
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class HomeState(
    val starred: List<StarredBlock> = emptyList(),
    val pinned: List<Note> = emptyList(),
    val recent: List<Note> = emptyList(),
    val copyFormat: CopyFormat = CopyFormat.MARKDOWN,
    val loading: Boolean = true,
)

class HomeViewModel(private val container: AppContainer) : ViewModel() {
    val state: StateFlow<HomeState> = combine(
        container.notes.observeStarred(),
        container.notes.observePinned(),
        container.notes.observeRecent(20),
        container.settings.settings,
    ) { starred, pinned, recent, settings ->
        HomeState(starred, pinned, recent.filter { it !in pinned }, settings.copyFormat, loading = false)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), HomeState())

    fun copyBlock(id: String, fillValues: Map<String, String> = emptyMap()) = viewModelScope.launch {
        val block = container.notes.getBlock(id) ?: return@launch
        val text = if (fillValues.isEmpty()) block.copyText
        else app.folio.model.PromptVariables.fill(block.copyText, fillValues)
        container.clipboard.copy(text, block.label.ifBlank { "Folio" }, block.sensitive, noteId = null)
    }

    fun createNote(): String? = null

    suspend fun newNote(): String = container.notes.createNote(folderId = null, kind = NoteKind.PERMANENT, tempDays = 0)
    suspend fun newTemporary(): String = container.notes.createNote(
        folderId = null, kind = NoteKind.TEMPORARY, tempDays = container.settings.current().tempDefaultDays,
    )

    fun setPinned(id: String, pinned: Boolean) = viewModelScope.launch { container.notes.setPinned(listOf(id), pinned) }
}
