package com.glarry.filemanager

import com.glarry.filemanager.data.local.TrashOperationJournal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

class TrashOperationJournalTest {
    @Test
    fun journalRoundTripsPathsWithWindowsAndUnicodeCharacters() {
        val directory = Files.createTempDirectory("glarry-trash-journal-").toFile()
        try {
            val journal = TrashOperationJournal(directory)
            val record = TrashOperationJournal.Record(
                TrashOperationJournal.Operation.TRASH,
                "operation-123",
                "family photo 📷.jpg",
                "C:\\Users\\owner\\Pictures\\family photo 📷.jpg",
                "C:\\Users\\owner\\.glarry\\trash\\operation-123_family photo 📷.jpg",
                false,
                4096,
                123456
            )
            journal.write(record)
            assertEquals(listOf(record), journal.records())
            assertTrue(journal.remove(record.id))
            assertTrue(journal.records().isEmpty())
        } finally {
            directory.deleteRecursively()
        }
    }

    @Test
    fun corruptJournalIsNotSilentlyDiscarded() {
        val directory = Files.createTempDirectory("glarry-trash-journal-corrupt-").toFile()
        try {
            File(directory, "broken.pending").writeText("not a valid operation record")
            var didThrow = false
            try { TrashOperationJournal(directory).records() } catch (_: Exception) { didThrow = true }
            assertTrue("A corrupt recovery record must stay visible as an error", didThrow)
        } finally {
            directory.deleteRecursively()
        }
    }
}
