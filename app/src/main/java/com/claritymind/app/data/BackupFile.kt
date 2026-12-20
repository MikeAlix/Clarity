package com.claritymind.app.data

import android.content.Context
import android.net.Uri
import java.io.ByteArrayOutputStream
import java.io.FileNotFoundException
import java.io.IOException
import java.io.InputStream

/** Reads and writes backups through Android's Storage Access Framework. */
object BackupFile {
    const val MAX_BACKUP_BYTES = 2 * 1024 * 1024
    const val MIME_TYPE = "application/json"

    @Throws(IOException::class, BackupFormatException::class, SecurityException::class)
    fun read(context: Context, uri: Uri): BackupData {
        val resolver = context.applicationContext.contentResolver
        val bytes = resolver.openInputStream(uri)?.use { input ->
            readLimited(input, MAX_BACKUP_BYTES)
        } ?: throw IOException("Не удалось открыть выбранный файл.")
        if (bytes.isEmpty()) throw BackupFormatException("Файл пустой.")
        return BackupCodec.decode(String(bytes, Charsets.UTF_8))
    }

    @Throws(IOException::class, SecurityException::class)
    fun write(context: Context, uri: Uri, backup: BackupData) {
        val resolver = context.applicationContext.contentResolver
        val stream = try {
            resolver.openOutputStream(uri, "wt")
        } catch (_: FileNotFoundException) {
            // A few document providers do not support the truncate mode.
            resolver.openOutputStream(uri, "w")
        } catch (_: IllegalArgumentException) {
            resolver.openOutputStream(uri, "w")
        } ?: throw IOException("Не удалось открыть файл для записи.")
        stream.use { output ->
            output.write(BackupCodec.encode(backup).toByteArray(Charsets.UTF_8))
            output.flush()
        }
    }

    @Throws(IOException::class, BackupFormatException::class)
    private fun readLimited(input: InputStream, limit: Int): ByteArray {
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(8 * 1024)
        var total = 0
        while (true) {
            val count = input.read(buffer)
            if (count < 0) break
            if (count == 0) continue
            total += count
            if (total > limit) {
                throw BackupFormatException("Файл слишком большой: резервная копия не может превышать 2 МБ.")
            }
            output.write(buffer, 0, count)
        }
        return output.toByteArray()
    }
}
