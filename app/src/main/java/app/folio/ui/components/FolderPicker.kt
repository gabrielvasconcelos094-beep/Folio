package app.folio.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.folio.AppContainer
import app.folio.ui.theme.FolderIcons
import app.folio.ui.theme.Swatches

/** Diálogo para escolher uma pasta de destino (mover notas, tornar permanente). */
@Composable
fun FolderPickerDialog(
    container: AppContainer,
    onPick: (String?) -> Unit,
    onDismiss: () -> Unit,
    allowNoFolder: Boolean = true,
) {
    val folders by container.folders.observeFolders().collectAsState(initial = emptyList())
    val byParent = folders.groupBy { it.parentId }
    fun depthOf(id: String?): Int {
        var d = 0
        var cur = id
        val byId = folders.associateBy { it.id }
        while (cur != null) { d++; cur = byId[cur]?.parentId }
        return d
    }
    fun flatten(parentId: String?): List<app.folio.model.Folder> =
        byParent[parentId].orEmpty().sortedBy { it.position }.flatMap { listOf(it) + flatten(it.id) }
    val list = flatten(null)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Mover para") },
        text = {
            LazyColumn(androidx.compose.ui.Modifier.heightIn(max = 360.dp)) {
                if (allowNoFolder) {
                    item {
                        Row(
                            Modifier.fillMaxWidth().clickable { onPick(null) }.padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Outlined.Inbox, contentDescription = null, tint = app.folio.ui.theme.FolioTheme.colors.muted)
                            Spacer(Modifier.width(12.dp))
                            Text("Sem pasta")
                        }
                    }
                }
                items(list, key = { it.id }) { folder ->
                    Row(
                        Modifier.fillMaxWidth().clickable { onPick(folder.id) }
                            .padding(start = (16 + depthOf(folder.id) * 16).dp, top = 10.dp, bottom = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(FolderIcons.get(folder.iconKey), contentDescription = null, tint = Swatches.color(folder.colorKey))
                        Spacer(Modifier.width(12.dp))
                        Text(folder.name)
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
}
