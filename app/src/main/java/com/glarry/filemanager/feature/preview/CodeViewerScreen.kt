package com.glarry.filemanager.feature.preview

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FormatListNumbered
import androidx.compose.material.icons.rounded.FormatSize
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.WrapText
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.glarry.filemanager.core.common.FileActions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private const val MAX_PREVIEW_BYTES = 512 * 1024L

private val CODE_BG = Color(0xFF060B16)
private val CODE_BAR = Color(0xFF0E1A30)
private val CODE_TEXT = Color(0xFFE2EEFA)
private val CODE_MUTED = Color(0xFF647A96)
private val SYNTAX_KEYWORD = Color(0xFF38BDF8)
private val SYNTAX_STRING = Color(0xFF34D399)
private val SYNTAX_COMMENT = Color(0xFF566E8F)
private val SYNTAX_NUMBER = Color(0xFFFBBF24)
private val SYNTAX_TAG = Color(0xFF818CF8)
private val MATCH_HIGHLIGHT = Color(0xFF0E4D6B)

private val KEYWORDS = setOf(
    "fun", "val", "var", "class", "interface", "object", "data", "sealed", "enum", "override",
    "private", "public", "internal", "protected", "suspend", "return", "if", "else", "when",
    "for", "while", "do", "try", "catch", "finally", "import", "package", "true", "false",
    "null", "is", "in", "as", "new", "static", "final", "void", "def", "lambda", "async",
    "await", "function", "const", "let", "export", "from", "switch", "case", "break",
    "continue", "struct", "impl", "fn", "pub", "use", "mod", "match", "mut", "type", "SELECT",
    "FROM", "WHERE", "INSERT", "UPDATE", "DELETE", "CREATE", "TABLE"
)

private val TOKEN_REGEX = Regex(
    """(//.*$|#[^\n]*$|"(\\.|[^"\\])*"|'(\\.|[^'\\])*'|</?[\w:.-]+|\b\d+(\.\d+)?\b|\b[A-Za-z_]\w*\b)"""
)

private fun highlightLine(line: String, search: String, isXmlOrHtml: Boolean): AnnotatedString {
    return buildAnnotatedString {
        append(line)
        TOKEN_REGEX.findAll(line).forEach { match ->
            val token = match.value
            val color = when {
                token.startsWith("//") || token.startsWith("#") -> SYNTAX_COMMENT
                token.startsWith("\"") || token.startsWith("'") -> SYNTAX_STRING
                isXmlOrHtml && (token.startsWith("<")) -> SYNTAX_TAG
                token[0].isDigit() -> SYNTAX_NUMBER
                token in KEYWORDS -> SYNTAX_KEYWORD
                else -> null
            }
            if (color != null) {
                addStyle(SpanStyle(color = color), match.range.first, match.range.last + 1)
            }
        }
        if (search.isNotBlank()) {
            val lowerLine = line.lowercase()
            val lowerQuery = search.lowercase()
            var start = 0
            while (true) {
                val idx = lowerLine.indexOf(lowerQuery, start)
                if (idx < 0) break
                addStyle(
                    SpanStyle(background = MATCH_HIGHLIGHT, color = Color.White, fontWeight = FontWeight.Bold),
                    idx,
                    idx + lowerQuery.length
                )
                start = idx + lowerQuery.length
            }
        }
    }
}

/**
 * Syntax-colored code & text viewer/editor for local files and content:// URIs.
 * Features line numbers, search, word wrap, font size toggle, copy, share, and save.
 */
@Composable
fun CodeViewerScreen(
    pathOrUri: String,
    displayName: String? = null,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }

    val isContent = pathOrUri.startsWith("content://", ignoreCase = true)
    val file = remember(pathOrUri) { if (isContent) null else File(pathOrUri) }
    val title = remember(pathOrUri, displayName) {
        displayName ?: file?.name ?: Uri.parse(pathOrUri).lastPathSegment?.substringAfterLast('/') ?: "File"
    }
    val ext = remember(title) { title.substringAfterLast('.', "").lowercase() }
    val isXmlOrHtml = ext in setOf("xml", "html", "htm", "svg")

    var isLoading by remember { mutableStateOf(true) }
    var content by remember { mutableStateOf("") }
    var truncated by remember { mutableStateOf(false) }
    var loadError by remember { mutableStateOf<String?>(null) }

    var showLineNumbers by remember { mutableStateOf(true) }
    var wordWrap by remember { mutableStateOf(false) }
    var fontSizeSp by remember { mutableFloatStateOf(13f) }
    var searchOpen by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var isEditing by remember { mutableStateOf(false) }
    var editBuffer by remember { mutableStateOf("") }
    var fontMenuOpen by remember { mutableStateOf(false) }

    BackHandler {
        when {
            searchOpen -> { searchOpen = false; searchQuery = "" }
            isEditing -> { isEditing = false; editBuffer = content }
            else -> onClose()
        }
    }

    LaunchedEffect(pathOrUri) {
        isLoading = true
        loadError = null
        val result = withContext(Dispatchers.IO) {
            try {
                if (file != null) {
                    if (!file.exists() || !file.canRead()) throw IllegalStateException("File cannot be read")
                    val tooBig = file.length() > MAX_PREVIEW_BYTES
                    val text = if (tooBig) {
                        file.inputStream().bufferedReader().use { reader ->
                            val buf = CharArray(MAX_PREVIEW_BYTES.toInt())
                            val read = reader.read(buf)
                            if (read > 0) String(buf, 0, read) else ""
                        }
                    } else file.readText()
                    Triple(text, tooBig, null)
                } else {
                    val stream = context.contentResolver.openInputStream(Uri.parse(pathOrUri))
                        ?: throw IllegalStateException("Could not open content URI")
                    val text = stream.bufferedReader().use { reader ->
                        val buf = CharArray(MAX_PREVIEW_BYTES.toInt())
                        val read = reader.read(buf)
                        if (read > 0) String(buf, 0, read) else ""
                    }
                    Triple(text, text.length >= MAX_PREVIEW_BYTES.toInt(), null)
                }
            } catch (e: Exception) {
                Triple("", false, e.message ?: "Failed to read file")
            }
        }
        content = result.first
        editBuffer = result.first
        truncated = result.second
        loadError = result.third
        isLoading = false
    }

    val lines = remember(content) { content.split('\n') }
    val matchCount = remember(content, searchQuery) {
        if (searchQuery.isBlank()) 0
        else Regex(Regex.escape(searchQuery), RegexOption.IGNORE_CASE).findAll(content).count()
    }
    val canEdit = file != null && file.canWrite() && !truncated && loadError == null

    Scaffold(
        topBar = {
            Surface(color = CODE_BAR, modifier = Modifier.fillMaxWidth()) {
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = {
                            if (isEditing) { isEditing = false; editBuffer = content }
                            else onClose()
                        }) {
                            Icon(
                                if (isEditing) Icons.Rounded.Close else Icons.AutoMirrored.Rounded.ArrowBack,
                                "Close",
                                tint = Color.White
                            )
                        }
                        Column(Modifier.weight(1f)) {
                            Text(
                                title,
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.White,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                if (isEditing) "Editing" else "${lines.size} lines${if (truncated) " • preview" else ""}${if (ext.isNotBlank()) " • ${ext.uppercase()}" else ""}",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFF9CA3AF)
                            )
                        }
                        if (isEditing) {
                            IconButton(onClick = {
                                val target = file ?: return@IconButton
                                scope.launch {
                                    val saved = withContext(Dispatchers.IO) {
                                        runCatching { target.writeText(editBuffer) }
                                    }
                                    saved.onSuccess {
                                        content = editBuffer
                                        isEditing = false
                                        snackbar.showSnackbar("Saved $title")
                                    }.onFailure {
                                        snackbar.showSnackbar("Save failed: ${it.message}")
                                    }
                                }
                            }) {
                                Icon(Icons.Rounded.Save, "Save", tint = Color(0xFF8AB4F8))
                            }
                        } else {
                            IconButton(onClick = { searchOpen = !searchOpen; if (!searchOpen) searchQuery = "" }) {
                                Icon(Icons.Rounded.Search, "Find", tint = if (searchOpen) Color(0xFF8AB4F8) else Color.White)
                            }
                            if (canEdit) {
                                IconButton(onClick = { isEditing = true; editBuffer = content }) {
                                    Icon(Icons.Rounded.Edit, "Edit", tint = Color.White)
                                }
                            }
                            IconButton(onClick = { showLineNumbers = !showLineNumbers }) {
                                Icon(
                                    Icons.Rounded.FormatListNumbered,
                                    "Line numbers",
                                    tint = if (showLineNumbers) Color(0xFF8AB4F8) else Color(0xFF9CA3AF)
                                )
                            }
                            IconButton(onClick = { wordWrap = !wordWrap }) {
                                Icon(
                                    Icons.Rounded.WrapText,
                                    "Word wrap",
                                    tint = if (wordWrap) Color(0xFF8AB4F8) else Color(0xFF9CA3AF)
                                )
                            }
                            Box {
                                IconButton(onClick = { fontMenuOpen = true }) {
                                    Icon(Icons.Rounded.FormatSize, "Font size", tint = Color.White)
                                }
                                DropdownMenu(expanded = fontMenuOpen, onDismissRequest = { fontMenuOpen = false }) {
                                    listOf(11f to "Small (11sp)", 13f to "Normal (13sp)", 15f to "Large (15sp)", 18f to "XL (18sp)").forEach { (sz, lbl) ->
                                        DropdownMenuItem(text = { Text(lbl) }, onClick = { fontSizeSp = sz; fontMenuOpen = false })
                                    }
                                    DropdownMenuItem(
                                        text = { Text("Copy all") },
                                        leadingIcon = { Icon(Icons.Rounded.ContentCopy, null) },
                                        onClick = {
                                            fontMenuOpen = false
                                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                            cm?.setPrimaryClip(ClipData.newPlainText(title, content))
                                            scope.launch { snackbar.showSnackbar("Copied to clipboard") }
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Share file") },
                                        leadingIcon = { Icon(Icons.Rounded.Share, null) },
                                        onClick = {
                                            fontMenuOpen = false
                                            if (file != null) FileActions.share(context, listOf(file))
                                            else FileActions.shareUris(context, listOf(Uri.parse(pathOrUri)), listOf("text/plain"))
                                        }
                                    )
                                }
                            }
                        }
                    }

                    AnimatedVisibility(searchOpen && !isEditing) {
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                placeholder = { Text("Find in file…", color = Color(0xFF9CA3AF)) },
                                singleLine = true,
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedTextColor = Color.White,
                                    unfocusedTextColor = Color.White,
                                    focusedBorderColor = Color(0xFF8AB4F8),
                                    unfocusedBorderColor = Color(0xFF374151)
                                ),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f)
                            )
                            if (searchQuery.isNotBlank()) {
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    "$matchCount",
                                    color = Color(0xFF8AB4F8),
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                        }
                    }
                }
            }
        },
        snackbarHost = { SnackbarHost(snackbar) },
        containerColor = CODE_BG
    ) { padding ->
        Box(
            Modifier.fillMaxSize().padding(padding).background(CODE_BG)
        ) {
            when {
                isLoading -> CircularProgressIndicator(
                    color = Color(0xFF8AB4F8),
                    modifier = Modifier.align(Alignment.Center)
                )
                loadError != null -> Text(
                    loadError.orEmpty(),
                    color = Color(0xFFFFB4AB),
                    modifier = Modifier.align(Alignment.Center).padding(24.dp)
                )
                isEditing -> BasicTextField(
                    value = editBuffer,
                    onValueChange = { editBuffer = it },
                    textStyle = TextStyle(
                        color = CODE_TEXT,
                        fontFamily = FontFamily.Monospace,
                        fontSize = fontSizeSp.sp,
                        lineHeight = (fontSizeSp + 6f).sp
                    ),
                    cursorBrush = SolidColor(Color(0xFF8AB4F8)),
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(14.dp)
                )
                else -> {
                    val hScroll = rememberScrollState()
                    val rowMod = if (wordWrap) Modifier.fillMaxWidth() else Modifier.horizontalScroll(hScroll)
                    LazyColumn(
                        modifier = Modifier.fillMaxSize().then(rowMod).padding(vertical = 8.dp)
                    ) {
                        itemsIndexed(lines, key = { idx, _ -> idx }) { index, rawLine ->
                            val highlighted = remember(rawLine, searchQuery, isXmlOrHtml) {
                                highlightLine(rawLine, searchQuery, isXmlOrHtml)
                            }
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 1.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                if (showLineNumbers) {
                                    Text(
                                        text = (index + 1).toString(),
                                        color = CODE_MUTED,
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = (fontSizeSp - 1f).coerceAtLeast(9f).sp,
                                        lineHeight = (fontSizeSp + 5f).sp,
                                        modifier = Modifier.widthIn(min = 34.dp).padding(end = 10.dp)
                                    )
                                }
                                Text(
                                    text = highlighted,
                                    color = CODE_TEXT,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = fontSizeSp.sp,
                                    lineHeight = (fontSizeSp + 5f).sp,
                                    softWrap = wordWrap
                                )
                            }
                        }
                        if (truncated) {
                            item(key = "truncated") {
                                Spacer(Modifier.height(12.dp))
                                Text(
                                    "… File truncated at 512 KB for smooth viewing.",
                                    color = SYNTAX_NUMBER,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 12.sp,
                                    modifier = Modifier.padding(16.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
