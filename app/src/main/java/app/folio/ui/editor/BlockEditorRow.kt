package app.folio.ui.editor

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DragIndicator
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.BasicAlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import app.folio.model.BlockType
import app.folio.ui.components.CopyIndicator
import app.folio.ui.theme.FolioTheme
import sh.calvin.reorderable.ReorderableCollectionItemScope

/**
 * Campo de texto "sem decoração" usado dentro dos blocos: cursor e seleção do Material,
 * mas sem contorno nem fundo próprios (o bloco desenha os seus).
 */
@Composable
fun BlockTextField(
    value: TextFieldValue,
    onValueChange: (TextFieldValue) -> Unit,
    textStyle: androidx.compose.ui.text.TextStyle,
    modifier: Modifier = Modifier,
    placeholder: String? = null,
    focusRequester: FocusRequester? = null,
    singleLine: Boolean = false,
    imeAction: ImeAction = ImeAction.Default,
    onImeAction: (() -> Unit)? = null,
    onBackspaceAtStart: (() -> Unit)? = null,
    color: Color = MaterialTheme.colorScheme.onSurface,
) {
    val showPlaceholder = EditorLogic.contentOf(value).isEmpty() && placeholder != null
    Box(modifier) {
        if (showPlaceholder) {
            Text(placeholder.orEmpty(), style = textStyle, color = FolioTheme.colors.muted)
        }
        androidx.compose.foundation.text.BasicTextField(
            value = value,
            onValueChange = onValueChange,
            textStyle = textStyle.copy(color = color),
            cursorBrush = androidx.compose.ui.graphics.SolidColor(MaterialTheme.colorScheme.primary),
            singleLine = singleLine,
            keyboardOptions = KeyboardOptions(imeAction = imeAction),
            keyboardActions = androidx.compose.foundation.text.KeyboardActions(
                onDone = { onImeAction?.invoke() },
                onNext = { onImeAction?.invoke() },
                onSend = { onImeAction?.invoke() },
            ),
            modifier = Modifier
                .fillMaxWidth()
                .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
                .onKeyEvent { e ->
                    if (e.type == KeyEventType.KeyDown && e.key == Key.Backspace &&
                        value.selection.collapsed && value.selection.start <= 1 && onBackspaceAtStart != null
                    ) {
                        onBackspaceAtStart(); true
                    } else false
                },
        )
    }
}

private val handleSlop = 8.dp

/** Linha de bloco: alça de arrastar + conteúdo renderizado conforme o tipo. */
@Composable
fun ReorderableCollectionItemScope.BlockRow(
    item: EditorItem,
    isFirst: Boolean,
    requestFocus: (FocusTarget) -> Unit,
    pendingFocus: FocusTarget?,
    focusConsumed: () -> Unit,
    vm: NoteEditorViewModel,
    justCopied: Boolean,
    onCopy: () -> Unit,
    onOpenMenu: () -> Unit,
    reordering: Boolean,
    modifier: Modifier = Modifier,
) {
    val focusRequester = remember(item.id) { FocusRequester() }
    androidx.compose.runtime.LaunchedEffect(pendingFocus) {
        if (pendingFocus?.blockId == item.id && pendingFocus.field == FocusField.TEXT) {
            runCatching { focusRequester.requestFocus() }
            focusConsumed()
        }
    }

    Row(modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.Top) {
        Box(
            Modifier
                .padding(top = 10.dp, end = 4.dp)
                .size(28.dp)
                .longPressDraggableHandle(
                    onDragStarted = {},
                    onDragStopped = { vm.commitReorder() },
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Icons.Filled.DragIndicator,
                contentDescription = "Arrastar para reordenar",
                tint = FolioTheme.colors.muted.copy(alpha = if (reordering) 0.9f else 0.35f),
                modifier = Modifier.size(18.dp),
            )
        }
        Box(Modifier.weight(1f)) {
            BlockContent(
                item = item,
                vm = vm,
                focusRequester = focusRequester,
                onCopy = onCopy,
                justCopied = justCopied,
                onOpenMenu = onOpenMenu,
            )
        }
    }
}

@Composable
private fun BlockContent(
    item: EditorItem,
    vm: NoteEditorViewModel,
    focusRequester: FocusRequester,
    onCopy: () -> Unit,
    justCopied: Boolean,
    onOpenMenu: () -> Unit,
) {
    val type = item.type
    val colors = FolioTheme.colors
    val typeScale = app.folio.ui.theme.FolioTheme.type

    fun onValueChange(v: TextFieldValue) = vm.onValueChange(indexOfSelf(vm, item.id), v)
    fun onBackspace() = vm.onValueChange(indexOfSelf(vm, item.id), backspaceSignal(item.value))
    fun onEnter() {
        val before = EditorLogic.contentOf(item.value).take(EditorLogic.cursorOf(item.value))
        val after = EditorLogic.contentOf(item.value).drop(EditorLogic.cursorOf(item.value))
        vm.onEnter(indexOfSelf(vm, item.id), before, after)
    }

    when (type) {
        BlockType.PARAGRAPH -> BlockTextField(
            value = item.value, onValueChange = ::onValueChange, textStyle = typeScale.body,
            placeholder = "Escreva…", imeAction = ImeAction.Default, onBackspaceAtStart = ::onBackspace,
        )
        BlockType.HEADING -> BlockTextField(
            value = item.value, onValueChange = ::onValueChange, textStyle = typeScale.heading,
            placeholder = "Título", onBackspaceAtStart = ::onBackspace,
        )
        BlockType.SUBHEADING -> BlockTextField(
            value = item.value, onValueChange = ::onValueChange, textStyle = typeScale.subheading,
            placeholder = "Subtítulo", onBackspaceAtStart = ::onBackspace,
        )
        BlockType.QUOTE -> Row(Modifier.fillMaxWidth()) {
            Box(Modifier.width(3.dp).padding(top = 2.dp).fillMaxWidthQuoteBar(colors.quoteBar))
            Spacer(Modifier.width(12.dp))
            BlockTextField(
                value = item.value, onValueChange = ::onValueChange, textStyle = typeScale.quote,
                placeholder = "Citação", onBackspaceAtStart = ::onBackspace,
                modifier = Modifier.weight(1f),
            )
        }
        BlockType.DIVIDER -> Box(
            Modifier.fillMaxWidth().padding(vertical = 14.dp).height(1.dp).background(colors.hairline)
                .clickable { vm.delete(item.id) },
        )
        BlockType.BULLET, BlockType.NUMBERED, BlockType.TODO -> ListItemRow(item, vm, ::onValueChange, ::onBackspace)
        BlockType.LINK -> LinkBlockRow(item, vm)
        BlockType.COPYABLE -> CopyableBlockRow(item, vm, justCopied, onCopy, onOpenMenu, ::onValueChange, ::onBackspace)
        BlockType.CODE -> CodeBlockRow(item, vm, justCopied, onCopy, onOpenMenu, ::onValueChange, ::onBackspace)
        BlockType.UNKNOWN -> UnknownBlockRow(item)
    }
}

private fun Modifier.fillMaxWidthQuoteBar(color: Color) = this.height(26.dp).background(color.copy(alpha = 0.6f))

/** Sinaliza um Backspace "antes do início" ao EditorLogic (ver SENTINEL). */
private fun backspaceSignal(value: TextFieldValue): TextFieldValue =
    TextFieldValue(value.text.drop(1), TextRange(0))

/** O índice muda a cada recomposição; buscamos pelo id, que é estável. */
private fun indexOfSelf(vm: NoteEditorViewModel, id: String): Int =
    vm.state.value.items.indexOfFirst { it.id == id }

@Composable
private fun ListItemRow(
    item: EditorItem,
    vm: NoteEditorViewModel,
    onValueChange: (TextFieldValue) -> Unit,
    onBackspace: () -> Unit,
) {
    val indent = item.block.indent
    Row(Modifier.fillMaxWidth().padding(start = (indent * 20).dp), verticalAlignment = Alignment.Top) {
        Box(Modifier.padding(top = 4.dp, end = 10.dp).width(20.dp), contentAlignment = Alignment.Center) {
            when (item.type) {
                BlockType.TODO -> Icon(
                    if (item.block.checked) Icons.Outlined.Check else Icons.Outlined.RadioButtonUnchecked,
                    contentDescription = if (item.block.checked) "Concluído" else "Pendente",
                    tint = if (item.block.checked) FolioTheme.colors.success else FolioTheme.colors.muted,
                    modifier = Modifier.size(19.dp).clickable { vm.toggleTodo(item.id) },
                )
                BlockType.NUMBERED -> Text(
                    "${vm.numberFor(item.id)}.",
                    style = app.folio.ui.theme.FolioTheme.type.body,
                    color = FolioTheme.colors.muted,
                )
                else -> Box(Modifier.size(5.dp).clip(CircleShape).background(FolioTheme.colors.muted))
            }
        }
        BlockTextField(
            value = item.value, onValueChange = onValueChange,
            textStyle = app.folio.ui.theme.FolioTheme.type.body.let {
                if (item.type == BlockType.TODO && item.block.checked) it.copy(textDecoration = TextDecoration.LineThrough) else it
            },
            color = if (item.type == BlockType.TODO && item.block.checked) FolioTheme.colors.muted else MaterialTheme.colorScheme.onSurface,
            placeholder = "Item da lista", onBackspaceAtStart = onBackspace,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun LabelField(
    label: String,
    onLabelChange: (String) -> Unit,
    tint: Color,
    modifier: Modifier = Modifier,
) {
    Box(modifier) {
        if (label.isEmpty()) {
            Text("Identificação (opcional)", style = MaterialTheme.typography.labelMedium, color = tint.copy(alpha = 0.6f))
        }
        androidx.compose.foundation.text.BasicTextField(
            value = label,
            onValueChange = { if (it.length <= 60 && !it.contains('\n')) onLabelChange(it) },
            textStyle = MaterialTheme.typography.labelMedium.copy(color = tint, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold),
            singleLine = true,
            cursorBrush = androidx.compose.ui.graphics.SolidColor(tint),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun CopyableBlockRow(
    item: EditorItem,
    vm: NoteEditorViewModel,
    justCopied: Boolean,
    onCopy: () -> Unit,
    onOpenMenu: () -> Unit,
    onValueChange: (TextFieldValue) -> Unit,
    onBackspace: () -> Unit,
) {
    val colors = FolioTheme.colors
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = colors.copyableBg,
        border = androidx.compose.foundation.BorderStroke(1.dp, colors.copyableBorder),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                LabelField(item.block.label, { vm.setLabel(item.id, it) }, colors.success, Modifier.weight(1f))
                if (item.block.sensitive) {
                    Icon(Icons.Outlined.VisibilityOff, contentDescription = "Sensível", tint = colors.muted, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(6.dp))
                }
                Icon(
                    if (item.block.starred) Icons.Filled.Star else Icons.Outlined.Star,
                    contentDescription = if (item.block.starred) "Remover da estrela" else "Marcar com estrela",
                    tint = if (item.block.starred) app.folio.ui.theme.Palette.Terracotta else colors.muted,
                    modifier = Modifier.size(20.dp).clickable { vm.toggleStar(item.id) },
                )
                Spacer(Modifier.width(10.dp))
                IconButton(onClick = onOpenMenu, modifier = Modifier.size(28.dp)) {
                    Icon(Icons.Outlined.MoreHoriz, contentDescription = "Mais opções", tint = colors.muted, modifier = Modifier.size(18.dp))
                }
            }
            Spacer(Modifier.height(4.dp))
            BlockTextField(
                value = item.value, onValueChange = onValueChange, textStyle = app.folio.ui.theme.FolioTheme.type.body,
                placeholder = "Texto para copiar…", onBackspaceAtStart = onBackspace,
            )
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                IconButton(onClick = onCopy) { CopyIndicator(justCopied) }
            }
        }
    }
}

@Composable
private fun CodeBlockRow(
    item: EditorItem,
    vm: NoteEditorViewModel,
    justCopied: Boolean,
    onCopy: () -> Unit,
    onOpenMenu: () -> Unit,
    onValueChange: (TextFieldValue) -> Unit,
    onBackspace: () -> Unit,
) {
    val colors = FolioTheme.colors
    Surface(shape = MaterialTheme.shapes.medium, color = colors.codeBg, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                LabelField(item.block.label, { vm.setLabel(item.id, it) }, colors.codeText, Modifier.weight(1f))
                LanguageField(item.block.language, { vm.setLanguage(item.id, it) }, colors.codeText.copy(alpha = 0.6f))
                Spacer(Modifier.width(8.dp))
                Icon(
                    if (item.block.starred) Icons.Filled.Star else Icons.Outlined.Star,
                    contentDescription = if (item.block.starred) "Remover da estrela" else "Marcar com estrela",
                    tint = if (item.block.starred) app.folio.ui.theme.Palette.Terracotta else colors.codeText.copy(alpha = 0.6f),
                    modifier = Modifier.size(20.dp).clickable { vm.toggleStar(item.id) },
                )
                Spacer(Modifier.width(10.dp))
                IconButton(onClick = onOpenMenu, modifier = Modifier.size(28.dp)) {
                    Icon(Icons.Outlined.MoreHoriz, contentDescription = "Mais opções", tint = colors.codeText.copy(alpha = 0.7f), modifier = Modifier.size(18.dp))
                }
            }
            Spacer(Modifier.height(6.dp))
            Box(Modifier.horizontalScroll(rememberScrollState())) {
                BlockTextField(
                    value = item.value, onValueChange = onValueChange, textStyle = app.folio.ui.theme.FolioTheme.type.code,
                    color = colors.codeText, placeholder = "código…", onBackspaceAtStart = onBackspace,
                    modifier = Modifier.widthIn(min = 160.dp),
                )
            }
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                IconButton(onClick = onCopy) { CopyIndicator(justCopied, tint = colors.codeText) }
            }
        }
    }
}

@Composable
private fun LanguageField(language: String, onChange: (String) -> Unit, tint: Color) {
    Box(Modifier.widthIn(max = 90.dp)) {
        if (language.isEmpty()) Text("linguagem", style = MaterialTheme.typography.labelSmall, color = tint)
        androidx.compose.foundation.text.BasicTextField(
            value = language,
            onValueChange = { if (it.length <= 20 && !it.contains('\n') && !it.contains(' ')) onChange(it) },
            textStyle = MaterialTheme.typography.labelSmall.copy(color = tint, fontFamily = app.folio.ui.theme.Mono),
            singleLine = true,
            cursorBrush = androidx.compose.ui.graphics.SolidColor(tint),
        )
    }
}

@Composable
private fun LinkBlockRow(item: EditorItem, vm: NoteEditorViewModel) {
    val colors = FolioTheme.colors
    val uriHandler = androidx.compose.ui.platform.LocalUriHandler.current
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.OpenInNew, contentDescription = null, tint = colors.muted, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(8.dp))
                var urlField by remember(item.id) { mutableStateOf(TextFieldValue(item.block.url, TextRange(item.block.url.length))) }
                androidx.compose.foundation.text.BasicTextField(
                    value = urlField,
                    onValueChange = { urlField = it; vm.setUrl(item.id, it.text) },
                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = MaterialTheme.colorScheme.primary),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                    cursorBrush = androidx.compose.ui.graphics.SolidColor(MaterialTheme.colorScheme.primary),
                    modifier = Modifier.weight(1f),
                    decorationBox = { inner ->
                        if (urlField.text.isEmpty()) Text("https://…", color = colors.muted, style = MaterialTheme.typography.bodyMedium)
                        inner()
                    },
                )
                if (item.block.url.isNotBlank()) {
                    IconButton(onClick = { runCatching { uriHandler.openUri(item.block.url) } }, modifier = Modifier.size(28.dp)) {
                        Icon(Icons.Outlined.OpenInNew, contentDescription = "Abrir link", tint = colors.muted, modifier = Modifier.size(16.dp))
                    }
                }
            }
            var textField by remember(item.id) { mutableStateOf(TextFieldValue(item.block.text, TextRange(item.block.text.length))) }
            androidx.compose.foundation.text.BasicTextField(
                value = textField,
                onValueChange = { textField = it; vm.setLinkText(item.id, it.text) },
                textStyle = MaterialTheme.typography.bodyMedium,
                singleLine = true,
                cursorBrush = androidx.compose.ui.graphics.SolidColor(MaterialTheme.colorScheme.primary),
                decorationBox = { inner ->
                    if (textField.text.isEmpty()) Text("Texto a exibir (opcional)", color = colors.muted, style = MaterialTheme.typography.bodyMedium)
                    inner()
                },
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
            )
        }
    }
}

@Composable
private fun UnknownBlockRow(item: EditorItem) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.MoreHoriz, contentDescription = null, tint = FolioTheme.colors.muted)
            Spacer(Modifier.width(10.dp))
            Column {
                Text("Bloco de um tipo mais recente", style = MaterialTheme.typography.labelMedium, color = FolioTheme.colors.muted)
                Text(
                    "Este bloco foi preservado, mas precisa de uma versão mais nova do Folio para ser exibido.",
                    style = MaterialTheme.typography.bodySmall, color = FolioTheme.colors.muted,
                )
            }
        }
    }
}
