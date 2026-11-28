package app.folio.ui.folders

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForwardIos
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import app.folio.AppContainer
import app.folio.ui.FolioViewModelFactory
import app.folio.ui.components.ConfirmDialog
import app.folio.ui.components.EmptyState
import app.folio.ui.components.FolderEditorDialog
import app.folio.ui.components.SectionEyebrow
import app.folio.ui.theme.FolderIcons
import app.folio.ui.theme.FolioTheme
import app.folio.ui.theme.Swatches
import kotlinx.coroutines.launch

@Composable
fun FoldersScreen(
    container: AppContainer,
    onOpenFolder: (String) -> Unit,
    onOpenUnfiled: () -> Unit,
    onOpenArchived: () -> Unit,
    onOpenTrash: () -> Unit,
    onNoteCreated: (String) -> Unit,
) {
    val vm = androidx.lifecycle.viewmodel.compose.viewModel<FoldersViewModel>(factory = FolioViewModelFactory(container))
    val state by vm.state.collectAsState()
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    var showCreate by remember { mutableStateOf<String?>(null) }
    var folderToDelete by remember { mutableStateOf<app.folio.model.Folder?>(null) }
    var deleteCounts by remember { mutableStateOf(0 to 0) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            FloatingActionButton(onClick = { showCreate = "" }) { Icon(Icons.Outlined.Add, contentDescription = "Nova pasta") }
        },
    ) { padding ->
        LazyColumn(Modifier.padding(padding).fillMaxSize(), contentPadding = PaddingValues(bottom = 96.dp)) {
            item {
                Text("Pastas", style = FolioTheme.type.noteTitle, modifier = Modifier.padding(start = 24.dp, top = 20.dp, bottom = 12.dp))
            }
            item {
                SystemRow(icon = Icons.Outlined.Inbox, label = "Sem pasta", onClick = onOpenUnfiled)
            }
            if (state.roots.isEmpty()) {
                item {
                    EmptyState(
                        title = "Nenhuma pasta ainda",
                        body = "Crie pastas coloridas para organizar suas notas.",
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            } else {
                item { SectionEyebrow("Suas pastas", Modifier.padding(top = 16.dp)) }
                items(flatten(state.roots)) { node ->
                    FolderRow(
                        node = node,
                        onClick = { onOpenFolder(node.folder.id) },
                        onDelete = {
                            scope.launch {
                                deleteCounts = vm.contentsCount(node.folder.id)
                                folderToDelete = node.folder
                            }
                        },
                    )
                }
            }
            item { SectionEyebrow("Outros", Modifier.padding(top = 20.dp)) }
            item { SystemRow(icon = Icons.Outlined.Archive, label = "Arquivadas", count = state.archivedCount, onClick = onOpenArchived) }
            item { SystemRow(icon = Icons.Outlined.DeleteOutline, label = "Lixeira", count = state.trashedCount, onClick = onOpenTrash) }
        }
    }

    if (showCreate != null) {
        FolderEditorDialog(
            initialName = "", initialColor = Swatches.all.first().key, initialIcon = "folder",
            title = "Nova pasta",
            onConfirm = { name, color, icon -> vm.createFolder(name, color, icon, null); showCreate = null },
            onDismiss = { showCreate = null },
        )
    }

    folderToDelete?.let { folder ->
        val (subfolders, notes) = deleteCounts
        ConfirmDialog(
            title = "Mover pasta para a lixeira?",
            body = buildString {
                append("A pasta \"${folder.name}\" será movida para a lixeira")
                if (subfolders > 0 || notes > 0) {
                    append(", junto com ")
                    val parts = mutableListOf<String>()
                    if (subfolders > 0) parts += "$subfolders subpasta(s)"
                    if (notes > 0) parts += "$notes nota(s)"
                    append(parts.joinToString(" e "))
                }
                append(". Tudo pode ser recuperado pela lixeira.")
            },
            confirmLabel = "Mover para a lixeira",
            destructive = true,
            onConfirm = { vm.deleteFolder(folder.id); folderToDelete = null },
            onDismiss = { folderToDelete = null },
        )
    }

    state.error?.let { msg ->
        androidx.compose.material3.AlertDialog(
            onDismissRequest = vm::clearError,
            title = { Text("Não foi possível concluir") },
            text = { Text(msg) },
            confirmButton = { androidx.compose.material3.TextButton(onClick = vm::clearError) { Text("Entendi") } },
        )
    }
}

private fun flatten(nodes: List<FolderNode>): List<FolderNode> = nodes.flatMap { listOf(it) + flatten(it.children) }

@Composable
private fun FolderRow(node: FolderNode, onClick: () -> Unit, onDelete: () -> Unit) {
    val color = Swatches.color(node.folder.colorKey)
    var showMenu by remember { mutableStateOf(false) }
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(start = (24 + node.depth * 20).dp, end = 8.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(38.dp).clip(CircleShape).background(color.copy(alpha = 0.18f)), contentAlignment = Alignment.Center) {
            Icon(FolderIcons.get(node.folder.iconKey), contentDescription = null, tint = color)
        }
        Spacer(Modifier.width(14.dp))
        Text(node.folder.name, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
        if (node.noteCount > 0) {
            Text(node.noteCount.toString(), style = MaterialTheme.typography.labelMedium, color = FolioTheme.colors.muted)
            Spacer(Modifier.width(8.dp))
        }
        Box {
            IconButton(onClick = { showMenu = true }) { Icon(Icons.Outlined.MoreVert, contentDescription = "Mais opções", tint = FolioTheme.colors.muted) }
            androidx.compose.material3.DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                androidx.compose.material3.DropdownMenuItem(
                    text = { Text("Mover para a lixeira", color = MaterialTheme.colorScheme.error) },
                    onClick = { showMenu = false; onDelete() },
                )
            }
        }
    }
}

@Composable
private fun SystemRow(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, count: Int? = null, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 24.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = FolioTheme.colors.muted)
        Spacer(Modifier.width(14.dp))
        Text(label, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
        if (count != null && count > 0) {
            Text(count.toString(), style = MaterialTheme.typography.labelMedium, color = FolioTheme.colors.muted)
            Spacer(Modifier.width(6.dp))
        }
        Icon(Icons.Outlined.ChevronRight, contentDescription = null, tint = FolioTheme.colors.muted)
    }
}
