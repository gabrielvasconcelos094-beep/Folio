package app.folio.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import app.folio.model.CopyFormat
import app.folio.model.SortMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable

enum class ThemeMode { SYSTEM, LIGHT, DARK }
enum class TextSize(val scale: Float) { SMALL(0.9f), MEDIUM(1f), LARGE(1.12f), XLARGE(1.25f) }
enum class LayoutMode { LIST, GRID }

@Serializable
data class Settings(
    val theme: ThemeMode = ThemeMode.SYSTEM,
    val textSize: TextSize = TextSize.MEDIUM,
    val layout: LayoutMode = LayoutMode.LIST,
    val sort: SortMode = SortMode.MODIFIED,
    val tempDefaultDays: Int = 30,
    /** 0 = nunca esvaziar automaticamente. */
    val trashRetentionDays: Int = 30,
    val copyFormat: CopyFormat = CopyFormat.MARKDOWN,
    val copyHistoryEnabled: Boolean = false,
    val lastMaintenanceAt: Long = 0,
    val lastBackupAt: Long = 0,
)

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "folio_settings")

class SettingsRepository(private val store: DataStore<Preferences>) {
    constructor(context: Context) : this(context.applicationContext.dataStore)

    private object K {
        val theme = stringPreferencesKey("theme")
        val textSize = stringPreferencesKey("text_size")
        val layout = stringPreferencesKey("layout")
        val sort = stringPreferencesKey("sort")
        val tempDays = intPreferencesKey("temp_default_days")
        val trashDays = intPreferencesKey("trash_retention_days")
        val copyFormat = stringPreferencesKey("copy_format")
        val copyHistory = booleanPreferencesKey("copy_history_enabled")
        val lastMaintenance = longPreferencesKey("last_maintenance_at")
        val lastBackup = longPreferencesKey("last_backup_at")
    }

    private inline fun <reified E : Enum<E>> Preferences.enum(key: Preferences.Key<String>, default: E): E =
        this[key]?.let { v -> enumValues<E>().firstOrNull { it.name == v } } ?: default

    val settings: Flow<Settings> = store.data.map { p ->
        val d = Settings()
        Settings(
            theme = p.enum(K.theme, d.theme),
            textSize = p.enum(K.textSize, d.textSize),
            layout = p.enum(K.layout, d.layout),
            sort = p.enum(K.sort, d.sort),
            tempDefaultDays = p[K.tempDays] ?: d.tempDefaultDays,
            trashRetentionDays = p[K.trashDays] ?: d.trashRetentionDays,
            copyFormat = p.enum(K.copyFormat, d.copyFormat),
            copyHistoryEnabled = p[K.copyHistory] ?: d.copyHistoryEnabled,
            lastMaintenanceAt = p[K.lastMaintenance] ?: 0,
            lastBackupAt = p[K.lastBackup] ?: 0,
        )
    }

    suspend fun current(): Settings = settings.first()

    suspend fun setTheme(v: ThemeMode) = store.edit { it[K.theme] = v.name }
    suspend fun setTextSize(v: TextSize) = store.edit { it[K.textSize] = v.name }
    suspend fun setLayout(v: LayoutMode) = store.edit { it[K.layout] = v.name }
    suspend fun setSort(v: SortMode) = store.edit { it[K.sort] = v.name }
    suspend fun setTempDefaultDays(v: Int) = store.edit { it[K.tempDays] = v }
    suspend fun setTrashRetentionDays(v: Int) = store.edit { it[K.trashDays] = v }
    suspend fun setCopyFormat(v: CopyFormat) = store.edit { it[K.copyFormat] = v.name }
    suspend fun setCopyHistoryEnabled(v: Boolean) = store.edit { it[K.copyHistory] = v }
    suspend fun setLastMaintenanceAt(v: Long) = store.edit { it[K.lastMaintenance] = v }
    suspend fun setLastBackupAt(v: Long) = store.edit { it[K.lastBackup] = v }

    /** Restaura as preferências do usuário vindas de um backup (não toca nos carimbos internos). */
    suspend fun applyFromBackup(s: Settings) = store.edit {
        it[K.theme] = s.theme.name
        it[K.textSize] = s.textSize.name
        it[K.layout] = s.layout.name
        it[K.sort] = s.sort.name
        it[K.tempDays] = s.tempDefaultDays
        it[K.trashDays] = s.trashRetentionDays
        it[K.copyFormat] = s.copyFormat.name
        it[K.copyHistory] = s.copyHistoryEnabled
    }
}
