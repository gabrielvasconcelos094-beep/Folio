package app.folio.widget

import android.content.Context
import android.content.Intent
import android.os.Build
import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.lazy.items
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.color.ColorProvider
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.text.FontStyle
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import app.folio.AppContainer
import app.folio.MainActivity
import app.folio.container
import app.folio.model.PromptVariables
import app.folio.model.StarredBlock
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

private val paper = ColorProvider(day = Color(0xFFFBF8F2), night = Color(0xFF26231F))
private val ink = ColorProvider(day = Color(0xFF2A2824), night = Color(0xFFEFE8DA))
private val muted = ColorProvider(day = Color(0xFF6B655B), night = Color(0xFFB5AC9C))
private val chip = ColorProvider(day = Color(0xFFEDE5D6), night = Color(0xFF332F29))
private val accent = ColorProvider(day = Color(0xFF5F7055), night = Color(0xFFB4C3A8))

/** Widget "Acesso rápido": toque em um texto estrelado para copiá-lo. */
class StarredWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val items = runCatching { context.container.notes.getStarred() }.getOrDefault(emptyList())
        provideContent {
            GlanceTheme { Content(items) }
        }
    }

    @Composable
    private fun Content(items: List<StarredBlock>) {
        Column(
            modifier = GlanceModifier.fillMaxSize().background(paper).cornerRadius(20.dp).padding(12.dp),
        ) {
            Row(
                modifier = GlanceModifier.fillMaxWidth().padding(bottom = 8.dp)
                    .clickable(actionStartActivity<MainActivity>()),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Folio", style = TextStyle(color = ink, fontSize = 17.sp, fontWeight = FontWeight.Medium, fontStyle = FontStyle.Italic))
                Text("  ·  Acesso rápido", style = TextStyle(color = muted, fontSize = 13.sp))
            }
            if (items.isEmpty()) {
                Box(GlanceModifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        "Marque blocos copiáveis com a estrela para vê-los aqui.",
                        style = TextStyle(color = muted, fontSize = 13.sp),
                    )
                }
            } else {
                LazyColumn {
                    items(items, itemId = { it.block.id.hashCode().toLong() }) { item ->
                        Column {
                            Column(
                                modifier = GlanceModifier.fillMaxWidth().background(chip).cornerRadius(12.dp)
                                    .padding(horizontal = 12.dp, vertical = 9.dp)
                                    .clickable(actionRunCallback<CopyBlockAction>(actionParametersOf(CopyBlockAction.KEY to item.block.id))),
                            ) {
                                Text(
                                    item.block.label.ifBlank { item.noteTitle.ifBlank { "Sem título" } },
                                    style = TextStyle(color = accent, fontSize = 12.sp, fontWeight = FontWeight.Medium),
                                    maxLines = 1,
                                )
                                Text(
                                    item.block.text.replace('\n', ' '),
                                    style = TextStyle(color = ink, fontSize = 14.sp),
                                    maxLines = 2,
                                )
                            }
                            Spacer(GlanceModifier.height(6.dp))
                        }
                    }
                }
            }
        }
    }
}

class CopyBlockAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val id = parameters[KEY] ?: return
        val c = context.container
        val block = c.notes.getBlock(id) ?: return
        if (PromptVariables.find(block.text).isNotEmpty()) {
            // Prompts com variáveis abrem o app para preencher antes de copiar.
            context.startActivity(
                Intent(context, MainActivity::class.java)
                    .setAction(MainActivity.ACTION_COPY_BLOCK)
                    .putExtra(MainActivity.EXTRA_BLOCK_ID, id)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            )
            return
        }
        c.clipboard.copy(block.copyText, block.label.ifBlank { "Folio" }, block.sensitive)
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            Toast.makeText(context, "Copiado", Toast.LENGTH_SHORT).show()
        }
    }

    companion object {
        val KEY = ActionParameters.Key<String>("block_id")
    }
}

class StarredWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = StarredWidget()
}

object WidgetUpdater {
    @OptIn(FlowPreview::class)
    fun start(context: Context, container: AppContainer) {
        val app = context.applicationContext
        container.appScope.launch {
            container.notes.observeStarred()
                .map { list -> list.map { Triple(it.block.id, it.block.text, it.block.label) } }
                .distinctUntilChanged()
                .drop(1)
                .debounce(800)
                .collect {
                    runCatching {
                        if (GlanceAppWidgetManager(app).getGlanceIds(StarredWidget::class.java).isNotEmpty()) {
                            StarredWidget().updateAll(app)
                        }
                    }
                }
        }
    }
}
