package app.folio.ui.settings

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowBack
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.FileUpload
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import app.folio.AppContainer
import app.folio.backup.RestoreMode
import app.folio.backup.SafetyPoint
import app.folio.ui.FolioViewModelFactory
import app.folio.ui.components.ConfirmDialog
import app.folio.ui.components.SectionEyebrow
import app.folio.ui.theme.FolioTheme
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BackupScreen(container: AppContainer, onBack: () -> Unit) {
    val vm = androidx.lifecycle.viewmodel.compose.viewModel<BackupViewModel>(factory = FolioViewModelFactory(container))
    val state by vm.state.collectAsState()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var confirmDeleteSafety by remember { mutableStateOf<SafetyPoint?>(null) }

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val result = vm.exportBytes()
            if (result != null) {
                runCatching {
                    context.contentResolver.openOutputStream(uri)?.use { it.write(result.first) }
                }
                vm.onExported(context, uri)
            }
        }
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) vm.onImportPicked(context, uri)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Backup e restauração") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Outlined.ArrowBack, contentDescription = "Voltar") } },
            )
        },
    ) { padding ->
        LazyColumn(Modifier.padding(padding).fillMaxSize(), contentPadding = PaddingValues(vertical = 8.dp, horizontal = 20.dp)) {
            item {
                Text(
                    "Seus dados ficam só neste aparelho. Faça backup de vez em quando para não os perder.",
                    style = MaterialTheme.typography.bodyMedium, color = FolioTheme.colors.muted,
                    modifier = Modifier.padding(vertical = 12.dp),
                )
            }
            item {
                if (state.lastBackupAt > 0) {
                    InfoBanner(
                        icon = Icons.Outlined.CheckCircle, tint = FolioTheme.colors.success,
                        text = "Último backup: " + formatDateTime(state.lastBackupAt),
                    )
                } else {
                    InfoBanner(icon = Icons.Outlined.ErrorOutline, tint = FolioTheme.colors.warning, text = "Você ainda não fez nenhum backup.")
                }
            }
            item {
                Spacer(Modifier.height(16.dp))
                Button(
                    onClick = { exportLauncher.launch(vm.safetyFile().name) },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Outlined.FileDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Criar backup (.folio)")
                }
                Text(
                    "Gera um arquivo .folio com todas as suas notas, pastas e configurações. Escolha onde salvar — inclusive no Google Drive, se preferir.",
                    style = MaterialTheme.typography.bodySmall, color = FolioTheme.colors.muted,
                    modifier = Modifier.padding(top = 6.dp, bottom = 16.dp),
                )
            }
            item {
                OutlinedButton(
                    onClick = { importLauncher.launch(arrayOf("application/octet-stream", "application/zip", "*/*")) },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Outlined.FileUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Importar backup (.folio)")
                }
                Text(
                    "Escolha um arquivo .folio para ver uma prévia antes de restaurar.",
                    style = MaterialTheme.typography.bodySmall, color = FolioTheme.colors.muted,
                    modifier = Modifier.padding(top = 6.dp, bottom = 16.dp),
                )
            }
            if (state.safetyPoints.isNotEmpty()) {
                item {
                    SectionEyebrow("Pontos de segurança locais", Modifier.padding(start = 0.dp, top = 8.dp))
                    Text(
                        "Criados automaticamente antes de cada restauração, para desfazer caso algo dê errado.",
                        style = MaterialTheme.typography.bodySmall, color = FolioTheme.colors.muted,
                        modifier = Modifier.padding(bottom = 8.dp),
                    )
                }
                items(state.safetyPoints, key = { it.file.name }) { point ->
                    SafetyPointRow(
                        point = point,
                        onRestore = { vm.restoreFromSafetyPoint(point) },
                        onDelete = { confirmDeleteSafety = point },
                    )
                }
            }
        }
    }

    confirmDeleteSafety?.let { point ->
        ConfirmDialog(
            title = "Remover ponto de segurança?",
            body = "Este ponto de segurança local será excluído.",
            confirmLabel = "Remover", destructive = true,
            onConfirm = { vm.deleteSafetyPoint(point); confirmDeleteSafety = null },
            onDismiss = { confirmDeleteSafety = null },
        )
    }

    when (val step = state.importStep) {
        is ImportStep.Invalid -> androidx.compose.material3.AlertDialog(
            onDismissRequest = vm::cancelImport,
            title = { Text("Não foi possível importar") },
            text = { Text(step.reason) },
            confirmButton = { TextButton(onClick = vm::cancelImport) { Text("Entendi") } },
        )
        is ImportStep.Previewing -> RestorePreviewDialog(
            preview = step.preview,
            busy = state.busy,
            onReplace = { vm.restore(RestoreMode.REPLACE) },
            onMerge = { vm.restore(RestoreMode.MERGE) },
            onCancel = vm::cancelImport,
        )
        is ImportStep.Done -> androidx.compose.material3.AlertDialog(
            onDismissRequest = vm::dismissDone,
            title = { Text("Restauração concluída") },
            text = {
                Column {
                    Text("${step.report.notesWritten} nota(s) e ${step.report.foldersWritten} pasta(s) foram restauradas.")
                    if (step.report.safetyPoint != null) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "Um ponto de segurança com os dados anteriores foi salvo, caso precise desfazer.",
                            style = MaterialTheme.typography.bodySmall, color = FolioTheme.colors.muted,
                        )
                    }
                }
            },
            confirmButton = { TextButton(onClick = vm::dismissDone) { Text("Pronto") } },
        )
        ImportStep.Idle -> {}
    }
}

@Composable
private fun InfoBanner(icon: androidx.compose.ui.graphics.vector.ImageVector, tint: androidx.compose.ui.graphics.Color, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(8.dp))
        Text(text, style = MaterialTheme.typography.bodySmall, color = tint)
    }
}

@Composable
private fun SafetyPointRow(point: SafetyPoint, onRestore: () -> Unit, onDelete: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Outlined.Shield, contentDescription = null, tint = FolioTheme.colors.muted, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(formatDateTime(point.createdAt), style = MaterialTheme.typography.bodyMedium)
            Text(
                "${point.counts.notes} nota(s) · ${point.counts.folders} pasta(s)",
                style = MaterialTheme.typography.labelSmall, color = FolioTheme.colors.muted,
            )
        }
        TextButton(onClick = onRestore) { Text("Restaurar") }
        IconButton(onClick = onDelete) { Icon(Icons.Outlined.DeleteOutline, contentDescription = "Remover", tint = FolioTheme.colors.muted) }
    }
}

@Composable
private fun RestorePreviewDialog(
    preview: app.folio.backup.RestorePreview,
    busy: Boolean,
    onReplace: () -> Unit,
    onMerge: () -> Unit,
    onCancel: () -> Unit,
) {
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onCancel,
        title = { Text("Restaurar backup") },
        text = {
            Column {
                Text("Backup de " + formatDateTime(preview.manifest.createdAt) + (preview.manifest.device.takeIf { it.isNotBlank() }?.let { " · $it" } ?: ""))
                Spacer(Modifier.height(10.dp))
                Text("Contém ${preview.manifest.counts.notes} nota(s) e ${preview.manifest.counts.folders} pasta(s).", style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(10.dp))
                Text("Comparado com o que está no aparelho agora (${preview.localNotes} nota(s)):", style = MaterialTheme.typography.labelMedium, color = FolioTheme.colors.muted)
                Text("• ${preview.notesNew} nota(s) nova(s)", style = MaterialTheme.typography.bodySmall)
                Text("• ${preview.notesUpdated} nota(s) mais recente(s) no backup", style = MaterialTheme.typography.bodySmall)
                Text("• ${preview.notesKeptLocal} nota(s) mais recente(s) no aparelho", style = MaterialTheme.typography.bodySmall)
                if (preview.warnings.isNotEmpty()) {
                    Spacer(Modifier.height(10.dp))
                    preview.warnings.forEach { Text("⚠ $it", style = MaterialTheme.typography.bodySmall, color = FolioTheme.colors.warning) }
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    "Um ponto de segurança com os dados atuais será criado automaticamente antes de qualquer alteração.",
                    style = MaterialTheme.typography.bodySmall, color = FolioTheme.colors.muted,
                )
            }
        },
        confirmButton = {
            Row {
                TextButton(onClick = onMerge, enabled = !busy) { Text("Mesclar") }
                Spacer(Modifier.width(4.dp))
                TextButton(onClick = onReplace, enabled = !busy) { Text("Substituir tudo", color = MaterialTheme.colorScheme.error) }
            }
        },
        dismissButton = { TextButton(onClick = onCancel, enabled = !busy) { Text("Cancelar") } },
    )
}

private fun formatDateTime(millis: Long): String = SimpleDateFormat("d MMM yyyy, HH:mm", Locale("pt", "BR")).format(Date(millis))
