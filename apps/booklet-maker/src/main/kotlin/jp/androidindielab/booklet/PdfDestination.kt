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

internal class PdfDestination(
    private val resolver: ContentResolver,
    private val signal: android.os.CancellationSignal = android.os.CancellationSignal(),
) {
    private companion object {
        val active = java.util.concurrent.ConcurrentHashMap.newKeySet<Uri>()
    }

    private inline fun <T> exclusive(uri: Uri, action: () -> T): T {
        if (!active.add(uri)) throw PdfProblem("この保存先では前の保存が続いています。終了後にもう一度保存してください。")
        try {
            return action()
        } finally {
            active.remove(uri)
        }
    }

    fun recoverWithoutProof(
        uri: Uri,
        message: String = "保存できませんでした。原稿を選び直してください。",
    ): String = exclusive(uri) { recover(uri, message) }

    private fun recover(uri: Uri, message: String): String {
        if (!isEmpty(uri) || delete(uri)) return message
        return "$message 作成された空のファイルは保存先から削除してください。"
    }

    /** Returns whether the saved length could be verified. */
    fun write(uri: Uri, file: File): Boolean = exclusive(uri) {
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
                checkpoint()
                signal.throwIfCanceled()
                if (failure is CancellationException || failure is android.os.OperationCanceledException) throw failure
                val removed = wasEmpty && delete(uri)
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

    private fun missingExport(uri: Uri) = PdfProblem(recover(
        uri, "作業用のPDFを読み込めず、保存できませんでした。設定に戻って作り直してください。",
    ))

    private fun open(uri: Uri): OutputStream {
        // Providers can reject a truncating mode. Retry only when opening fails, never after writing.
        for (mode in listOf("wt", "rwt")) {
            try {
                output(uri, mode)?.let { return it }
            } catch (_: FileNotFoundException) {
            } catch (_: IllegalArgumentException) {
            } catch (_: UnsupportedOperationException) {
            }
        }
        return output(uri, "w") ?: throw IOException("Cannot open the destination")
    }

    private fun output(uri: Uri, mode: String): OutputStream? {
        checkpoint()
        signal.throwIfCanceled()
        return resolver.openAssetFileDescriptor(uri, mode, signal)?.createOutputStream()
    }

    private fun isEmpty(uri: Uri): Boolean = runCatching {
        resolver.openAssetFileDescriptor(uri, "r", signal)?.createInputStream()?.use { it.read() == -1 } == true
    }.getOrDefault(false)

    private fun savedLength(uri: Uri): Long? = runCatching {
        resolver.openAssetFileDescriptor(uri, "r", signal)?.use { asset ->
            // Only a whole regular file's stat size can confirm the length after close.
            asset.parcelFileDescriptor.statSize.takeIf {
                it >= 0 && asset.startOffset == 0L &&
                    (asset.declaredLength < 0 || asset.declaredLength == it)
            }
        }
    }.getOrNull()

    private fun delete(uri: Uri): Boolean =
        !signal.isCanceled && !Thread.currentThread().isInterrupted &&
            runCatching { DocumentsContract.deleteDocument(resolver, uri) }.getOrDefault(false)
}
