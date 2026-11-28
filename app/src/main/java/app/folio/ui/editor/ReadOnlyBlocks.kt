package app.folio.ui.editor

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import app.folio.model.Block
import app.folio.model.BlockType
import app.folio.ui.components.CopyIndicator
import app.folio.ui.theme.FolioTheme
import app.folio.ui.theme.Palette

/** Renderização de um bloco em modo leitura: sem campos de edição, botões de copiar visíveis. */
@Composable
fun ReadOnlyBlockRow(block: Block, justCopied: Boolean, onCopy: () -> Unit) {
    val colors = FolioTheme.colors
    val type = FolioTheme.type
    Box(Modifier.padding(start = 24.dp, bottom = 10.dp, top = 2.dp).fillMaxWidth()) {
        when (block.type) {
            BlockType.PARAGRAPH -> if (block.text.isNotBlank()) Text(block.text, style = type.body)
            BlockType.HEADING -> Text(block.text, style = type.heading)
            BlockType.SUBHEADING -> Text(block.text, style = type.subheading)
            BlockType.QUOTE -> Row {
                Box(Modifier.width(3.dp).height(24.dp).background(colors.quoteBar.copy(alpha = 0.6f)))
                Spacer(Modifier.width(12.dp))
                Text(block.text, style = type.quote, color = colors.muted)
            }
            BlockType.DIVIDER -> Box(Modifier.fillMaxWidth().padding(vertical = 10.dp).height(1.dp).background(colors.hairline))
            BlockType.BULLET, BlockType.NUMBERED, BlockType.TODO -> ReadOnlyListItem(block)
            BlockType.LINK -> ReadOnlyLink(block)
            BlockType.COPYABLE -> ReadOnlyCopyable(block, justCopied, onCopy)
            BlockType.CODE -> ReadOnlyCode(block, justCopied, onCopy)
            BlockType.UNKNOWN -> Text("Bloco não suportado nesta versão", style = MaterialTheme.typography.bodySmall, color = colors.muted)
        }
    }
}

@Composable
private fun ReadOnlyListItem(block: Block) {
    Row(Modifier.padding(start = (block.indent * 20).dp), verticalAlignment = Alignment.Top) {
        Box(Modifier.padding(top = 4.dp, end = 10.dp).width(18.dp), contentAlignment = Alignment.Center) {
            when (block.type) {
                BlockType.TODO -> Icon(
                    if (block.checked) Icons.Outlined.Check else Icons.Outlined.RadioButtonUnchecked,
                    contentDescription = null,
                    tint = if (block.checked) FolioTheme.colors.success else FolioTheme.colors.muted,
                    modifier = Modifier.size(17.dp),
                )
                BlockType.NUMBERED -> Text("•", style = FolioTheme.type.body, color = FolioTheme.colors.muted)
                else -> Box(Modifier.size(5.dp).clip(CircleShape).background(FolioTheme.colors.muted))
            }
        }
        Text(
            block.text,
            style = if (block.type == BlockType.TODO && block.checked) FolioTheme.type.body.copy(textDecoration = TextDecoration.LineThrough) else FolioTheme.type.body,
            color = if (block.type == BlockType.TODO && block.checked) FolioTheme.colors.muted else MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun ReadOnlyLink(block: Block) {
    val uriHandler = androidx.compose.ui.platform.LocalUriHandler.current
    Row(
        Modifier.clickable(enabled = block.url.isNotBlank()) { runCatching { uriHandler.openUri(block.url) } },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Outlined.OpenInNew, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(6.dp))
        Text(
            block.text.ifBlank { block.url },
            style = MaterialTheme.typography.bodyLarge.copy(textDecoration = TextDecoration.Underline),
            color = MaterialTheme.colorScheme.primary,
        )
    }
}

@Composable
private fun ReadOnlyCopyable(block: Block, justCopied: Boolean, onCopy: () -> Unit) {
    val colors = FolioTheme.colors
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = colors.copyableBg,
        border = BorderStroke(1.dp, colors.copyableBorder),
        modifier = Modifier.fillMaxWidth().clickable(onClick = onCopy),
    ) {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (block.label.isNotBlank()) {
                    Text(block.label, style = MaterialTheme.typography.labelMedium, color = colors.success, modifier = Modifier.weight(1f))
                } else {
                    Spacer(Modifier.weight(1f))
                }
                if (block.sensitive) {
                    Icon(Icons.Outlined.VisibilityOff, contentDescription = "Sensível", tint = colors.muted, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(6.dp))
                }
                if (block.starred) {
                    Icon(Icons.Filled.Star, contentDescription = "Estrelado", tint = Palette.Terracotta, modifier = Modifier.size(16.dp))
                }
            }
            if (block.label.isNotBlank()) Spacer(Modifier.height(2.dp))
            Text(highlightVariables(block.text), style = FolioTheme.type.body)
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                IconButton(onClick = onCopy) { CopyIndicator(justCopied) }
            }
        }
    }
}

@Composable
private fun ReadOnlyCode(block: Block, justCopied: Boolean, onCopy: () -> Unit) {
    val colors = FolioTheme.colors
    Surface(shape = MaterialTheme.shapes.medium, color = colors.codeBg, modifier = Modifier.fillMaxWidth().clickable(onClick = onCopy)) {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (block.label.isNotBlank()) Text(block.label, style = MaterialTheme.typography.labelMedium, color = colors.codeText, modifier = Modifier.weight(1f))
                else Spacer(Modifier.weight(1f))
                if (block.language.isNotBlank()) Text(block.language, style = MaterialTheme.typography.labelSmall, color = colors.codeText.copy(alpha = 0.6f), fontFamily = app.folio.ui.theme.Mono)
                if (block.starred) {
                    Spacer(Modifier.width(8.dp))
                    Icon(Icons.Filled.Star, contentDescription = "Estrelado", tint = Palette.Terracotta, modifier = Modifier.size(16.dp))
                }
            }
            Spacer(Modifier.height(4.dp))
            Box(Modifier.horizontalScroll(rememberScrollState())) {
                Text(block.text, style = FolioTheme.type.code, color = colors.codeText)
            }
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                IconButton(onClick = onCopy) { CopyIndicator(justCopied, tint = colors.codeText) }
            }
        }
    }
}

private val variableRegex = Regex("\\{\\{\\s*[^{}\\n]{1,40}?\\s*\\}\\}")

@Composable
private fun highlightVariables(text: String) = buildAnnotatedString {
    var last = 0
    for (m in variableRegex.findAll(text)) {
        append(text.substring(last, m.range.first))
        withStyle(SpanStyle(color = Palette.TerracottaDeep, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold)) {
            append(m.value)
        }
        last = m.range.last + 1
    }
    append(text.substring(last))
}
