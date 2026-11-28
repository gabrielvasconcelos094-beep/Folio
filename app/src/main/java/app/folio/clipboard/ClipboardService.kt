package app.folio.clipboard

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.os.PersistableBundle
import app.folio.core.Clock
import app.folio.core.Ids
import app.folio.data.SettingsRepository
import app.folio.data.db.CopyHistoryDao
import app.folio.data.db.CopyHistoryEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

class ClipboardService(
    context: Context,
    private val history: CopyHistoryDao,
    private val settings: SettingsRepository,
    private val clock: Clock,
    private val scope: CoroutineScope,
) {
    private val app = context.applicationContext
    private val cm get() = app.getSystemService(ClipboardManager::class.java)

    /**
     * Copia [text]. Conteúdo marcado como sensível é ocultado na prévia do sistema (Android 13+)
     * e nunca entra no histórico de cópias.
     */
    fun copy(text: String, label: String = "Folio", sensitive: Boolean = false, noteId: String? = null) {
        val clip = ClipData.newPlainText(label.ifBlank { "Folio" }, text)
        if (sensitive) {
            clip.description.extras = PersistableBundle().apply {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true)
                } else {
                    putBoolean("android.content.extra.IS_SENSITIVE", true)
                }
            }
        }
        runCatching { cm?.setPrimaryClip(clip) }
        if (!sensitive && text.isNotBlank()) {
            scope.launch {
                if (settings.current().copyHistoryEnabled) {
                    history.deleteText(text)
                    history.insert(CopyHistoryEntity(Ids.newId(), text, label, noteId, clock.now()))
                    history.trim(HISTORY_LIMIT)
                }
            }
        }
    }

    /** Lê a área de transferência. Só funciona com o app em primeiro plano (regra do Android 10+). */
    fun readText(): String? = runCatching {
        val clip = cm?.primaryClip ?: return null
        if (clip.itemCount == 0) return null
        clip.getItemAt(0).coerceToText(app)?.toString()
    }.getOrNull()?.takeIf { it.isNotBlank() }

    /** No Android 13+ o sistema já mostra a confirmação de cópia; antes disso o app mostra a sua. */
    val systemShowsCopyConfirmation: Boolean get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

    companion object {
        const val HISTORY_LIMIT = 100
    }
}
