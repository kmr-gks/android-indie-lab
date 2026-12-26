package jp.androidindielab.booklet

import android.content.ContentResolver
import android.net.Uri
import android.provider.DocumentsContract
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException
import java.io.OutputStream
import java.util.concurrent.CancellationException

internal class DestinationFailure(val wasEmpty: Boolean, val removed: Boolean, cause: Exception) :
    IOException(cause)

internal class SavedLengthMismatch : IOException("Saved PDF length differs from export")

internal class PdfDestination(private val resolver: ContentResolver) {
    fun recoverWithoutProof(uri: Uri): String {
        val message = "保存できませんでした。原稿を選び直してください。"
        if (!isEmpty(uri) || delete(uri)) return message
        return "$message 作成された空のファイルは保存先から削除してください。"
    }

    /** Returns whether the saved length could be verified. */
    fun write(uri: Uri, file: File): Boolean {
        val wasEmpty = isEmpty(uri)
        try {
            open(uri).use { target -> file.inputStream().use { copyPdf(it, target) } }
        } catch (failure: Exception) {
            val removed = wasEmpty && delete(uri)
            if (failure is CancellationException) throw failure
            throw DestinationFailure(wasEmpty, removed, failure)
        }
        val size = savedLength(uri) ?: return false
        if (size != file.length()) {
            throw DestinationFailure(wasEmpty, false, SavedLengthMismatch())
        }
        return true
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

    private fun savedLength(uri: Uri): Long? = runCatching {
        resolver.openAssetFileDescriptor(uri, "r")?.use { asset ->
            // Only a whole regular file's stat size can confirm the length after close.
            asset.parcelFileDescriptor.statSize.takeIf {
                it >= 0 && asset.startOffset == 0L &&
                    (asset.declaredLength < 0 || asset.declaredLength == it)
            }
        }
    }.getOrNull()

    private fun delete(uri: Uri): Boolean =
        runCatching { DocumentsContract.deleteDocument(resolver, uri) }.getOrDefault(false)
}
