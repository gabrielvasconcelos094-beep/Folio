package app.folio.ui

import android.content.Context
import android.content.Intent
import app.folio.model.Block
import app.folio.model.CopyFormat
import app.folio.model.NoteText

/** Compartilha o texto de uma nota (ou bloco) via a folha de compartilhamento nativa do Android. */
fun shareText(context: Context, text: String, title: String? = null) {
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, text)
        if (!title.isNullOrBlank()) putExtra(Intent.EXTRA_TITLE, title)
    }
    context.startActivity(Intent.createChooser(send, "Compartilhar").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK.takeIf { context !is android.app.Activity } ?: 0))
}

fun shareNote(context: Context, title: String, blocks: List<Block>, format: CopyFormat) {
    shareText(context, NoteText.format(title, blocks, format), title.ifBlank { "Nota do Folio" })
}

fun shareBlock(context: Context, block: Block) {
    shareText(context, block.copyText, block.label.ifBlank { null })
}
