package com.glarry.filemanager.feature.preview

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight

/**
 * Color + bold/italic syntax theme for [CodeViewerScreen].
 */
data class SyntaxTheme(
    val background: Color,
    val bar: Color,
    val text: Color,
    val muted: Color,
    val keyword: Color,
    val string: Color,
    val comment: Color,
    val number: Color,
    val tag: Color,
    val attribute: Color,
    val function: Color,
    val type: Color,
    val annotation: Color,
    val matchHighlight: Color
) {
    companion object {
        val Dark = SyntaxTheme(
            background = Color(0xFF060B16),
            bar = Color(0xFF0E1A30),
            text = Color(0xFFE2EEFA),
            muted = Color(0xFF647A96),
            keyword = Color(0xFF38BDF8),
            string = Color(0xFF34D399),
            comment = Color(0xFF6B84A3),
            number = Color(0xFFFBBF24),
            tag = Color(0xFFA78BFA),
            attribute = Color(0xFF2DD4BF),
            function = Color(0xFF60A5FA),
            type = Color(0xFF67E8F9),
            annotation = Color(0xFFF472B6),
            matchHighlight = Color(0xFF0E5A7A)
        )

        val Light = SyntaxTheme(
            background = Color(0xFFF5F9FF),
            bar = Color(0xFFEAF2FC),
            text = Color(0xFF0F1E33),
            muted = Color(0xFF6B7F99),
            keyword = Color(0xFF0284C7),
            string = Color(0xFF059669),
            comment = Color(0xFF64748B),
            number = Color(0xFFB45309),
            tag = Color(0xFF7C3AED),
            attribute = Color(0xFF0D9488),
            function = Color(0xFF2563EB),
            type = Color(0xFF0891B2),
            annotation = Color(0xFFDB2777),
            matchHighlight = Color(0xFFBAE6FD)
        )
    }
}

object SyntaxHighlighter {
    private val KEYWORDS = setOf(
        "fun", "val", "var", "class", "interface", "object", "data", "sealed", "enum", "override",
        "private", "public", "internal", "protected", "suspend", "return", "if", "else", "elif",
        "when", "for", "while", "do", "try", "catch", "finally", "throw", "throws", "import",
        "package", "true", "false", "null", "none", "None", "True", "False", "is", "in", "as",
        "new", "this", "super", "static", "final", "void", "def", "lambda", "async", "await",
        "function", "const", "let", "export", "default", "from", "switch", "case", "break",
        "continue", "struct", "impl", "fn", "pub", "use", "mod", "match", "mut", "type", "typeof",
        "extends", "implements", "abstract", "companion", "lateinit", "by", "out", "reified",
        "inline", "noinline", "crossinline", "operator", "infix", "where", "yield", "pass",
        "global", "nonlocal", "with", "assert", "raise", "except", "SELECT", "FROM", "WHERE",
        "INSERT", "INTO", "VALUES", "UPDATE", "SET", "DELETE", "CREATE", "TABLE", "ALTER", "DROP",
        "JOIN", "LEFT", "RIGHT", "INNER", "ON", "AND", "OR", "NOT", "ORDER", "BY", "GROUP",
        "LIMIT", "AS", "DISTINCT", "DOCTYPE", "important", "echo", "fi", "then", "done", "esac"
    )

    private val HTML_XML_EXTS = setOf("html", "htm", "xhtml", "xml", "svg", "vue", "svelte")
    private val MARKDOWN_EXTS = setOf("md", "markdown", "mdown", "mkd", "txt")
    private val CSS_EXTS = setOf("css", "scss", "sass", "less")

    private val LINE_TOKEN_REGEX = Regex(
        """(<!--.*?-->|/\*.*?\*/|//.*$|#(?![0-9a-fA-F]{3,8}\b)[^\n]*$|"(\\.|[^"\\])*"|'(\\.|[^'\\])*'|`(\\.|[^`\\])*`|@[A-Za-z_]\w*|</?[A-Za-z][\w:.-]*|/>|#[0-9a-fA-F]{3,8}\b|\b\d+(\.\d+)?\b|\b[A-Za-z_]\w*(?=\s*\()|\b[A-Za-z_][\w-]*\s*(?==)|\b[A-Za-z_]\w*\b)"""
    )
    private val JSON_KEY_REGEX = Regex("""^\s*"([^"\\]|\\.)*"\s*:""")
    private val CSS_PROP_REGEX = Regex("""^\s*[a-zA-Z-]+\s*(?=:)""")
    private val INLINE_BOLD_ITALIC = Regex("""(\*\*\*|___)(.+?)\1""")
    private val INLINE_BOLD = Regex("""(\*\*|__)(.+?)\1""")
    private val INLINE_ITALIC = Regex("""(?<![*\w])(\*|_)([^*\n_]+?)\1(?![*\w])""")
    private val HTML_BOLD_CONTENT = Regex("""<(b|strong)\b[^>]*>(.*?)</\1>""", RegexOption.IGNORE_CASE)
    private val HTML_ITALIC_CONTENT = Regex("""<(i|em)\b[^>]*>(.*?)</\1>""", RegexOption.IGNORE_CASE)

    /**
     * Tracks multi-line comment state (`/* ... */` and `<!-- ... -->`) across lines.
     * Returns an array of Boolean flags where `result[i]` indicates whether line `i`
     * starts inside a block comment.
     */
    fun computeBlockCommentStarts(lines: List<String>, ext: String): List<Pair<Boolean, Boolean>> {
        val supportsHtmlComments = ext in HTML_XML_EXTS || ext in MARKDOWN_EXTS
        val result = ArrayList<Pair<Boolean, Boolean>>(lines.size)
        var inSlashComment = false
        var inHtmlComment = false
        for (line in lines) {
            result.add(inSlashComment to inHtmlComment)
            var i = 0
            while (i < line.length) {
                when {
                    inSlashComment -> {
                        val end = line.indexOf("*/", i)
                        if (end < 0) break
                        inSlashComment = false
                        i = end + 2
                    }
                    inHtmlComment -> {
                        val end = line.indexOf("-->", i)
                        if (end < 0) break
                        inHtmlComment = false
                        i = end + 3
                    }
                    else -> {
                        val slashStart = if (!supportsHtmlComments || ext in HTML_XML_EXTS) line.indexOf("/*", i) else -1
                        val htmlStart = if (supportsHtmlComments) line.indexOf("<!--", i) else -1
                        val next = listOfNotNull(
                            slashStart.takeIf { it >= 0 }?.let { it to "slash" },
                            htmlStart.takeIf { it >= 0 }?.let { it to "html" }
                        ).minByOrNull { it.first } ?: break

                        if (next.second == "slash") {
                            val end = line.indexOf("*/", next.first + 2)
                            if (end < 0) {
                                inSlashComment = true
                                break
                            }
                            i = end + 2
                        } else {
                            val end = line.indexOf("-->", next.first + 4)
                            if (end < 0) {
                                inHtmlComment = true
                                break
                            }
                            i = end + 3
                        }
                    }
                }
            }
        }
        return result
    }

    fun highlightLine(
        line: String,
        ext: String,
        search: String,
        theme: SyntaxTheme,
        startsInSlashComment: Boolean = false,
        startsInHtmlComment: Boolean = false
    ): AnnotatedString {
        val isMarkup = ext in HTML_XML_EXTS
        val isMarkdown = ext in MARKDOWN_EXTS
        val isCss = ext in CSS_EXTS
        val isJson = ext == "json" || ext == "jsonc"

        return buildAnnotatedString {
            append(line)

            // Handle lines continuing inside a multi-line comment block.
            if (startsInSlashComment) {
                val end = line.indexOf("*/")
                val commentEnd = if (end >= 0) end + 2 else line.length
                addStyle(
                    SpanStyle(color = theme.comment, fontStyle = FontStyle.Italic),
                    0,
                    commentEnd
                )
                if (end < 0) {
                    applySearchHighlight(line, search, theme)
                    return@buildAnnotatedString
                }
            } else if (startsInHtmlComment) {
                val end = line.indexOf("-->")
                val commentEnd = if (end >= 0) end + 3 else line.length
                addStyle(
                    SpanStyle(color = theme.comment, fontStyle = FontStyle.Italic),
                    0,
                    commentEnd
                )
                if (end < 0) {
                    applySearchHighlight(line, search, theme)
                    return@buildAnnotatedString
                }
            }

            if (isMarkdown && line.trimStart().startsWith("#")) {
                addStyle(
                    SpanStyle(color = theme.keyword, fontWeight = FontWeight.Bold),
                    0,
                    line.length
                )
            } else if (isMarkdown && line.trimStart().startsWith(">")) {
                addStyle(
                    SpanStyle(color = theme.comment, fontStyle = FontStyle.Italic),
                    0,
                    line.length
                )
            } else {
                // Token-level syntax highlighting with bold keywords/tags & italic comments/attrs
                LINE_TOKEN_REGEX.findAll(line).forEach { match ->
                    val token = match.value
                    val start = match.range.first
                    val end = match.range.last + 1
                    val style = when {
                        token.startsWith("<!--") || token.startsWith("/*") ||
                            token.startsWith("//") || (token.startsWith("#") && !isCss && !isMarkup && !token.matches(Regex("#[0-9a-fA-F]{3,8}"))) ->
                            SpanStyle(color = theme.comment, fontStyle = FontStyle.Italic)
                        token.startsWith("\"") || token.startsWith("'") || token.startsWith("`") ->
                            SpanStyle(color = theme.string)
                        token.startsWith("@") ->
                            SpanStyle(color = theme.annotation, fontStyle = FontStyle.Italic)
                        isMarkup && (token.startsWith("<") || token == "/>") ->
                            SpanStyle(color = theme.tag, fontWeight = FontWeight.Bold)
                        isMarkup && start > 0 && line.getOrNull(end) == '=' ->
                            SpanStyle(color = theme.attribute, fontStyle = FontStyle.Italic)
                        token.startsWith("#") && token.matches(Regex("#[0-9a-fA-F]{3,8}")) ->
                            SpanStyle(color = theme.number, fontWeight = FontWeight.SemiBold)
                        token[0].isDigit() ->
                            SpanStyle(color = theme.number)
                        token in KEYWORDS ->
                            SpanStyle(color = theme.keyword, fontWeight = FontWeight.Bold)
                        line.getOrNull(end) == '(' && token.all { it.isLetterOrDigit() || it == '_' } ->
                            SpanStyle(color = theme.function, fontWeight = FontWeight.SemiBold)
                        token[0].isUpperCase() && token.any { it.isLowerCase() } ->
                            SpanStyle(color = theme.type)
                        else -> null
                    }
                    if (style != null) {
                        addStyle(style, start, end)
                    }
                }

                // Trailing unclosed /* or <!-- comment on this line
                val openSlash = line.indexOf("/*")
                if (openSlash >= 0 && line.indexOf("*/", openSlash + 2) < 0) {
                    addStyle(
                        SpanStyle(color = theme.comment, fontStyle = FontStyle.Italic),
                        openSlash,
                        line.length
                    )
                }
                val openHtml = if (isMarkup || isMarkdown) line.indexOf("<!--") else -1
                if (openHtml >= 0 && line.indexOf("-->", openHtml + 4) < 0) {
                    addStyle(
                        SpanStyle(color = theme.comment, fontStyle = FontStyle.Italic),
                        openHtml,
                        line.length
                    )
                }

                if (isJson) {
                    JSON_KEY_REGEX.find(line)?.let { m ->
                        val colon = m.value.lastIndexOf(':')
                        if (colon > 0) {
                            addStyle(
                                SpanStyle(color = theme.keyword, fontWeight = FontWeight.SemiBold),
                                m.range.first,
                                m.range.first + colon
                            )
                        }
                    }
                }

                if (isCss) {
                    CSS_PROP_REGEX.find(line)?.let { m ->
                        addStyle(
                            SpanStyle(color = theme.attribute, fontStyle = FontStyle.Italic),
                            m.range.first,
                            m.range.last + 1
                        )
                    }
                }
            }

            // Literal bold/italic formatting inside HTML (<b>, <strong>, <i>, <em>) and Markdown (**, *, ***)
            if (isMarkup) {
                HTML_BOLD_CONTENT.findAll(line).forEach { m ->
                    val inner = m.groups[2] ?: return@forEach
                    addStyle(SpanStyle(fontWeight = FontWeight.Bold), inner.range.first, inner.range.last + 1)
                }
                HTML_ITALIC_CONTENT.findAll(line).forEach { m ->
                    val inner = m.groups[2] ?: return@forEach
                    addStyle(SpanStyle(fontStyle = FontStyle.Italic), inner.range.first, inner.range.last + 1)
                }
            }
            if (isMarkdown) {
                INLINE_BOLD_ITALIC.findAll(line).forEach { m ->
                    val inner = m.groups[2] ?: return@forEach
                    addStyle(
                        SpanStyle(fontWeight = FontWeight.Bold, fontStyle = FontStyle.Italic),
                        inner.range.first,
                        inner.range.last + 1
                    )
                }
                INLINE_BOLD.findAll(line).forEach { m ->
                    val inner = m.groups[2] ?: return@forEach
                    addStyle(SpanStyle(fontWeight = FontWeight.Bold), inner.range.first, inner.range.last + 1)
                }
                INLINE_ITALIC.findAll(line).forEach { m ->
                    val inner = m.groups[2] ?: return@forEach
                    addStyle(SpanStyle(fontStyle = FontStyle.Italic), inner.range.first, inner.range.last + 1)
                }
            }

            applySearchHighlight(line, search, theme)
        }
    }

    private fun AnnotatedString.Builder.applySearchHighlight(line: String, search: String, theme: SyntaxTheme) {
        if (search.isBlank()) return
        val lowerLine = line.lowercase()
        val lowerQuery = search.lowercase()
        var start = 0
        while (true) {
            val idx = lowerLine.indexOf(lowerQuery, start)
            if (idx < 0) break
            addStyle(
                SpanStyle(
                    background = theme.matchHighlight,
                    color = if (theme.background.red < 0.5f) Color.White else Color.Black,
                    fontWeight = FontWeight.Bold
                ),
                idx,
                idx + lowerQuery.length
            )
            start = idx + lowerQuery.length
        }
    }

    /** Wraps SVG markup in a clean responsive HTML preview document. */
    fun wrapSvgForPreview(svgContent: String, dark: Boolean): String {
        val bg = if (dark) "#060B16" else "#F5F9FF"
        val fg = if (dark) "#E2EEFA" else "#0F1E33"
        val checker = if (dark) "#101C32" else "#E2ECF9"
        return """
            <!DOCTYPE html>
            <html>
            <head>
              <meta charset="utf-8" />
              <meta name="viewport" content="width=device-width, initial-scale=1.0" />
              <style>
                body {
                  margin: 0; padding: 24px; min-height: 100vh; box-sizing: border-box;
                  display: flex; align-items: center; justify-content: center;
                  color: $fg;
                  background-color: $bg;
                  background-image: linear-gradient(45deg, $checker 25%, transparent 25%),
                    linear-gradient(-45deg, $checker 25%, transparent 25%),
                    linear-gradient(45deg, transparent 75%, $checker 75%),
                    linear-gradient(-45deg, transparent 75%, $checker 75%);
                  background-size: 24px 24px;
                  background-position: 0 0, 0 12px, 12px -12px, -12px 0;
                }
                svg { max-width: 100%; height: auto; }
              </style>
            </head>
            <body>$svgContent</body>
            </html>
        """.trimIndent()
    }

    /** Converts Markdown text to clean Liquid Glass-styled HTML (bold, italic, headings, code, lists, quotes). */
    fun markdownToHtml(markdown: String, dark: Boolean): String {
        val bg = if (dark) "#071020" else "#F5F9FF"
        val card = if (dark) "#101D34" else "#FFFFFF"
        val text = if (dark) "#E2EEFA" else "#0F1E33"
        val muted = if (dark) "#94A3B8" else "#475569"
        val accent = if (dark) "#38BDF8" else "#0284C7"
        val border = if (dark) "rgba(255,255,255,0.12)" else "rgba(15,30,51,0.12)"

        val out = StringBuilder()
        val lines = markdown.replace("\r\n", "\n").split('\n')
        var inCode = false
        var inUl = false
        var inOl = false

        fun closeLists() {
            if (inUl) { out.append("</ul>\n"); inUl = false }
            if (inOl) { out.append("</ol>\n"); inOl = false }
        }

        fun formatInline(raw: String): String {
            var s = escapeHtml(raw)
            // Inline code first
            s = Regex("`([^`]+)`").replace(s) { "<code>${it.groupValues[1]}</code>" }
            // Bold + italic
            s = Regex("""\*\*\*([^*]+)\*\*\*""").replace(s) { "<strong><em>${it.groupValues[1]}</em></strong>" }
            s = Regex("""___([^_]+)___""").replace(s) { "<strong><em>${it.groupValues[1]}</em></strong>" }
            // Bold
            s = Regex("""\*\*([^*]+)\*\*""").replace(s) { "<strong>${it.groupValues[1]}</strong>" }
            s = Regex("""__([^_]+)__""").replace(s) { "<strong>${it.groupValues[1]}</strong>" }
            // Italic
            s = Regex("""(?<!\*)\*([^*\n]+)\*(?!\*)""").replace(s) { "<em>${it.groupValues[1]}</em>" }
            s = Regex("""(?<![_\w])_([^_\n]+)_(?![_\w])""").replace(s) { "<em>${it.groupValues[1]}</em>" }
            // Safe links (http/https only)
            s = Regex("""\[([^\]]+)]\((https?://[^)\s]+)\)""").replace(s) {
                """<a href="${it.groupValues[2]}">${it.groupValues[1]}</a>"""
            }
            return s
        }

        for (rawLine in lines) {
            val trimmed = rawLine.trim()
            if (trimmed.startsWith("```")) {
                closeLists()
                if (!inCode) {
                    inCode = true
                    out.append("<pre><code>")
                } else {
                    inCode = false
                    out.append("</code></pre>\n")
                }
                continue
            }
            if (inCode) {
                out.append(escapeHtml(rawLine)).append('\n')
                continue
            }
            when {
                trimmed.isEmpty() -> {
                    closeLists()
                    out.append("<div style='height:8px'></div>\n")
                }
                trimmed.matches(Regex("^[-*_]{3,}$")) -> {
                    closeLists()
                    out.append("<hr />\n")
                }
                trimmed.startsWith("#") -> {
                    val level = trimmed.takeWhile { it == '#' }.length.coerceIn(1, 6)
                    if (trimmed.getOrNull(level) == ' ') {
                        closeLists()
                        out.append("<h$level>${formatInline(trimmed.substring(level + 1))}</h$level>\n")
                    } else {
                        closeLists()
                        out.append("<p>${formatInline(trimmed)}</p>\n")
                    }
                }
                trimmed.startsWith(">") -> {
                    closeLists()
                    out.append("<blockquote>${formatInline(trimmed.removePrefix(">").trim())}</blockquote>\n")
                }
                trimmed.matches(Regex("^[-*+]\\s+.+")) -> {
                    if (inOl) { out.append("</ol>\n"); inOl = false }
                    if (!inUl) { out.append("<ul>\n"); inUl = true }
                    out.append("<li>${formatInline(trimmed.substring(2))}</li>\n")
                }
                trimmed.matches(Regex("^\\d+\\.\\s+.+")) -> {
                    if (inUl) { out.append("</ul>\n"); inUl = false }
                    if (!inOl) { out.append("<ol>\n"); inOl = true }
                    out.append("<li>${formatInline(trimmed.replaceFirst(Regex("^\\d+\\.\\s+"), ""))}</li>\n")
                }
                else -> {
                    closeLists()
                    out.append("<p>${formatInline(trimmed)}</p>\n")
                }
            }
        }
        if (inCode) out.append("</code></pre>\n")
        closeLists()

        return """
            <!DOCTYPE html>
            <html>
            <head>
              <meta charset="utf-8" />
              <meta name="viewport" content="width=device-width, initial-scale=1.0" />
              <style>
                body {
                  margin: 0; padding: 18px 16px 40px;
                  font-family: -apple-system, BlinkMacSystemFont, 'Segoe UI', Roboto, sans-serif;
                  font-size: 15px; line-height: 1.65;
                  background: $bg; color: $text; word-wrap: break-word;
                }
                h1, h2, h3, h4, h5, h6 { margin: 18px 0 8px; line-height: 1.3; font-weight: 700; }
                h1 { font-size: 1.7em; border-bottom: 1px solid $border; padding-bottom: 6px; }
                h2 { font-size: 1.35em; color: $accent; }
                p { margin: 6px 0; }
                strong { font-weight: 700; }
                em { font-style: italic; }
                a { color: $accent; text-decoration: none; font-weight: 600; }
                blockquote {
                  margin: 10px 0; padding: 10px 14px;
                  border-left: 3px solid $accent; background: $card;
                  color: $muted; font-style: italic; border-radius: 0 12px 12px 0;
                }
                code {
                  font-family: monospace; font-size: 0.9em;
                  background: $card; padding: 2px 6px; border-radius: 6px;
                  border: 1px solid $border;
                }
                pre {
                  background: $card; padding: 14px; border-radius: 14px;
                  border: 1px solid $border; overflow-x: auto;
                }
                pre code { background: none; border: none; padding: 0; }
                ul, ol { padding-left: 22px; margin: 6px 0; }
                li { margin: 4px 0; }
                hr { border: none; border-top: 1px solid $border; margin: 16px 0; }
              </style>
            </head>
            <body>$out</body>
            </html>
        """.trimIndent()
    }

    private fun escapeHtml(input: String): String = input
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
        .replace("'", "&#39;")
}
