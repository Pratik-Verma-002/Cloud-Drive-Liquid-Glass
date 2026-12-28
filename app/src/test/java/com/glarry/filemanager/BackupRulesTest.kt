package com.glarry.filemanager

import com.glarry.filemanager.data.backup.BackupCategory
import com.glarry.filemanager.data.backup.BackupRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupRulesTest {
    @Test fun retryUsesSameId() {
        assertEquals(BackupRules.operationId("job", "file"), BackupRules.operationId("job", "file"))
        assertNotEquals(BackupRules.operationId("job", "file"), BackupRules.operationId("other", "file"))
        assertNotEquals(BackupRules.operationId("job", "file"), BackupRules.operationId("job", "other"))
    }

    @Test fun matchingCopyRequiresChecksumAndSize() {
        assertTrue(BackupRules.matchesCopy("abc", 12, "ABC", 12))
        assertFalse(BackupRules.matchesCopy("abc", 12, "abc", 11))
        assertFalse(BackupRules.matchesCopy("abc", 12, "def", 12))
        assertFalse(BackupRules.matchesCopy("abc", 12, null, 12))
        assertFalse(BackupRules.matchesCopy("abc", 12, "abc", null))
    }

    @Test fun unknownSourceSizeStillRequiresRemoteSize() {
        assertTrue(BackupRules.matchesCopy("abc", -1, "abc", 100))
        assertFalse(BackupRules.matchesCopy("", -1, "", 100))
    }

    @Test fun classifiesSmartBackupFoldersAndSkipsJunk() {
        assertEquals(BackupCategory.IMAGES, BackupRules.classify("IMG_2026.jpg", "image/jpeg", "DCIM/Camera"))
        assertEquals(BackupCategory.SCREENSHOTS, BackupRules.classify("Screenshot_2026.png", "image/png", "Pictures/Screenshots"))
        assertEquals(BackupCategory.VIDEOS, BackupRules.classify("clip.mp4", "video/mp4", "DCIM/Camera"))
        assertEquals(BackupCategory.MUSIC, BackupRules.classify("track.mp3", "audio/mpeg", "Music"))
        assertEquals(BackupCategory.PDFS, BackupRules.classify("ticket.pdf", "application/pdf", "Download"))
        assertEquals(BackupCategory.DOCS, BackupRules.classify("notes.docx", "", "Documents"))
        assertEquals(BackupCategory.APPS, BackupRules.classify("glarry.apk", "", "Download"))
        assertEquals(BackupCategory.ARCHIVES, BackupRules.classify("pack.zip", "application/zip", "Download"))
        assertNull(BackupRules.classify("pack.zip", "application/zip", "Download", includeArchives = false))
        assertNull(BackupRules.classify(".nomedia", "", "DCIM"))
        assertNull(BackupRules.classify("thumb.jpg", "image/jpeg", "DCIM/.thumbnails"))
        assertNull(BackupRules.classify("secret.png", "image/png", "Android/data/com.example"))
        assertNull(BackupRules.classify("data.bin", "application/octet-stream", "Download"))
    }
}
