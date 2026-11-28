package app.folio.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.folio.AppContainer
import app.folio.data.LayoutMode
import app.folio.data.Settings
import app.folio.data.ThemeMode
import app.folio.data.TextSize
import app.folio.model.CopyFormat
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SettingsViewModel(private val container: AppContainer) : ViewModel() {
    val settings: StateFlow<Settings> = container.settings.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), Settings())

    fun setTheme(v: ThemeMode) = viewModelScope.launch { container.settings.setTheme(v) }
    fun setTextSize(v: TextSize) = viewModelScope.launch { container.settings.setTextSize(v) }
    fun setLayout(v: LayoutMode) = viewModelScope.launch { container.settings.setLayout(v) }
    fun setTempDefaultDays(v: Int) = viewModelScope.launch { container.settings.setTempDefaultDays(v) }
    fun setTrashRetentionDays(v: Int) = viewModelScope.launch { container.settings.setTrashRetentionDays(v) }
    fun setCopyFormat(v: CopyFormat) = viewModelScope.launch { container.settings.setCopyFormat(v) }
    fun setCopyHistoryEnabled(v: Boolean) = viewModelScope.launch {
        container.settings.setCopyHistoryEnabled(v)
        if (!v) container.db.copyHistory().clear()
    }

    suspend fun emptyTrashNow() = container.trash.emptyTrash()
    suspend fun runMaintenanceNow() = container.maintenance.run()
}
