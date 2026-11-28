package app.folio.ui.trash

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
import androidx.compose.material.icons.outlined.ArrowBack
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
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
import app.folio.data.TrashEntry
import app.folio.model.displayTitle
import app.folio.ui.FolioViewModelFactory
import app.folio.ui.components.ConfirmDialog
import app.folio.ui.components.EmptyState
import app.folio.ui.theme.FolderIcons
import app.folio.ui.theme.FolioTheme
import app.folio.ui.theme.Swatches
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrashScreen(container: AppContainer, onBack: () -> Unit) {
    val vm = androidx.lifecycle.viewmodel.compose.viewModel<TrashViewModel>(factory = FolioViewModelFactory(container))
    val state by vm.state.collectAsState()
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    var toDeleteForever by remember { mutableStateOf<TrashEntry?>(null) }
    var confirmEmpty by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text("Lixeira") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Outlined.ArrowBack, contentDescription = "Voltar") } },
                actions = {
                    if (state.entries.isNotEmpty()) {
                        TextButton(onClick = { confirmEmpty = true }) { Text("Esvaziar") }
                    }
                },
            )
        },
    ) { padding ->
        if (state.entries.isEmpty() && !state.loading) {
            Box(Modifier.padding(padding).fillMaxSize()) {
                EmptyState(
                    title = "A lixeira está vazia",
                    body = "Notas e pastas excluídas ficam aqui por ${state.retentionDays} dias antes de serem removidas para sempre.",
                    modifier = Modifier.fillMaxSize().padding(top = 48.dp),
                )
            }
        } else {
            LazyColumn(Modifier.padding(padding).fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
                item {
                    Text(
                        "Itens ficam aqui por ${state.retentionDays} dias" + if (state.retentionDays == 0) " (retenção desativada)" else "",
                        style = MaterialTheme.typography.bodySmall, color = FolioTheme.colors.muted,
                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp),
                    )
                }
                items(state.entries, key = { entryKey(it) }) { entry ->
                    TrashRow(
                        entry = entry,
                        onRestore = { vm.restore(entry) },
                        onDeleteForever = { toDeleteForever = entry },
                    )
                }
            }
        }
    }

    toDeleteForever?.let { entry ->
        ConfirmDialog(
            title = "Excluir definitivamente?",
            body = "Este item será apagado para sempre e não poderá ser recuperado.",
            confirmLabel = "Excluir para sempre", destructive = true,
            onConfirm = { vm.deleteForever(entry); toDeleteForever = null },
            onDismiss = { toDeleteForever = null },
        )
    }
    if (confirmEmpty) {
        ConfirmDialog(
            title = "Esvaziar a lixeira?",
            body = "Todos os ${state.entries.size} itens da lixeira serão excluídos para sempre.",
            confirmLabel = "Esvaziar", destructive = true,
            onConfirm = { confirmEmpty = false; scope.launch { vm.emptyTrash() } },
            onDismiss = { confirmEmpty = false },
        )
    }
}

private fun entryKey(e: TrashEntry) = when (e) {
    is TrashEntry.NoteItem -> "note_${e.note.id}"
    is TrashEntry.FolderItem -> "folder_${e.folder.id}"
}

@Composable
private fun TrashRow(entry: TrashEntry, onRestore: () -> Unit, onDeleteForever: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        when (entry) {
            is TrashEntry.FolderItem -> {
                val color = Swatches.color(entry.folder.colorKey)
                Box(Modifier.size(36.dp).clip(CircleShape).background(color.copy(alpha = 0.18f)), contentAlignment = Alignment.Center) {
                    Icon(FolderIcons.get(entry.folder.iconKey), contentDescription = null, tint = color, modifier = Modifier.size(18.dp))
                }
                Spacer(Modifier.width(12.dp))
                TrashEntryText(
                    Modifier.weight(1f), entry.folder.name,
                    "Pasta" + if (entry.notes + entry.subfolders > 0) " · ${entry.notes} nota(s), ${entry.subfolders} subpasta(s)" else "",
                    entry.deletedAt,
                )
            }
            is TrashEntry.NoteItem -> {
                Box(Modifier.size(36.dp).clip(CircleShape).background(FolioTheme.colors.hairline), contentAlignment = Alignment.Center) {
                    Icon(Icons.Outlined.Description, contentDescription = null, tint = FolioTheme.colors.muted, modifier = Modifier.size(16.dp))
                }
                Spacer(Modifier.width(12.dp))
                TrashEntryText(
                    Modifier.weight(1f),
                    displayTitle(entry.note.title, entry.note.preview).ifBlank { "Sem título" }, reasonLabel(entry), entry.deletedAt,
                )
            }
        }
        IconButton(onClick = onRestore) { Icon(Icons.Outlined.Restore, contentDescription = "Restaurar", tint = FolioTheme.colors.success) }
        IconButton(onClick = onDeleteForever) { Icon(Icons.Outlined.DeleteForever, contentDescription = "Excluir para sempre", tint = MaterialTheme.colorScheme.error) }
    }
}

@Composable
private fun TrashEntryText(modifier: Modifier, title: String, subtitle: String, deletedAt: Long) {
    androidx.compose.foundation.layout.Column(modifier) {
        Text(title, style = MaterialTheme.typography.titleMedium, maxLines = 1)
        Text(
            listOf(subtitle, "Excluído " + SimpleDateFormat("d MMM", Locale("pt", "BR")).format(Date(deletedAt))).filter { it.isNotBlank() }.joinToString(" · "),
            style = MaterialTheme.typography.labelMedium, color = FolioTheme.colors.muted, maxLines = 1,
        )
    }
}

private fun reasonLabel(e: TrashEntry.NoteItem): String = when (e.note.trashReason) {
    app.folio.model.TrashReason.EXPIRED -> "Expirou"
    app.folio.model.TrashReason.FOLDER -> "Pasta excluída"
    else -> ""
}
