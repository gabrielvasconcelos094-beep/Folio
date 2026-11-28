package app.folio.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Block
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.dp
import app.folio.ui.theme.FolioTheme
import app.folio.ui.theme.FolderIcons
import app.folio.ui.theme.Swatches

@Composable
fun ConfirmDialog(
    title: String,
    body: String,
    confirmLabel: String = "Confirmar",
    destructive: Boolean = false,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(body) },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(confirmLabel, color = if (destructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
}

@Composable
fun ColorSwatchRow(
    selected: String?,
    onSelect: (String?) -> Unit,
    modifier: Modifier = Modifier,
    allowNone: Boolean = true,
) {
    FlowRow(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        if (allowNone) {
            SwatchDot(null, selected == null, onSelect)
        }
        Swatches.all.forEach { s -> SwatchDot(s.key, selected == s.key, onSelect) }
    }
}

@Composable
private fun SwatchDot(key: String?, selected: Boolean, onSelect: (String?) -> Unit) {
    val color = if (key == null) Color.Transparent else Swatches.color(key)
    androidx.compose.foundation.layout.Box(
        Modifier
            .size(36.dp)
            .clip(CircleShape)
            .background(color)
            .border(
                width = if (selected) 2.5.dp else 1.dp,
                color = if (selected) MaterialTheme.colorScheme.primary else FolioTheme.colors.hairline,
                shape = CircleShape,
            )
            .clickable { onSelect(key) },
        contentAlignment = Alignment.Center,
    ) {
        if (key == null) {
            Icon(Icons.Outlined.Block, contentDescription = "Sem cor", tint = FolioTheme.colors.muted, modifier = Modifier.size(16.dp))
        }
    }
}

@Composable
fun IconPickerRow(selected: String, onSelect: (String) -> Unit, tint: Color, modifier: Modifier = Modifier) {
    FlowRow(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FolderIcons.all.forEach { (key, icon) ->
            val isSel = key == selected
            androidx.compose.foundation.layout.Box(
                Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(if (isSel) tint.copy(alpha = 0.18f) else Color.Transparent)
                    .clickable { onSelect(key) },
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = key, tint = if (isSel) tint else FolioTheme.colors.muted)
            }
        }
    }
}

@Composable
fun FolderEditorDialog(
    initialName: String,
    initialColor: String,
    initialIcon: String,
    title: String,
    onConfirm: (name: String, color: String, icon: String) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(initialName) }
    var color by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(initialColor) }
    var icon by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(initialIcon) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nome da pasta") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(16.dp))
                Text("Cor", style = MaterialTheme.typography.labelLarge, color = FolioTheme.colors.muted)
                Spacer(Modifier.height(8.dp))
                ColorSwatchRow(selected = color, onSelect = { color = it ?: Swatches.all.first().key }, allowNone = false)
                Spacer(Modifier.height(16.dp))
                Text("Ícone", style = MaterialTheme.typography.labelLarge, color = FolioTheme.colors.muted)
                Spacer(Modifier.height(8.dp))
                IconPickerRow(selected = icon, onSelect = { icon = it }, tint = Swatches.color(color))
            }
        },
        confirmButton = {
            TextButton(onClick = { if (name.isNotBlank()) onConfirm(name.trim(), color, icon) }, enabled = name.isNotBlank()) {
                Text("Salvar")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
}
