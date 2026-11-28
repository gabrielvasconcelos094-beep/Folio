package app.folio.ui.temporary

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.folio.AppContainer
import app.folio.core.DAY_MS
import app.folio.model.Note
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class ExpiryBucket { EXPIRING_SOON, LATER, NO_EXPIRY }

data class TemporaryGroup(val bucket: ExpiryBucket, val notes: List<Note>)

data class TemporaryState(
    val groups: List<TemporaryGroup> = emptyList(),
    val defaultDays: Int = 30,
    val selection: Set<String> = emptySet(),
    val loading: Boolean = true,
) {
    val selecting get() = selection.isNotEmpty()
}

class TemporaryViewModel(private val container: AppContainer) : ViewModel() {
    private val selection = kotlinx.coroutines.flow.MutableStateFlow<Set<String>>(emptySet())

    val state: StateFlow<TemporaryState> = combine(
        container.notes.observeTemporary(), container.settings.settings, selection,
    ) { notes, settings, sel ->
        val now = container.clock.now()
        val soonCutoff = now + 3 * DAY_MS
        val sorted = notes.sortedWith(compareBy(nullsLast()) { it.expiresAt })
        val expiring = sorted.filter { it.expiresAt != null && it.expiresAt <= soonCutoff }
        val later = sorted.filter { it.expiresAt != null && it.expiresAt > soonCutoff }
        val noExpiry = sorted.filter { it.expiresAt == null }
        TemporaryState(
            groups = listOfNotNull(
                expiring.takeIf { it.isNotEmpty() }?.let { TemporaryGroup(ExpiryBucket.EXPIRING_SOON, it) },
                later.takeIf { it.isNotEmpty() }?.let { TemporaryGroup(ExpiryBucket.LATER, it) },
                noExpiry.takeIf { it.isNotEmpty() }?.let { TemporaryGroup(ExpiryBucket.NO_EXPIRY, it) },
            ),
            defaultDays = settings.tempDefaultDays, selection = sel, loading = false,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), TemporaryState())

    fun toggleSelect(id: String) { selection.value = selection.value.let { if (id in it) it - id else it + id } }
    fun clearSelection() { selection.value = emptySet() }

    fun newTemporary() = viewModelScope.launch {
        container.notes.createNote(folderId = null, kind = app.folio.model.NoteKind.TEMPORARY, tempDays = state.value.defaultDays)
    }

    fun extend(ids: Collection<String>, days: Int = 30) = viewModelScope.launch {
        container.notes.extendExpiry(ids, days); clearSelection()
    }
    fun setNoExpiry(ids: Collection<String>) = viewModelScope.launch { container.notes.setNoExpiry(ids); clearSelection() }
    fun makePermanent(ids: Collection<String>, folderId: String?) = viewModelScope.launch {
        container.notes.makePermanent(ids, folderId); clearSelection()
    }
    fun trash(ids: Collection<String>) = viewModelScope.launch { container.trash.trashNotes(ids); clearSelection() }
}
