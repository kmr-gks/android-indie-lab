package jp.androidindielab.booklet

import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.io.IOException

internal fun readJpeg(input: DataInputStream, encoded: File): ImageData {
    jpegCheck(input.readUnsignedShort() == 0xffd8)
    var frame: ByteArray? = null
    var orientation = 1
    var adobe: Int? = null
    var jfif = false
    var scans = 0
    var coding: JpegScan? = null
    var restart = 0
    val huffman = arrayOfNulls<JpegHuffman>(8)
    val quantization = BooleanArray(4)
    var badProfile = false
    var profileCount = 0
    var profileSize = 0
    val profiles = mutableMapOf<Int, ByteArray>()

    DataOutputStream(encoded.outputStream().buffered()).use { output ->
        output.writeShort(0xffd8)
        var marker = readMarker(input)
        while (marker >= 0 && marker != 0xd9) {
            checkpoint()
            jpegCheck(marker in 0xc0..0xfe && marker !in 0xd0..0xd8)
            val length = input.readUnsignedShort() - 2
            jpegCheck(length >= 0)
            val segment = ByteArray(length).also(input::readFully)
            when (marker) {
                0xc0, 0xc1, 0xc2 -> {
                    jpegCheck(frame == null && length >= 6 && segment.u8(0) == 8)
                    val components = segment.u8(5)
                    if (components == 4) {
                        throw ImageProblem("CMYKのJPEGは印刷時の色を保証できません。RGBかグレースケールで書き出してください。")
                    }
                    jpegCheck(components in setOf(1, 3) && length == 6 + 3 * components)
                    jpegCheck((0 until components).map { segment.u8(6 + it * 3) }.toSet().size == components)
                    imageDimensions(segment.u16(3), segment.u16(1))
                    frame = segment
                    coding = JpegScan(segment, marker == 0xc2)
                }
                0xc4 -> {
                    var offset = 0
                    jpegCheck(length > 0)
                    while (offset < length) {
                        jpegCheck(offset + 17 <= length)
                        val kind = segment.u8(offset++)
                        jpegCheck(kind ushr 4 in 0..1 && kind and 15 < 4)
                        val counts = segment.copyOfRange(offset, offset + 16)
                        offset += 16
                        val symbols = counts.sumOf { it.toInt() and 255 }
                        jpegCheck(symbols in 1..256 && offset + symbols <= length)
                        huffman[(kind ushr 4) * 4 + (kind and 15)] =
                            JpegHuffman(counts, segment.copyOfRange(offset, offset + symbols))
                        offset += symbols
                    }
                }
                in 0xc0..0xcf ->
                    throw ImageProblem("対応していないJPEGの圧縮方式です。一般的なRGBのJPEGかPNGで書き出してください。")
                0xda -> {
                    val header = frame ?: throw IOException("Missing JPEG frame")
                    jpegCheck(length >= 6)
                    val count = segment.u8(0)
                    jpegCheck(count in 1..header.u8(5) && length == 4 + count * 2 && ++scans <= 1024)
                    val ids = (0 until count).map { segment.u8(1 + 2 * it) }
                    jpegCheck(ids.toSet().size == count &&
                        ids.all { id -> (0 until header.u8(5)).any { header.u8(6 + it * 3) == id } })
                    jpegCheck(ids.all { id ->
                        val index = (0 until header.u8(5)).first { header.u8(6 + it * 3) == id }
                        quantization[header.u8(8 + index * 3)]
                    })
                }
                0xe0 -> if (segment.startsWithAscii("JFIF\u0000")) {
                    jpegCheck(length >= 14)
                    jfif = true
                }
                0xe1 -> if (segment.startsWithAscii("Exif\u0000\u0000")) orientation = exifOrientation(segment)
                0xe2 -> if (!badProfile && segment.startsWithAscii("ICC_PROFILE\u0000")) {
                    val index = if (length > 14) segment.u8(12) else 0
                    val total = if (length > 14) segment.u8(13) else 0
                    if (index !in 1..total || (profileCount != 0 && total != profileCount) ||
                        index in profiles || profileSize + length - 14 > MAX_ICC_BYTES) {
                        badProfile = true
                        profiles.clear()
                    } else {
                        profileCount = total
                        profileSize += length - 14
                        profiles[index] = segment.copyOfRange(14, length)
                    }
                }
                0xee -> if (segment.startsWithAscii("Adobe")) {
                    jpegCheck(length >= 12 && segment.u8(11) in 0..2 && adobe == null)
                    adobe = segment.u8(11)
                }
                0xdd -> {
                    jpegCheck(length == 2)
                    restart = segment.u16(0)
                }
                0xdb -> {
                    var offset = 0
                    jpegCheck(length > 0)
                    while (offset < length) {
                        val kind = segment.u8(offset++)
                        val precision = kind ushr 4
                        val index = kind and 15
                        jpegCheck(precision in 0..1 && index < 4 && offset + 64 * (1 + precision) <= length)
                        repeat(64) {
                            val value = if (precision == 0) segment.u8(offset) else segment.u16(offset)
                            jpegCheck(value != 0)
                            offset += 1 + precision
                        }
                        quantization[index] = true
                    }
                }
                in 0xe0..0xef, 0xfe -> Unit
                else -> throw ImageProblem("対応していないJPEGの構造です。JPEGかPNGで書き出し直してください。")
            }
            // Keep only coding segments and the color transform. All EXIF, XMP and comments go away.
            if (marker !in 0xe0..0xef && marker != 0xfe || marker == 0xee && segment.startsWithAscii("Adobe")) {
                output.writeShort(0xff00 or marker)
                val kept = if (marker == 0xee) 12 else length
                output.writeShort(kept + 2)
                output.write(segment, 0, kept)
            }
            if (marker == 0xda) checkNotNull(coding).copy(input, output, segment, huffman, restart)
            marker = readMarker(input)
            if (marker in 0xd0..0xd7) {
                jpegCheck(scans > 0)
                do { marker = readMarker(input) } while (marker in 0xd0..0xd7)
                jpegCheck(marker == 0xd9 || marker < 0)
            }
        }
        jpegCheck(coding?.complete == true && (marker == 0xd9 || coding.completeWithoutEoi))
        output.writeShort(0xffd9)
    }
    val header = frame ?: throw IOException("Missing JPEG frame")
    val channels = header.u8(5)
    jpegCheck(adobe != 2)
    val profile = if (!badProfile && profileCount > 0 && profiles.size == profileCount) {
        val bytes = ByteArray(profileSize)
        var offset = 0
        for (index in 1..profileCount) {
            val part = profiles.getValue(index)
            part.copyInto(bytes, offset)
            offset += part.size
        }
        bytes.takeIf { validIcc(it, channels) }
    } else null
    val rgbIds = channels == 3 && header.u8(6) == 82 && header.u8(9) == 71 && header.u8(12) == 66
    val transform = if (channels == 1) 0 else adobe ?: if (rgbIds && !jfif) 0 else 1
    return ImageData(header.u16(3), header.u16(1), 8, channels, icc = profile,
        orientation = orientation, jpegTransform = transform)
}

private fun readMarker(input: DataInputStream): Int {
    var prefix = false
    var bytes = 0
    while (true) {
        if (bytes++ % 65536 == 0) checkpoint()
        val value = input.read()
        if (value < 0) return value
        if (prefix && value != 0 && value != 0xff) return value
        prefix = value == 0xff
    }
}

private fun ByteArray.startsWithAscii(prefix: String): Boolean =
    size >= prefix.length && prefix.indices.all { u8(it) == prefix[it].code }

internal fun exifOrientation(bytes: ByteArray, base: Int = 6): Int {
    if (bytes.size < base + 8) return 1
    val little = bytes.u16(base) == 0x4949
    if (!little && bytes.u16(base) != 0x4d4d) return 1
    fun short(at: Int) = if (little) bytes.u8(at) or (bytes.u8(at + 1) shl 8) else bytes.u16(at)
    fun integer(at: Int): Long = if (little) short(at).toLong() or (short(at + 2).toLong() shl 16)
        else (short(at).toLong() shl 16) or short(at + 2).toLong()
    if (short(base + 2) != 42) return 1
    val offset = integer(base + 4) + base
    if (offset !in (base + 8L)..(bytes.size - 2).toLong()) return 1
    val start = offset.toInt()
    val entries = short(start)
    if (start + 2L + entries * 12L > bytes.size) return 1
    repeat(entries) { i ->
        val at = start + 2 + i * 12
        if (short(at) == 0x0112 && short(at + 2) == 3 && integer(at + 4) == 1L) {
            return short(at + 8).takeIf { it in 1..8 } ?: 1
        }
    }
    return 1
}

internal fun validIcc(profile: ByteArray, components: Int): Boolean {
    val space = if (components == 1) "GRAY" else "RGB "
    if (profile.size < 132 || !space.indices.all { profile[16 + it].toInt() == space[it].code } ||
        !("acsp".indices.all { profile[36 + it].toInt() == "acsp"[it].code })) {
        return false
    }
    if (DataInputStream(profile.inputStream()).readInt() != profile.size) return false
    val entries = DataInputStream(profile.inputStream(128, profile.size - 128))
    val count = entries.readInt()
    val headerSize = 132L + count * 12L
    if (count <= 0 || headerSize > profile.size) return false
    repeat(count) {
        checkpoint()
        entries.readInt() // Tag signature.
        val offset = entries.readInt()
        val length = entries.readInt()
        if (offset < headerSize || length < 8 || offset.toLong() + length > profile.size) return false
    }
    return true
}
