package app.folio.ui

import androidx.compose.runtime.Composable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import app.folio.AppContainer
import app.folio.ui.capture.ShareCaptureViewModel
import app.folio.ui.editor.NoteEditorViewModel
import app.folio.ui.folders.FolderContentsViewModel
import app.folio.ui.folders.FoldersViewModel
import app.folio.ui.home.HomeViewModel
import app.folio.ui.search.SearchViewModel
import app.folio.ui.settings.BackupViewModel
import app.folio.ui.settings.SettingsViewModel
import app.folio.ui.temporary.TemporaryViewModel
import app.folio.ui.trash.TrashViewModel

/**
 * Fábrica de ViewModels a partir do [AppContainer] (DI manual).
 *
 * Cada construtor é chamado diretamente, SEM reflexão: no build de release o R8 remove
 * ou renomeia construtores que só seriam acessados por reflexão, o que fazia o app
 * fechar ao abrir. Ao adicionar um ViewModel novo, registre-o aqui.
 */
class FolioViewModelFactory(private val container: AppContainer) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        val vm: ViewModel = when (modelClass) {
            HomeViewModel::class.java -> HomeViewModel(container)
            FoldersViewModel::class.java -> FoldersViewModel(container)
            FolderContentsViewModel::class.java -> FolderContentsViewModel(container)
            TemporaryViewModel::class.java -> TemporaryViewModel(container)
            TrashViewModel::class.java -> TrashViewModel(container)
            SearchViewModel::class.java -> SearchViewModel(container)
            SettingsViewModel::class.java -> SettingsViewModel(container)
            BackupViewModel::class.java -> BackupViewModel(container)
            NoteEditorViewModel::class.java -> NoteEditorViewModel(container)
            ShareCaptureViewModel::class.java -> ShareCaptureViewModel(container)
            else -> throw IllegalArgumentException("ViewModel não registrado na fábrica: ${modelClass.name}")
        }
        @Suppress("UNCHECKED_CAST")
        return vm as T
    }
}

@Composable
inline fun <reified VM : ViewModel> folioViewModel(container: AppContainer): VM =
    viewModel(factory = FolioViewModelFactory(container))
