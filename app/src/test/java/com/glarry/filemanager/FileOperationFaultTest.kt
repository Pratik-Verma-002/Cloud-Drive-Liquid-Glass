package com.glarry.filemanager

import com.glarry.filemanager.domain.model.ConflictResolution
import com.glarry.filemanager.domain.operations.FileOperationFaultInjector
import com.glarry.filemanager.domain.operations.FileOperationManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.io.IOException
import java.nio.file.FileSystemException
import java.nio.file.Files

class FileOperationFaultTest {
    @Test
    fun childCopyFailurePropagatesAndDoesNotPublishPartialTree() = runBlocking {
        withRoot { root ->
            val source = File(root, "source").apply { mkdir() }
            File(source, "good.txt").writeText("good")
            File(source, "bad.txt").writeText("bad")
            val destination = File(root, "destination").apply { mkdir() }
            val manager = FileOperationManager(object : FileOperationFaultInjector {
                override fun beforeNode(source: File) {
                    if (source.name == "bad.txt") throw IOException("injected child read failure")
                }
            })

            assertTrue(manager.copyItem(source, destination).isFailure)
            assertEquals("good", File(source, "good.txt").readText())
            assertEquals("bad", File(source, "bad.txt").readText())
            assertFalse(File(destination, "source").exists())
            assertTrue(destination.listFiles().orEmpty().none { it.name.startsWith(".glarry-copy-") })
        }
    }

    @Test
    fun destinationWriteFailureCleansPartialStagingAndPreservesSource() = runBlocking {
        withRoot { root ->
            val source = File(root, "payload.bin").apply { writeBytes(ByteArray(4096) { 7 }) }
            val destination = File(root, "destination").apply { mkdir() }
            val manager = FileOperationManager(object : FileOperationFaultInjector {
                override fun afterFileBytes(source: File, bytesCopied: Long) {
                    if (bytesCopied >= 1024) throw IOException("injected destination write failure")
                }
            })

            assertTrue(manager.copyItem(source, destination).isFailure)
            assertEquals(4096L, source.length())
            assertFalse(File(destination, source.name).exists())
            assertTrue(destination.listFiles().orEmpty().none { it.name.startsWith(".glarry-copy-") })
        }
    }

    @Test
    fun cancellationDuringFileStreamingRemovesPartialAndPreservesSource() = runBlocking {
        withRoot { root ->
            val source = File(root, "cancel.bin").apply { writeBytes(ByteArray(256 * 1024) { 3 }) }
            val destination = File(root, "destination").apply { mkdir() }
            val manager = FileOperationManager(object : FileOperationFaultInjector {
                override fun afterFileBytes(source: File, bytesCopied: Long) {
                    if (bytesCopied > 0L) throw CancellationException("injected stream cancellation")
                }
            })

            try {
                manager.copyItem(source, destination)
                throw AssertionError("expected cancellation")
            } catch (_: CancellationException) {
                // Expected cancellation at the first copied chunk.
            }
            assertEquals(256L * 1024L, source.length())
            assertFalse(File(destination, source.name).exists())
            assertTrue(destination.listFiles().orEmpty().none { it.name.startsWith(".glarry-copy-") })
        }
    }

    @Test
    fun simulatedStorageExhaustionDoesNotPublishOrDeleteSource() = runBlocking {
        withRoot { root ->
            val source = File(root, "full-disk.bin").apply { writeBytes(ByteArray(4096) { 9 }) }
            val destination = File(root, "destination").apply { mkdir() }
            val manager = FileOperationManager(object : FileOperationFaultInjector {
                override fun afterFileBytes(source: File, bytesCopied: Long) {
                    if (bytesCopied >= 1024) throw FileSystemException(source.path, null, "No space left on device")
                }
            })

            assertTrue(manager.copyItem(source, destination).isFailure)
            assertEquals(4096L, source.length())
            assertFalse(File(destination, source.name).exists())
            assertTrue(destination.listFiles().orEmpty().none { it.name.startsWith(".glarry-copy-") })
        }
    }

    @Test
    fun verificationFailureDoesNotReplaceExistingDestination() = runBlocking {
        withRoot { root ->
            val source = File(root, "same.txt").apply { writeText("new") }
            val destination = File(root, "destination").apply { mkdir() }
            val old = File(destination, source.name).apply { writeText("old") }
            val manager = FileOperationManager(object : FileOperationFaultInjector {
                override fun beforePublish() { throw IOException("injected verification failure") }
            })

            assertTrue(manager.copyItem(source, destination, ConflictResolution.REPLACE).isFailure)
            assertEquals("new", source.readText())
            assertEquals("old", old.readText())
            assertTrue(destination.listFiles().orEmpty().none { it.name.startsWith(".glarry-backup-") || it.name.startsWith(".glarry-copy-") })
        }
    }

    @Test
    fun interruptionAfterVerifiedCopyBeforeSourceDeletionKeepsOriginal() = runBlocking {
        withRoot { root ->
            val source = File(root, "source.txt").apply { writeText("preserve") }
            val destination = File(root, "destination").apply { mkdir() }
            val manager = FileOperationManager(object : FileOperationFaultInjector {
                override fun beforeSourceDelete() { throw CancellationException("injected process interruption") }
            })

            try {
                manager.moveItem(source, destination)
                throw AssertionError("expected cancellation")
            } catch (_: CancellationException) {
                // Simulates worker/process cancellation at the dangerous copy/delete boundary.
            }
            assertEquals("preserve", source.readText())
            assertEquals("preserve", File(destination, source.name).readText())
        }
    }

    @Test
    fun failedReplacePublicationRestoresOldDestination() = runBlocking {
        withRoot { root ->
            val source = File(root, "same.txt").apply { writeText("new") }
            val destination = File(root, "destination").apply { mkdir() }
            val existing = File(destination, source.name).apply { writeText("old") }
            val manager = FileOperationManager(object : FileOperationFaultInjector {
                override fun beforePublish() { throw IOException("simulated failure before replace publication") }
            })

            val result = manager.copyItem(source, destination, ConflictResolution.REPLACE)
            assertTrue(result.isFailure)
            assertEquals("old", existing.readText())
            assertTrue(destination.listFiles().orEmpty().none { it.name.startsWith(".glarry-backup-") })
        }
    }

    private inline fun withRoot(block: (File) -> Unit) {
        val root = Files.createTempDirectory("glarry-fault-").toFile()
        try { block(root) } finally { root.deleteRecursively() }
    }
}
