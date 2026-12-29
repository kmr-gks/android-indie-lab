package jp.androidindielab.booklet

import java.io.DataInputStream
import java.io.File
import java.io.FilterInputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.io.PushbackInputStream
import java.util.Locale

internal const val MAX_IMAGE_PAGES = 200
internal const val MAX_IMAGE_BYTES = 256L * 1024 * 1024
internal const val MAX_ICC_BYTES = 4 * 1024 * 1024
internal val pngSignature = byteArrayOf(-119, 80, 78, 71, 13, 10, 26, 10)

internal class ImageProblem(message: String) : IOException(message)

internal data class ImageData(
    val width: Int,
    val height: Int,
    val bits: Int,
    val components: Int,
    val palette: ByteArray? = null,
    val icc: ByteArray? = null,
    val orientation: Int = 1,
    val predictor: Boolean = false,
    val jpegTransform: Int? = null,
) {
    val jpeg get() = jpegTransform != null
    val pixelWidth get() = if (orientation >= 5) height else width
    val pixelHeight get() = if (orientation >= 5) width else height
}

internal fun imageDimensions(width: Int, height: Int) {
    if (width !in 1..32768 || height !in 1..32768 || width.toLong() * height > 64_000_000) {
        throw ImageProblem("画像の寸法が無効か、大きすぎます（最大32,768 px／辺、6,400万画素）。")
    }
}

internal fun readImage(source: InputStream, encoded: File, pngThumbnailSource: OutputStream? = null): ImageData {
    val bounded = object : FilterInputStream(source) {
        private var count = 0L

        private fun count(bytes: Int) {
            if (bytes > 0) count += bytes
            if (count > MAX_IMAGE_BYTES) throw ImageProblem("画像が256 MiBを超えています。")
        }

        override fun read(): Int = super.read().also { if (it >= 0) count(1) }
        override fun read(bytes: ByteArray, offset: Int, length: Int): Int =
            super.read(bytes, offset, length).also(::count)
    }
    // Do not buffer ahead for PNG: IEND marks the last byte we need from the provider.
    val input = PushbackInputStream(bounded, 2)
    val first = input.read()
    val second = input.read()
    if (second >= 0) input.unread(second)
    if (first >= 0) input.unread(first)
    return when {
        first == 0xff && second == 0xd8 -> {
            val jpeg = DataInputStream(input.buffered())
            val image = readJpeg(jpeg, encoded)
            // Keep the file-size limit for the entire JPEG, including any bytes after EOI.
            val buffer = ByteArray(64 * 1024)
            while (jpeg.read(buffer) >= 0) checkpoint()
            image
        }
        first == 0x89 && second == 0x50 -> readPng(DataInputStream(input), encoded, pngThumbnailSource)
        else -> throw ImageProblem("対応していない形式です。元のアプリでPNGかJPEGとして書き出してください。")
    }
}

// Compare digit runs by magnitude without parsing them into a bounded integer.
private fun String.orderKey() = lowercase(Locale.ROOT).map {
    if (it in '０'..'９') '0' + (it - '０') else it
}.joinToString("")

internal val naturalFileOrder = Comparator<String> { first, second ->
    val a = first.orderKey()
    val b = second.orderKey()
    var i = 0
    var j = 0
    var tie = 0
    while (i < a.length && j < b.length) {
        val result: Int
        if (a[i] in '0'..'9' && b[j] in '0'..'9') {
            val startA = i
            val startB = j
            while (i < a.length && a[i] in '0'..'9') i++
            while (j < b.length && b[j] in '0'..'9') j++
            val digitsA = a.substring(startA, i).trimStart('0')
            val digitsB = b.substring(startB, j).trimStart('0')
            result = digitsA.length.compareTo(digitsB.length).takeIf { it != 0 } ?: digitsA.compareTo(digitsB)
            if (tie == 0) tie = (i - startA).compareTo(j - startB)
        } else {
            result = a[i++].compareTo(b[j++])
        }
        if (result != 0) return@Comparator result
    }
    (a.length - i).compareTo(b.length - j).takeIf { it != 0 }
        ?: tie.takeIf { it != 0 } ?: first.compareTo(second)
}

internal fun <T> List<T>.movePage(from: Int, to: Int): List<T> {
    if (from !in indices || to !in indices || from == to) return this
    return toMutableList().apply { add(to, removeAt(from)) }
}

internal fun <T> List<T>.removePage(index: Int): List<T> =
    if (index !in indices) this else toMutableList().apply { removeAt(index) }

internal fun imageDpi(layout: Layout, pixels: List<PageSize>): List<Double> {
    val slots = layout.faces.flatMap(Face::slots).mapNotNull { slot ->
        slot.sourcePage?.let { it to slot }
    }.toMap()
    return pixels.mapIndexed { index, size ->
        72 / place(slots.getValue(index + 1), size.width, size.height, layout.options).scale
    }
}

/** Formats page numbers in ascending order, as supplied by the manuscript. */
internal fun formatPageRanges(pages: List<Int>): String = buildList {
    val iterator = pages.iterator()
    if (iterator.hasNext()) {
        var start = iterator.next()
        var end = start
        while (iterator.hasNext()) {
            val page = iterator.next()
            if (page - end != 1) {
                add(if (start == end) "$start" else "$start〜$end")
                start = page
            }
            end = page
        }
        add(if (start == end) "$start" else "$start〜$end")
    }
}.joinToString("、")
