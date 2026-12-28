package com.glarry.filemanager

import com.glarry.filemanager.domain.operations.VerifiedStreamCopy
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.IOException

class VerifiedStreamCopyTest {
    @Test
    fun copiesAndVerifiesExactBytes(): Unit = runBlocking {
        val bytes = ByteArray(128_000) { (it % 251).toByte() }
        val output = ByteArrayOutputStream()
        val count = VerifiedStreamCopy.copyAndVerify(
            ByteArrayInputStream(bytes), output, { ByteArrayInputStream(output.toByteArray()) }
        )
        assertEquals(bytes.size.toLong(), count)
        assertArrayEquals(bytes, output.toByteArray())
    }

    @Test
    fun propagatesSourcePermissionFailure(): Unit = runBlocking {
        val denied = object : ByteArrayInputStream(byteArrayOf()) {
            override fun read(buffer: ByteArray, offset: Int, length: Int): Int = throw SecurityException("revoked")
        }
        assertThrows(SecurityException::class.java) {
            runBlocking { VerifiedStreamCopy.copyAndVerify(denied, ByteArrayOutputStream(), { ByteArrayInputStream(byteArrayOf()) }) }
        }
    }

    @Test
    fun propagatesDestinationWriteFailure(): Unit = runBlocking {
        val output = object : ByteArrayOutputStream() {
            override fun write(bytes: ByteArray, offset: Int, length: Int) { throw IOException("full") }
        }
        assertThrows(IOException::class.java) {
            runBlocking { VerifiedStreamCopy.copyAndVerify(ByteArrayInputStream(byteArrayOf(1)), output, { ByteArrayInputStream(byteArrayOf(1)) }) }
        }
    }

    @Test
    fun rejectsDestinationContentMismatch(): Unit = runBlocking {
        val output = ByteArrayOutputStream()
        assertThrows(IllegalStateException::class.java) {
            runBlocking { VerifiedStreamCopy.copyAndVerify(ByteArrayInputStream(byteArrayOf(1, 2)), output, { ByteArrayInputStream(byteArrayOf(1, 3)) }) }
        }
    }

    @Test
    fun stopsWhenOperationIsCancelled(): Unit = runBlocking {
        val job = Job()
        val output = ByteArrayOutputStream()
        val context = coroutineContext + job
        assertThrows(CancellationException::class.java) {
            runBlocking(context) {
                VerifiedStreamCopy.copyAndVerify(
                    ByteArrayInputStream(ByteArray(64) { 1 }), output, { ByteArrayInputStream(output.toByteArray()) }
                ) { job.cancel() }
            }
        }
    }
}
