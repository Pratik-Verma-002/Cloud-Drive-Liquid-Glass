package com.glarry.filemanager.feature.preview

import android.annotation.SuppressLint
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DesktopWindows
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FormatBold
import androidx.compose.material.icons.rounded.FormatItalic
import androidx.compose.material.icons.rounded.FormatListNumbered
import androidx.compose.material.icons.rounded.FormatSize
import androidx.compose.material.icons.rounded.Javascript
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Preview
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.WrapText
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.glarry.filemanager.core.common.FileActions
import com.glarry.filemanager.core.design.LocalGlarryPalette
import com.glarry.filemanager.core.design.liquidglass.LiquidGlassChip
import com.glarry.filemanager.core.design.liquidglass.LiquidGlassIconButton
import com.glarry.filemanager.core.design.liquidglass.LiquidGlassPreset
import com.glarry.filemanager.core.design.liquidglass.LiquidGlassSearchBar
import com.glarry.filemanager.core.design.liquidglass.LiquidGlassSegmentedTabs
import com.glarry.filemanager.core.design.liquidglass.LiquidGlassSurface
import com.glarry.filemanager.domain.model.StorageItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private const val MAX_PREVIEW_BYTES = 512 * 1024L

private enum class ReaderFont(val label: String, val family: FontFamily) {
    MONO("Mono", FontFamily.Monospace),
    SANS("Sans", FontFamily.SansSerif),
    SERIF("Serif", FontFamily.Serif)
}

/**
 * Built-in HTML / SVG / Markdown previewer & rich syntax-highlighted code/text viewer & editor.
 * - Live sandboxed WebView preview for HTML, HTM, XHTML, SVG, and Markdown files
 * - Multi-line-aware syntax highlighting with bold keywords/tags & italic comments/attributes
 * - Explicit Bold (`B`), Italic (`I`), combined Bold+Italic, Font Family (Mono/Sans/Serif),
 *   Font Size (`-`/`+`), and Dark/Light reader theme controls
 * - Edit mode with Bold/Italic selection wrapping (`<b>`/`<i>` for HTML, `**`/`*` for Markdown/text)
 */
@Composable
fun CodeViewerScreen(
    pathOrUri: String,
    displayName: String? = null,
    onClose: () -> Unit,
    onSaveToDrive: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val appPalette = LocalGlarryPalette.current

    val isContent = pathOrUri.startsWith("content://", ignoreCase = true)
    val file = remember(pathOrUri) { if (isContent) null else File(pathOrUri) }
    val title = remember(pathOrUri, displayName) {
        displayName ?: file?.name ?: Uri.parse(pathOrUri).lastPathSegment?.substringAfterLast('/') ?: "File"
    }
    val ext = remember(title) { title.substringAfterLast('.', "").lowercase() }
    val isHtml = remember(ext) { ext in StorageItem.HTML_EXTENSIONS && ext != "svg" }
    val isSvg = remember(ext) { ext == "svg" }
    val isMarkdown = remember(ext) { ext in StorageItem.MARKDOWN_EXTENSIONS }
    val supportsPreview = isHtml || isSvg || isMarkdown

    var isLoading by remember { mutableStateOf(true) }
    var content by remember { mutableStateOf("") }
    var truncated by remember { mutableStateOf(false) }
    var loadError by remember { mutableStateOf<String?>(null) }

    // 0 = Preview, 1 = Code (defaults to Preview for HTML/SVG/Markdown)
    var selectedMode by remember(supportsPreview) { mutableIntStateOf(if (supportsPreview) 0 else 1) }
    var darkReader by remember { mutableStateOf(appPalette.isDark) }
    var showLineNumbers by remember { mutableStateOf(true) }
    var wordWrap by remember { mutableStateOf(ext in setOf("txt", "md", "markdown", "log")) }
    var fontSizeSp by remember { mutableFloatStateOf(13f) }
    var readerFont by remember { mutableStateOf(if (ext in setOf("txt", "md", "markdown")) ReaderFont.SANS else ReaderFont.MONO) }
    var boldEnabled by remember { mutableStateOf(false) }
    var italicEnabled by remember { mutableStateOf(false) }
    var showStyleBar by remember { mutableStateOf(false) }

    // HTML WebView state
    var jsEnabled by remember { mutableStateOf(false) }
    var desktopMode by remember { mutableStateOf(false) }
    var reloadNonce by remember { mutableIntStateOf(0) }

    var searchOpen by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var isEditing by remember { mutableStateOf(false) }
    var editValue by remember { mutableStateOf(TextFieldValue("")) }
    var menuOpen by remember { mutableStateOf(false) }

    val theme = if (darkReader) SyntaxTheme.Dark else SyntaxTheme.Light
    val headerIconTint = if (darkReader) Color.White else Color(0xFF0F1E33)

    BackHandler {
        when {
            searchOpen -> { searchOpen = false; searchQuery = "" }
            isEditing -> { isEditing = false; editValue = TextFieldValue(content) }
            showStyleBar -> showStyleBar = false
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
        editValue = TextFieldValue(result.first)
        truncated = result.second
        loadError = result.third
        isLoading = false
    }

    val lines = remember(content) { content.split('\n') }
    val commentStarts = remember(lines, ext) {
        SyntaxHighlighter.computeBlockCommentStarts(lines, ext)
    }
    val matchCount = remember(content, searchQuery) {
        if (searchQuery.isBlank()) 0
        else Regex(Regex.escape(searchQuery), RegexOption.IGNORE_CASE).findAll(content).count()
    }
    val canEdit = file != null && file.canWrite() && !truncated && loadError == null

    fun wrapSelection(openTag: String, closeTag: String) {
        val current = editValue
        val text = current.text
        val start = current.selection.min.coerceIn(0, text.length)
        val end = current.selection.max.coerceIn(0, text.length)
        val selected = text.substring(start, end)
        val replacement = "$openTag$selected$closeTag"
        val updated = text.substring(0, start) + replacement + text.substring(end)
        val cursor = if (selected.isEmpty()) start + openTag.length else start + replacement.length
        editValue = TextFieldValue(updated, TextRange(cursor))
    }

    Scaffold(
        topBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(theme.background)
                    .statusBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                LiquidGlassSurface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(24.dp),
                    cornerRadius = 24.dp,
                    preset = LiquidGlassPreset.Chrome,
                    tintOverride = theme.bar.copy(alpha = if (darkReader) 0.88f else 0.92f),
                    useLiveBackdrop = false
                ) {
                    Column(Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            LiquidGlassIconButton(
                                icon = if (isEditing) Icons.Rounded.Close else Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = if (isEditing) "Cancel" else "Close",
                                tint = headerIconTint,
                                size = 36.dp,
                                onClick = {
                                    if (isEditing) { isEditing = false; editValue = TextFieldValue(content) }
                                    else onClose()
                                }
                            )
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    title,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = theme.text,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                val subtitle = buildString {
                                    if (isEditing) append("Editing")
                                    else {
                                        append("${lines.size} lines")
                                        if (truncated) append(" • preview")
                                        if (ext.isNotBlank()) append(" • ${ext.uppercase()}")
                                        if (supportsPreview && selectedMode == 0) append(" • Web Preview")
                                    }
                                }
                                Text(
                                    subtitle,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = theme.muted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                if (isEditing) {
                                    LiquidGlassIconButton(
                                        icon = Icons.Rounded.FormatBold,
                                        contentDescription = "Wrap bold",
                                        tint = headerIconTint,
                                        size = 34.dp,
                                        onClick = {
                                            if (isHtml || ext == "xml") wrapSelection("<b>", "</b>")
                                            else wrapSelection("**", "**")
                                        }
                                    )
                                    LiquidGlassIconButton(
                                        icon = Icons.Rounded.FormatItalic,
                                        contentDescription = "Wrap italic",
                                        tint = headerIconTint,
                                        size = 34.dp,
                                        onClick = {
                                            if (isHtml || ext == "xml") wrapSelection("<i>", "</i>")
                                            else wrapSelection("*", "*")
                                        }
                                    )
                                    LiquidGlassIconButton(
                                        icon = Icons.Rounded.Save,
                                        contentDescription = "Save",
                                        accented = true,
                                        size = 36.dp,
                                        onClick = {
                                            val target = file ?: return@LiquidGlassIconButton
                                            scope.launch {
                                                val saved = withContext(Dispatchers.IO) {
                                                    runCatching { target.writeText(editValue.text) }
                                                }
                                                saved.onSuccess {
                                                    content = editValue.text
                                                    isEditing = false
                                                    reloadNonce++
                                                    snackbar.showSnackbar("Saved $title")
                                                }.onFailure {
                                                    snackbar.showSnackbar("Save failed: ${it.message}")
                                                }
                                            }
                                        }
                                    )
                                } else {
                                    if (selectedMode == 1 || !supportsPreview) {
                                        LiquidGlassIconButton(
                                            icon = Icons.Rounded.Search,
                                            contentDescription = "Find",
                                            accented = searchOpen,
                                            tint = if (searchOpen) Color.White else headerIconTint,
                                            size = 34.dp,
                                            onClick = { searchOpen = !searchOpen; if (!searchOpen) searchQuery = "" }
                                        )
                                        LiquidGlassIconButton(
                                            icon = Icons.Rounded.FormatSize,
                                            contentDescription = "Font & Style",
                                            accented = showStyleBar,
                                            tint = if (showStyleBar) Color.White else headerIconTint,
                                            size = 34.dp,
                                            onClick = { showStyleBar = !showStyleBar }
                                        )
                                    } else {
                                        LiquidGlassIconButton(
                                            icon = Icons.Rounded.Refresh,
                                            contentDescription = "Reload preview",
                                            tint = headerIconTint,
                                            size = 34.dp,
                                            onClick = { reloadNonce++ }
                                        )
                                    }
                                    if (canEdit) {
                                        LiquidGlassIconButton(
                                            icon = Icons.Rounded.Edit,
                                            contentDescription = "Edit",
                                            tint = headerIconTint,
                                            size = 34.dp,
                                            onClick = {
                                                isEditing = true
                                                editValue = TextFieldValue(content)
                                            }
                                        )
                                    }
                                    Box {
                                        LiquidGlassIconButton(
                                            icon = Icons.Rounded.MoreVert,
                                            contentDescription = "More options",
                                            tint = headerIconTint,
                                            size = 34.dp,
                                            onClick = { menuOpen = true }
                                        )
                                        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                                            DropdownMenuItem(
                                                text = { Text(if (darkReader) "Light theme" else "Dark theme") },
                                                leadingIcon = { Icon(if (darkReader) Icons.Rounded.LightMode else Icons.Rounded.DarkMode, null) },
                                                onClick = { darkReader = !darkReader; menuOpen = false }
                                            )
                                            DropdownMenuItem(
                                                text = { Text(if (boldEnabled) "Normal weight" else "Bold font") },
                                                leadingIcon = { Icon(Icons.Rounded.FormatBold, null) },
                                                onClick = { boldEnabled = !boldEnabled; menuOpen = false }
                                            )
                                            DropdownMenuItem(
                                                text = { Text(if (italicEnabled) "Upright font" else "Italic font") },
                                                leadingIcon = { Icon(Icons.Rounded.FormatItalic, null) },
                                                onClick = { italicEnabled = !italicEnabled; menuOpen = false }
                                            )
                                            DropdownMenuItem(
                                                text = { Text(if (showLineNumbers) "Hide line numbers" else "Show line numbers") },
                                                leadingIcon = { Icon(Icons.Rounded.FormatListNumbered, null) },
                                                onClick = { showLineNumbers = !showLineNumbers; menuOpen = false }
                                            )
                                            DropdownMenuItem(
                                                text = { Text(if (wordWrap) "Disable word wrap" else "Enable word wrap") },
                                                leadingIcon = { Icon(Icons.Rounded.WrapText, null) },
                                                onClick = { wordWrap = !wordWrap; menuOpen = false }
                                            )
                                            DropdownMenuItem(
                                                text = { Text("Copy all") },
                                                leadingIcon = { Icon(Icons.Rounded.ContentCopy, null) },
                                                onClick = {
                                                    menuOpen = false
                                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                                    cm?.setPrimaryClip(ClipData.newPlainText(title, content))
                                                    scope.launch { snackbar.showSnackbar("Copied to clipboard") }
                                                }
                                            )
                                            DropdownMenuItem(
                                                text = { Text("Open with…") },
                                                leadingIcon = { Icon(Icons.AutoMirrored.Rounded.OpenInNew, null) },
                                                onClick = {
                                                    menuOpen = false
                                                    if (file != null) FileActions.open(context, file)
                                                    else FileActions.openUri(context, Uri.parse(pathOrUri), if (isHtml) "text/html" else "text/plain", title)
                                                }
                                            )
                                            if (onSaveToDrive != null) {
                                                DropdownMenuItem(
                                                    text = { Text("Save to Google Drive") },
                                                    leadingIcon = { Icon(Icons.Rounded.CloudUpload, null) },
                                                    onClick = {
                                                        menuOpen = false
                                                        onSaveToDrive()
                                                    }
                                                )
                                            }
                                            DropdownMenuItem(
                                                text = { Text("Share file") },
                                                leadingIcon = { Icon(Icons.Rounded.Share, null) },
                                                onClick = {
                                                    menuOpen = false
                                                    if (file != null) FileActions.share(context, listOf(file))
                                                    else FileActions.shareUris(context, listOf(Uri.parse(pathOrUri)), listOf(if (isHtml) "text/html" else "text/plain"))
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Preview | Code switcher for HTML, SVG, and Markdown files
                        if (supportsPreview && !isEditing) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 10.dp, end = 10.dp, bottom = 10.dp)
                            ) {
                                LiquidGlassSegmentedTabs(
                                    tabs = listOf(if (isSvg) "Image Preview" else "Preview", "Code"),
                                    selectedIndex = selectedMode,
                                    onSelect = { selectedMode = it },
                                    leadingIcon = { idx, _ ->
                                        if (idx == 0) Icons.Rounded.Preview else Icons.Rounded.Code
                                    }
                                )
                            }
                        }

                        // Search bar for Code mode
                        AnimatedVisibility(visible = searchOpen && !isEditing && (selectedMode == 1 || !supportsPreview)) {
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .padding(start = 10.dp, end = 10.dp, bottom = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                LiquidGlassSearchBar(
                                    query = searchQuery,
                                    onQueryChange = { searchQuery = it },
                                    placeholder = "Find in file…",
                                    modifier = Modifier.weight(1f)
                                )
                                if (searchQuery.isNotBlank()) {
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        "$matchCount",
                                        color = theme.keyword,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }

                        // Font & Style bar: Bold (B), Italic (I), Mono/Sans/Serif, Size (-/+), Wrap, Theme
                        AnimatedVisibility(visible = showStyleBar && !isEditing && (selectedMode == 1 || !supportsPreview)) {
                            LazyRow(
                                contentPadding = PaddingValues(start = 10.dp, end = 10.dp, bottom = 10.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                item {
                                    LiquidGlassChip(
                                        label = "B",
                                        selected = boldEnabled,
                                        leadingIcon = Icons.Rounded.FormatBold,
                                        onClick = { boldEnabled = !boldEnabled }
                                    )
                                }
                                item {
                                    LiquidGlassChip(
                                        label = "I",
                                        selected = italicEnabled,
                                        leadingIcon = Icons.Rounded.FormatItalic,
                                        onClick = { italicEnabled = !italicEnabled }
                                    )
                                }
                                ReaderFont.values().forEach { font ->
                                    item(key = font.name) {
                                        LiquidGlassChip(
                                            label = font.label,
                                            selected = readerFont == font,
                                            onClick = { readerFont = font }
                                        )
                                    }
                                }
                                item {
                                    LiquidGlassIconButton(
                                        icon = Icons.Rounded.Remove,
                                        contentDescription = "Smaller font",
                                        tint = headerIconTint,
                                        size = 32.dp,
                                        onClick = { fontSizeSp = (fontSizeSp - 1f).coerceAtLeast(10f) }
                                    )
                                }
                                item {
                                    Text(
                                        "${fontSizeSp.toInt()}sp",
                                        color = theme.text,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                item {
                                    LiquidGlassIconButton(
                                        icon = Icons.Rounded.Add,
                                        contentDescription = "Larger font",
                                        tint = headerIconTint,
                                        size = 32.dp,
                                        onClick = { fontSizeSp = (fontSizeSp + 1f).coerceAtMost(24f) }
                                    )
                                }
                                item {
                                    LiquidGlassChip(
                                        label = if (darkReader) "Dark" else "Light",
                                        selected = false,
                                        leadingIcon = if (darkReader) Icons.Rounded.DarkMode else Icons.Rounded.LightMode,
                                        onClick = { darkReader = !darkReader }
                                    )
                                }
                            }
                        }

                        // HTML / Markdown preview quick toolbar
                        AnimatedVisibility(visible = supportsPreview && selectedMode == 0 && !isEditing) {
                            LazyRow(
                                contentPadding = PaddingValues(start = 10.dp, end = 10.dp, bottom = 10.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (isHtml) {
                                    item {
                                        LiquidGlassChip(
                                            label = if (jsEnabled) "JS: ON" else "JS: OFF",
                                            selected = jsEnabled,
                                            leadingIcon = Icons.Rounded.Javascript,
                                            onClick = { jsEnabled = !jsEnabled; reloadNonce++ }
                                        )
                                    }
                                    item {
                                        LiquidGlassChip(
                                            label = if (desktopMode) "Desktop" else "Mobile",
                                            selected = desktopMode,
                                            leadingIcon = if (desktopMode) Icons.Rounded.DesktopWindows else Icons.Rounded.PhoneAndroid,
                                            onClick = { desktopMode = !desktopMode; reloadNonce++ }
                                        )
                                    }
                                }
                                item {
                                    LiquidGlassChip(
                                        label = if (darkReader) "Dark" else "Light",
                                        selected = false,
                                        leadingIcon = if (darkReader) Icons.Rounded.DarkMode else Icons.Rounded.LightMode,
                                        onClick = { darkReader = !darkReader }
                                    )
                                }
                                item {
                                    LiquidGlassChip(
                                        label = "Open external",
                                        selected = false,
                                        leadingIcon = Icons.AutoMirrored.Rounded.OpenInNew,
                                        onClick = {
                                            if (file != null) FileActions.open(context, file)
                                            else FileActions.openUri(context, Uri.parse(pathOrUri), if (isHtml) "text/html" else "text/plain", title)
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        snackbarHost = { SnackbarHost(snackbar, modifier = Modifier.navigationBarsPadding()) },
        containerColor = theme.background
    ) { padding ->
        Box(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .navigationBarsPadding()
                .background(theme.background)
        ) {
            when {
                isLoading -> CircularProgressIndicator(
                    color = theme.keyword,
                    modifier = Modifier.align(Alignment.Center)
                )
                loadError != null -> Text(
                    loadError.orEmpty(),
                    color = Color(0xFFFF8A80),
                    modifier = Modifier.align(Alignment.Center).padding(24.dp)
                )
                isEditing -> BasicTextField(
                    value = editValue,
                    onValueChange = { editValue = it },
                    textStyle = TextStyle(
                        color = theme.text,
                        fontFamily = readerFont.family,
                        fontWeight = if (boldEnabled) FontWeight.Bold else FontWeight.Normal,
                        fontStyle = if (italicEnabled) FontStyle.Italic else FontStyle.Normal,
                        fontSize = fontSizeSp.sp,
                        lineHeight = (fontSizeSp + 7f).sp
                    ),
                    cursorBrush = SolidColor(theme.keyword),
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(14.dp)
                )
                supportsPreview && selectedMode == 0 -> {
                    val htmlPayload = remember(content, isSvg, isMarkdown, darkReader) {
                        when {
                            isSvg -> SyntaxHighlighter.wrapSvgForPreview(content, darkReader)
                            isMarkdown -> SyntaxHighlighter.markdownToHtml(content, darkReader)
                            else -> content
                        }
                    }
                    val baseUrl = remember(file) {
                        file?.parentFile?.toURI()?.toString()
                    }
                    HtmlPreviewPane(
                        html = htmlPayload,
                        baseUrl = baseUrl,
                        jsEnabled = jsEnabled && isHtml,
                        desktopMode = desktopMode,
                        allowLocalFileAccess = file != null && isHtml,
                        reloadNonce = reloadNonce
                    )
                }
                else -> {
                    val hScroll = rememberScrollState()
                    val rowMod = if (wordWrap) Modifier.fillMaxWidth() else Modifier.horizontalScroll(hScroll)
                    val baseWeight = if (boldEnabled) FontWeight.Bold else FontWeight.Normal
                    val baseStyle = if (italicEnabled) FontStyle.Italic else FontStyle.Normal
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .then(rowMod)
                            .padding(vertical = 8.dp)
                    ) {
                        itemsIndexed(lines, key = { idx, _ -> idx }) { index, rawLine ->
                            val (inSlash, inHtml) = commentStarts.getOrElse(index) { false to false }
                            val highlighted = remember(rawLine, ext, searchQuery, theme, inSlash, inHtml) {
                                SyntaxHighlighter.highlightLine(
                                    line = rawLine,
                                    ext = ext,
                                    search = searchQuery,
                                    theme = theme,
                                    startsInSlashComment = inSlash,
                                    startsInHtmlComment = inHtml
                                )
                            }
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 1.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                if (showLineNumbers) {
                                    Text(
                                        text = (index + 1).toString(),
                                        color = theme.muted,
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = (fontSizeSp - 1f).coerceAtLeast(9f).sp,
                                        lineHeight = (fontSizeSp + 6f).sp,
                                        modifier = Modifier.widthIn(min = 34.dp).padding(end = 10.dp)
                                    )
                                }
                                Text(
                                    text = highlighted,
                                    color = theme.text,
                                    fontFamily = readerFont.family,
                                    fontWeight = baseWeight,
                                    fontStyle = baseStyle,
                                    fontSize = fontSizeSp.sp,
                                    lineHeight = (fontSizeSp + 6f).sp,
                                    softWrap = wordWrap
                                )
                            }
                        }
                        if (truncated) {
                            item(key = "truncated") {
                                Spacer(Modifier.height(12.dp))
                                Text(
                                    "… File truncated at 512 KB for smooth viewing.",
                                    color = theme.number,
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

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun HtmlPreviewPane(
    html: String,
    baseUrl: String?,
    jsEnabled: Boolean,
    desktopMode: Boolean,
    allowLocalFileAccess: Boolean,
    reloadNonce: Int
) {
    val context = LocalContext.current
    var progress by remember { mutableIntStateOf(0) }
    var isPageLoading by remember { mutableStateOf(false) }

    val webView = remember {
        WebView(context).apply {
            setBackgroundColor(android.graphics.Color.TRANSPARENT)
            settings.apply {
                allowUniversalAccessFromFileURLs = false
                allowFileAccessFromFileURLs = false
                allowContentAccess = false
                mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                builtInZoomControls = true
                displayZoomControls = false
                loadWithOverviewMode = true
                domStorageEnabled = true
                defaultTextEncodingName = "UTF-8"
            }
            webViewClient = object : WebViewClient() {
                override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                    isPageLoading = true
                }
                override fun onPageFinished(view: WebView?, url: String?) {
                    isPageLoading = false
                }
                override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                    val uri = request?.url ?: return true
                    val scheme = uri.scheme?.lowercase().orEmpty()
                    return when {
                        scheme == "http" || scheme == "https" -> {
                            runCatching {
                                context.startActivity(Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                            }
                            true
                        }
                        scheme == "about" || scheme == "data" -> false
                        else -> true
                    }
                }
            }
            webChromeClient = object : WebChromeClient() {
                override fun onProgressChanged(view: WebView?, newProgress: Int) {
                    progress = newProgress
                }
            }
        }
    }

    DisposableEffect(webView) {
        onDispose {
            runCatching {
                webView.stopLoading()
                webView.clearHistory()
                webView.destroy()
            }
        }
    }

    Box(Modifier.fillMaxSize()) {
        AndroidView(
            factory = { webView },
            update = { view ->
                view.settings.javaScriptEnabled = jsEnabled
                view.settings.allowFileAccess = allowLocalFileAccess
                view.settings.useWideViewPort = desktopMode
                view.settings.loadWithOverviewMode = true
                val tagKey = "$reloadNonce|$jsEnabled|$desktopMode|${html.hashCode()}|$baseUrl"
                if (view.tag != tagKey) {
                    view.tag = tagKey
                    view.loadDataWithBaseURL(baseUrl, html, "text/html", "UTF-8", null)
                }
            },
            modifier = Modifier.fillMaxSize()
        )
        if (isPageLoading && progress in 1..99) {
            LinearProgressIndicator(
                progress = { progress / 100f },
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .height(3.dp)
                    .clip(RoundedCornerShape(999.dp))
            )
        }
    }
}
