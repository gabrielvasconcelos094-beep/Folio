package app.folio

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import app.folio.ui.FolioRoot
import app.folio.ui.StartupAction

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        var sharedTextState: String? = extractSharedText(intent)
        var startupActionState: StartupAction? = extractStartupAction(intent)

        setContent {
            var sharedText by remember { mutableStateOf(sharedTextState) }
            var startupAction by remember { mutableStateOf(startupActionState) }

            androidx.compose.runtime.DisposableEffect(Unit) {
                val listener: (Intent) -> Unit = { newIntent ->
                    extractSharedText(newIntent)?.let { sharedText = it }
                    extractStartupAction(newIntent)?.let { startupAction = it }
                }
                pendingIntentListener = listener
                onDispose { pendingIntentListener = null }
            }

            Surface(modifier = Modifier.fillMaxSize()) {
                FolioRoot(
                    container = container,
                    sharedText = sharedText,
                    onSharedTextConsumed = { sharedText = null },
                    startupAction = startupAction,
                    onStartupActionConsumed = { startupAction = null },
                )
            }
        }
    }

    private var pendingIntentListener: ((Intent) -> Unit)? = null

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        pendingIntentListener?.invoke(intent)
    }

    private fun extractSharedText(intent: Intent?): String? {
        if (intent?.action != Intent.ACTION_SEND) return null
        if (intent.type?.startsWith("text/") != true) return null
        return intent.getStringExtra(Intent.EXTRA_TEXT)?.takeIf { it.isNotBlank() }
    }

    private fun extractStartupAction(intent: Intent?): StartupAction? = when (intent?.action) {
        ACTION_NEW_NOTE -> StartupAction.NewNote
        ACTION_NEW_TEMP -> StartupAction.NewTemporary
        ACTION_SEARCH -> StartupAction.Search
        ACTION_COPY_BLOCK -> intent.getStringExtra(EXTRA_BLOCK_ID)?.let { StartupAction.CopyBlock(it) }
        else -> null
    }

    companion object {
        const val ACTION_NEW_NOTE = "app.folio.action.NEW_NOTE"
        const val ACTION_NEW_TEMP = "app.folio.action.NEW_TEMP"
        const val ACTION_SEARCH = "app.folio.action.SEARCH"
        const val ACTION_COPY_BLOCK = "app.folio.action.COPY_BLOCK"
        const val EXTRA_BLOCK_ID = "block_id"
    }
}
