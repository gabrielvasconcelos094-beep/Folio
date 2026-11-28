package app.folio.ui.temporary

import app.folio.core.DAY_MS
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Texto amigável para o prazo de uma nota temporária. */
fun expiryLabel(expiresAt: Long?, now: Long = System.currentTimeMillis()): String {
    if (expiresAt == null) return "Sem prazo"
    val diff = expiresAt - now
    val days = Math.floorDiv(diff, DAY_MS)
    return when {
        diff <= 0 -> "Expirada"
        days <= 0 -> "Expira em algumas horas"
        days == 1L -> "Expira em 1 dia"
        days < 30 -> "Expira em $days dias"
        else -> "Expira em " + SimpleDateFormat("d 'de' MMMM", Locale("pt", "BR")).format(Date(expiresAt))
    }
}
