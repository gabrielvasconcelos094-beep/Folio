package app.folio.ui.temporary

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.BottomAppBar
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.folio.AppContainer
import app.folio.ui.FolioViewModelFactory
import app.folio.ui.components.EmptyState
import app.folio.ui.components.NoteCard
import app.folio.ui.components.SectionEyebrow
import app.folio.ui.theme.FolioTheme
import kotlinx.coroutines.launch

@Composable
fun TemporaryScreen(
    container: AppContainer,
    onOpenNote: (String, Boolean) -> Unit,
    onPickFolderForPermanent: suspend () -> String?,
) {
    val vm = androidx.lifecycle.viewmodel.compose.viewModel<TemporaryViewModel>(factory = FolioViewModelFactory(container))
    val state by vm.state.collectAsState()
    val scope = androidx.compose.runtime.rememberCoroutineScope()

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            if (!state.selecting) {
                FloatingActionButton(onClick = { scope.launch { vm.newTemporary() } }) {
                    Icon(Icons.Outlined.Add, contentDescription = "Nova nota temporária")
                }
            }
        },
        bottomBar = {
            if (state.selecting) {
                BottomAppBar {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                        IconButton(onClick = { vm.extend(state.selection) }) { Icon(Icons.Outlined.Schedule, contentDescription = "Estender +30 dias") }
                        IconButton(onClick = {
                            scope.launch { onPickFolderForPermanent()?.let { vm.makePermanent(state.selection, it) } }
                        }) { Icon(Icons.Outlined.PushPin, contentDescription = "Tornar permanente") }
                        IconButton(onClick = { vm.trash(state.selection) }) { Icon(Icons.Outlined.DeleteOutline, contentDescription = "Mover para a lixeira") }
                    }
                }
            }
        },
    ) { padding ->
        if (state.groups.isEmpty() && !state.loading) {
            Box(Modifier.padding(padding).fillMaxSize()) {
                EmptyState(
                    title = "Nenhuma nota temporária",
                    body = "Use as temporárias para guardar coisas passageiras: endereços, códigos, ideias rápidas. Elas expiram em ${state.defaultDays} dias por padrão.",
                    modifier = Modifier.fillMaxSize().padding(top = 48.dp),
                )
            }
        } else {
            LazyColumn(Modifier.padding(padding).fillMaxSize(), contentPadding = PaddingValues(bottom = 96.dp)) {
                item {
                    Text("Temporárias", style = FolioTheme.type.noteTitle, modifier = Modifier.padding(start = 24.dp, top = 20.dp, bottom = 8.dp))
                }
                state.groups.forEach { group ->
                    item(key = "header_${group.bucket}") {
                        SectionEyebrow(
                            when (group.bucket) {
                                ExpiryBucket.EXPIRING_SOON -> "Expirando em breve"
                                ExpiryBucket.LATER -> "Mais tarde"
                                ExpiryBucket.NO_EXPIRY -> "Sem prazo"
                            },
                            Modifier.padding(top = 12.dp),
                        )
                    }
                    items(group.notes, key = { it.id }) { note ->
                        NoteCard(
                            note = note, grid = false, selected = note.id in state.selection, selecting = state.selecting,
                            expiryLabel = expiryLabel(note.expiresAt),
                            onClick = { if (state.selecting) vm.toggleSelect(note.id) else onOpenNote(note.id, false) },
                            onLongClick = { vm.toggleSelect(note.id) },
                        )
                    }
                }
            }
        }
    }
}
