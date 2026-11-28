package app.folio.ui.trash

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.folio.AppContainer
import app.folio.data.TrashEntry
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class TrashState(
    val entries: List<TrashEntry> = emptyList(),
    val retentionDays: Int = 30,
    val loading: Boolean = true,
)

class TrashViewModel(private val container: AppContainer) : ViewModel() {
    val state: StateFlow<TrashState> = combine(container.trash.observeEntries(), container.settings.settings) { e, s ->
        TrashState(e, s.trashRetentionDays, loading = false)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), TrashState())

    fun restore(entry: TrashEntry) = viewModelScope.launch { container.trash.restore(entry) }
    fun deleteForever(entry: TrashEntry) = viewModelScope.launch { container.trash.deleteForever(entry) }
    suspend fun emptyTrash(): Int = container.trash.emptyTrash()
}
