package app.folio.ui.editor

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.folio.ui.theme.FolioTheme

/**
 * Antes de copiar um prompt com variáveis como {{tema}}, pede os valores e os preenche.
 * Deixar um campo em branco preserva a variável original (ex.: para preencher manualmente depois).
 */
@Composable
fun VariableFillDialog(prompt: VariablePrompt, onConfirm: (Map<String, String>) -> Unit, onDismiss: () -> Unit) {
    val values = remember(prompt.blockId) { mutableStateMapOf<String, String>() }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Preencher variáveis") },
        text = {
            Column {
                Text(
                    "Este texto tem variáveis. Preencha o que quiser copiar — o que ficar em branco é copiado como está.",
                    style = androidx.compose.material3.MaterialTheme.typography.bodySmall,
                    color = FolioTheme.colors.muted,
                )
                prompt.variables.forEach { variable ->
                    androidx.compose.foundation.layout.Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = values[variable] ?: "",
                        onValueChange = { values[variable] = it },
                        label = { Text(variable) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        },
        confirmButton = { TextButton(onClick = { onConfirm(values.toMap()) }) { Text("Copiar") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
}
