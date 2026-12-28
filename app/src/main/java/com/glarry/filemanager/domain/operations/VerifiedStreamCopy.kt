package com.glarry.filemanager.domain.operations

import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import java.io.InputStream
import java.io.OutputStream
import java.security.MessageDigest

/** Copies one stream and compares the destination bytes before the caller publishes or deletes. */
object VerifiedStreamCopy {
    suspend fun copyAndVerify(
        source: InputStream,
        destination: OutputStream,
        reopenDestination: () -> InputStream,
        onProgress: (Long) -> Unit = {}
    ): Long {
        val sourceDigest = MessageDigest.getInstance("SHA-256")
        var total = 0L
        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
        while (true) {
            currentCoroutineContext().ensureActive()
            val read = source.read(buffer)
            if (read < 0) break
            if (read == 0) continue
            sourceDigest.update(buffer, 0, read)
            destination.write(buffer, 0, read)
            total = Math.addExact(total, read.toLong())
            onProgress(total)
        }
        destination.flush()
        currentCoroutineContext().ensureActive()

        val destinationDigest = MessageDigest.getInstance("SHA-256")
        reopenDestination().use { input ->
            while (true) {
                currentCoroutineContext().ensureActive()
                val read = input.read(buffer)
                if (read < 0) break
                if (read > 0) destinationDigest.update(buffer, 0, read)
            }
        }
        check(sourceDigest.digest().contentEquals(destinationDigest.digest())) {
            "Destination content verification failed"
        }
        return total
    }
}
