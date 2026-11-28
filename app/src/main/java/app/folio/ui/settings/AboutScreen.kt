package app.folio.ui.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.folio.BuildConfig
import app.folio.ui.components.BotanicalSprig
import app.folio.ui.components.SectionEyebrow
import app.folio.ui.theme.FolioTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AboutScreen(onBack: () -> Unit) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Sobre o Folio") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Outlined.ArrowBack, contentDescription = "Voltar") } },
            )
        },
    ) { padding ->
        LazyColumn(Modifier.padding(padding).fillMaxSize(), contentPadding = PaddingValues(vertical = 8.dp)) {
            item {
                Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally) {
                    BotanicalSprig()
                    androidx.compose.foundation.layout.Spacer(Modifier.height(12.dp))
                    Text("Folio", style = FolioTheme.type.noteTitle)
                    Text("versão ${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.bodyMedium, color = FolioTheme.colors.muted)
                }
            }
            item {
                SectionEyebrow("Sobre")
                Text(
                    "Um caderno pessoal para guardar, organizar e reutilizar prompts, textos, código e ideias. " +
                        "Funciona inteiramente offline: seus dados ficam só no seu aparelho.",
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
                )
            }
            item {
                SectionEyebrow("Privacidade", androidx.compose.ui.Modifier.padding(top = 16.dp))
                Text(
                    "O Folio não usa internet, não tem contas e não envia dados para nenhum servidor. " +
                        "O único jeito de levar seus dados para fora do aparelho é o backup manual, que você mesmo controla.",
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
                )
            }
            item {
                SectionEyebrow("Tipografia", androidx.compose.ui.Modifier.padding(top = 16.dp))
                Text(
                    "Newsreader, Inter e JetBrains Mono, sob a licença SIL Open Font License 1.1.",
                    style = MaterialTheme.typography.bodySmall, color = FolioTheme.colors.muted,
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
                )
            }
        }
    }
}
