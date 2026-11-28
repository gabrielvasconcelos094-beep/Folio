package app.folio.data

import androidx.room.withTransaction
import app.folio.core.Clock
import app.folio.core.DAY_MS
import app.folio.data.db.FolioDatabase
import app.folio.model.TrashReason

data class MaintenanceReport(
    val expiredMovedToTrash: Int,
    val purged: Int,
    val purgeDeferred: Boolean,
)

/**
 * Tarefas locais periódicas:
 *  1. Temporárias vencidas -> lixeira (nunca exclusão direta).
 *  2. Lixeira mais antiga que a retenção -> exclusão definitiva.
 *
 * Notas permanentes NUNCA são afetadas pela regra de expiração: a consulta filtra
 * kind = 'temporary' no próprio SQL.
 */
class MaintenanceService(
    private val db: FolioDatabase,
    private val trash: TrashRepository,
    private val settings: SettingsRepository,
    private val clock: Clock,
) {
    suspend fun run(): MaintenanceReport {
        val now = clock.now()
        val s = settings.current()

        val expired = db.withTransaction {
            val list = db.notes().getExpiredTemporary(now).filter { it.kind == "temporary" }
            trash.trashNotes(list.map { it.id }, TrashReason.EXPIRED)
            list.size
        }

        var purged = 0
        var deferred = false
        if (s.trashRetentionDays > 0) {
            val before = now - s.trashRetentionDays * DAY_MS
            val count = trash.countPurgeable(before)
            // Proteção contra relógio adiantado: se o relógio saltou muito desde a última
            // execução e a exclusão seria grande, adia uma rodada em vez de apagar de imediato.
            val last = s.lastMaintenanceAt
            val jumped = last > 0 && now - last > LARGE_GAP_MS
            val backwards = last > 0 && now < last - DAY_MS
            if ((jumped && count > LARGE_PURGE) || backwards) {
                deferred = true
            } else if (count > 0) {
                purged = trash.purgeOlderThan(before)
            }
        }
        if (now >= s.lastMaintenanceAt) settings.setLastMaintenanceAt(now)
        return MaintenanceReport(expired, purged, deferred)
    }

    companion object {
        const val LARGE_GAP_MS = 60 * DAY_MS
        const val LARGE_PURGE = 25
    }
}
