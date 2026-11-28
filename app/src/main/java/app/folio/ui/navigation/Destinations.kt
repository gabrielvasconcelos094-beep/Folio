package app.folio.ui.navigation

import kotlinx.serialization.Serializable

/** Rotas de navegação tipadas (Navigation Compose). */
sealed interface Dest {
    @Serializable data object Home : Dest
    @Serializable data object Folders : Dest
    @Serializable data class FolderContents(val folderId: String) : Dest
    @Serializable data object Unfiled : Dest
    @Serializable data object Archived : Dest
    @Serializable data object Trash : Dest
    @Serializable data object Temporary : Dest
    @Serializable data class Note(val noteId: String, val startInEdit: Boolean = false) : Dest
    @Serializable data object Search : Dest
    @Serializable data object Settings : Dest
    @Serializable data object SettingsAppearance : Dest
    @Serializable data object SettingsBackup : Dest
    @Serializable data object SettingsTemporary : Dest
    @Serializable data object SettingsCopy : Dest
    @Serializable data object SettingsAbout : Dest
    @Serializable data object CopyHistory : Dest
}

enum class TopLevel { HOME, FOLDERS, TEMPORARY, SETTINGS }
