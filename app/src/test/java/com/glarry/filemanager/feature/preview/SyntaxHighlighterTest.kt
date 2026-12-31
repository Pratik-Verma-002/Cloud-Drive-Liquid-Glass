package com.glarry.filemanager.feature.preview

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SyntaxHighlighterTest {

    @Test
    fun `tracks multiline slash and html comments across lines`() {
        val ktLines = listOf("val x = 1", "/* start", "middle", "end */", "val y = 2")
        val ktStarts = SyntaxHighlighter.computeBlockCommentStarts(ktLines, "kt")
        assertEquals(false to false, ktStarts[0])
        assertEquals(false to false, ktStarts[1])
        assertEquals(true to false, ktStarts[2])
        assertEquals(true to false, ktStarts[3])
        assertEquals(false to false, ktStarts[4])

        val htmlLines = listOf("<div>", "<!-- note", "line 2 -->", "<p>hi</p>")
        val htmlStarts = SyntaxHighlighter.computeBlockCommentStarts(htmlLines, "html")
        assertEquals(false to false, htmlStarts[0])
        assertEquals(false to false, htmlStarts[1])
        assertEquals(false to true, htmlStarts[2])
        assertEquals(false to false, htmlStarts[3])
    }

    @Test
    fun `markdownToHtml renders bold italic headings code and escapes raw html`() {
        val md = """
            # Title
            Hello ***both*** and **bold** and *italic* and `code`
            <script>alert(1)</script>
            - item 1
            > quote
        """.trimIndent()
        val html = SyntaxHighlighter.markdownToHtml(md, dark = true)
        assertTrue(html.contains("<h1>Title</h1>"))
        assertTrue(html.contains("<strong><em>both</em></strong>"))
        assertTrue(html.contains("<strong>bold</strong>"))
        assertTrue(html.contains("<em>italic</em>"))
        assertTrue(html.contains("<code>code</code>"))
        assertTrue(html.contains("<li>item 1</li>"))
        assertTrue(html.contains("<blockquote>quote</blockquote>"))
        assertFalse(html.contains("<script>"))
        assertTrue(html.contains("&lt;script&gt;"))
    }

    @Test
    fun `wrapSvgForPreview includes responsive styling and svg markup`() {
        val wrapped = SyntaxHighlighter.wrapSvgForPreview("<svg><circle r=\"10\"/></svg>", dark = false)
        assertTrue(wrapped.contains("<!DOCTYPE html>"))
        assertTrue(wrapped.contains("<svg><circle r=\"10\"/></svg>"))
        assertTrue(wrapped.contains("max-width: 100%"))
    }
}
