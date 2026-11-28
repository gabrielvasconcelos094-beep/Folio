package app.folio.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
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
import androidx.compose.ui.unit.dp
import app.folio.AppContainer
import app.folio.model.CopyFormat
import app.folio.ui.FolioViewModelFactory
import app.folio.ui.components.ConfirmDialog
import app.folio.ui.components.SectionEyebrow
import app.folio.ui.theme.FolioTheme
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CopyPrefsScreen(container: AppContainer, onBack: () -> Unit) {
    val vm = androidx.lifecycle.viewmodel.compose.viewModel<SettingsViewModel>(factory = FolioViewModelFactory(container))
    val settings by vm.settings.collectAsState()
    val history by container.db.copyHistory().observe().collectAsState(initial = emptyList())
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    var confirmClear by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Cópia") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Outlined.ArrowBack, contentDescription = "Voltar") } },
            )
        },
    ) { padding ->
        LazyColumn(Modifier.padding(padding).fillMaxSize(), contentPadding = PaddingValues(vertical = 8.dp)) {
            item { SectionEyebrow("Formato padrão de \"copiar tudo\"") }
            item {
                Row(
                    Modifier.fillMaxWidth().selectable(settings.copyFormat == CopyFormat.MARKDOWN) { vm.setCopyFormat(CopyFormat.MARKDOWN) }.padding(horizontal = 20.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(selected = settings.copyFormat == CopyFormat.MARKDOWN, onClick = { vm.setCopyFormat(CopyFormat.MARKDOWN) })
                    Text("Markdown", modifier = Modifier.padding(start = 8.dp))
                }
            }
            item {
                Row(
                    Modifier.fillMaxWidth().selectable(settings.copyFormat == CopyFormat.PLAIN) { vm.setCopyFormat(CopyFormat.PLAIN) }.padding(horizontal = 20.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(selected = settings.copyFormat == CopyFormat.PLAIN, onClick = { vm.setCopyFormat(CopyFormat.PLAIN) })
                    Text("Texto puro", modifier = Modifier.padding(start = 8.dp))
                }
            }
            item {
                SettingsSwitchRow(
                    "Histórico de cópias",
                    "Guarda localmente o que você copiou pelo Folio (conteúdo sensível nunca é guardado)",
                    settings.copyHistoryEnabled,
                    vm::setCopyHistoryEnabled,
                )
            }
            if (settings.copyHistoryEnabled && history.isNotEmpty()) {
                item {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 24.dp).padding(top = 20.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Histórico recente", style = MaterialTheme.typography.labelLarge, color = FolioTheme.colors.muted, modifier = Modifier.padding(top = 10.dp))
                        TextButton(onClick = { confirmClear = true }) { Text("Limpar") }
                    }
                }
                items(history.take(50), key = { it.id }) { h ->
                    Row(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp)) {
                        Column(Modifier.weight(1f)) {
                            Text(h.text.replace('\n', ' ').take(120), style = MaterialTheme.typography.bodyMedium, maxLines = 2)
                            Text(h.label, style = MaterialTheme.typography.labelSmall, color = FolioTheme.colors.muted)
                        }
                        IconButton(onClick = { scope.launch { container.db.copyHistory().delete(h.id) } }) {
                            Icon(Icons.Outlined.Delete, contentDescription = "Remover", tint = FolioTheme.colors.muted)
                        }
                    }
                }
            }
        }
    }

    if (confirmClear) {
        ConfirmDialog(
            title = "Limpar histórico de cópias?",
            body = "Todo o histórico local de textos copiados será removido.",
            confirmLabel = "Limpar", destructive = true,
            onConfirm = { scope.launch { container.db.copyHistory().clear() }; confirmClear = false },
            onDismiss = { confirmClear = false },
        )
    }
}
