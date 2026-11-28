package app.folio.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.Add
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import app.folio.AppContainer
import app.folio.ui.FolioViewModelFactory
import app.folio.ui.components.SectionEyebrow
import app.folio.ui.theme.FolioTheme
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TemporaryPrefsScreen(container: AppContainer, onBack: () -> Unit) {
    val vm = androidx.lifecycle.viewmodel.compose.viewModel<SettingsViewModel>(factory = FolioViewModelFactory(container))
    val settings by vm.settings.collectAsState()
    val scope = androidx.compose.runtime.rememberCoroutineScope()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Notas temporárias") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Outlined.ArrowBack, contentDescription = "Voltar") } },
            )
        },
    ) { padding ->
        LazyColumn(Modifier.padding(padding).fillMaxSize(), contentPadding = PaddingValues(vertical = 8.dp)) {
            item {
                SectionEyebrow("Prazo padrão para novas temporárias")
                StepperRow(
                    value = settings.tempDefaultDays,
                    label = if (settings.tempDefaultDays == 0) "Sem prazo" else "${settings.tempDefaultDays} dias",
                    onDecrease = { vm.setTempDefaultDays((settings.tempDefaultDays - 15).coerceAtLeast(0)) },
                    onIncrease = { vm.setTempDefaultDays((settings.tempDefaultDays + 15).coerceAtMost(365)) },
                )
                Text(
                    "O prazo começa na data de criação da nota. Editar o conteúdo não reinicia o prazo.",
                    style = MaterialTheme.typography.bodySmall, color = FolioTheme.colors.muted,
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
                )
            }
            item {
                SectionEyebrow("Retenção da lixeira", Modifier.padding(top = 20.dp))
                StepperRow(
                    value = settings.trashRetentionDays,
                    label = if (settings.trashRetentionDays == 0) "Nunca esvaziar automaticamente" else "${settings.trashRetentionDays} dias",
                    onDecrease = { vm.setTrashRetentionDays((settings.trashRetentionDays - 15).coerceAtLeast(0)) },
                    onIncrease = { vm.setTrashRetentionDays((settings.trashRetentionDays + 15).coerceAtMost(365)) },
                )
                Text(
                    "Itens na lixeira são excluídos para sempre depois desse prazo. Notas permanentes só vão para a lixeira se você as excluir manualmente.",
                    style = MaterialTheme.typography.bodySmall, color = FolioTheme.colors.muted,
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
                )
            }
            item {
                TextButton(
                    onClick = { scope.launch { vm.runMaintenanceNow() } },
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                ) { Text("Verificar expiração e lixeira agora") }
            }
        }
    }
}

@Composable
private fun StepperRow(value: Int, label: String, onDecrease: () -> Unit, onIncrease: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, style = MaterialTheme.typography.bodyLarge)
        Row(verticalAlignment = Alignment.CenterVertically) {
            RoundIconButton(Icons.Outlined.Remove, "Diminuir", onDecrease, enabled = value > 0)
            androidx.compose.foundation.layout.Spacer(Modifier.size(16.dp))
            RoundIconButton(Icons.Outlined.Add, "Aumentar", onIncrease, enabled = value < 365)
        }
    }
}

@Composable
private fun RoundIconButton(icon: androidx.compose.ui.graphics.vector.ImageVector, desc: String, onClick: () -> Unit, enabled: Boolean) {
    androidx.compose.foundation.layout.Box(
        Modifier.size(34.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = desc, tint = if (enabled) MaterialTheme.colorScheme.onSurface else FolioTheme.colors.muted, modifier = Modifier.size(18.dp))
    }
}
