package jp.androidindielab.booklet

import java.io.FilterInputStream
import java.io.IOException
import java.io.InputStream

private class ProviderFailure(val opening: Boolean, cause: Exception) : IOException(cause)

internal fun providerStream(open: () -> InputStream?): InputStream {
    val source = try {
        open() ?: throw IOException()
    } catch (failure: IOException) {
        throw ProviderFailure(true, failure)
    } catch (failure: IllegalArgumentException) {
        throw ProviderFailure(true, failure)
    }
    return ProviderInput(source)
}

private class ProviderInput(private val source: InputStream) : FilterInputStream(source) {
    private inline fun readFromProvider(block: () -> Int) = try {
        block()
    } catch (failure: IOException) {
        throw ProviderFailure(false, failure)
    }

    override fun read() = readFromProvider { source.read() }
    override fun read(bytes: ByteArray, offset: Int, length: Int) =
        readFromProvider { source.read(bytes, offset, length) }
}

internal fun fileMessage(operation: Operation, failure: Exception, fallback: String): String {
    val causes = generateSequence<Throwable>(failure) { it.cause }.take(16).toList()
    if (causes.any { it is SecurityException || it.message.orEmpty().contains("EACCES") }) {
        return if (operation == Operation.SAVE) "書き込む権限がありません。保存先を選び直してください。"
        else "読み取る権限がありません。原稿を選び直してください。"
    }
    if (causes.any { cause ->
            val message = cause.message.orEmpty().lowercase()
            "enospc" in message || "no space left" in message || "not enough space" in message
        }) {
        return when (operation) {
            Operation.SAVE -> "空き容量が足りません。空きを増やすか、別の保存先を選んでください。"
            Operation.SHARE -> "端末の空きを増やして、もう一度共有してください。"
            Operation.OPEN, Operation.IMPORT -> "端末の空きを増やして、原稿を選び直してください。"
            Operation.IMPOSE -> "端末の空きを増やして、もう一度「仕上がりを確認」を押してください。"
            Operation.COMPOSE -> "端末の空きを増やして、もう一度「この順番で進む」を押してください。"
            Operation.RENDER -> "端末の空きを増やして、もう一度表示してください。"
        }
    }
    val provider = causes.filterIsInstance<ProviderFailure>().firstOrNull()
    return when {
        provider?.opening == true -> "ファイルを開けません。提供元のアプリで開けるか確認してください。"
        causes.any { it is java.net.SocketException || it is java.net.SocketTimeoutException ||
            it is java.net.UnknownHostException } -> "通信できません。接続を確認してもう一度試してください。"
        provider != null -> "読み込みが途中で止まりました。提供元のアプリや通信を確認してください。"
        operation == Operation.IMPORT && causes.any { it is java.io.EOFException ||
            it is java.util.zip.ZipException || it is java.util.zip.DataFormatException } -> CORRUPT_IMAGE
        else -> fallback
    }
}

internal const val CORRUPT_IMAGE = "データが壊れている可能性があります。書き出し直してください。"
