package com.vasyl.survivalai.feature.chat

import androidx.core.content.res.ResourcesCompat
import android.text.method.LinkMovementMethod
import android.util.TypedValue
import android.widget.TextView
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.vasyl.survivalai.core.ui.R as CoreUiR
import io.noties.markwon.AbstractMarkwonPlugin
import io.noties.markwon.Markwon
import io.noties.markwon.core.CorePlugin
import io.noties.markwon.core.MarkwonTheme
import io.noties.markwon.ext.strikethrough.StrikethroughPlugin
import io.noties.markwon.ext.tables.TablePlugin
import io.noties.markwon.ext.tasklist.TaskListPlugin
import io.noties.markwon.html.HtmlPlugin
import io.noties.markwon.inlineparser.MarkwonInlineParserPlugin
import io.noties.markwon.linkify.LinkifyPlugin

private val thinkBlockRegex = Regex(
    pattern = "<think>(.*?)</think>",
    options = setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE),
)

@Composable
internal fun ChatMarkdownText(
    markdown: String,
    modifier: Modifier = Modifier,
    textColor: Color,
    textSize: TextUnit = 15.sp,
) {
    val context = LocalContext.current
    val markwon = remember(context) {
        val monoTypeface = ResourcesCompat.getFont(context, CoreUiR.font.jetbrains_mono_regular)
        Markwon.builder(context)
            .usePlugin(CorePlugin.create())
            .usePlugin(MarkwonInlineParserPlugin.create())
            .usePlugin(StrikethroughPlugin.create())
            .usePlugin(TablePlugin.create(context))
            .usePlugin(TaskListPlugin.create(context))
            .usePlugin(HtmlPlugin.create())
            .usePlugin(LinkifyPlugin.create())
            .usePlugin(
                object : AbstractMarkwonPlugin() {
                    override fun configureTheme(builder: MarkwonTheme.Builder) {
                        monoTypeface?.let {
                            builder.codeTypeface(it)
                            builder.codeBlockTypeface(it)
                        }
                        builder.codeTextSize(spToPx(context, 13f))
                        builder.codeBlockTextSize(spToPx(context, 13f))
                        builder.codeBackgroundColor(android.graphics.Color.parseColor("#142535"))
                        builder.codeBlockBackgroundColor(android.graphics.Color.parseColor("#0C1824"))
                    }
                },
            )
            .build()
    }

    AndroidView(
        modifier = modifier,
        factory = { viewContext ->
            TextView(viewContext).apply {
                linksClickable = true
                movementMethod = LinkMovementMethod.getInstance()
            }
        },
        update = { textView ->
            textView.setTextColor(textColor.toArgb())
            textView.textSize = textSize.value
            markwon.setMarkdown(textView, normalizeChatMarkdown(markdown))
        },
    )
}

internal fun normalizeChatMarkdown(markdown: String): String = thinkBlockRegex.replace(markdown) { match ->
    val content = match.groupValues[1].trim()
    if (content.isBlank()) {
        ""
    } else {
        buildString {
            append("> Thinking")
            append('\n')
            append('>')
            content.lineSequence().forEach { line ->
                append('\n')
                append("> ")
                append(line.trimEnd())
            }
        }
    }
}

internal fun stripThinkingFromMessageContent(message: String): String = thinkBlockRegex
    .replace(message, "")
    .replace(Regex("\\n{3,}"), "\n\n")
    .trim()

private fun spToPx(
    textViewContext: android.content.Context,
    value: Float,
): Int = TypedValue.applyDimension(
    TypedValue.COMPLEX_UNIT_SP,
    value,
    textViewContext.resources.displayMetrics,
).toInt()
