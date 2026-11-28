package app.folio.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.folio.R
import app.folio.data.ThemeMode

// ---------------------------------------------------------------- Paleta base

object Palette {
    val Paper = Color(0xFFF5F0E6)
    val Surface = Color(0xFFFBF8F2)
    val Ink = Color(0xFF2A2824)
    val Sage = Color(0xFF8A9A7E)
    val SageText = Color(0xFF5F7055)
    val SageMist = Color(0xFFE4EADF)
    val Terracotta = Color(0xFFB8664A)
    val TerracottaDeep = Color(0xFF9E5238)
    val TerracottaMist = Color(0xFFF3DDD3)
    val Sand = Color(0xFFD9C9AE)
    val Charcoal = Color(0xFF1D1B18)
    val CharcoalRaised = Color(0xFF26231F)
    val CharcoalHigh = Color(0xFF302C27)
    val Cream = Color(0xFFEFE8DA)
}

/** Cores extras que o Material 3 não modela. */
@Immutable
data class FolioColors(
    val muted: Color,
    val hairline: Color,
    val copyableBg: Color,
    val copyableBorder: Color,
    val codeBg: Color,
    val codeText: Color,
    val quoteBar: Color,
    val botanical: Color,
    val success: Color,
    val warning: Color,
    val dark: Boolean,
)

private val LightExtra = FolioColors(
    muted = Color(0xFF6B655B),
    hairline = Color(0xFFE2D9C8),
    copyableBg = Color(0xFFF0EBDF),
    copyableBorder = Color(0xFFDCD1BC),
    codeBg = Color(0xFF2E2B26),
    codeText = Color(0xFFEDE6D8),
    quoteBar = Palette.Sage,
    botanical = Palette.Sage,
    success = Color(0xFF4F6B45),
    warning = Color(0xFF9E5238),
    dark = false,
)

private val DarkExtra = FolioColors(
    muted = Color(0xFFB5AC9C),
    hairline = Color(0xFF3A352E),
    copyableBg = Color(0xFF2B2722),
    copyableBorder = Color(0xFF3F3931),
    codeBg = Color(0xFF141311),
    codeText = Color(0xFFE6DFD0),
    quoteBar = Color(0xFF8A9A7E),
    botanical = Color(0xFF7D8C72),
    success = Color(0xFFB4C3A8),
    warning = Color(0xFFE39A7E),
    dark = true,
)

private val LightScheme: ColorScheme = lightColorScheme(
    primary = Palette.TerracottaDeep,
    onPrimary = Color.White,
    primaryContainer = Palette.TerracottaMist,
    onPrimaryContainer = Color(0xFF3D1A0E),
    secondary = Palette.SageText,
    onSecondary = Color.White,
    secondaryContainer = Palette.SageMist,
    onSecondaryContainer = Color(0xFF1F2A1A),
    tertiary = Color(0xFF7A6340),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFEDE2CC),
    onTertiaryContainer = Color(0xFF2B2010),
    background = Palette.Paper,
    onBackground = Palette.Ink,
    surface = Palette.Paper,
    onSurface = Palette.Ink,
    surfaceVariant = Color(0xFFEDE6D8),
    onSurfaceVariant = Color(0xFF5A544A),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Palette.Surface,
    surfaceContainer = Color(0xFFF2ECE0),
    surfaceContainerHigh = Color(0xFFEDE6D8),
    surfaceContainerHighest = Color(0xFFE7DFCF),
    outline = Color(0xFF9C9384),
    outlineVariant = Color(0xFFE2D9C8),
    error = Color(0xFFA33A2A),
    onError = Color.White,
    inverseSurface = Palette.Ink,
    inverseOnSurface = Palette.Cream,
    inversePrimary = Color(0xFFE39A7E),
    scrim = Color(0x99000000),
)

private val DarkScheme: ColorScheme = darkColorScheme(
    primary = Color(0xFFE39A7E),
    onPrimary = Palette.Charcoal,
    primaryContainer = Color(0xFF5A2E1F),
    onPrimaryContainer = Color(0xFFF7DCD0),
    secondary = Color(0xFFB4C3A8),
    onSecondary = Palette.Charcoal,
    secondaryContainer = Color(0xFF3A4434),
    onSecondaryContainer = Color(0xFFDDE7D4),
    tertiary = Color(0xFFD9C29A),
    onTertiary = Palette.Charcoal,
    tertiaryContainer = Color(0xFF4A3D27),
    onTertiaryContainer = Color(0xFFF0E2C6),
    background = Palette.Charcoal,
    onBackground = Palette.Cream,
    surface = Palette.Charcoal,
    onSurface = Palette.Cream,
    surfaceVariant = Color(0xFF34302A),
    onSurfaceVariant = Color(0xFFC9BFAE),
    surfaceContainerLowest = Color(0xFF161512),
    surfaceContainerLow = Palette.CharcoalRaised,
    surfaceContainer = Color(0xFF2A2621),
    surfaceContainerHigh = Palette.CharcoalHigh,
    surfaceContainerHighest = Color(0xFF3A352F),
    outline = Color(0xFF8E8576),
    outlineVariant = Color(0xFF3A352E),
    error = Color(0xFFFFB4A6),
    onError = Color(0xFF5C1A10),
    inverseSurface = Palette.Cream,
    inverseOnSurface = Palette.Ink,
    inversePrimary = Palette.TerracottaDeep,
    scrim = Color(0xCC000000),
)

// ---------------------------------------------------------------- Tipografia

val Serif = FontFamily(
    Font(R.font.newsreader_regular, FontWeight.Normal),
    Font(R.font.newsreader_italic, FontWeight.Normal, FontStyle.Italic),
    Font(R.font.newsreader_medium, FontWeight.Medium),
    Font(R.font.newsreader_semibold, FontWeight.SemiBold),
)

val Sans = FontFamily(
    Font(R.font.inter_regular, FontWeight.Normal),
    Font(R.font.inter_medium, FontWeight.Medium),
    Font(R.font.inter_semibold, FontWeight.SemiBold),
)

val Mono = FontFamily(
    Font(R.font.jetbrains_mono_regular, FontWeight.Normal),
    Font(R.font.jetbrains_mono_medium, FontWeight.Medium),
)

private fun typography(scale: Float): Typography {
    fun s(size: Int, line: Int) = (size * scale).sp to (line * scale).sp
    fun style(family: FontFamily, weight: FontWeight, size: Int, line: Int, spacing: Float = 0f): TextStyle {
        val (fs, lh) = s(size, line)
        return TextStyle(fontFamily = family, fontWeight = weight, fontSize = fs, lineHeight = lh, letterSpacing = spacing.sp)
    }
    return Typography(
        displayLarge = style(Serif, FontWeight.Normal, 44, 52, -0.5f),
        displayMedium = style(Serif, FontWeight.Normal, 36, 44, -0.25f),
        displaySmall = style(Serif, FontWeight.Normal, 30, 38),
        headlineLarge = style(Serif, FontWeight.Medium, 30, 38, -0.2f),
        headlineMedium = style(Serif, FontWeight.Medium, 26, 34, -0.1f),
        headlineSmall = style(Serif, FontWeight.Medium, 22, 30),
        titleLarge = style(Serif, FontWeight.Medium, 21, 28),
        titleMedium = style(Sans, FontWeight.Medium, 16, 24, 0.1f),
        titleSmall = style(Sans, FontWeight.Medium, 14, 20, 0.1f),
        bodyLarge = style(Sans, FontWeight.Normal, 16, 25),
        bodyMedium = style(Sans, FontWeight.Normal, 14, 21),
        bodySmall = style(Sans, FontWeight.Normal, 12, 17, 0.1f),
        labelLarge = style(Sans, FontWeight.Medium, 14, 20, 0.1f),
        labelMedium = style(Sans, FontWeight.Medium, 12, 16, 0.3f),
        labelSmall = style(Sans, FontWeight.Medium, 11, 16, 0.4f),
    )
}

/** Estilos editoriais próprios (fora da escala do Material). */
@Immutable
data class FolioType(
    val noteTitle: TextStyle,
    val heading: TextStyle,
    val subheading: TextStyle,
    val body: TextStyle,
    val code: TextStyle,
    val quote: TextStyle,
    val eyebrow: TextStyle,
)

private fun folioType(scale: Float) = FolioType(
    noteTitle = TextStyle(fontFamily = Serif, fontWeight = FontWeight.Medium, fontSize = (30 * scale).sp, lineHeight = (37 * scale).sp, letterSpacing = (-0.3).sp),
    heading = TextStyle(fontFamily = Serif, fontWeight = FontWeight.Medium, fontSize = (23 * scale).sp, lineHeight = (30 * scale).sp),
    subheading = TextStyle(fontFamily = Serif, fontWeight = FontWeight.Medium, fontStyle = FontStyle.Italic, fontSize = (19 * scale).sp, lineHeight = (26 * scale).sp),
    body = TextStyle(fontFamily = Sans, fontWeight = FontWeight.Normal, fontSize = (16 * scale).sp, lineHeight = (25 * scale).sp),
    code = TextStyle(fontFamily = Mono, fontWeight = FontWeight.Normal, fontSize = (13.5f * scale).sp, lineHeight = (20 * scale).sp),
    quote = TextStyle(fontFamily = Serif, fontStyle = FontStyle.Italic, fontSize = (18 * scale).sp, lineHeight = (27 * scale).sp),
    eyebrow = TextStyle(fontFamily = Sans, fontWeight = FontWeight.Medium, fontSize = (11 * scale).sp, lineHeight = (16 * scale).sp, letterSpacing = 1.2.sp),
)

val LocalFolioColors = staticCompositionLocalOf { LightExtra }
val LocalFolioType = staticCompositionLocalOf { folioType(1f) }

object FolioTheme {
    val colors: FolioColors @Composable get() = LocalFolioColors.current
    val type: FolioType @Composable get() = LocalFolioType.current
}

private val FolioShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun FolioTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    textScale: Float = 1f,
    content: @Composable () -> Unit,
) {
    val dark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    CompositionLocalProvider(
        LocalFolioColors provides if (dark) DarkExtra else LightExtra,
        LocalFolioType provides folioType(textScale),
    ) {
        MaterialTheme(
            colorScheme = if (dark) DarkScheme else LightScheme,
            typography = typography(textScale),
            shapes = FolioShapes,
            content = content,
        )
    }
}
