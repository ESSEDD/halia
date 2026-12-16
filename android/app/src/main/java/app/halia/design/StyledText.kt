package app.halia.design

import android.text.Html
import android.text.Spanned
import android.text.TextUtils
import android.text.style.StyleSpan
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight

/** A text of the resources with its parts in bold, and [arguments] in their places. */
@Composable
fun styledText(id: Int, vararg arguments: Any): AnnotatedString {
    val text = LocalContext.current.resources.getText(id)
    return when {
        text !is Spanned -> AnnotatedString(text.toString().format(args = arguments))
        arguments.isEmpty() -> text.annotated()
        else -> text.filled(arguments.toList()).annotated()
    }
}

/** Filling in a text loses its styles: they go through HTML. */
private fun Spanned.filled(arguments: List<Any>): Spanned {
    val safe = arguments.map { if (it is String) TextUtils.htmlEncode(it) else it }
    val html = Html.toHtml(this, Html.TO_HTML_PARAGRAPH_LINES_CONSECUTIVE)
    return Html.fromHtml(html.format(args = safe.toTypedArray()), Html.FROM_HTML_MODE_COMPACT)
}

private fun Spanned.annotated() = buildAnnotatedString {
    val text = this@annotated
    append(text.trimEnd().toString())
    text.getSpans(0, text.length, StyleSpan::class.java).forEach {
        addStyle(
            SpanStyle(fontWeight = FontWeight.Bold),
            text.getSpanStart(it),
            text.getSpanEnd(it)
        )
    }
}
