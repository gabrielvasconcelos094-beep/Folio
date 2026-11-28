package app.folio.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import app.folio.ui.theme.FolioTheme
import kotlin.math.cos
import kotlin.math.sin

/**
 * Ilustração botânica discreta para telas vazias: um ramo simples com algumas folhas,
 * desenhado por código (sem imagens bitmap), seguindo a cor orgânica do tema.
 */
@Composable
fun BotanicalSprig(modifier: Modifier = Modifier, color: Color = FolioTheme.colors.botanical) {
    Box(modifier.size(96.dp)) {
        Canvas(Modifier.size(96.dp)) {
            val w = size.width
            val h = size.height
            val stroke = Stroke(width = 3.2f, cap = StrokeCap.Round)
            // Caule principal.
            val stemStart = Offset(w * 0.5f, h * 0.95f)
            val stemEnd = Offset(w * 0.56f, h * 0.12f)
            drawLine(color.copy(alpha = 0.85f), stemStart, stemEnd, strokeWidth = stroke.width, cap = StrokeCap.Round)

            fun leaf(t: Float, angleDeg: Float, length: Float, flip: Boolean) {
                val base = Offset(
                    stemStart.x + (stemEnd.x - stemStart.x) * t,
                    stemStart.y + (stemEnd.y - stemStart.y) * t,
                )
                val angle = Math.toRadians(angleDeg.toDouble())
                val dir = (if (flip) -1 else 1)
                val tip = Offset(
                    base.x + dir * length * cos(angle).toFloat(),
                    base.y - length * sin(angle).toFloat(),
                )
                val mid = Offset((base.x + tip.x) / 2, (base.y + tip.y) / 2)
                val perp = Offset(-(tip.y - base.y), tip.x - base.x)
                val norm = kotlin.math.sqrt(perp.x * perp.x + perp.y * perp.y).takeIf { it > 0 } ?: 1f
                val bulge = Offset(perp.x / norm * length * 0.22f, perp.y / norm * length * 0.22f)
                val path = androidx.compose.ui.graphics.Path().apply {
                    moveTo(base.x, base.y)
                    quadraticTo(mid.x + bulge.x, mid.y + bulge.y, tip.x, tip.y)
                    quadraticTo(mid.x - bulge.x, mid.y - bulge.y, base.x, base.y)
                    close()
                }
                drawPath(path, color.copy(alpha = 0.55f))
            }
            leaf(0.30f, 35f, 26f, flip = true)
            leaf(0.45f, 40f, 24f, flip = false)
            leaf(0.62f, 38f, 22f, flip = true)
            leaf(0.78f, 34f, 18f, flip = false)
        }
    }
}
