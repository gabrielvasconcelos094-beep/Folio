package app.folio.ui.folders

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.folio.AppContainer
import app.folio.data.FolderException
import app.folio.model.Folder
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class FolderNode(val folder: Folder, val depth: Int, val noteCount: Int, val children: List<FolderNode>)

data class FoldersState(
    val roots: List<FolderNode> = emptyList(),
    val unfiledCount: Int = 0,
    val archivedCount: Int = 0,
    val trashedCount: Int = 0,
    val error: String? = null,
)

class FoldersViewModel(private val container: AppContainer) : ViewModel() {
    private val errors = MutableStateFlow<String?>(null)

    val state: StateFlow<FoldersState> = combine(
        container.folders.observeFolders(),
        container.notes.observeFolderCounts(),
        container.notes.observeUnfiledCount(),
        container.notes.observeArchivedCount(),
    ) { folders, counts, unfiled, archived ->
        folders to Triple(counts, unfiled, archived)
    }.combine(container.notes.observeTrashedCount()) { (folders, rest), trashed ->
        val (counts, unfiled, archived) = rest
        FoldersState(buildTree(folders, counts), unfiled, archived, trashed)
    }.combine(errors) { s, err -> s.copy(error = err) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), FoldersState())

    private fun buildTree(folders: List<Folder>, counts: Map<String, Int>): List<FolderNode> {
        val byParent = folders.groupBy { it.parentId }
        fun build(parentId: String?, depth: Int): List<FolderNode> =
            byParent[parentId].orEmpty().sortedWith(compareBy({ it.position }, { it.name.lowercase() })).map { f ->
                val children = build(f.id, depth + 1)
                val ownCount = counts[f.id] ?: 0
                FolderNode(f, depth, ownCount + children.sumOf { it.noteCount }, children)
            }
        return build(null, 0)
    }

    fun createFolder(name: String, colorKey: String, iconKey: String, parentId: String?) = viewModelScope.launch {
        runCatching { container.folders.create(name, colorKey, iconKey, parentId) }
            .onFailure { errors.value = (it as? FolderException)?.message ?: "Não foi possível criar a pasta." }
    }

    fun updateFolder(id: String, name: String, colorKey: String, iconKey: String) = viewModelScope.launch {
        runCatching { container.folders.update(id, name, colorKey, iconKey) }
            .onFailure { errors.value = (it as? FolderException)?.message ?: "Não foi possível atualizar a pasta." }
    }

    fun moveFolder(id: String, newParentId: String?) = viewModelScope.launch {
        runCatching { container.folders.move(id, newParentId) }
            .onFailure { errors.value = (it as? FolderException)?.message ?: "Não foi possível mover a pasta." }
    }

    suspend fun contentsCount(id: String) = container.folders.contentsCount(id)

    fun deleteFolder(id: String) = viewModelScope.launch { container.trash.trashFolder(id) }

    suspend fun moveTargets(id: String): List<Folder> = container.folders.validMoveTargets(id)

    fun clearError() { errors.value = null }
}
