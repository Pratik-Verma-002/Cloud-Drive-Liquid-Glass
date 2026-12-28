package com.glarry.filemanager.core.common

/** Formats long filesystem or Drive paths so the UI never overflows or hides the target folder. */
object PathFormatters {

    /**
     * Compactly summarizes a path string (e.g. for Duplicate rows or subtitles).
     * Example: "/storage/emulated/0/Android/media/com.whatsapp/WhatsApp/Docs/file.pdf"
     *       -> "Internal / … / WhatsApp / Docs / file.pdf"
     */
    fun compactPath(raw: String, maxSegments: Int = 3): String {
        if (raw.isBlank()) return ""
        val normalized = raw
            .replace("/storage/emulated/0", "Internal")
            .replace("/sdcard", "Internal")
            .trim('/')
        val parts = normalized.split('/').filter { it.isNotBlank() }
        if (parts.size <= maxSegments + 1) return parts.joinToString(" / ")
        return "${parts.first()} / … / ${parts.takeLast(maxSegments).joinToString(" / ")}"
    }

    /**
     * Formats a breadcrumb trail for compact one-line display (e.g. Share bottom bar),
     * always preserving the destination folder name at the end.
     */
    fun compactTrail(segments: List<String>, maxChars: Int = 42): String {
        if (segments.isEmpty()) return ""
        val joined = segments.joinToString(" / ")
        if (joined.length <= maxChars || segments.size <= 2) return joined
        val tail = segments.last()
        val parent = segments[segments.lastIndex - 1]
        val twoTail = "… / $parent / $tail"
        return if (twoTail.length <= maxChars) twoTail else "… / $tail"
    }

    /** Returns at most the last [maxSegments] folder names for tight row subtitles. */
    fun compactFolder(raw: String, maxSegments: Int = 2): String {
        val parts = raw.trim('/').split('/').filter { it.isNotBlank() }
        if (parts.isEmpty()) return ""
        if (parts.size <= maxSegments) return parts.joinToString("/")
        return "…/${parts.takeLast(maxSegments).joinToString("/")}"
    }
}
