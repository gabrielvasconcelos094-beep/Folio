package app.folio.ui.home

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.folio.AppContainer
import app.folio.model.displayTitle
import app.folio.ui.FolioViewModelFactory
import app.folio.ui.components.EmptyState
import app.folio.ui.components.NoteCard
import app.folio.ui.components.SectionEyebrow
import app.folio.ui.theme.FolioTheme
import kotlinx.coroutines.launch

@Composable
fun HomeScreen(
    container: AppContainer,
    onOpenNote: (String, Boolean) -> Unit,
    onOpenSearch: () -> Unit,
    onOpenSettings: () -> Unit,
    onFabCreated: (String) -> Unit,
) {
    val vm = androidx.lifecycle.viewmodel.compose.viewModel<HomeViewModel>(factory = FolioViewModelFactory(container))
    val state by vm.state.collectAsState()
    val scope = rememberCoroutineScopeSafe()

    androidx.compose.material3.Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            FloatingActionButton(onClick = { scope.launch { onFabCreated(vm.newNote()) } }) {
                Icon(Icons.Outlined.Add, contentDescription = "Nova nota")
            }
        },
    ) { padding ->
        LazyColumn(Modifier.padding(padding).fillMaxSize(), contentPadding = PaddingValues(bottom = 96.dp)) {
            item {
                Row(
                    Modifier.fillMaxWidth().padding(start = 24.dp, end = 12.dp, top = 20.dp, bottom = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Folio", style = FolioTheme.type.noteTitle, modifier = Modifier.weight(1f))
                    IconButton(onClick = onOpenSettings) { Icon(Icons.Outlined.Settings, contentDescription = "Configurações") }
                }
            }
            item {
                SearchBarEntry(onClick = onOpenSearch, modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp))
            }
            if (state.starred.isNotEmpty()) {
                item { SectionEyebrow("Acesso rápido", Modifier.padding(top = 20.dp)) }
                item {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        items(state.starred, key = { it.block.id }) { starred ->
                            StarredChip(
                                label = starred.block.label.ifBlank { starred.noteTitle.ifBlank { "Sem título" } },
                                text = starred.block.text,
                                onClick = { scope.launch { vm.copyBlock(starred.block.id) } },
                            )
                        }
                    }
                }
            }
            if (state.pinned.isNotEmpty()) {
                item { SectionEyebrow("Fixadas", Modifier.padding(top = 24.dp)) }
                items(state.pinned, key = { "pin_" + it.id }) { note ->
                    NoteCard(
                        note = note, grid = false, selected = false, selecting = false,
                        onClick = { onOpenNote(note.id, false) }, onLongClick = {},
                    )
                }
            }
            item { SectionEyebrow("Recentes", Modifier.padding(top = 24.dp)) }
            if (state.recent.isEmpty() && state.pinned.isEmpty() && !state.loading) {
                item {
                    EmptyState(
                        title = "Seu caderno está vazio",
                        body = "Toque no botão + para escrever sua primeira nota.",
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            } else {
                items(state.recent, key = { "recent_" + it.id }) { note ->
                    NoteCard(
                        note = note, grid = false, selected = false, selecting = false,
                        onClick = { onOpenNote(note.id, false) }, onLongClick = {},
                    )
                }
            }
        }
    }
}

@Composable
private fun rememberCoroutineScopeSafe() = androidx.compose.runtime.rememberCoroutineScope()

@Composable
private fun SearchBarEntry(onClick: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = modifier.fillMaxWidth().clickable(onClick = onClick),
    ) {
        Row(Modifier.padding(horizontal = 18.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.Search, contentDescription = null, tint = FolioTheme.colors.muted)
            Spacer(Modifier.width(10.dp))
            Text("Pesquisar notas e prompts…", color = FolioTheme.colors.muted, style = MaterialTheme.typography.bodyLarge)
        }
    }
}

@Composable
private fun StarredChip(label: String, text: String, onClick: () -> Unit) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = FolioTheme.colors.copyableBg,
        modifier = Modifier.width(190.dp).clickable(onClick = onClick),
    ) {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Star, contentDescription = null, tint = app.folio.ui.theme.Palette.Terracotta, modifier = Modifier.width(14.dp))
                Spacer(Modifier.width(6.dp))
                Text(label, style = MaterialTheme.typography.labelMedium, color = FolioTheme.colors.success, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Spacer(Modifier.height(4.dp))
            Text(text.replace('\n', ' '), style = MaterialTheme.typography.bodyMedium, maxLines = 3, overflow = TextOverflow.Ellipsis)
        }
    }
}
