package com.glarry.filemanager.domain.model

/** One filter chip inside a category screen (e.g. Docs > PDF). */
data class CategoryFilterSpec(
    val key: String,
    val label: String,
    val extensions: List<String> = emptyList(),
    val pathContains: List<String> = emptyList(),
    val pathExcludes: List<String> = emptyList()
) {
    fun matches(item: StorageItem): Boolean {
        val ext = item.extension.lowercase()
        if (extensions.isNotEmpty() && ext !in extensions) return false
        val path = item.relativePath?.let { "/$it" } ?: item.path
        if (pathContains.isNotEmpty() && pathContains.none { path.contains(it, ignoreCase = true) }) return false
        if (pathExcludes.isNotEmpty() && pathExcludes.any { path.contains(it, ignoreCase = true) }) return false
        return true
    }
}

/**
 * Every section gets its OWN definition of what belongs in it. Nothing falls back to
 * "open the generic Files screen" any more.
 */
object CategorySpecs {

    private val pdf = listOf("pdf")
    private val word = listOf("doc", "docx", "odt", "rtf", "dot", "dotx")
    private val sheets = listOf("xls", "xlsx", "ods", "csv", "xlsm")
    private val slides = listOf("ppt", "pptx", "odp", "pps", "ppsx")
    private val text = listOf("txt", "md", "log")
    private val books = listOf("epub", "mobi", "azw3", "djvu", "cbz", "cbr")

    private val music = listOf("mp3", "flac", "wav", "m4a", "aac", "ogg", "opus", "wma", "amr", "m4b", "mid")
    private val ringtonePaths = listOf("/Ringtones", "/Notifications", "/Alarms")
    private val recordingPaths = listOf("Record", "Voice", "Call")

    fun title(category: FileCategory): String = when (category) {
        FileCategory.AUDIO -> "Audio"
        FileCategory.DOCUMENTS -> "Documents"
        FileCategory.ARCHIVES -> "Archives"
        FileCategory.APK -> "Apps"
        FileCategory.IMAGES -> "Images"
        FileCategory.VIDEOS -> "Videos"
        FileCategory.CODE -> "Code"
        else -> "Files"
    }

    fun filters(category: FileCategory): List<CategoryFilterSpec> = when (category) {
        FileCategory.DOCUMENTS -> listOf(
            CategoryFilterSpec("all", "All", allExtensions(FileCategory.DOCUMENTS)),
            CategoryFilterSpec("pdf", "PDF", pdf),
            CategoryFilterSpec("word", "Word", word),
            CategoryFilterSpec("sheets", "Sheets", sheets),
            CategoryFilterSpec("slides", "Slides", slides),
            CategoryFilterSpec("text", "Text", text),
            CategoryFilterSpec("books", "Books", books)
        )
        FileCategory.ARCHIVES -> listOf(
            CategoryFilterSpec("all", "All", allExtensions(FileCategory.ARCHIVES)),
            CategoryFilterSpec("zip", "ZIP", listOf("zip")),
            CategoryFilterSpec("rar", "RAR", listOf("rar")),
            CategoryFilterSpec("7z", "7Z", listOf("7z")),
            CategoryFilterSpec("tar", "TAR / GZ", listOf("tar", "gz", "tgz", "bz2", "xz"))
        )
        FileCategory.AUDIO -> listOf(
            CategoryFilterSpec("all", "All", music),
            CategoryFilterSpec("music", "Music", music, pathExcludes = ringtonePaths + recordingPaths),
            CategoryFilterSpec("recordings", "Recordings", music, pathContains = recordingPaths),
            CategoryFilterSpec("ringtones", "Ringtones", music, pathContains = ringtonePaths)
        )
        else -> listOf(CategoryFilterSpec("all", "All"))
    }

    fun allExtensions(category: FileCategory): List<String> = when (category) {
        FileCategory.DOCUMENTS -> pdf + word + sheets + slides + text + books
        FileCategory.ARCHIVES -> listOf("zip", "rar", "7z", "tar", "gz", "tgz", "bz2", "xz")
        FileCategory.AUDIO -> music
        FileCategory.APK -> listOf("apk")
        else -> emptyList()
    }
}
