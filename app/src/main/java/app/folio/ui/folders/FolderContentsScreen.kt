package app.folio.ui.folders

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DriveFileMove
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.SelectAll
import androidx.compose.material.icons.outlined.SortByAlpha
import androidx.compose.material.icons.outlined.ViewList
import androidx.compose.material3.BottomAppBar
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.folio.AppContainer
import app.folio.model.Note
import app.folio.model.SortMode
import app.folio.ui.FolioViewModelFactory
import app.folio.ui.components.ColorSwatchRow
import app.folio.ui.components.ConfirmDialog
import app.folio.ui.components.EmptyState
import app.folio.ui.components.FolderEditorDialog
import app.folio.ui.components.NoteCard
import app.folio.ui.theme.FolderIcons
import app.folio.ui.theme.FolioTheme
import app.folio.ui.theme.Swatches
import app.folio.data.LayoutMode
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FolderContentsScreen(
    scope: NoteScope,
    container: AppContainer,
    onOpenNote: (String, Boolean) -> Unit,
    onBack: () -> Unit,
    onPickMoveTarget: suspend () -> String?,
) {
    val vm = androidx.lifecycle.viewmodel.compose.viewModel<FolderContentsViewModel>(factory = FolioViewModelFactory(container))
    LaunchedEffect(scope) { vm.setScope(scope) }
    val state by vm.state.collectAsState()
    val coroutineScope = androidx.compose.runtime.rememberCoroutineScope()
    var showSortMenu by remember { mutableStateOf(false) }
    var showColorDialog by remember { mutableStateOf(false) }
    var showTrashConfirm by remember { mutableStateOf(false) }
    var showEditFolder by remember { mutableStateOf(false) }

    val title = when (scope) {
        is NoteScope.InFolder -> state.folder?.name ?: "Pasta"
        NoteScope.Unfiled -> "Sem pasta"
        NoteScope.Archived -> "Arquivadas"
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text(if (state.selecting) "${state.selection.size} selecionada(s)" else title) },
                navigationIcon = {
                    IconButton(onClick = { if (state.selecting) vm.clearSelection() else onBack() }) {
                        Icon(if (state.selecting) Icons.Outlined.Close else Icons.Outlined.ArrowBack, contentDescription = "Voltar")
                    }
                },
                actions = {
                    if (state.selecting) {
                        IconButton(onClick = vm::selectAll) { Icon(Icons.Outlined.SelectAll, contentDescription = "Selecionar todas") }
                    } else {
                        if (scope is NoteScope.InFolder) {
                            IconButton(onClick = { showEditFolder = true }) { Icon(FolderIcons.get(state.folder?.iconKey), contentDescription = "Editar pasta") }
                        }
                        IconButton(onClick = { vm.setLayout(if (state.layout == LayoutMode.LIST) LayoutMode.GRID else LayoutMode.LIST) }) {
                            Icon(if (state.layout == LayoutMode.LIST) Icons.Outlined.GridView else Icons.Outlined.ViewList, contentDescription = "Alternar visualização")
                        }
                        Box {
                            IconButton(onClick = { showSortMenu = true }) { Icon(Icons.Outlined.SortByAlpha, contentDescription = "Ordenar") }
                            DropdownMenu(expanded = showSortMenu, onDismissRequest = { showSortMenu = false }) {
                                DropdownMenuItem(text = { Text("Última modificação") }, onClick = { vm.setSort(SortMode.MODIFIED); showSortMenu = false })
                                DropdownMenuItem(text = { Text("Data de criação") }, onClick = { vm.setSort(SortMode.CREATED); showSortMenu = false })
                                DropdownMenuItem(text = { Text("Título") }, onClick = { vm.setSort(SortMode.TITLE); showSortMenu = false })
                            }
                        }
                    }
                },
            )
        },
        floatingActionButton = {
            if (!state.selecting && scope !is NoteScope.Archived) {
                FloatingActionButton(onClick = {
                    coroutineScope.launch { onOpenNote(vm.newNoteInScope(scope), true) }
                }) { Icon(Icons.Outlined.Add, contentDescription = "Nova nota") }
            }
        },
        bottomBar = {
            if (state.selecting) {
                BottomAppBar {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                        IconButton(onClick = { vm.pinSelected(true) }) { Icon(Icons.Outlined.PushPin, contentDescription = "Fixar") }
                        if (scope !is NoteScope.Archived) {
                            IconButton(onClick = { vm.archiveSelected(true) }) { Icon(Icons.Outlined.Archive, contentDescription = "Arquivar") }
                        } else {
                            IconButton(onClick = { vm.archiveSelected(false) }) { Icon(Icons.Outlined.Archive, contentDescription = "Desarquivar") }
                        }
                        IconButton(onClick = {
                            coroutineScope.launch { onPickMoveTarget()?.let { vm.moveSelected(it) } }
                        }) { Icon(Icons.Outlined.DriveFileMove, contentDescription = "Mover") }
                        IconButton(onClick = { showColorDialog = true }) { Icon(Icons.Outlined.Palette, contentDescription = "Cor") }
                        IconButton(onClick = { showTrashConfirm = true }) { Icon(Icons.Outlined.DeleteOutline, contentDescription = "Excluir") }
                    }
                }
            }
        },
    ) { padding ->
        if (state.notes.isEmpty() && state.subfolders.isEmpty() && !state.loading) {
            Box(Modifier.padding(padding).fillMaxSize()) {
                EmptyState(
                    title = "Nada por aqui ainda",
                    body = if (scope is NoteScope.Archived) "Notas arquivadas aparecerão aqui." else "Toque no botão + para criar uma nota.",
                    modifier = Modifier.fillMaxSize().padding(top = 48.dp),
                )
            }
        } else if (state.layout == LayoutMode.GRID) {
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                modifier = Modifier.padding(padding).fillMaxSize(),
                contentPadding = PaddingValues(12.dp),
            ) {
                gridItems(state.notes, key = { it.id }) { note ->
                    NoteCard(
                        note = note, grid = true, selected = note.id in state.selection, selecting = state.selecting,
                        onClick = { if (state.selecting) vm.toggleSelect(note.id) else onOpenNote(note.id, false) },
                        onLongClick = { vm.toggleSelect(note.id) },
                        modifier = Modifier.padding(4.dp),
                    )
                }
            }
        } else {
            LazyColumn(Modifier.padding(padding).fillMaxSize(), contentPadding = PaddingValues(bottom = 96.dp)) {
                items(state.notes, key = { it.id }) { note ->
                    NoteCard(
                        note = note, grid = false, selected = note.id in state.selection, selecting = state.selecting,
                        onClick = { if (state.selecting) vm.toggleSelect(note.id) else onOpenNote(note.id, false) },
                        onLongClick = { vm.toggleSelect(note.id) },
                    )
                }
            }
        }
    }

    if (showColorDialog) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { showColorDialog = false },
            title = { Text("Cor das notas") },
            text = { ColorSwatchRow(selected = null, onSelect = { vm.colorSelected(it); showColorDialog = false }) },
            confirmButton = { androidx.compose.material3.TextButton(onClick = { showColorDialog = false }) { Text("Pronto") } },
        )
    }
    if (showTrashConfirm) {
        ConfirmDialog(
            title = "Mover para a lixeira?",
            body = "${state.selection.size} nota(s) serão movidas para a lixeira.",
            confirmLabel = "Mover para a lixeira", destructive = true,
            onConfirm = { vm.trashSelected(); showTrashConfirm = false },
            onDismiss = { showTrashConfirm = false },
        )
    }
    if (showEditFolder && state.folder != null) {
        val folder = state.folder!!
        FolderEditorDialog(
            initialName = folder.name, initialColor = folder.colorKey, initialIcon = folder.iconKey,
            title = "Editar pasta",
            onConfirm = { name, color, icon ->
                coroutineScope.launch { container.folders.update(folder.id, name, color, icon) }
                showEditFolder = false
            },
            onDismiss = { showEditFolder = false },
        )
    }
}
