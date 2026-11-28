package app.folio.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.folio.model.Note
import app.folio.model.displayTitle
import app.folio.ui.theme.FolioTheme
import app.folio.ui.theme.Swatches

/** Cartão de nota para a lista/grade. Toque abre; toque longo seleciona. */
@Composable
fun NoteCard(
    note: Note,
    grid: Boolean,
    selected: Boolean,
    selecting: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    expiryLabel: String? = null,
    modifier: Modifier = Modifier,
) {
    val colors = FolioTheme.colors
    val stripe = Swatches.colorOrNull(note.colorKey)
    val title = displayTitle(note.title, note.preview).ifBlank { "Nota sem título" }
    val isUntitled = displayTitle(note.title, note.preview).isBlank()

    Row(
        modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .background(if (selected) MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f) else Color.Transparent)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(horizontal = 20.dp, vertical = if (grid) 14.dp else 13.dp),
    ) {
        if (stripe != null) {
            Box(Modifier.width(3.dp).height(if (grid) 70.dp else 44.dp).clip(RoundedCornerShape(2.dp)).background(stripe))
            Spacer(Modifier.width(12.dp))
        } else if (selecting) {
            Spacer(Modifier.width(0.dp))
        }
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (note.pinned) {
                    Icon(Icons.Filled.PushPin, contentDescription = "Fixada", tint = colors.muted, modifier = Modifier.size(13.dp))
                    Spacer(Modifier.width(5.dp))
                }
                Text(
                    title,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium),
                    color = if (isUntitled) colors.muted else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
            }
            if (note.preview.isNotBlank()) {
                Spacer(Modifier.height(3.dp))
                Text(
                    note.preview.replace('\n', ' '),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.muted,
                    maxLines = if (grid) 3 else 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (expiryLabel != null) {
                Spacer(Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.Schedule, contentDescription = null, tint = colors.warning, modifier = Modifier.size(13.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(expiryLabel, style = MaterialTheme.typography.labelMedium, color = colors.warning)
                }
            }
        }
        if (selecting) {
            Spacer(Modifier.width(8.dp))
            Icon(
                if (selected) Icons.Outlined.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                contentDescription = if (selected) "Selecionada" else "Não selecionada",
                tint = if (selected) MaterialTheme.colorScheme.primary else colors.muted,
            )
        }
    }
}
