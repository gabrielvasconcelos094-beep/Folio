package app.folio

import android.app.Application
import android.content.Context
import android.os.Build
import app.folio.backup.AppInfo
import app.folio.backup.BackupManager
import app.folio.clipboard.ClipboardService
import app.folio.core.Clock
import app.folio.data.FolderRepository
import app.folio.data.MaintenanceService
import app.folio.data.NoteRepository
import app.folio.data.SettingsRepository
import app.folio.data.TrashRepository
import app.folio.data.db.FolioDatabase
import app.folio.widget.WidgetUpdater
import app.folio.work.MaintenanceWorker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.io.File

/** Injeção de dependências manual: simples, explícita e suficiente para este app. */
class AppContainer(context: Context, val clock: Clock = Clock.System) {
    private val app = context.applicationContext

    /** Escopo da aplicação: gravações não são canceladas quando uma tela é fechada. */
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val db: FolioDatabase by lazy { FolioDatabase.build(app) }
    val settings: SettingsRepository by lazy { SettingsRepository(app) }
    val notes: NoteRepository by lazy { NoteRepository(db, clock) }
    val folders: FolderRepository by lazy { FolderRepository(db, clock) }
    val trash: TrashRepository by lazy { TrashRepository(db, clock) { settings.current().tempDefaultDays } }
    val maintenance: MaintenanceService by lazy { MaintenanceService(db, trash, settings, clock) }
    val clipboard: ClipboardService by lazy { ClipboardService(app, db.copyHistory(), settings, clock, appScope) }
    val backup: BackupManager by lazy {
        val info = runCatching { app.packageManager.getPackageInfo(app.packageName, 0) }.getOrNull()
        @Suppress("DEPRECATION")
        val code = info?.let { if (Build.VERSION.SDK_INT >= 28) it.longVersionCode.toInt() else it.versionCode } ?: 0
        BackupManager(
            db, settings, clock, File(app.filesDir, "safety"),
            AppInfo(info?.versionName ?: "", code, "${Build.MANUFACTURER} ${Build.MODEL}".trim()),
        )
    }
}

class FolioApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        MaintenanceWorker.schedule(this)
        container.appScope.launch {
            runCatching { container.maintenance.run() }
        }
        WidgetUpdater.start(this, container)
    }
}

val Context.container: AppContainer get() = (applicationContext as FolioApp).container
