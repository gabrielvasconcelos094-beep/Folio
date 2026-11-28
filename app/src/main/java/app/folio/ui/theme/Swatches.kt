package app.folio.ui.theme

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.Bookmark
import androidx.compose.material.icons.outlined.Brush
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.Eco
import androidx.compose.material.icons.outlined.Favorite
import androidx.compose.material.icons.outlined.Flight
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.LocalFlorist
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material.icons.outlined.Spa
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material.icons.outlined.WorkOutline
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector

/** Paleta fixa de cores de pastas e notas (tons terrosos), com variante clara e escura. */
data class Swatch(val key: String, val label: String, val light: Color, val dark: Color)

object Swatches {
    val all = listOf(
        Swatch("sage", "Sálvia", Color(0xFF8A9A7E), Color(0xFFA4B398)),
        Swatch("terracotta", "Terracota", Color(0xFFB8664A), Color(0xFFD98A6E)),
        Swatch("sand", "Areia", Color(0xFFBFA77F), Color(0xFFCDBB98)),
        Swatch("moss", "Musgo", Color(0xFF6F7F4F), Color(0xFF9DAE7A)),
        Swatch("clay", "Argila", Color(0xFFA0705A), Color(0xFFC9967F)),
        Swatch("ochre", "Ocre", Color(0xFFB8902F), Color(0xFFD7B05A)),
        Swatch("slate", "Ardósia", Color(0xFF6E7F8A), Color(0xFF9AABB5)),
        Swatch("plum", "Ameixa", Color(0xFF8A6A7E), Color(0xFFB696AA)),
        Swatch("rose", "Rosa-seco", Color(0xFFC28A84), Color(0xFFD9A6A0)),
        Swatch("stone", "Pedra", Color(0xFF8C857A), Color(0xFFADA698)),
    )
    private val byKey = all.associateBy { it.key }

    fun get(key: String?): Swatch? = key?.let(byKey::get)

    @Composable
    fun color(key: String?): Color {
        val s = get(key) ?: all.first()
        return if (FolioTheme.colors.dark) s.dark else s.light
    }

    @Composable
    fun colorOrNull(key: String?): Color? {
        val s = get(key) ?: return null
        return if (FolioTheme.colors.dark) s.dark else s.light
    }
}

/** Ícones delicados (traço) disponíveis para pastas. */
object FolderIcons {
    val all: List<Pair<String, ImageVector>> = listOf(
        "folder" to Icons.Outlined.Folder,
        "leaf" to Icons.Outlined.Eco,
        "flower" to Icons.Outlined.LocalFlorist,
        "spa" to Icons.Outlined.Spa,
        "idea" to Icons.Outlined.Lightbulb,
        "ai" to Icons.Outlined.Psychology,
        "chat" to Icons.Outlined.ChatBubbleOutline,
        "code" to Icons.Outlined.Code,
        "terminal" to Icons.Outlined.Terminal,
        "book" to Icons.Outlined.AutoStories,
        "bookmark" to Icons.Outlined.Bookmark,
        "work" to Icons.Outlined.WorkOutline,
        "school" to Icons.Outlined.School,
        "science" to Icons.Outlined.Science,
        "home" to Icons.Outlined.Home,
        "heart" to Icons.Outlined.Favorite,
        "art" to Icons.Outlined.Brush,
        "music" to Icons.Outlined.MusicNote,
        "food" to Icons.Outlined.Restaurant,
        "travel" to Icons.Outlined.Flight,
        "shopping" to Icons.Outlined.ShoppingBag,
    )
    private val byKey = all.toMap()
    fun get(key: String?): ImageVector = key?.let(byKey::get) ?: Icons.Outlined.Folder
}
