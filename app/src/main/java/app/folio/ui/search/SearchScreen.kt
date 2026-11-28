package app.folio.ui.search

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.folio.AppContainer
import app.folio.data.NoteHit
import app.folio.model.BlockHit
import app.folio.model.BlockType
import app.folio.model.NoteKind
import app.folio.model.displayTitle
import app.folio.ui.FolioViewModelFactory
import app.folio.ui.components.CopyIndicator
import app.folio.ui.components.SectionEyebrow
import app.folio.ui.theme.FolioTheme

@Composable
fun SearchScreen(container: AppContainer, onBack: () -> Unit, onOpenNote: (String, Boolean) -> Unit) {
    val vm = androidx.lifecycle.viewmodel.compose.viewModel<SearchViewModel>(factory = FolioViewModelFactory(container))
    val state by vm.state.collectAsState()
    val focusRequester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    var justCopiedId by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) { focusRequester.requestFocus() }

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.Outlined.ArrowBack, contentDescription = "Voltar") }
            Surface(
                shape = MaterialTheme.shapes.extraLarge,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.weight(1f),
            ) {
                Row(Modifier.padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.Search, contentDescription = null, tint = FolioTheme.colors.muted)
                    Spacer(Modifier.width(10.dp))
                    androidx.compose.foundation.text.BasicTextField(
                        value = state.query,
                        onValueChange = vm::setQuery,
                        textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        cursorBrush = androidx.compose.ui.graphics.SolidColor(MaterialTheme.colorScheme.primary),
                        modifier = Modifier.weight(1f).focusRequester(focusRequester),
                        decorationBox = { inner ->
                            if (state.query.isEmpty()) Text("Pesquisar notas e prompts…", color = FolioTheme.colors.muted, style = MaterialTheme.typography.bodyLarge)
                            inner()
                        },
                    )
                    if (state.query.isNotEmpty()) {
                        Icon(
                            Icons.Outlined.Close, contentDescription = "Limpar",
                            tint = FolioTheme.colors.muted,
                            modifier = Modifier.clickable { vm.setQuery("") },
                        )
                    }
                }
            }
        }

        val results = state.results
        when {
            state.query.isBlank() -> Box(Modifier.fillMaxSize().padding(top = 60.dp), contentAlignment = Alignment.TopCenter) {
                Text("Procure por título, texto, código ou prompts", color = FolioTheme.colors.muted, style = MaterialTheme.typography.bodyMedium)
            }
            results != null && results.isEmpty && !state.searching -> Box(Modifier.fillMaxSize().padding(top = 60.dp), contentAlignment = Alignment.TopCenter) {
                Text("Nenhum resultado para \"${state.query}\"", color = FolioTheme.colors.muted, style = MaterialTheme.typography.bodyMedium)
            }
            results != null -> LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
                if (results.blocks.isNotEmpty()) {
                    item { SectionEyebrow("Blocos copiáveis") }
                    items(results.blocks, key = { "b_" + it.block.id }) { hit ->
                        BlockHitRow(
                            hit = hit,
                            justCopied = justCopiedId == hit.block.id,
                            onCopy = { vm.copyBlock(hit.block.id); justCopiedId = hit.block.id },
                            onOpenNote = { onOpenNote(hit.noteId, false) },
                        )
                    }
                }
                if (results.notes.isNotEmpty()) {
                    item { SectionEyebrow("Notas") }
                    items(results.notes, key = { "n_" + it.note.id }) { hit ->
                        NoteHitRow(hit = hit, onClick = { onOpenNote(hit.note.id, false) })
                    }
                }
            }
        }
    }
}

@Composable
private fun BlockHitRow(hit: BlockHit, justCopied: Boolean, onCopy: () -> Unit, onOpenNote: () -> Unit) {
    val colors = FolioTheme.colors
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = if (hit.block.type == BlockType.CODE) colors.codeBg else colors.copyableBg,
        border = if (hit.block.type == BlockType.CODE) null else BorderStroke(1.dp, colors.copyableBorder),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 5.dp).clickable(onClick = onCopy),
    ) {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    hit.block.label.ifBlank { hit.noteTitle.ifBlank { "Sem título" } },
                    style = MaterialTheme.typography.labelMedium,
                    color = if (hit.block.type == BlockType.CODE) colors.codeText else colors.success,
                    modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                if (hit.block.starred) Icon(Icons.Filled.Star, contentDescription = null, tint = app.folio.ui.theme.Palette.Terracotta, modifier = Modifier.width(14.dp))
            }
            Text(
                hit.block.text.replace('\n', ' '),
                style = if (hit.block.type == BlockType.CODE) FolioTheme.type.code else FolioTheme.type.body,
                color = if (hit.block.type == BlockType.CODE) colors.codeText else MaterialTheme.colorScheme.onSurface,
                maxLines = 3, overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(6.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "em ${hit.noteTitle.ifBlank { "nota sem título" }}",
                    style = MaterialTheme.typography.labelSmall,
                    color = (if (hit.block.type == BlockType.CODE) colors.codeText else colors.muted).let { if (hit.block.type == BlockType.CODE) it.copy(alpha = 0.6f) else it },
                    modifier = Modifier.clickable(onClick = onOpenNote),
                )
                IconButton(onClick = onCopy) { CopyIndicator(justCopied, tint = if (hit.block.type == BlockType.CODE) colors.codeText else colors.success) }
            }
        }
    }
}

@Composable
private fun NoteHitRow(hit: NoteHit, onClick: () -> Unit) {
    Column(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 20.dp, vertical = 10.dp)) {
        Text(
            displayTitle(hit.note.title, hit.note.preview).ifBlank { "Sem título" },
            style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
        Text(hit.snippet.replace('\n', ' '), style = MaterialTheme.typography.bodyMedium, color = FolioTheme.colors.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
