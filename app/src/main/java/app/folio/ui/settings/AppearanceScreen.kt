package app.folio.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.selectable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.folio.AppContainer
import app.folio.data.LayoutMode
import app.folio.data.ThemeMode
import app.folio.data.TextSize
import app.folio.ui.FolioViewModelFactory
import app.folio.ui.components.SectionEyebrow

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppearanceScreen(container: AppContainer, onBack: () -> Unit) {
    val vm = androidx.lifecycle.viewmodel.compose.viewModel<SettingsViewModel>(factory = FolioViewModelFactory(container))
    val settings by vm.settings.collectAsState()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Aparência") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Outlined.ArrowBack, contentDescription = "Voltar") } },
            )
        },
    ) { padding ->
        LazyColumn(Modifier.padding(padding).fillMaxSize(), contentPadding = PaddingValues(vertical = 8.dp)) {
            item { SectionEyebrow("Tema") }
            item { RadioRow("Automático (seguir o sistema)", settings.theme == ThemeMode.SYSTEM) { vm.setTheme(ThemeMode.SYSTEM) } }
            item { RadioRow("Claro", settings.theme == ThemeMode.LIGHT) { vm.setTheme(ThemeMode.LIGHT) } }
            item { RadioRow("Escuro", settings.theme == ThemeMode.DARK) { vm.setTheme(ThemeMode.DARK) } }

            item { SectionEyebrow("Tamanho do texto", androidx.compose.ui.Modifier.padding(top = 20.dp)) }
            item { RadioRow("Pequeno", settings.textSize == TextSize.SMALL) { vm.setTextSize(TextSize.SMALL) } }
            item { RadioRow("Médio (padrão)", settings.textSize == TextSize.MEDIUM) { vm.setTextSize(TextSize.MEDIUM) } }
            item { RadioRow("Grande", settings.textSize == TextSize.LARGE) { vm.setTextSize(TextSize.LARGE) } }
            item { RadioRow("Extra grande", settings.textSize == TextSize.XLARGE) { vm.setTextSize(TextSize.XLARGE) } }

            item { SectionEyebrow("Visualização padrão das notas", androidx.compose.ui.Modifier.padding(top = 20.dp)) }
            item { RadioRow("Lista", settings.layout == LayoutMode.LIST) { vm.setLayout(LayoutMode.LIST) } }
            item { RadioRow("Grade", settings.layout == LayoutMode.GRID) { vm.setLayout(LayoutMode.GRID) } }
        }
    }
}

@Composable
private fun RadioRow(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().selectable(selected = selected, onClick = onClick).padding(horizontal = 20.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = onClick)
        Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(start = 8.dp))
    }
}
