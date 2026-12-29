package jp.androidindielab.booklet

import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.io.IOException
import java.io.OutputStream
import java.util.zip.CRC32
import java.util.zip.Deflater
import java.util.zip.DeflaterOutputStream
import java.util.zip.Inflater
import java.util.zip.InflaterInputStream
import kotlin.math.abs

private fun pngCheck(condition: Boolean) {
    if (!condition) throw IOException("Invalid PNG structure")
}

private data class PngHeader(val width: Int, val height: Int, val bits: Int, val type: Int, val interlaced: Boolean) {
    val gray = type == 0 || type == 4
    val indexed = type == 3
    val alpha = type == 4 || type == 6
    val colors = if (gray || indexed) 1 else 3
    val channels = colors + if (alpha) 1 else 0
    val stride = (channels * bits + 7) / 8
    fun rowBytes(pixels: Int) = (pixels * channels * bits + 7) / 8
}

private fun pngHeader(bytes: ByteArray): PngHeader {
    pngCheck(bytes.size == 13)
    val input = DataInputStream(bytes.inputStream())
    val width = input.readInt()
    val height = input.readInt()
    val bits = input.readUnsignedByte()
    val type = input.readUnsignedByte()
    val depths = when (type) {
        0 -> setOf(1, 2, 4, 8, 16)
        3 -> setOf(1, 2, 4, 8)
        2, 4, 6 -> setOf(8, 16)
        else -> emptySet()
    }
    pngCheck(bits in depths && input.readUnsignedShort() == 0)
    val interlace = input.readUnsignedByte()
    pngCheck(interlace in 0..1)
    imageDimensions(width, height)
    return PngHeader(width, height, bits, type, interlace != 0)
}

internal fun readPng(input: DataInputStream, encoded: File, thumbnailSource: OutputStream?): ImageData {
    pngCheck(ByteArray(8).also(input::readFully).contentEquals(pngSignature))
    val thumbnail = thumbnailSource?.let(::DataOutputStream)
    thumbnail?.write(pngSignature)
    val idat = File.createTempFile("idat-", ".tmp", encoded.parentFile)
    try {
        var header: PngHeader? = null
        var palette: ByteArray? = null
        var transparency: ByteArray? = null
        var profile: ByteArray? = null
        var orientation = 1
        var seenData = false
        var afterData = false
        val buffer = ByteArray(64 * 1024)
        idat.outputStream().buffered().use { data ->
            while (true) {
                checkpoint()
                val length = input.readInt()
                pngCheck(length >= 0 && length.toLong() <= MAX_IMAGE_BYTES)
                val tag = ByteArray(4).also(input::readFully)
                pngCheck(tag.all { it.toInt() in 65..90 || it.toInt() in 97..122 } && tag[2].toInt() in 65..90)
                val name = String(tag, Charsets.US_ASCII)
                pngCheck(header != null || name == "IHDR")
                if (seenData && name != "IDAT") afterData = true
                val crc = CRC32().apply { update(tag) }
                fun chunk(limit: Int): ByteArray {
                    pngCheck(length <= limit)
                    return ByteArray(length).also { input.readFully(it); crc.update(it) }
                }
                if (name == "eXIf") {
                    // Only the first TIFF directory is needed. Skip oversized metadata without allocating it.
                    if (length <= MAX_ICC_BYTES) {
                        val bytes = chunk(MAX_ICC_BYTES)
                        if (input.readInt() == crc.value.toInt()) orientation = exifOrientation(bytes, 0)
                    } else {
                        copyPngChunk(input, null, null, length, buffer, crc)
                        input.readInt()
                    }
                    continue
                }
                if (name == "iCCP") {
                    val bytes = if (length <= MAX_ICC_BYTES + 1024 && !seenData &&
                        palette == null && profile == null) {
                        chunk(MAX_ICC_BYTES + 1024)
                    } else {
                        copyPngChunk(input, null, null, length, buffer, crc)
                        null
                    }
                    val checksum = input.readInt()
                    if (bytes != null && checksum == crc.value.toInt()) {
                        profile = readPngProfile(bytes, if (checkNotNull(header).gray) 1 else 3)
                        if (profile != null) {
                            thumbnail?.writeInt(length)
                            thumbnail?.write(tag)
                            thumbnail?.write(bytes)
                            thumbnail?.writeInt(checksum)
                        }
                    }
                    continue
                }
                thumbnail?.writeInt(length)
                thumbnail?.write(tag)
                fun thumbnailChunk(limit: Int) = chunk(limit).also { thumbnail?.write(it) }
                when (name) {
                    "IHDR" -> {
                        pngCheck(header == null)
                        header = pngHeader(thumbnailChunk(13))
                    }
                    "PLTE" -> {
                        val h = checkNotNull(header)
                        pngCheck(!seenData && palette == null && transparency == null && !h.gray &&
                            length in 3..768 && length % 3 == 0 && (!h.indexed || length / 3 <= 1 shl h.bits))
                        palette = thumbnailChunk(768)
                    }
                    "tRNS" -> {
                        val h = checkNotNull(header)
                        pngCheck(!seenData && transparency == null && when (h.type) {
                            0 -> length == 2
                            2 -> length == 6
                            3 -> length in 1..((palette?.size ?: 0) / 3)
                            else -> false
                        })
                        transparency = thumbnailChunk(768)
                        if (!h.indexed) {
                            val key = DataInputStream(transparency.inputStream())
                            repeat(h.colors) { pngCheck(key.readUnsignedShort() < (1 shl h.bits)) }
                        }
                    }
                    "IDAT" -> {
                        pngCheck(!afterData && (header?.indexed != true || palette != null))
                        seenData = true
                        copyPngChunk(input, data, thumbnail, length, buffer, crc)
                    }
                    "IEND" -> pngCheck(seenData && length == 0)
                    else -> {
                        pngCheck(tag[0].toInt() in 97..122)
                        copyPngChunk(input, null, thumbnail, length, buffer, crc)
                    }
                }
                val checksum = input.readInt()
                pngCheck(crc.value.toInt() == checksum)
                thumbnail?.writeInt(checksum)
                if (name == "IEND") break
            }
        }
        val h = checkNotNull(header)
        val combine = h.alpha || transparency != null && !h.indexed
        if (h.interlaced && h.rowBytes(h.width).toLong() * h.height > 8L * 1024 * 1024) {
            throw ImageProblem("インターレースPNGの展開サイズが8 MiBを超えています。インターレースなしで書き出してください。")
        }
        val indexed = palette.takeIf { h.indexed }
        val key = transparency?.takeIf { !h.indexed }?.let { bytes ->
            val stream = DataInputStream(bytes.inputStream())
            IntArray(h.colors) { stream.readUnsignedShort() }
        }
        val zlib = Inflater()
        try {
            idat.inputStream().buffered().use { compressed ->
                val rows = DataInputStream(InflaterInputStream(compressed, zlib, 64 * 1024))
                if (combine || h.interlaced) {
                    val compressor = Deflater(Deflater.BEST_SPEED)
                    try {
                        DeflaterOutputStream(encoded.outputStream().buffered(), compressor, 64 * 1024).use { output ->
                            val writer = PngRows(h, if (h.alpha) null else key)
                            decodePngRows(rows, h, indexed?.size?.div(3), unfilter = true) { row ->
                                writer.write(row, output)
                            }
                        }
                    } finally {
                        compressor.end()
                    }
                } else {
                    decodePngRows(rows, h, indexed?.size?.div(3), indexed != null) {}
                }
                pngCheck(rows.read() == -1 && zlib.finished() && zlib.remaining == 0 && compressed.read() == -1)
            }
        } finally {
            zlib.end()
        }
        if (!combine && !h.interlaced) {
            idat.inputStream().buffered().use { source -> encoded.outputStream().buffered().use { copyPdf(source, it) } }
        }
        val resultPalette = indexed?.also { colors ->
            transparency?.forEachIndexed { index, alpha ->
                for (i in index * 3 until index * 3 + 3) {
                    colors[i] = onWhite(colors[i].toInt() and 255, alpha.toInt() and 255, 255).toByte()
                }
            }
        }
        return ImageData(h.width, h.height, h.bits, h.colors, resultPalette, profile, orientation, predictor = true)
    } finally {
        idat.delete()
    }
}

private fun copyPngChunk(
    input: DataInputStream, output: OutputStream?, thumbnail: OutputStream?, length: Int, buffer: ByteArray, crc: CRC32,
) {
    var remaining = length
    while (remaining > 0) {
        checkpoint()
        val count = minOf(remaining, buffer.size)
        input.readFully(buffer, 0, count)
        crc.update(buffer, 0, count)
        output?.write(buffer, 0, count)
        thumbnail?.write(buffer, 0, count)
        remaining -= count
    }
}

private fun readPngProfile(bytes: ByteArray, components: Int): ByteArray? {
    val separator = bytes.indexOf(0)
    val offset = separator + 2
    if (separator !in 1..79 || offset >= bytes.size || bytes[separator + 1] != 0.toByte()) return null
    val inflater = Inflater()
    try {
        val input = InflaterInputStream(bytes.inputStream(offset, bytes.size - offset), inflater)
        val result = java.io.ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        while (true) {
            checkpoint()
            val count = input.read(buffer)
            if (count < 0) break
            pngCheck(result.size() + count <= MAX_ICC_BYTES)
            result.write(buffer, 0, count)
        }
        pngCheck(inflater.finished() && inflater.bytesRead == (bytes.size - offset).toLong())
        return result.toByteArray().takeIf { validIcc(it, components) }
    } catch (_: IOException) {
        return null
    } finally {
        inflater.end()
    }
}

private data class PngPass(val x: Int, val y: Int, val dx: Int, val dy: Int)
private val adam7 = listOf(
    PngPass(0, 0, 8, 8), PngPass(4, 0, 8, 8), PngPass(0, 4, 4, 8), PngPass(2, 0, 4, 4),
    PngPass(0, 2, 2, 4), PngPass(1, 0, 2, 2), PngPass(0, 1, 1, 2),
)

private fun decodePngRows(
    input: DataInputStream, h: PngHeader, colors: Int?, unfilter: Boolean, consume: (ByteArray) -> Unit,
) {
    val rowBytes = h.rowBytes(h.width)
    val raster = if (h.interlaced) ByteArray(rowBytes * h.height) else null
    for ((x, y, dx, dy) in if (h.interlaced) adam7 else listOf(PngPass(0, 0, 1, 1))) {
        val width = (h.width - x + dx - 1) / dx
        if (width <= 0 || y >= h.height) continue
        var previous = ByteArray(h.rowBytes(width))
        var row = ByteArray(previous.size)
        for (line in y until h.height step dy) {
            checkpoint()
            val filter = input.readUnsignedByte()
            pngCheck(filter in 0..4)
            input.readFully(row)
            if (unfilter) undoFilter(row, previous, filter, h.stride)
            if (colors != null) for (i in 0 until width) pngCheck(sample(row, i, h.bits) < colors)
            if (raster == null) {
                consume(row)
            } else if (h.bits < 8) {
                val base = line * rowBytes * (8 / h.bits)
                for (i in 0 until width) setSample(raster, base + x + i * dx, h.bits, sample(row, i, h.bits))
            } else {
                for (i in 0 until width) {
                    row.copyInto(raster, line * rowBytes + (x + i * dx) * h.stride, i * h.stride, (i + 1) * h.stride)
                }
            }
            val swap = previous
            previous = row
            row = swap
        }
    }
    if (raster != null) {
        val row = ByteArray(rowBytes)
        repeat(h.height) { y ->
            checkpoint()
            raster.copyInto(row, 0, y * rowBytes, (y + 1) * rowBytes)
            consume(row)
        }
    }
}

private fun undoFilter(row: ByteArray, previous: ByteArray, filter: Int, stride: Int) {
    if (filter == 0) return
    for (i in row.indices) {
        val a = if (i >= stride) row[i - stride].toInt() and 255 else 0
        val b = previous[i].toInt() and 255
        val c = if (i >= stride) previous[i - stride].toInt() and 255 else 0
        val addition = when (filter) {
            1 -> a
            2 -> b
            3 -> (a + b) / 2
            else -> {
                val da = abs(b - c)
                val db = abs(a - c)
                val dc = abs(a + b - 2 * c)
                if (da <= db && da <= dc) a else if (db <= dc) b else c
            }
        }
        row[i] = (row[i] + addition).toByte()
    }
}

private fun sample(row: ByteArray, index: Int, bits: Int): Int = when (bits) {
    8 -> row[index].toInt() and 255
    16 -> ((row[index * 2].toInt() and 255) shl 8) or (row[index * 2 + 1].toInt() and 255)
    else -> {
        val position = index * bits
        (row[position / 8].toInt() ushr (8 - bits - position % 8)) and ((1 shl bits) - 1)
    }
}

private fun setSample(row: ByteArray, index: Int, bits: Int, sample: Int) {
    when (bits) {
        8 -> row[index] = sample.toByte()
        16 -> {
            row[index * 2] = (sample ushr 8).toByte()
            row[index * 2 + 1] = sample.toByte()
        }
        else -> {
            val position = index * bits
            val shift = 8 - bits - position % 8
            val mask = ((1 shl bits) - 1) shl shift
            row[position / 8] = ((row[position / 8].toInt() and mask.inv()) or (sample shl shift)).toByte()
        }
    }
}

private fun onWhite(value: Int, alpha: Int, max: Int): Int =
    max - (((max - value).toLong() * alpha + max / 2) / max).toInt()

private class PngRows(private val h: PngHeader, private val key: IntArray?) {
    private val row = ByteArray((h.width * h.colors * h.bits + 7) / 8)
    private val max = (1 shl h.bits) - 1

    fun write(source: ByteArray, output: OutputStream) {
        if (!h.alpha && key == null) {
            output.write(0)
            output.write(source)
            return
        }
        var pixel = 0
        for (x in 0 until h.width) {
            val at = x * h.channels
            val alpha = when {
                h.alpha -> sample(source, at + h.colors, h.bits)
                key != null && key.indices.all { sample(source, at + it, h.bits) == key[it] } -> 0
                else -> max
            }
            repeat(h.colors) { channel ->
                val value = sample(source, at + channel, h.bits)
                setSample(row, pixel++, h.bits, onWhite(value, alpha, max))
            }
        }
        val stride = (h.colors * h.bits + 7) / 8
        for (i in row.lastIndex downTo stride) row[i] = (row[i] - row[i - stride]).toByte()
        output.write(1) // PNG Sub predictor, applied to bytes even for 16-bit samples.
        output.write(row)
    }
}
