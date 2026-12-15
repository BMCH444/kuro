package eu.kanade.tachiyomi.util.storage

import okio.Buffer
import okio.BufferedSource
import okio.buffer
import okio.sink
import java.io.File
import java.io.OutputStream

/**
 * Saves the given source to a file and closes it. Directories will be created if needed.
 *
 * @param file the file where the source is copied.
 */
fun BufferedSource.saveTo(file: File) {
    try {
        // Create parent dirs if needed
        file.parentFile?.mkdirs()

        // Copy to destination
        saveTo(file.outputStream())
    } catch (e: Exception) {
        close()
        file.delete()
        throw e
    }
}

/**
 * Saves the given source to an output stream and closes both resources.
 *
 * @param stream the stream where the source is copied.
 */
fun BufferedSource.saveTo(stream: OutputStream) {
    use { input ->
        stream.sink().buffer().use {
            it.writeAll(input)
            it.flush()
        }
    }
}

/**
 * Saves the given source to an output stream while reporting downloaded byte chunks.
 *
 * @param stream the stream where the source is copied.
 * @param onBytesRead invoked after each chunk is written with the chunk's byte count.
 */
fun BufferedSource.saveTo(stream: OutputStream, onBytesRead: (Long) -> Unit) {
    use { input ->
        stream.sink().buffer().use { sink ->
            val buffer = Buffer()
            while (true) {
                val read = input.read(buffer, 8192L)
                if (read == -1L) break
                sink.write(buffer, read)
                onBytesRead(read)
            }
            sink.flush()
        }
    }
}
