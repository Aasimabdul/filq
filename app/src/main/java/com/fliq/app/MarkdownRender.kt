package com.fliq.app

import android.graphics.Typeface
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.BackgroundColorSpan
import android.text.style.ForegroundColorSpan
import android.text.style.StyleSpan
import android.text.style.TypefaceSpan

/** Draws parsed Markdown (see [Markdown]) onto A4 pages with Android's own text engine. Offline, no extra library. */
object MarkdownRender {
    private const val BODY = 11f
    private val HEADING_SIZE = floatArrayOf(22f, 18f, 15f, 13f, 12f, 11f)

    fun render(text: String, sink: PageSink) {
        val flow = Flow(sink, 595, 842, 56f)
        val body = textPaint(BODY)
        val mono = textPaint(9.5f, mono = true)
        for (b in Markdown.parse(text)) {
            when (b) {
                is MdBlock.Heading -> {
                    flow.space(if (b.level <= 2) 8f else 4f)
                    flow.text(spans(b.runs), textPaint(HEADING_SIZE[b.level - 1], bold = true), after = 6f)
                }
                is MdBlock.Para -> flow.text(spans(b.runs), body, after = 7f)
                is MdBlock.Item -> {
                    val sb = SpannableStringBuilder(b.marker + "  ").append(spans(b.runs))
                    flow.text(sb, body, indent = 10f + 14f * b.depth, after = 3f)
                }
                is MdBlock.Quote -> {
                    val sb = spans(b.runs)
                    sb.setSpan(ForegroundColorSpan(0xFF555555.toInt()), 0, sb.length, Spanned.SPAN_INCLUSIVE_INCLUSIVE)
                    flow.text(sb, textPaint(BODY, italic = true), indent = 16f, after = 7f)
                }
                is MdBlock.Code -> {
                    var i = 0
                    while (i < b.lines.size) {
                        val end = minOf(b.lines.size, i + 120)
                        flow.text(b.lines.subList(i, end).joinToString("\n").ifEmpty { " " }, mono, indent = 8f, after = 0f)
                        i = end
                    }
                    flow.space(7f)
                }
                is MdBlock.Table -> table(flow, b)
                MdBlock.Rule -> flow.rule()
            }
        }
        flow.endPage()
    }

    private fun table(flow: Flow, t: MdBlock.Table) {
        val cols = t.rows.maxOfOrNull { it.size } ?: return
        if (cols == 0) return
        val w = FloatArray(cols) { flow.contentW / cols }
        val rows = t.rows.map { r -> List(cols) { c -> spans(r.getOrNull(c).orEmpty()) as CharSequence } }
        flow.table(rows, w, textPaint(9.5f), textPaint(9.5f, bold = true), header = true)
    }

    private fun spans(runs: List<Run>): SpannableStringBuilder {
        val sb = SpannableStringBuilder()
        for (r in runs) {
            val s = sb.length
            sb.append(r.text)
            val e = sb.length
            if (e == s) continue
            val style = when {
                r.bold && r.italic -> Typeface.BOLD_ITALIC
                r.bold -> Typeface.BOLD
                r.italic -> Typeface.ITALIC
                else -> Typeface.NORMAL
            }
            if (style != Typeface.NORMAL) sb.setSpan(StyleSpan(style), s, e, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            if (r.code) {
                sb.setSpan(TypefaceSpan("monospace"), s, e, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                sb.setSpan(BackgroundColorSpan(0xFFEEEEEE.toInt()), s, e, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            }
        }
        return sb
    }
}
