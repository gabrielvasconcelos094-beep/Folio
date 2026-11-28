package app.folio.ui.editor

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.FormatListBulleted
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.ArrowBack
import androidx.compose.material.icons.outlined.CheckBox
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.ContentCut
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.FormatQuote
import androidx.compose.material.icons.outlined.HorizontalRule
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Numbers
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Redo
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Subject
import androidx.compose.material.icons.outlined.Title
import androidx.compose.material.icons.outlined.Undo
import androidx.compose.material.icons.outlined.Unarchive
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import app.folio.AppContainer
import app.folio.model.Block
import app.folio.model.BlockType
import app.folio.model.CopyFormat
import app.folio.model.NoteKind
import app.folio.model.PromptVariables
import app.folio.ui.FolioViewModelFactory
import app.folio.ui.components.ConfirmDialog
import app.folio.ui.components.CopyIndicator
import app.folio.ui.theme.FolioTheme
import app.folio.ui.theme.Swatches
import kotlinx.coroutines.launch
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun NoteEditorScreen(
    noteId: String,
    startInEdit: Boolean,
    container: AppContainer,
    onBack: () -> Unit,
    onDuplicated: (String) -> Unit,
) {
    val vm = androidx.lifecycle.viewmodel.compose.viewModel<NoteEditorViewModel>(factory = FolioViewModelFactory(container))
    val state by vm.state.collectAsState()
    val scope = rememberCoroutineScope()
    val context = androidx.compose.ui.platform.LocalContext.current

    LaunchedEffect(noteId) { vm.load(noteId, startInEdit) }

    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { vm.flush() }
    androidx.compose.runtime.DisposableEffect(Unit) {
        onDispose { vm.flush() }
    }

    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showMoreMenu by remember { mutableStateOf(false) }
    var showColorPicker by remember { mutableStateOf(false) }

    val handleBack: () -> Unit = {
        scope.launch {
            val discarded = vm.flushAndDiscardIfEmpty()
            onBack()
        }
    }

    androidx.activity.compose.BackHandler(enabled = true) { handleBack() }

    if (state.loading) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            androidx.compose.material3.CircularProgressIndicator()
        }
        return
    }
    if (state.notFound) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("Esta nota não existe mais.", color = FolioTheme.colors.muted)
        }
        return
    }

    val note = state.note
    val titleFocus = remember { FocusRequester() }
    val lazyState = rememberLazyListState()
    val reorderState = rememberReorderableLazyListState(lazyState) { from, to ->
        val items = state.items
        val fromId = items.getOrNull(from.index - 1)?.id
        val toId = items.getOrNull(to.index - 1)?.id
        if (fromId != null && toId != null) vm.move(fromId, toId)
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {},
                navigationIcon = {
                    IconButton(onClick = handleBack) { Icon(Icons.Outlined.ArrowBack, contentDescription = "Voltar") }
                },
                actions = {
                    if (note?.pinned == true) {
                        Icon(Icons.Outlined.PushPin, contentDescription = "Fixada", tint = FolioTheme.colors.muted, modifier = Modifier.padding(end = 4.dp))
                    }
                    IconButton(onClick = vm::undo, enabled = state.canUndo) {
                        Icon(Icons.Outlined.Undo, contentDescription = "Desfazer", tint = if (state.canUndo) MaterialTheme.colorScheme.onSurface else FolioTheme.colors.muted)
                    }
                    IconButton(onClick = vm::redo, enabled = state.canRedo) {
                        Icon(Icons.Outlined.Redo, contentDescription = "Refazer", tint = if (state.canRedo) MaterialTheme.colorScheme.onSurface else FolioTheme.colors.muted)
                    }
                    Box {
                        IconButton(onClick = { vm.copyAll(state.copyFormat) }) {
                            CopyIndicator(state.justCopiedId == "__all__")
                        }
                    }
                    Box {
                        IconButton(onClick = { showMoreMenu = true }) {
                            Icon(Icons.Outlined.MoreVert, contentDescription = "Mais opções")
                        }
                        EditorMoreMenu(
                            expanded = showMoreMenu,
                            onDismiss = { showMoreMenu = false },
                            note = note,
                            copyFormat = state.copyFormat,
                            onToggleEdit = { if (!state.editing) vm.startEditing() },
                            editing = state.editing,
                            onPin = { vm.setPinned(note?.pinned != true) },
                            onArchive = { vm.setArchived(note?.archived != true) },
                            onColor = { showColorPicker = true },
                            onDuplicate = { vm.duplicateNote { id -> id?.let(onDuplicated) } },
                            onCopyFormat = { vm.copyAll(it); vm.setCopyFormatPreference(it) },
                            onShare = { app.folio.ui.shareNote(context, state.title, state.blocks, state.copyFormat) },
                            onDelete = { showDeleteConfirm = true },
                            onExtendExpiry = if (note?.kind == NoteKind.TEMPORARY) { { vm.extendExpiry(30) } } else null,
                            onNoExpiry = if (note?.kind == NoteKind.TEMPORARY) { { vm.setNoExpiry() } } else null,
                            onMakePermanent = if (note?.kind == NoteKind.TEMPORARY) { { vm.makePermanent(null) } } else null,
                        )
                    }
                },
            )
        },
        bottomBar = {
            if (state.editing) {
                BlockToolbar(
                    onAdd = { type -> vm.insertBlock(state.items.lastOrNull()?.id, type) },
                    modifier = Modifier.imePadding().navigationBarsPadding(),
                )
            }
        },
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            if (note?.kind == NoteKind.TEMPORARY) {
                TemporaryBanner(
                    expiresAt = note.expiresAt,
                    onExtend = { vm.extendExpiry(30) },
                    onMakePermanent = { vm.makePermanent(null) },
                )
            }
            LazyColumn(
                state = lazyState,
                contentPadding = PaddingValues(start = 12.dp, end = 20.dp, top = 12.dp, bottom = 120.dp),
                modifier = Modifier.weight(1f).fillMaxWidth(),
            ) {
                item(key = "__title__") {
                    Row(Modifier.padding(start = 24.dp, bottom = 8.dp)) {
                        androidx.compose.foundation.text.BasicTextField(
                            value = state.titleField,
                            onValueChange = vm::onTitleChange,
                            textStyle = FolioTheme.type.noteTitle.copy(color = MaterialTheme.colorScheme.onSurface),
                            enabled = state.editing,
                            cursorBrush = androidx.compose.ui.graphics.SolidColor(MaterialTheme.colorScheme.primary),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                            keyboardActions = KeyboardActions(onNext = { vm.onTitleEnter() }),
                            decorationBox = { inner ->
                                if (state.titleField.text.isEmpty()) {
                                    Text("Sem título", style = FolioTheme.type.noteTitle, color = FolioTheme.colors.muted)
                                }
                                inner()
                            },
                            modifier = Modifier.fillMaxWidth().focusRequester(titleFocus)
                                .clickable(enabled = !state.editing) { vm.startEditing() },
                        )
                    }
                }
                itemsIndexed(state.items, key = { _, it -> it.id }) { index, item ->
                    if (state.editing) {
                        ReorderableItem(reorderState, key = item.id) { dragging ->
                            BlockRow(
                                item = item,
                                isFirst = index == 0,
                                requestFocus = vm::requestFocus,
                                pendingFocus = state.focus,
                                focusConsumed = { vm.requestFocus(null) },
                                vm = vm,
                                justCopied = state.justCopiedId == item.id,
                                onCopy = { vm.copyBlock(item.id) },
                                onOpenMenu = { },
                                reordering = dragging,
                            )
                        }
                    } else {
                        ReadOnlyBlockRow(
                            block = item.block,
                            justCopied = state.justCopiedId == item.id,
                            onCopy = { vm.copyBlock(item.id) },
                        )
                    }
                }
                item(key = "__footer__") {
                    if (state.editing) {
                        Row(Modifier.fillMaxWidth().padding(start = 36.dp, top = 8.dp)) {
                            Text(
                                "${state.wordCount} palavras · ${state.charCount} caracteres",
                                style = MaterialTheme.typography.labelSmall, color = FolioTheme.colors.muted,
                            )
                        }
                    } else if (!state.editing) {
                        Row(
                            Modifier.fillMaxWidth().padding(start = 24.dp, top = 16.dp).clickable { vm.startEditing() },
                        ) {
                            Icon(Icons.Outlined.Edit, contentDescription = null, tint = FolioTheme.colors.muted, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Toque para editar", style = MaterialTheme.typography.bodyMedium, color = FolioTheme.colors.muted)
                        }
                    }
                }
            }
        }
    }

    if (showDeleteConfirm) {
        ConfirmDialog(
            title = "Mover para a lixeira?",
            body = "A nota será movida para a lixeira e poderá ser recuperada por lá.",
            confirmLabel = "Mover para a lixeira",
            destructive = true,
            onConfirm = { showDeleteConfirm = false; vm.trash(); onBack() },
            onDismiss = { showDeleteConfirm = false },
        )
    }
    if (showColorPicker) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { showColorPicker = false },
            title = { Text("Cor da nota") },
            text = { app.folio.ui.components.ColorSwatchRow(selected = note?.colorKey, onSelect = { vm.setColor(it); showColorPicker = false }) },
            confirmButton = { androidx.compose.material3.TextButton(onClick = { showColorPicker = false }) { Text("Pronto") } },
        )
    }

    state.variablePrompt?.let { prompt ->
        VariableFillDialog(prompt = prompt, onConfirm = vm::confirmVariables, onDismiss = vm::cancelVariablePrompt)
    }
}

@Composable
private fun EditorMoreMenu(
    expanded: Boolean,
    onDismiss: () -> Unit,
    note: app.folio.model.Note?,
    copyFormat: CopyFormat,
    editing: Boolean,
    onToggleEdit: () -> Unit,
    onPin: () -> Unit,
    onArchive: () -> Unit,
    onColor: () -> Unit,
    onDuplicate: () -> Unit,
    onCopyFormat: (CopyFormat) -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit,
    onExtendExpiry: (() -> Unit)?,
    onNoExpiry: (() -> Unit)?,
    onMakePermanent: (() -> Unit)?,
) {
    DropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
        if (!editing) {
            DropdownMenuItem(text = { Text("Editar") }, leadingIcon = { Icon(Icons.Outlined.Edit, null) }, onClick = { onToggleEdit(); onDismiss() })
        }
        DropdownMenuItem(
            text = { Text(if (note?.pinned == true) "Desafixar" else "Fixar") },
            leadingIcon = { Icon(Icons.Outlined.PushPin, null) },
            onClick = { onPin(); onDismiss() },
        )
        if (note?.kind != NoteKind.TEMPORARY) {
            DropdownMenuItem(
                text = { Text(if (note?.archived == true) "Desarquivar" else "Arquivar") },
                leadingIcon = { Icon(if (note?.archived == true) Icons.Outlined.Unarchive else Icons.Outlined.Archive, null) },
                onClick = { onArchive(); onDismiss() },
            )
        }
        DropdownMenuItem(text = { Text("Cor da nota") }, leadingIcon = { Icon(Icons.Outlined.Palette, null) }, onClick = { onColor(); onDismiss() })
        DropdownMenuItem(text = { Text("Duplicar") }, leadingIcon = { Icon(Icons.Outlined.ContentCopy, null) }, onClick = { onDuplicate(); onDismiss() })
        DropdownMenuItem(text = { Text("Compartilhar") }, leadingIcon = { Icon(Icons.Outlined.Share, null) }, onClick = { onShare(); onDismiss() })
        DropdownMenuItem(
            text = { Text(if (copyFormat == CopyFormat.MARKDOWN) "Copiar como texto puro" else "Copiar como Markdown") },
            leadingIcon = { Icon(Icons.Outlined.ContentCopy, null) },
            onClick = { onCopyFormat(if (copyFormat == CopyFormat.MARKDOWN) CopyFormat.PLAIN else CopyFormat.MARKDOWN); onDismiss() },
        )
        if (onExtendExpiry != null) {
            androidx.compose.material3.HorizontalDivider()
            DropdownMenuItem(text = { Text("Estender prazo (+30 dias)") }, leadingIcon = { Icon(Icons.Outlined.Schedule, null) }, onClick = { onExtendExpiry(); onDismiss() })
        }
        if (onNoExpiry != null) {
            DropdownMenuItem(text = { Text("Manter sem prazo") }, leadingIcon = { Icon(Icons.Outlined.Schedule, null) }, onClick = { onNoExpiry(); onDismiss() })
        }
        if (onMakePermanent != null) {
            DropdownMenuItem(text = { Text("Tornar permanente") }, leadingIcon = { Icon(Icons.Outlined.PushPin, null) }, onClick = { onMakePermanent(); onDismiss() })
        }
        androidx.compose.material3.HorizontalDivider()
        DropdownMenuItem(
            text = { Text("Mover para a lixeira", color = MaterialTheme.colorScheme.error) },
            leadingIcon = { Icon(Icons.Outlined.DeleteOutline, null, tint = MaterialTheme.colorScheme.error) },
            onClick = { onDelete(); onDismiss() },
        )
    }
}

@Composable
private fun TemporaryBanner(expiresAt: Long?, onExtend: () -> Unit, onMakePermanent: () -> Unit) {
    val text = app.folio.ui.temporary.expiryLabel(expiresAt)
    Surface(color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.5f)) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.Schedule, contentDescription = null, tint = FolioTheme.colors.warning, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(6.dp))
                Text(text, style = MaterialTheme.typography.labelMedium, color = FolioTheme.colors.warning)
            }
            Row {
                Text("Estender", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, modifier = Modifier.clickable(onClick = onExtend).padding(6.dp))
                Spacer(Modifier.width(4.dp))
                Text("Tornar permanente", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, modifier = Modifier.clickable(onClick = onMakePermanent).padding(6.dp))
            }
        }
    }
}

@Composable
private fun BlockToolbar(onAdd: (BlockType) -> Unit, modifier: Modifier = Modifier) {
    val items = listOf(
        BlockType.PARAGRAPH to Icons.Outlined.Subject,
        BlockType.HEADING to Icons.Outlined.Title,
        BlockType.COPYABLE to Icons.Outlined.ContentCopy,
        BlockType.CODE to Icons.Outlined.Code,
        BlockType.BULLET to Icons.AutoMirrored.Outlined.FormatListBulleted,
        BlockType.NUMBERED to Icons.Outlined.Numbers,
        BlockType.TODO to Icons.Outlined.CheckBox,
        BlockType.QUOTE to Icons.Outlined.FormatQuote,
        BlockType.LINK to Icons.Outlined.Link,
        BlockType.DIVIDER to Icons.Outlined.HorizontalRule,
    )
    Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = modifier) {
        androidx.compose.foundation.lazy.LazyRow(
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            items(items) { (type, icon) ->
                IconButton(onClick = { onAdd(type) }) { Icon(icon, contentDescription = blockTypeLabel(type)) }
            }
        }
    }
}

fun blockTypeLabel(type: BlockType): String = when (type) {
    BlockType.PARAGRAPH -> "Parágrafo"
    BlockType.HEADING -> "Título"
    BlockType.SUBHEADING -> "Subtítulo"
    BlockType.COPYABLE -> "Texto copiável"
    BlockType.CODE -> "Código"
    BlockType.BULLET -> "Lista"
    BlockType.NUMBERED -> "Lista numerada"
    BlockType.TODO -> "Lista de tarefas"
    BlockType.QUOTE -> "Citação"
    BlockType.LINK -> "Link"
    BlockType.DIVIDER -> "Separador"
    BlockType.UNKNOWN -> "Desconhecido"
}
