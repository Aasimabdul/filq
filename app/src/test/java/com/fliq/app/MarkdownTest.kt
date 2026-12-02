package com.fliq.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MarkdownTest {
    private fun plain(runs: List<Run>) = runs.joinToString("") { it.text }

    @Test fun headingsAndParagraphs() {
        val b = Markdown.parse("# Title\n\nHello\nworld\n\n## Sub ##\n")
        assertEquals(3, b.size)
        val h1 = b[0] as MdBlock.Heading
        assertEquals(1, h1.level)
        assertEquals("Title", plain(h1.runs))
        assertEquals("Hello world", plain((b[1] as MdBlock.Para).runs))
        val h2 = b[2] as MdBlock.Heading
        assertEquals(2, h2.level)
        assertEquals("Sub", plain(h2.runs))
    }

    @Test fun listsKeepMarkersAndDepth() {
        val b = Markdown.parse("- one\n  - nested\n1. first\n2) second")
        val items = b.map { it as MdBlock.Item }
        assertEquals("•", items[0].marker)
        assertEquals(0, items[0].depth)
        assertEquals(1, items[1].depth)
        assertEquals("1.", items[2].marker)
        assertEquals("2.", items[3].marker)
        assertEquals("second", plain(items[3].runs))
    }

    @Test fun inlineBoldItalicCode() {
        val r = Markdown.inline("a **bold** and *it* and `x*y`")
        assertEquals("a bold and it and x*y", plain(r))
        assertTrue(r.first { it.text == "bold" }.bold)
        assertTrue(r.first { it.text == "it" }.italic)
        assertTrue(r.first { it.text == "x*y" }.code)
    }

    @Test fun snakeCaseIsNotItalic() {
        val r = Markdown.inline("use snake_case_name here")
        assertEquals("use snake_case_name here", plain(r))
        assertTrue(r.none { it.italic })
    }

    @Test fun unmatchedMarkersStayPlain() {
        assertEquals("2 * 3 = 6", plain(Markdown.inline("2 * 3 = 6")))
        assertEquals("**oops", plain(Markdown.inline("**oops")))
    }

    @Test fun linksAndImages() {
        assertEquals("Fliq (https://example.org)", plain(Markdown.inline("[Fliq](https://example.org)")))
        assertEquals("[image: logo]", plain(Markdown.inline("![logo](a.png)")))
    }

    @Test fun codeFenceKeepsLinesVerbatim() {
        val b = Markdown.parse("```kotlin\nval a = 1\n\n# not a heading\n```\nafter")
        val code = b[0] as MdBlock.Code
        assertEquals(listOf("val a = 1", "", "# not a heading"), code.lines)
        assertEquals("after", plain((b[1] as MdBlock.Para).runs))
    }

    @Test fun tableAndRuleAndQuote() {
        val b = Markdown.parse("| A | B |\n|---|---|\n| 1 | 2 |\n\n---\n\n> quoted\n> text")
        val t = b[0] as MdBlock.Table
        assertEquals(2, t.rows.size)
        assertEquals("B", plain(t.rows[0][1]))
        assertEquals("2", plain(t.rows[1][1]))
        assertTrue(b[1] === MdBlock.Rule)
        assertEquals("quoted text", plain((b[2] as MdBlock.Quote).runs))
    }

    @Test fun windowsLineEndingsAndEmptyInput() {
        assertEquals(2, Markdown.parse("# A\r\n\r\ntext\r\n").size)
        assertTrue(Markdown.parse("").isEmpty())
        assertTrue(Markdown.parse("\n\n  \n").isEmpty())
    }
}
