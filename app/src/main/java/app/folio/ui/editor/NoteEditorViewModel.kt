package app.folio.ui.editor

import androidx.compose.ui.text.input.TextFieldValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.folio.AppContainer
import app.folio.model.Block
import app.folio.model.BlockType
import app.folio.model.CopyFormat
import app.folio.model.Note
import app.folio.model.NoteKind
import app.folio.model.NoteText
import app.folio.model.PromptVariables
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Preenchimento de variáveis {{...}} antes de copiar. */
data class VariablePrompt(val blockId: String, val variables: List<String>, val text: String, val label: String, val sensitive: Boolean)

data class EditorUiState(
    val loading: Boolean = true,
    val notFound: Boolean = false,
    val note: Note? = null,
    val title: String = "",
    val titleField: TextFieldValue = TextFieldValue(""),
    val items: List<EditorItem> = emptyList(),
    val editing: Boolean = false,
    val focus: FocusTarget? = null,
    val focusRequestId: Int = 0,
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val selection: Set<String> = emptySet(),
    val copyFormat: CopyFormat = CopyFormat.MARKDOWN,
    val variablePrompt: VariablePrompt? = null,
    val justCopiedId: String? = null,
    val addMenuAfter: String? = null,
) {
    val blocks get() = items.map { it.block }
    val wordCount get() = app.folio.core.TextStats.words(NoteText.allText(title, blocks))
    val charCount get() = app.folio.core.TextStats.chars(NoteText.allText(title, blocks))
    val selecting get() = selection.isNotEmpty()
}

class NoteEditorViewModel(private val container: AppContainer) : ViewModel() {
    private val _state = MutableStateFlow(EditorUiState())
    val state: StateFlow<EditorUiState> = _state.asStateFlow()

    private val history = UndoHistory()
    private var saveJob: Job? = null
    private var loadedNoteId: String? = null
    private var isNewNote = false

    fun load(noteId: String, startInEdit: Boolean) {
        if (loadedNoteId == noteId) return
        loadedNoteId = noteId
        isNewNote = startInEdit
        viewModelScope.launch {
            val note = container.notes.getNote(noteId)
            if (note == null) {
                _state.update { it.copy(loading = false, notFound = true) }
                return@launch
            }
            val blocks = container.notes.getBlocks(noteId)
            val format = container.settings.current().copyFormat
            _state.update {
                it.copy(
                    loading = false, note = note, title = note.title,
                    titleField = TextFieldValue(note.title, androidx.compose.ui.text.TextRange(note.title.length)),
                    items = EditorLogic.items(blocks), editing = startInEdit, copyFormat = format,
                )
            }
            history.record(UndoHistory.Snapshot(note.title, blocks))
        }
    }

    fun startEditing() = _state.update { it.copy(editing = true) }

    fun requestFocus(target: FocusTarget?) = _state.update { it.copy(focus = target, focusRequestId = it.focusRequestId + 1) }

    /** Número exibido para um item de lista numerada (considerando indentação e sequência). */
    fun numberFor(blockId: String): Int {
        val items = _state.value.items
        val idx = items.indexOfFirst { it.id == blockId }
        if (idx < 0) return 1
        return NoteText.numbering(items.map { it.block })[idx]
    }

    fun onTitleChange(value: TextFieldValue) {
        val now = container.clock.now()
        history.recordTyping(currentSnapshot(), "__title__", now)
        _state.update { it.copy(titleField = value, title = value.text) }
        scheduleSave()
    }

    fun onTitleEnter() {
        val first = _state.value.items.firstOrNull()
        if (first != null && first.type.hasText) requestFocus(FocusTarget(first.id, 0))
    }

    private fun currentSnapshot() = UndoHistory.Snapshot(_state.value.title, _state.value.blocks)

    fun onValueChange(index: Int, value: TextFieldValue) {
        val s = _state.value
        val item = s.items.getOrNull(index) ?: return
        history.recordTyping(currentSnapshot(), item.id, container.clock.now())
        val result = EditorLogic.onValueChange(s.items, index, value)
        apply(result)
    }

    fun onEnter(index: Int, before: String, after: String) = apply(EditorLogic.enter(_state.value.items, index, before, after))

    fun insertBlock(after: String?, type: BlockType) {
        val index = after?.let { id -> _state.value.items.indexOfFirst { it.id == id } }
        history.record(currentSnapshot())
        apply(EditorLogic.insertBlock(_state.value.items, index, type))
        _state.update { it.copy(addMenuAfter = null) }
    }

    fun openAddMenu(afterId: String?) = _state.update { it.copy(addMenuAfter = afterId ?: "") }
    fun closeAddMenu() = _state.update { it.copy(addMenuAfter = null) }

    fun convert(id: String, type: BlockType) {
        val idx = _state.value.items.indexOfFirst { it.id == id }
        if (idx < 0) return
        history.record(currentSnapshot())
        apply(EditorLogic.convert(_state.value.items, idx, type))
    }

    fun delete(id: String) {
        val idx = _state.value.items.indexOfFirst { it.id == id }
        if (idx < 0) return
        history.record(currentSnapshot())
        apply(EditorLogic.delete(_state.value.items, idx))
    }

    fun duplicate(id: String) {
        val idx = _state.value.items.indexOfFirst { it.id == id }
        if (idx < 0) return
        history.record(currentSnapshot())
        apply(EditorLogic.duplicate(_state.value.items, idx))
    }

    fun move(fromId: String, toId: String) {
        val items = _state.value.items
        val from = items.indexOfFirst { it.id == fromId }
        val to = items.indexOfFirst { it.id == toId }
        if (from < 0 || to < 0) return
        apply(EditorLogic.move(items, from, to))
    }

    fun commitReorder() = history.record(currentSnapshot())

    fun indent(id: String, delta: Int) {
        val idx = _state.value.items.indexOfFirst { it.id == id }
        if (idx < 0) return
        apply(EditorLogic.indent(_state.value.items, idx, delta))
    }

    fun setLabel(id: String, label: String) = updateBlock(id) { it.copy(label = label) }
    fun setLanguage(id: String, language: String) = updateBlock(id) { it.copy(language = language) }
    fun setUrl(id: String, url: String) = updateBlock(id) { it.copy(url = url) }
    fun setLinkText(id: String, text: String) = updateBlock(id) { it.copy(text = text) }
    fun setSensitive(id: String, sensitive: Boolean) = updateBlock(id) { it.copy(sensitive = sensitive) }

    fun toggleTodo(id: String) {
        val idx = _state.value.items.indexOfFirst { it.id == id }
        if (idx < 0) return
        val cur = _state.value.items[idx]
        updateBlock(id) { it.copy(checked = !cur.block.checked) }
        if (!_state.value.editing) viewModelScope.launch { container.notes.setTodoChecked(id, !cur.block.checked) }
    }

    private fun updateBlock(id: String, f: (Block) -> Block) {
        val idx = _state.value.items.indexOfFirst { it.id == id }
        if (idx < 0) return
        history.record(currentSnapshot())
        apply(EditorLogic.update(_state.value.items, idx, f))
    }

    fun toggleStar(id: String) = viewModelScope.launch {
        val idx = _state.value.items.indexOfFirst { it.id == id }
        if (idx < 0) return@launch
        val block = _state.value.items[idx].block
        val newStarred = !block.starred
        history.record(currentSnapshot())
        apply(EditorLogic.update(_state.value.items, idx) { it.copy(starred = newStarred) })
        container.notes.setStarred(id, newStarred)
    }

    private fun apply(result: EditResult) {
        _state.update { it.copy(items = result.items, canUndo = history.canUndo, canRedo = history.canRedo) }
        result.focus?.let { requestFocus(it) }
        if (result.structural) history.record(currentSnapshot())
        scheduleSave()
    }

    fun undo() {
        val prev = history.undo(currentSnapshot()) ?: return
        _state.update {
            it.copy(
                title = prev.title,
                titleField = TextFieldValue(prev.title, androidx.compose.ui.text.TextRange(prev.title.length)),
                items = EditorLogic.items(prev.blocks),
                canUndo = history.canUndo, canRedo = history.canRedo,
            )
        }
        scheduleSave(immediate = true)
    }

    fun redo() {
        val next = history.redo(currentSnapshot()) ?: return
        _state.update {
            it.copy(
                title = next.title,
                titleField = TextFieldValue(next.title, androidx.compose.ui.text.TextRange(next.title.length)),
                items = EditorLogic.items(next.blocks),
                canUndo = history.canUndo, canRedo = history.canRedo,
            )
        }
        scheduleSave(immediate = true)
    }

    private fun scheduleSave(immediate: Boolean = false) {
        saveJob?.cancel()
        saveJob = viewModelScope.launch {
            if (!immediate) delay(SAVE_DEBOUNCE_MS)
            persist()
        }
    }

    private suspend fun persist() {
        val noteId = loadedNoteId ?: return
        val s = _state.value
        container.notes.saveContent(noteId, s.title, s.blocks)
    }

    /** Força a gravação imediata (ex.: a tela está sendo fechada). */
    fun flush() {
        saveJob?.cancel()
        viewModelScope.launch { persist() }
    }

    suspend fun flushAndDiscardIfEmpty(): Boolean {
        saveJob?.cancel()
        persist()
        val noteId = loadedNoteId ?: return false
        return if (isNewNote) container.notes.discardIfEmpty(noteId) else false
    }

    // ---------------------------------------------------------------- Cópia

    private fun showCopiedFeedback(id: String) {
        _state.update { it.copy(justCopiedId = id) }
        viewModelScope.launch { delay(1500); _state.update { s -> if (s.justCopiedId == id) s.copy(justCopiedId = null) else s } }
    }

    fun copyBlock(id: String) {
        val block = _state.value.items.firstOrNull { it.id == id }?.block ?: return
        val text = EditorLogic.contentOf(_state.value.items.first { it.id == id }.value).let { current ->
            if (block.type == BlockType.LINK) block.copyText else current
        }
        val vars = PromptVariables.find(text)
        if (vars.isNotEmpty()) {
            _state.update { it.copy(variablePrompt = VariablePrompt(id, vars, text, block.label, block.sensitive)) }
            return
        }
        container.clipboard.copy(text, block.label.ifBlank { "Folio" }, block.sensitive, loadedNoteId)
        showCopiedFeedback(id)
    }

    fun confirmVariables(values: Map<String, String>) {
        val prompt = _state.value.variablePrompt ?: return
        val filled = PromptVariables.fill(prompt.text, values)
        container.clipboard.copy(filled, prompt.label.ifBlank { "Folio" }, prompt.sensitive, loadedNoteId)
        _state.update { it.copy(variablePrompt = null) }
        showCopiedFeedback(prompt.blockId)
    }

    fun cancelVariablePrompt() = _state.update { it.copy(variablePrompt = null) }

    fun copyAll(format: CopyFormat) {
        val s = _state.value
        val text = NoteText.format(s.title, s.blocks, format)
        container.clipboard.copy(text, s.title.ifBlank { "Nota" })
        showCopiedFeedback("__all__")
    }

    fun setCopyFormatPreference(format: CopyFormat) = viewModelScope.launch { container.settings.setCopyFormat(format) }

    // ---------------------------------------------------------------- Metadados da nota

    fun setPinned(pinned: Boolean) = viewModelScope.launch {
        val id = loadedNoteId ?: return@launch
        container.notes.setPinned(listOf(id), pinned)
        _state.update { it.copy(note = it.note?.copy(pinned = pinned)) }
    }

    fun setColor(colorKey: String?) = viewModelScope.launch {
        val id = loadedNoteId ?: return@launch
        container.notes.setColor(listOf(id), colorKey)
        _state.update { it.copy(note = it.note?.copy(colorKey = colorKey)) }
    }

    fun setArchived(archived: Boolean) = viewModelScope.launch {
        val id = loadedNoteId ?: return@launch
        container.notes.setArchived(listOf(id), archived)
        _state.update { it.copy(note = it.note?.copy(archived = archived)) }
    }

    fun trash() = viewModelScope.launch {
        val id = loadedNoteId ?: return@launch
        flush(); container.trash.trashNotes(listOf(id))
    }

    fun duplicateNote(onDone: (String?) -> Unit) = viewModelScope.launch {
        val id = loadedNoteId ?: return@launch
        flush()
        onDone(container.notes.duplicate(id))
    }

    fun extendExpiry(days: Int = 30) = viewModelScope.launch {
        val id = loadedNoteId ?: return@launch
        container.notes.extendExpiry(listOf(id), days)
        _state.update { it.copy(note = it.note?.let { n -> n.copy(expiresAt = maxOf(n.expiresAt ?: container.clock.now(), container.clock.now()) + days * app.folio.core.DAY_MS) }) }
        reloadNoteMeta()
    }

    fun setNoExpiry() = viewModelScope.launch {
        val id = loadedNoteId ?: return@launch
        container.notes.setNoExpiry(listOf(id))
        reloadNoteMeta()
    }

    fun makePermanent(folderId: String?) = viewModelScope.launch {
        val id = loadedNoteId ?: return@launch
        container.notes.makePermanent(listOf(id), folderId)
        reloadNoteMeta()
    }

    fun makeTemporary(days: Int) = viewModelScope.launch {
        val id = loadedNoteId ?: return@launch
        container.notes.makeTemporary(listOf(id), days)
        reloadNoteMeta()
    }

    fun moveToFolder(folderId: String?) = viewModelScope.launch {
        val id = loadedNoteId ?: return@launch
        container.notes.moveToFolder(listOf(id), folderId)
        reloadNoteMeta()
    }

    private suspend fun reloadNoteMeta() {
        val id = loadedNoteId ?: return
        container.notes.getNote(id)?.let { n -> _state.update { it.copy(note = n) } }
    }

    companion object {
        const val SAVE_DEBOUNCE_MS = 700L
    }
}
