package app.folio.ui

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import app.folio.AppContainer
import app.folio.ui.capture.ShareCaptureDialog
import app.folio.ui.components.FolderPickerDialog
import app.folio.ui.editor.NoteEditorScreen
import app.folio.ui.folders.FolderContentsScreen
import app.folio.ui.folders.FoldersScreen
import app.folio.ui.folders.NoteScope
import app.folio.ui.home.HomeScreen
import app.folio.ui.navigation.Dest
import app.folio.ui.search.SearchScreen
import app.folio.ui.settings.AboutScreen
import app.folio.ui.settings.AppearanceScreen
import app.folio.ui.settings.BackupScreen
import app.folio.ui.settings.CopyPrefsScreen
import app.folio.ui.settings.SettingsScreen
import app.folio.ui.settings.SettingsViewModel
import app.folio.ui.settings.TemporaryPrefsScreen
import app.folio.ui.temporary.TemporaryScreen
import app.folio.ui.theme.FolioTheme
import app.folio.ui.trash.TrashScreen
import kotlinx.coroutines.CompletableDeferred

/** Pedido pendente de escolha de pasta (usado por "mover" e "tornar permanente"). */
private class FolderPickRequest(val allowNoFolder: Boolean, val result: CompletableDeferred<String?>)

private class TopLevelTab(
    val selected: Boolean,
    val outlinedIcon: androidx.compose.ui.graphics.vector.ImageVector,
    val filledIcon: androidx.compose.ui.graphics.vector.ImageVector,
    val label: String,
    val onClick: () -> Unit,
)

/** Ação a executar assim que o app abre: atalhos do ícone, compartilhamento, widget. */
sealed interface StartupAction {
    data object NewNote : StartupAction
    data object NewTemporary : StartupAction
    data object Search : StartupAction
    data class CopyBlock(val blockId: String) : StartupAction
}

@Composable
fun FolioRoot(
    container: AppContainer,
    sharedText: String?,
    onSharedTextConsumed: () -> Unit,
    startupAction: StartupAction?,
    onStartupActionConsumed: () -> Unit,
) {
    val settingsVm = androidx.lifecycle.viewmodel.compose.viewModel<SettingsViewModel>(factory = FolioViewModelFactory(container))
    val settings by settingsVm.settings.collectAsState()

    FolioTheme(themeMode = settings.theme, textScale = settings.textSize.scale) {
        var pickRequest by remember { mutableStateOf<FolderPickRequest?>(null) }

        val pickFolder: suspend (Boolean) -> String? = { allowNoFolder ->
            val deferred = CompletableDeferred<String?>()
            pickRequest = FolderPickRequest(allowNoFolder, deferred)
            val result = deferred.await()
            pickRequest = null
            result
        }

        MainNavHost(
            container = container, pickFolder = pickFolder,
            startupAction = startupAction, onStartupActionConsumed = onStartupActionConsumed,
        )

        pickRequest?.let { req ->
            FolderPickerDialog(
                container = container,
                allowNoFolder = req.allowNoFolder,
                onPick = { id -> req.result.complete(id) },
                onDismiss = { req.result.complete(null) },
            )
        }

        if (sharedText != null) {
            ShareCaptureDialog(
                text = sharedText,
                container = container,
                onSaved = { onSharedTextConsumed() },
                onDismiss = onSharedTextConsumed,
            )
        }
    }
}

@Composable
private fun MainNavHost(
    container: AppContainer,
    pickFolder: suspend (Boolean) -> String?,
    startupAction: StartupAction?,
    onStartupActionConsumed: () -> Unit,
) {
    val navController = rememberNavController()
    val backStack by navController.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination

    androidx.compose.runtime.LaunchedEffect(startupAction) {
        when (val action = startupAction) {
            null -> {}
            StartupAction.NewNote -> {
                val id = container.notes.createNote(folderId = null, kind = app.folio.model.NoteKind.PERMANENT, tempDays = 0)
                navController.navigate(Dest.Note(id, true))
                onStartupActionConsumed()
            }
            StartupAction.NewTemporary -> {
                val id = container.notes.createNote(
                    folderId = null, kind = app.folio.model.NoteKind.TEMPORARY,
                    tempDays = container.settings.current().tempDefaultDays,
                )
                navController.navigate(Dest.Note(id, true))
                onStartupActionConsumed()
            }
            StartupAction.Search -> { navController.navigate(Dest.Search); onStartupActionConsumed() }
            is StartupAction.CopyBlock -> {
                val noteId = container.notes.getNoteIdForBlock(action.blockId)
                if (noteId != null) navController.navigate(Dest.Note(noteId, false))
                onStartupActionConsumed()
            }
        }
    }

    // Comparação pelo nome qualificado da rota: mais simples e robusta que a API
    // genérica hasRoute(KClass), que apresenta problemas de resolução de sobrecarga
    // quando o valor vem de uma variável de tipo selado (em vez de um literal).
    val homeRoute = Dest.Home::class.qualifiedName
    val foldersRoute = Dest.Folders::class.qualifiedName
    val temporaryRoute = Dest.Temporary::class.qualifiedName
    val homeSelected = currentRoute?.hierarchy?.any { it.route == homeRoute } == true
    val foldersSelected = currentRoute?.hierarchy?.any { it.route == foldersRoute } == true
    val temporarySelected = currentRoute?.hierarchy?.any { it.route == temporaryRoute } == true
    val showBottomBar = homeSelected || foldersSelected || temporarySelected

    val topLevelRoutes = listOf(
        TopLevelTab(homeSelected, Icons.Outlined.Home, Icons.Filled.Home, "Início") { navController.navigate(Dest.Home) { popUpTo(navController.graph.findStartDestination().id) { saveState = true }; launchSingleTop = true; restoreState = true } },
        TopLevelTab(foldersSelected, Icons.Outlined.Folder, Icons.Filled.Folder, "Pastas") { navController.navigate(Dest.Folders) { popUpTo(navController.graph.findStartDestination().id) { saveState = true }; launchSingleTop = true; restoreState = true } },
        TopLevelTab(temporarySelected, Icons.Outlined.Schedule, Icons.Filled.Schedule, "Temporárias") { navController.navigate(Dest.Temporary) { popUpTo(navController.graph.findStartDestination().id) { saveState = true }; launchSingleTop = true; restoreState = true } },
    )

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            if (showBottomBar) {
                NavigationBar {
                    topLevelRoutes.forEach { tab ->
                        NavigationBarItem(
                            selected = tab.selected,
                            onClick = tab.onClick,
                            icon = { Icon(if (tab.selected) tab.filledIcon else tab.outlinedIcon, contentDescription = tab.label) },
                            label = { Text(tab.label) },
                        )
                    }
                }
            }
        },
    ) { padding ->
        NavHost(
            navController = navController,
            startDestination = Dest.Home,
            modifier = Modifier.fillMaxSize().padding(padding),
        ) {
            composable<Dest.Home> {
                HomeScreen(
                    container = container,
                    onOpenNote = { id, edit -> navController.navigate(Dest.Note(id, edit)) },
                    onOpenSearch = { navController.navigate(Dest.Search) },
                    onOpenSettings = { navController.navigate(Dest.Settings) },
                    onFabCreated = { id -> navController.navigate(Dest.Note(id, true)) },
                )
            }
            composable<Dest.Folders> {
                FoldersScreen(
                    container = container,
                    onOpenFolder = { id -> navController.navigate(Dest.FolderContents(id)) },
                    onOpenUnfiled = { navController.navigate(Dest.Unfiled) },
                    onOpenArchived = { navController.navigate(Dest.Archived) },
                    onOpenTrash = { navController.navigate(Dest.Trash) },
                    onNoteCreated = { id -> navController.navigate(Dest.Note(id, true)) },
                )
            }
            composable<Dest.FolderContents> { entry ->
                val route: Dest.FolderContents = entry.toRoute()
                FolderContentsScreen(
                    scope = NoteScope.InFolder(route.folderId), container = container,
                    onOpenNote = { id, edit -> navController.navigate(Dest.Note(id, edit)) },
                    onBack = { navController.popBackStack() },
                    onPickMoveTarget = { pickFolder(true) },
                )
            }
            composable<Dest.Unfiled> {
                FolderContentsScreen(
                    scope = NoteScope.Unfiled, container = container,
                    onOpenNote = { id, edit -> navController.navigate(Dest.Note(id, edit)) },
                    onBack = { navController.popBackStack() },
                    onPickMoveTarget = { pickFolder(true) },
                )
            }
            composable<Dest.Archived> {
                FolderContentsScreen(
                    scope = NoteScope.Archived, container = container,
                    onOpenNote = { id, edit -> navController.navigate(Dest.Note(id, edit)) },
                    onBack = { navController.popBackStack() },
                    onPickMoveTarget = { pickFolder(true) },
                )
            }
            composable<Dest.Trash> {
                TrashScreen(container = container, onBack = { navController.popBackStack() })
            }
            composable<Dest.Temporary> {
                TemporaryScreen(
                    container = container,
                    onOpenNote = { id, edit -> navController.navigate(Dest.Note(id, edit)) },
                    onPickFolderForPermanent = { pickFolder(true) },
                )
            }
            composable<Dest.Note> { entry ->
                val route: Dest.Note = entry.toRoute()
                NoteEditorScreen(
                    noteId = route.noteId, startInEdit = route.startInEdit, container = container,
                    onBack = { navController.popBackStack() },
                    onDuplicated = { id -> navController.navigate(Dest.Note(id, false)) { popUpTo<Dest.Home>() } },
                )
            }
            composable<Dest.Search> {
                SearchScreen(
                    container = container,
                    onBack = { navController.popBackStack() },
                    onOpenNote = { id, edit -> navController.navigate(Dest.Note(id, edit)) },
                )
            }
            composable<Dest.Settings> {
                SettingsScreen(
                    onBack = { navController.popBackStack() },
                    onOpenAppearance = { navController.navigate(Dest.SettingsAppearance) },
                    onOpenBackup = { navController.navigate(Dest.SettingsBackup) },
                    onOpenTemporary = { navController.navigate(Dest.SettingsTemporary) },
                    onOpenCopy = { navController.navigate(Dest.SettingsCopy) },
                    onOpenAbout = { navController.navigate(Dest.SettingsAbout) },
                )
            }
            composable<Dest.SettingsAppearance> { AppearanceScreen(container, onBack = { navController.popBackStack() }) }
            composable<Dest.SettingsBackup> { BackupScreen(container, onBack = { navController.popBackStack() }) }
            composable<Dest.SettingsTemporary> { TemporaryPrefsScreen(container, onBack = { navController.popBackStack() }) }
            composable<Dest.SettingsCopy> { CopyPrefsScreen(container, onBack = { navController.popBackStack() }) }
            composable<Dest.SettingsAbout> { AboutScreen(onBack = { navController.popBackStack() }) }
        }
    }
}
