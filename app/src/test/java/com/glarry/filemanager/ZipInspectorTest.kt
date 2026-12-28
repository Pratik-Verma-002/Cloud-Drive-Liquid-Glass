package com.glarry.filemanager

import com.glarry.filemanager.domain.usecase.ZipInspectorUseCase
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class ZipInspectorTest {
    @Test
    fun extractsWithinLimitsAndPublishesOnlyCompleteTree() = runBlocking {
        withTempDirectory { root ->
            val archive = zip(root, "safe.zip", "folder/file.txt" to "payload")
            val destination = File(root, "safe")
            val result = ZipInspectorUseCase().extractZip(archive, destination)
            assertTrue(result.isSuccess)
            assertEquals(1, result.getOrThrow())
            assertEquals("payload", File(destination, "folder/file.txt").readText())
        }
    }

    @Test
    fun rejectsTraversalAndLeavesNoPublishedOrStagingFiles() = runBlocking {
        withTempDirectory { root ->
            val archive = zip(root, "attack.zip", "../outside.txt" to "must not escape")
            val destination = File(root, "out")
            val result = ZipInspectorUseCase().extractZip(archive, destination)
            assertTrue(result.isFailure)
            assertFalse(File(root.parentFile, "outside.txt").exists())
            assertFalse(destination.exists())
            assertTrue(root.listFiles().orEmpty().none { it.name.startsWith(".glarry-extract-") })
        }
    }

    @Test
    fun rejectsExpandedFileOverConfiguredLimitAndCleansStaging() = runBlocking {
        withTempDirectory { root ->
            val archive = zip(root, "large.zip", "large.bin" to "123456789")
            val useCase = ZipInspectorUseCase(ZipInspectorUseCase.Limits(maxFileBytes = 4, maxExpandedBytes = 8))
            val destination = File(root, "out")
            val result = useCase.extractZip(archive, destination)
            assertTrue(result.isFailure)
            assertFalse(destination.exists())
            assertTrue(root.listFiles().orEmpty().none { it.name.startsWith(".glarry-extract-") })
        }
    }

    @Test
    fun refusesExistingExtractionFolderWithoutOverwritingIt() = runBlocking {
        withTempDirectory { root ->
            val archive = zip(root, "safe.zip", "file.txt" to "archive")
            val destination = File(root, "out").apply { mkdir() }
            File(destination, "important.txt").writeText("existing")
            val result = ZipInspectorUseCase().extractZip(archive, destination)
            assertTrue(result.isFailure)
            assertEquals("existing", File(destination, "important.txt").readText())
        }
    }

    private fun zip(root: File, name: String, vararg entries: Pair<String, String>): File {
        val archive = File(root, name)
        ZipOutputStream(archive.outputStream()).use { out ->
            entries.forEach { (path, contents) ->
                out.putNextEntry(ZipEntry(path))
                out.write(contents.toByteArray())
                out.closeEntry()
            }
        }
        return archive
    }

    private inline fun withTempDirectory(block: (File) -> Unit) {
        val root = Files.createTempDirectory("glarry-zip-").toFile()
        try { block(root) } finally { root.deleteRecursively() }
    }
}
