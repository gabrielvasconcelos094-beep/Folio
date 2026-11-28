package app.folio.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.compose.runtime.Composable
import app.folio.AppContainer

/** Fábrica simples de ViewModels a partir do [AppContainer] (DI manual). */
class FolioViewModelFactory(private val container: AppContainer) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        @Suppress("UNCHECKED_CAST")
        return when (modelClass) {
            else -> modelClass.getConstructor(AppContainer::class.java).newInstance(container)
        } as T
    }
}

@Composable
inline fun <reified VM : ViewModel> folioViewModel(container: AppContainer): VM =
    viewModel(factory = FolioViewModelFactory(container))
