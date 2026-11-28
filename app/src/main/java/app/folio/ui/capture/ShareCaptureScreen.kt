package app.folio.ui.capture

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.folio.AppContainer
import app.folio.ui.FolioViewModelFactory
import app.folio.ui.theme.FolioTheme

/** Diálogo exibido quando o Folio recebe um texto compartilhado por outro aplicativo. */
@Composable
fun ShareCaptureDialog(
    text: String,
    container: AppContainer,
    onSaved: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val vm = androidx.lifecycle.viewmodel.compose.viewModel<ShareCaptureViewModel>(factory = FolioViewModelFactory(container))
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Salvar no Folio") },
        text = {
            Column {
                Text("Transformar este texto em uma nota?", style = MaterialTheme.typography.bodyMedium)
                Text(
                    text.take(240),
                    style = MaterialTheme.typography.bodySmall, color = FolioTheme.colors.muted,
                    maxLines = 5, modifier = Modifier.padding(top = 10.dp),
                )
            }
        },
        confirmButton = {
            Button(onClick = { vm.saveAsNote(text, asTemporary = false, onDone = onSaved) }) { Text("Nota permanente") }
        },
        dismissButton = {
            TextButton(onClick = { vm.saveAsNote(text, asTemporary = true, onDone = onSaved) }) { Text("Nota temporária") }
        },
    )
}
