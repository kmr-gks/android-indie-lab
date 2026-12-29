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
    fun recoverWithoutProof(
        uri: Uri,
        message: String = "保存できませんでした。原稿を選び直してください。",
    ): String {
        if (!isEmpty(uri) || delete(uri)) return message
        return "$message 作成された空のファイルは保存先から削除してください。"
    }

    /** Returns whether the saved length could be verified. */
    fun write(uri: Uri, file: File): Boolean {
        // Keep this descriptor open across truncation, even if the path disappears.
        val input = try {
            file.inputStream()
        } catch (_: IOException) {
            throw missingExport(uri)
        }
        val wasEmpty: Boolean
        val expected = input.use {
            val length = try {
                if (it.read() < 0) throw IOException()
                it.channel.position(0).size()
            } catch (_: IOException) {
                throw missingExport(uri)
            }
            wasEmpty = isEmpty(uri)
            try {
                open(uri).use { target -> copyPdf(input, target) }
            } catch (failure: Exception) {
                val removed = wasEmpty && delete(uri)
                if (failure is CancellationException) throw failure
                throw DestinationFailure(wasEmpty, removed, failure)
            }
            length
        }
        val size = savedLength(uri) ?: return false
        if (size != expected) {
            throw DestinationFailure(wasEmpty, false, SavedLengthMismatch())
        }
        return true
    }

    private fun missingExport(uri: Uri) = PdfProblem(recoverWithoutProof(
        uri, "作業用のPDFを読み込めず、保存できませんでした。設定に戻って作り直してください。",
    ))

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
