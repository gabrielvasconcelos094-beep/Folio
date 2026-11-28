package app.folio.ui.folders

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.folio.AppContainer
import app.folio.data.NoteRepository
import app.folio.model.CopyFormat
import app.folio.data.LayoutMode
import app.folio.model.Folder
import app.folio.model.Note
import app.folio.model.SortMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Qual coleção de notas esta tela mostra. */
sealed interface NoteScope {
    data class InFolder(val folderId: String) : NoteScope
    data object Unfiled : NoteScope
    data object Archived : NoteScope
}

data class NoteListState(
    val folder: Folder? = null,
    val breadcrumb: List<Folder> = emptyList(),
    val subfolders: List<FolderNode> = emptyList(),
    val notes: List<Note> = emptyList(),
    val sort: SortMode = SortMode.MODIFIED,
    val layout: LayoutMode = LayoutMode.LIST,
    val copyFormat: CopyFormat = CopyFormat.MARKDOWN,
    val selection: Set<String> = emptySet(),
    val loading: Boolean = true,
) {
    val selecting get() = selection.isNotEmpty()
}

class FolderContentsViewModel(private val container: AppContainer) : ViewModel() {
    private val scopeFlow = MutableStateFlow<NoteScope?>(null)
    private val selection = MutableStateFlow<Set<String>>(emptySet())

    val state: StateFlow<NoteListState> = scopeFlow.flatMapLatest { scope ->
        if (scope == null) return@flatMapLatest kotlinx.coroutines.flow.flowOf(NoteListState())
        val notesFlow = when (scope) {
            is NoteScope.InFolder -> container.notes.observeInFolder(scope.folderId)
            NoteScope.Unfiled -> container.notes.observeInFolder(null)
            NoteScope.Archived -> container.notes.observeArchived()
        }
        combine(notesFlow, container.folders.observeFolders(), container.settings.settings, selection) { notes, allFolders, settings, sel ->
            val byId = allFolders.associateBy { it.id }
            val folder = (scope as? NoteScope.InFolder)?.let { byId[it.folderId] }
            val breadcrumb = folder?.let { app.folio.data.FolderTree.path(it.id, byId) } ?: emptyList()
            val subfolders = if (scope is NoteScope.InFolder) {
                allFolders.filter { it.parentId == scope.folderId }
                    .sortedWith(compareBy({ it.position }, { it.name.lowercase() }))
                    .map { FolderNode(it, 0, 0, emptyList()) }
            } else emptyList()
            NoteListState(
                folder = folder, breadcrumb = breadcrumb, subfolders = subfolders,
                notes = NoteRepository.sort(notes, settings.sort), sort = settings.sort, layout = settings.layout,
                copyFormat = settings.copyFormat, selection = sel, loading = false,
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), NoteListState())

    fun setScope(scope: NoteScope) { scopeFlow.value = scope; selection.value = emptySet() }

    fun toggleSelect(id: String) { selection.value = selection.value.let { if (id in it) it - id else it + id } }
    fun clearSelection() { selection.value = emptySet() }
    fun selectAll() = viewModelScope.launch { selection.value = state.value.notes.map { it.id }.toSet() }

    fun setSort(mode: SortMode) = viewModelScope.launch { container.settings.setSort(mode) }
    fun setLayout(mode: LayoutMode) = viewModelScope.launch { container.settings.setLayout(mode) }

    fun pinSelected(pinned: Boolean) = viewModelScope.launch {
        container.notes.setPinned(selection.value, pinned); clearSelection()
    }
    fun archiveSelected(archived: Boolean) = viewModelScope.launch {
        container.notes.setArchived(selection.value, archived); clearSelection()
    }
    fun trashSelected() = viewModelScope.launch { container.trash.trashNotes(selection.value); clearSelection() }
    fun moveSelected(folderId: String?) = viewModelScope.launch {
        container.notes.moveToFolder(selection.value, folderId); clearSelection()
    }
    fun colorSelected(colorKey: String?) = viewModelScope.launch {
        container.notes.setColor(selection.value, colorKey); clearSelection()
    }

    suspend fun newNoteInScope(scope: NoteScope): String {
        val folderId = (scope as? NoteScope.InFolder)?.folderId
        return container.notes.createNote(folderId = folderId, kind = app.folio.model.NoteKind.PERMANENT, tempDays = 0)
    }

    fun duplicate(id: String) = viewModelScope.launch { container.notes.duplicate(id) }
}
