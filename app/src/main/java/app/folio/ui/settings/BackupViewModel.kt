package app.folio.ui.settings

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.folio.AppContainer
import app.folio.backup.BackupManager
import app.folio.backup.BackupManifest
import app.folio.backup.ParseResult
import app.folio.backup.RestoreMode
import app.folio.backup.RestorePreview
import app.folio.backup.RestoreReport
import app.folio.backup.SafetyPoint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

sealed interface ImportStep {
    data object Idle : ImportStep
    data class Previewing(val valid: ParseResult.Valid, val preview: RestorePreview, val uri: Uri) : ImportStep
    data class Invalid(val reason: String) : ImportStep
    data class Done(val report: RestoreReport) : ImportStep
}

data class BackupUiState(
    val busy: Boolean = false,
    val lastBackupAt: Long = 0,
    val lastExportedFileName: String? = null,
    val lastExportedUri: Uri? = null,
    val error: String? = null,
    val importStep: ImportStep = ImportStep.Idle,
    val safetyPoints: List<SafetyPoint> = emptyList(),
)

class BackupViewModel(private val container: AppContainer) : ViewModel() {
    private val _state = MutableStateFlow(BackupUiState(safetyPoints = container.backup.listSafetyPoints()))
    val state: StateFlow<BackupUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch { container.settings.settings.collect { s -> _state.update { it.copy(lastBackupAt = s.lastBackupAt) } } }
    }

    /** Gera o backup; a Activity então grava os bytes no Uri escolhido pelo SAF. */
    suspend fun exportBytes(): Pair<ByteArray, BackupManifest>? = withContext(Dispatchers.Default) {
        runCatching { container.backup.createBackupBytes() }
            .onFailure { e -> _state.update { it.copy(error = "Não foi possível criar o backup: ${e.message ?: e::class.simpleName}") } }
            .getOrNull()
    }

    fun onExported(context: Context, uri: Uri) = viewModelScope.launch {
        container.settings.setLastBackupAt(container.clock.now())
        _state.update { it.copy(lastExportedUri = uri, lastExportedFileName = displayName(context, uri)) }
    }

    private fun displayName(context: Context, uri: Uri): String? = runCatching {
        context.contentResolver.query(uri, null, null, null, null)?.use { c ->
            val idx = c.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
            if (c.moveToFirst() && idx >= 0) c.getString(idx) else null
        }
    }.getOrNull()

    fun onImportPicked(context: Context, uri: Uri) = viewModelScope.launch {
        _state.update { it.copy(busy = true) }
        val bytes = withContext(Dispatchers.IO) {
            runCatching { context.contentResolver.openInputStream(uri)?.use { it.readBytes() } }.getOrNull()
        }
        if (bytes == null) {
            _state.update { it.copy(busy = false, importStep = ImportStep.Invalid("Não foi possível ler o arquivo escolhido.")) }
            return@launch
        }
        val parsed = withContext(Dispatchers.Default) { container.backup.parse(bytes) }
        when (parsed) {
            is ParseResult.Invalid -> _state.update { it.copy(busy = false, importStep = ImportStep.Invalid(parsed.reason)) }
            is ParseResult.Valid -> {
                val preview = withContext(Dispatchers.Default) { container.backup.preview(parsed) }
                _state.update { it.copy(busy = false, importStep = ImportStep.Previewing(parsed, preview, uri)) }
            }
        }
    }

    fun restore(mode: RestoreMode) = viewModelScope.launch {
        val step = _state.value.importStep as? ImportStep.Previewing ?: return@launch
        _state.update { it.copy(busy = true) }
        val report = withContext(Dispatchers.Default) { container.backup.restore(step.valid, mode) }
        _state.update { it.copy(busy = false, importStep = ImportStep.Done(report), safetyPoints = container.backup.listSafetyPoints()) }
    }

    fun cancelImport() = _state.update { it.copy(importStep = ImportStep.Idle) }
    fun dismissDone() = _state.update { it.copy(importStep = ImportStep.Idle) }
    fun clearError() = _state.update { it.copy(error = null) }

    fun refreshSafetyPoints() = _state.update { it.copy(safetyPoints = container.backup.listSafetyPoints()) }

    fun restoreFromSafetyPoint(point: SafetyPoint) = viewModelScope.launch {
        _state.update { it.copy(busy = true) }
        val bytes = withContext(Dispatchers.IO) { point.file.readBytes() }
        val parsed = withContext(Dispatchers.Default) { container.backup.parse(bytes) }
        if (parsed is ParseResult.Valid) {
            val report = withContext(Dispatchers.Default) { container.backup.restore(parsed, RestoreMode.REPLACE, restoreSettings = false) }
            _state.update { it.copy(busy = false, importStep = ImportStep.Done(report), safetyPoints = container.backup.listSafetyPoints()) }
        } else {
            _state.update { it.copy(busy = false, error = "O ponto de segurança está corrompido.") }
        }
    }

    fun deleteSafetyPoint(point: SafetyPoint) {
        container.backup.deleteSafetyPoint(point)
        refreshSafetyPoints()
    }

    fun safetyFile(): File = File(container.backup.suggestedFileName())
}
