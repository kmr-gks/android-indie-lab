package jp.androidindielab.booklet

import android.content.ContentResolver
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException
import java.io.OutputStream
import java.util.concurrent.CancellationException

internal class DestinationFailure(val wasEmpty: Boolean, val removed: Boolean, cause: Exception) :
    IOException(cause)

internal class PdfDestination(private val resolver: ContentResolver) {
    fun recoverWithoutProof(uri: Uri): String {
        val message = "保存できませんでした。原稿を選び直してください。"
        if (!isEmpty(uri) || delete(uri)) return message
        return "$message 作成された空のファイルは保存先から削除してください。"
    }

    fun write(uri: Uri, file: File) {
        val wasEmpty = isEmpty(uri)
        try {
            open(uri).use { target -> file.inputStream().use { copyPdf(it, target) } }
            val size = size(uri)
            if (size != null && size != file.length()) throw IOException("Saved PDF length differs from export")
        } catch (failure: Exception) {
            val removed = wasEmpty && delete(uri)
            if (failure is CancellationException) throw failure
            throw DestinationFailure(wasEmpty, removed, failure)
        }
    }

    private fun open(uri: Uri): OutputStream {
        // Providers can reject a truncating mode. Retry only when opening fails, never after writing.
        for (mode in listOf("wt", "rwt")) {
            try {
                resolver.openOutputStream(uri, mode)?.let { return it }
            } catch (_: FileNotFoundException) {
            } catch (_: IllegalArgumentException) {
            } catch (_: UnsupportedOperationException) {
            }
        }
        return resolver.openOutputStream(uri, "w") ?: throw IOException("Cannot open the destination")
    }

    private fun isEmpty(uri: Uri): Boolean = runCatching {
        resolver.openInputStream(uri)?.use { it.read() == -1 } == true
    }.getOrDefault(false)

    private fun size(uri: Uri): Long? {
        val length = runCatching { resolver.openAssetFileDescriptor(uri, "r")?.use { it.length } }.getOrNull()
        if (length != null && length >= 0) return length
        return runCatching {
            resolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { cursor ->
                val index = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (index >= 0 && cursor.moveToFirst() && !cursor.isNull(index)) {
                    cursor.getLong(index).takeIf { it >= 0 }
                } else null
            }
        }.getOrNull()
    }

    private fun delete(uri: Uri): Boolean =
        runCatching { DocumentsContract.deleteDocument(resolver, uri) }.getOrDefault(false)
}
