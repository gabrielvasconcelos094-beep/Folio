package app.folio.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import app.folio.ui.theme.FolioTheme

/**
 * Indicador discreto de "copiado": alterna entre o ícone de copiar e um check,
 * sem depender de Toast (no Android 13+ o próprio sistema já confirma a cópia).
 */
@Composable
fun CopyIndicator(copied: Boolean, modifier: Modifier = Modifier, tint: Color = FolioTheme.colors.success) {
    AnimatedVisibility(
        visible = copied,
        enter = fadeIn(tween(120)) + scaleIn(tween(120), initialScale = 0.7f),
        exit = fadeOut(tween(180)) + scaleOut(tween(180), targetScale = 0.7f),
    ) {
        Icon(Icons.Outlined.Check, contentDescription = "Copiado", tint = tint, modifier = modifier.size(18.dp))
    }
    AnimatedVisibility(
        visible = !copied,
        enter = fadeIn(tween(180)),
        exit = fadeOut(tween(80)),
    ) {
        Icon(Icons.Outlined.ContentCopy, contentDescription = "Copiar", modifier = modifier.size(18.dp))
    }
}

@Composable
fun SectionEyebrow(text: String, modifier: Modifier = Modifier, color: Color = FolioTheme.colors.muted) {
    Text(
        text.uppercase(),
        style = FolioTheme.type.eyebrow,
        color = color,
        modifier = modifier.padding(horizontal = 20.dp, vertical = 4.dp),
    )
}

@Composable
fun EmptyState(
    title: String,
    body: String,
    modifier: Modifier = Modifier,
    action: (@Composable () -> Unit)? = null,
) {
    androidx.compose.foundation.layout.Column(
        modifier = modifier.padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        BotanicalSprig()
        androidx.compose.foundation.layout.Spacer(Modifier.size(16.dp))
        Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
        androidx.compose.foundation.layout.Spacer(Modifier.size(6.dp))
        Text(
            body,
            style = MaterialTheme.typography.bodyMedium,
            color = FolioTheme.colors.muted,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )
        if (action != null) {
            androidx.compose.foundation.layout.Spacer(Modifier.size(16.dp))
            action()
        }
    }
}

@Composable
fun Hairline(modifier: Modifier = Modifier) {
    androidx.compose.foundation.layout.Box(
        modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(FolioTheme.colors.hairline),
    )
}
