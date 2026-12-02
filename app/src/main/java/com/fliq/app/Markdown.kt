package com.fliq.app

import java.util.regex.Pattern

/** A piece of inline text with its style. */
data class Run(val text: String, val bold: Boolean = false, val italic: Boolean = false, val code: Boolean = false)

sealed class MdBlock {
    data class Heading(val level: Int, val runs: List<Run>) : MdBlock()
    data class Para(val runs: List<Run>) : MdBlock()
    /** [marker] is "•" for bullets or "3." for numbered items; [depth] is the nesting level (0, 1, 2...). */
    data class Item(val marker: String, val depth: Int, val runs: List<Run>) : MdBlock()
    data class Quote(val runs: List<Run>) : MdBlock()
    data class Code(val lines: List<String>) : MdBlock()
    data class Table(val rows: List<List<List<Run>>>) : MdBlock()
    object Rule : MdBlock()
}

/**
 * A small Markdown reader: headings, paragraphs, bullet and numbered lists, block quotes, fenced code,
 * simple pipe tables, horizontal rules, and inline **bold**, *italic*, `code` and [links](url).
 * Pure Kotlin (no Android classes). Images are not embedded: they appear as "[image: alt]".
 */
object Markdown {
    private val HEADING = Regex("^(#{1,6})\\s+(.*?)\\s*#*\\s*$")
    private val BULLET = Regex("^(\\s*)[-*+]\\s+(.*)$")
    private val NUMBERED = Regex("^(\\s*)(\\d{1,9})[.)]\\s+(.*)$")
    private val RULE = Regex("^\\s{0,3}([-*_])(\\s*\\1){2,}\\s*$")
    private val FENCE = Regex("^\\s*(```|~~~)")
    private val TABLE_SEP = Regex("^\\s*\\|?\\s*:?-{1,}:?\\s*(\\|\\s*:?-{1,}:?\\s*)*\\|?\\s*$")
    private val LINK = Pattern.compile("!?\\[([^\\]]*)]\\(([^)\\s]*)[^)]*\\)")

    fun parse(text: String): List<MdBlock> {
        val lines = text.replace("\r\n", "\n").replace('\r', '\n').replace("\t", "    ").split('\n')
        val out = ArrayList<MdBlock>()
        val para = StringBuilder()
        fun flush() {
            if (para.isNotBlank()) out += MdBlock.Para(inline(para.toString().trim()))
            para.setLength(0)
        }
        var i = 0
        while (i < lines.size) {
            val line = lines[i]
            val fence = FENCE.find(line)
            when {
                fence != null -> {
                    flush()
                    val mark = fence.groupValues[1]
                    val code = ArrayList<String>()
                    i++
                    while (i < lines.size && !lines[i].trimStart().startsWith(mark)) { code += lines[i]; i++ }
                    out += MdBlock.Code(code)
                }
                line.isBlank() -> flush()
                RULE.matches(line) -> { flush(); out += MdBlock.Rule }
                HEADING.matches(line) -> {
                    flush()
                    val m = HEADING.find(line)!!
                    out += MdBlock.Heading(m.groupValues[1].length, inline(m.groupValues[2]))
                }
                line.trimStart().startsWith(">") -> {
                    flush()
                    val q = StringBuilder()
                    while (i < lines.size && lines[i].trimStart().startsWith(">")) {
                        if (q.isNotEmpty()) q.append(' ')
                        q.append(lines[i].trimStart().removePrefix(">").trim())
                        i++
                    }
                    i--
                    out += MdBlock.Quote(inline(q.toString().trim()))
                }
                line.contains('|') && i + 1 < lines.size && TABLE_SEP.matches(lines[i + 1]) && lines[i + 1].contains('-') -> {
                    flush()
                    val rows = ArrayList<List<List<Run>>>()
                    rows += cells(line)
                    i += 2
                    while (i < lines.size && lines[i].isNotBlank() && lines[i].contains('|')) { rows += cells(lines[i]); i++ }
                    i--
                    out += MdBlock.Table(rows)
                }
                BULLET.matches(line) -> {
                    flush()
                    val m = BULLET.find(line)!!
                    out += MdBlock.Item("•", m.groupValues[1].length / 2, inline(m.groupValues[2].trim()))
                }
                NUMBERED.matches(line) -> {
                    flush()
                    val m = NUMBERED.find(line)!!
                    out += MdBlock.Item(m.groupValues[2] + ".", m.groupValues[1].length / 2, inline(m.groupValues[3].trim()))
                }
                else -> {
                    val last = out.lastOrNull()
                    if (para.isEmpty() && last is MdBlock.Item && line.startsWith("  ")) {
                        // an indented line right after a list item continues that item
                        out[out.size - 1] = last.copy(runs = last.runs + Run(" ") + inline(line.trim()))
                    } else {
                        if (para.isNotEmpty()) para.append(' ')
                        para.append(line.trim())
                    }
                }
            }
            i++
        }
        flush()
        return out
    }

    private fun cells(line: String): List<List<Run>> {
        var s = line.trim()
        if (s.startsWith("|")) s = s.substring(1)
        if (s.endsWith("|") && !s.endsWith("\\|")) s = s.substring(0, s.length - 1)
        return s.split(Regex("(?<!\\\\)\\|")).map { inline(it.trim().replace("\\|", "|")) }
    }

    /** Inline styling. Unmatched markers stay as plain text; snake_case words are not italicised. */
    fun inline(s: String): List<Run> {
        val runs = ArrayList<Run>()
        val sb = StringBuilder()
        var bold = false
        var italic = false
        fun flush() {
            if (sb.isNotEmpty()) { runs += Run(sb.toString(), bold, italic); sb.setLength(0) }
        }
        var i = 0
        val n = s.length
        while (i < n) {
            val c = s[i]
            if (c == '\\' && i + 1 < n && s[i + 1] in "\\`*_{}[]()#+-.!|>~") {
                sb.append(s[i + 1]); i += 2; continue
            }
            if (c == '`') {
                val close = s.indexOf('`', i + 1)
                if (close > i + 1) {
                    flush()
                    runs += Run(s.substring(i + 1, close), bold, italic, code = true)
                    i = close + 1
                    continue
                }
            }
            if (c == '[' || (c == '!' && i + 1 < n && s[i + 1] == '[')) {
                val m = LINK.matcher(s).region(i, n)
                if (m.lookingAt()) {
                    val label = m.group(1).orEmpty()
                    val url = m.group(2).orEmpty()
                    if (c == '!') {
                        sb.append("[image: ").append(label.ifEmpty { url }).append(']')
                    } else {
                        sb.append(label.ifEmpty { url })
                        if (url.isNotEmpty() && url != label) sb.append(" (").append(url).append(')')
                    }
                    i = m.end()
                    continue
                }
            }
            if (c == '*' || c == '_') {
                var len = 1
                while (i + len < n && s[i + len] == c && len < 3) len++
                val delim = c.toString().repeat(len)
                val closing = when (len) {
                    1 -> italic
                    2 -> bold
                    else -> bold && italic
                } && i > 0 && !s[i - 1].isWhitespace()
                val intraword = c == '_' && ((i > 0 && s[i - 1].isLetterOrDigit()) &&
                    (i + len < n && s[i + len].isLetterOrDigit()))
                val opening = !intraword && when (len) {
                    1 -> !italic
                    2 -> !bold
                    else -> !bold && !italic
                } && i + len < n && !s[i + len].isWhitespace() && s.indexOf(delim, i + len) > 0
                if (closing || opening) {
                    flush()
                    when (len) {
                        1 -> italic = !italic
                        2 -> bold = !bold
                        else -> { bold = !bold; italic = !italic }
                    }
                    i += len
                    continue
                }
                sb.append(delim)
                i += len
                continue
            }
            sb.append(c)
            i++
        }
        flush()
        return runs
    }
}
