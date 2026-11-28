package app.folio.ui.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.folio.AppContainer
import app.folio.data.SearchResults
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SearchUiState(val query: String = "", val results: SearchResults? = null, val searching: Boolean = false)

class SearchViewModel(private val container: AppContainer) : ViewModel() {
    private val query = MutableStateFlow("")
    private val searching = MutableStateFlow(false)

    @OptIn(FlowPreview::class)
    val results: StateFlow<SearchResults?> = query
        .debounce(180)
        .distinctUntilChanged()
        .flatMapLatest { q ->
            if (q.isBlank()) flowOf<SearchResults?>(null)
            else kotlinx.coroutines.flow.flow {
                searching.value = true
                emit(container.notes.search(q))
                searching.value = false
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val state: StateFlow<SearchUiState> = kotlinx.coroutines.flow.combine(query, results, searching) { q, r, s ->
        SearchUiState(q, r, s)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), SearchUiState())

    fun setQuery(q: String) { query.value = q }

    fun copyBlock(id: String) = viewModelScope.launch {
        val b = container.notes.getBlock(id) ?: return@launch
        container.clipboard.copy(b.copyText, b.label.ifBlank { "Folio" }, b.sensitive)
    }
}
