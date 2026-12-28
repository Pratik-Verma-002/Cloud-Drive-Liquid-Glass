package com.glarry.filemanager

import com.glarry.filemanager.domain.model.FileCategory
import com.glarry.filemanager.domain.model.ConflictResolution
import com.glarry.filemanager.domain.model.FileSortField
import com.glarry.filemanager.domain.model.SortDirection
import com.glarry.filemanager.domain.model.StorageItem
import com.glarry.filemanager.domain.model.StorageProviderType
import com.glarry.filemanager.domain.operations.ClipboardAction
import com.glarry.filemanager.domain.operations.ClipboardManager
import com.glarry.filemanager.domain.operations.FileOperationManager
import kotlinx.coroutines.runBlocking
import java.io.File
import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FileOperationTest {

    @Test
    fun testFileCategoryResolution() {
        assertEquals(
            FileCategory.IMAGES,
            StorageItem.resolveCategory("image/jpeg", "jpg", false)
        )
        assertEquals(
            FileCategory.VIDEOS,
            StorageItem.resolveCategory("video/mp4", "mp4", false)
        )
        assertEquals(
            FileCategory.CODE,
            StorageItem.resolveCategory("text/x-kotlin", "kt", false)
        )
        assertEquals(
            FileCategory.ARCHIVES,
            StorageItem.resolveCategory("application/zip", "zip", false)
        )
        assertEquals(
            FileCategory.APK,
            StorageItem.resolveCategory("application/vnd.android.package-archive", "apk", false)
        )
    }

    @Test
    fun testClipboardCopyAndClear() {
        val testItem = StorageItem(
            id = "test_1",
            provider = StorageProviderType.LOCAL,
            name = "report.pdf",
            path = "/storage/emulated/0/Download/report.pdf",
            uriString = "file:///storage/emulated/0/Download/report.pdf",
            mimeType = "application/pdf",
            extension = "pdf",
            size = 1024L,
            modifiedAt = 1000L,
            isDirectory = false
        )

        ClipboardManager.copy(listOf(testItem))
        val state = ClipboardManager.state.value
        assertTrue(state.isActive)
        assertEquals(ClipboardAction.COPY, state.action)
        assertEquals(1, state.items.size)

        ClipboardManager.clear()
        assertFalse(ClipboardManager.state.value.isActive)
        assertTrue(ClipboardManager.state.value.items.isEmpty())
    }

    @Test
    fun testClipboardCut() {
        val testItem = StorageItem(
            id = "test_2",
            provider = StorageProviderType.LOCAL,
            name = "source.kt",
            path = "/storage/emulated/0/source.kt",
            uriString = "file:///storage/emulated/0/source.kt",
            mimeType = "text/x-kotlin",
            extension = "kt",
            size = 2048L,
            modifiedAt = 2000L,
            isDirectory = false
        )

        ClipboardManager.cut(listOf(testItem))
        val state = ClipboardManager.state.value
        assertTrue(state.isActive)
        assertEquals(ClipboardAction.CUT, state.action)
        assertEquals(1, state.items.size)
    }

    @Test
    fun recursiveCopyPreservesHiddenAndEmptyDirectoriesAndContents() = runBlocking {
        withTempDirectory { root ->
            val source = File(root, "source").apply { mkdir() }
            File(source, ".hidden").writeText("hidden payload")
            File(source, "empty").mkdir()
            File(source, "nested").mkdir()
            File(source, "nested/data.bin").writeBytes(ByteArray(8192) { (it % 251).toByte() })
            val destination = File(root, "destination").apply { mkdir() }

            val result = FileOperationManager().copyItem(source, destination)

            assertTrue(result.isSuccess)
            val copy = result.getOrThrow()
            assertEquals(File(source, ".hidden").readText(), File(copy, ".hidden").readText())
            assertEquals(File(source, "nested/data.bin").readBytes().toList(), File(copy, "nested/data.bin").readBytes().toList())
            assertTrue(File(copy, "empty").isDirectory)
        }
    }

    @Test
    fun failedCopyLeavesSourceAndDoesNotClaimSuccess() = runBlocking {
        withTempDirectory { root ->
            val source = File(root, "important.txt").apply { writeText("keep me") }
            val destinationIsAFile = File(root, "not-a-directory").apply { writeText("existing data") }

            val result = FileOperationManager().copyItem(source, destinationIsAFile)

            assertTrue(result.isFailure)
            assertTrue(source.exists())
            assertEquals("keep me", source.readText())
            assertEquals("existing data", destinationIsAFile.readText())
        }
    }

    @Test
    fun skippedMoveConflictKeepsOriginalAndExistingDestination() = runBlocking {
        withTempDirectory { root ->
            val sourceDir = File(root, "source-dir").apply { mkdir() }
            val source = File(sourceDir, "same.txt").apply { writeText("original") }
            val destination = File(root, "destination").apply { mkdir() }
            val existing = File(destination, source.name).apply { writeText("destination data") }

            val result = FileOperationManager().moveItem(
                source,
                destination,
                ConflictResolution.SKIP
            )

            assertTrue(result.isFailure)
            assertEquals("original", source.readText())
            assertEquals("destination data", existing.readText())
        }
    }

    @Test
    fun keepBothDoesNotOverwriteDestination() = runBlocking {
        withTempDirectory { root ->
            val source = File(root, "same.txt").apply { writeText("source data") }
            val destination = File(root, "destination").apply { mkdir() }
            val existing = File(destination, source.name).apply { writeText("keep this") }

            val result = FileOperationManager().copyItem(source, destination)

            assertTrue(result.isSuccess)
            assertEquals("keep this", existing.readText())
            assertEquals("source data", result.getOrThrow().readText())
            assertFalse(existing == result.getOrThrow())
        }
    }

    @Test
    fun replaceOnlyPublishesVerifiedNewContents() = runBlocking {
        withTempDirectory { root ->
            val sourceDir = File(root, "source").apply { mkdir() }
            File(sourceDir, "item.txt").writeText("new contents")
            val destination = File(root, "destination").apply { mkdir() }
            val existingDir = File(destination, sourceDir.name).apply { mkdir() }
            File(existingDir, "old.txt").writeText("old contents")

            val result = FileOperationManager().copyItem(
                sourceDir,
                destination,
                ConflictResolution.REPLACE
            )

            assertTrue(result.isSuccess)
            assertEquals("new contents", File(result.getOrThrow(), "item.txt").readText())
            assertFalse(File(result.getOrThrow(), "old.txt").exists())
        }
    }

    @Test
    fun directoryCannotBeCopiedIntoItself() = runBlocking {
        withTempDirectory { root ->
            val source = File(root, "folder").apply { mkdir() }
            File(source, "keep.txt").writeText("still here")

            val result = FileOperationManager().copyItem(source, File(source, "child"))

            assertTrue(result.isFailure)
            assertEquals("still here", File(source, "keep.txt").readText())
            assertFalse(File(source, "child").exists())
        }
    }

    @Test
    fun verifiedMoveRemovesSourceOnlyAfterCopy() = runBlocking {
        withTempDirectory { root ->
            val source = File(root, "source.txt").apply { writeText("verified bytes") }
            val destination = File(root, "destination").apply { mkdir() }

            val result = FileOperationManager().moveItem(source, destination)

            assertTrue(result.isSuccess)
            assertFalse(source.exists())
            assertEquals("verified bytes", result.getOrThrow().readText())
        }
    }

    private inline fun withTempDirectory(block: (File) -> Unit) {
        val directory = Files.createTempDirectory("glarry-file-ops-").toFile()
        try {
            block(directory)
        } finally {
            directory.deleteRecursively()
        }
    }
}
