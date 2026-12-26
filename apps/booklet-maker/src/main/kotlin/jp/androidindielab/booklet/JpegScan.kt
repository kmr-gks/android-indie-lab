package jp.androidindielab.booklet

import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.IOException

internal fun jpegCheck(condition: Boolean) {
    if (!condition) throw IOException("Invalid JPEG structure or scan")
}

internal fun ByteArray.u8(index: Int) = this[index].toInt() and 255
internal fun ByteArray.u16(index: Int) = (u8(index) shl 8) or u8(index + 1)

/** Checks the coded block count, without decoding a raster or changing the compressed bytes. */
internal class JpegScan(header: ByteArray, private val progressive: Boolean) {
    private class Component(val id: Int, val h: Int, val v: Int) {
        val levels = IntArray(64) { -1 }
        var blocks: LongArray? = null
    }

    private val width = header.u16(3)
    private val height = header.u16(1)
    private val components = (0 until header.u8(5)).map {
        val at = 6 + 3 * it
        val sampling = header.u8(at + 1)
        val h = sampling ushr 4
        val v = sampling and 15
        jpegCheck(h in 1..4 && v in 1..4 && header.u8(at + 2) < 4)
        Component(header.u8(at), h, v)
    }
    private val hMax = components.maxOf { it.h }
    private val vMax = components.maxOf { it.v }
    private val mcuWide = (width + 8 * hMax - 1) / (8 * hMax)
    private val mcuHigh = (height + 8 * vMax - 1) / (8 * vMax)

    val complete get() = components.all { it.levels[0] >= 0 }
    val completeWithoutEoi get() = components.all { component -> component.levels.all { it == 0 } }

    fun copy(input: DataInputStream, output: DataOutputStream, header: ByteArray,
             tables: Array<JpegHuffman?>, restartInterval: Int) {
        val count = header.u8(0)
        val start = header.u8(1 + 2 * count)
        val end = header.u8(2 + 2 * count)
        val high = header.u8(3 + 2 * count) ushr 4
        val low = header.u8(3 + 2 * count) and 15
        if (progressive) {
            jpegCheck(start in 0..63 && end in start..63 && low <= 13 && (high == 0 || high == low + 1))
            jpegCheck(if (start == 0) end == 0 else count == 1)
        } else {
            jpegCheck(start == 0 && end == 63 && high == 0 && low == 0)
        }
        val readers = (0 until count).map { scanIndex ->
            val component = components.first { it.id == header.u8(1 + 2 * scanIndex) }
            val selectors = header.u8(2 + scanIndex * 2)
            jpegCheck(selectors ushr 4 < 4 && selectors and 15 < 4)
            for (i in start..end) {
                jpegCheck(component.levels[i] == if (high == 0) -1 else high)
                component.levels[i] = low
            }
            if (progressive && start > 0) {
                jpegCheck(component.levels[0] >= 0)
                if (component.blocks == null) {
                    val bytes = components.sumOf { it.h.toLong() * it.v } * mcuWide * mcuHigh * 8
                    if (bytes > 12 * 1024 * 1024) {
                        throw ImageProblem("プログレッシブJPEGの検査に必要なメモリが上限を超えます。標準のJPEGかPNGで書き出してください。")
                    }
                    component.blocks = LongArray(mcuWide * mcuHigh * component.h * component.v)
                }
            }
            val dc = if (start == 0 && high == 0) tables[selectors ushr 4] ?: throw IOException("Missing DC table") else null
            val ac = if (end > 0) tables[4 + (selectors and 15)] ?: throw IOException("Missing AC table") else null
            BlockReader(component, dc, ac, start, end, high != 0, progressive)
        }
        val interleaved = count > 1
        val first = readers.first().component
        val across = if (interleaved) mcuWide else (width * first.h + 8 * hMax - 1) / (8 * hMax)
        val down = if (interleaved) mcuHigh else (height * first.v + 8 * vMax - 1) / (8 * vMax)
        val bits = JpegBits(input, output)
        var mcu = 0
        var restart = 0
        for (y in 0 until down) {
            checkpoint()
            for (x in 0 until across) {
                if (restartInterval > 0 && mcu != 0 && mcu % restartInterval == 0) {
                    jpegCheck(readers.all { it.skip == 0 })
                    jpegCheck(bits.restartMarker() == 0xd0 + restart)
                    output.writeShort(0xffd0 + restart)
                    restart = (restart + 1) % 8
                }
                for (reader in readers) {
                    val component = reader.component
                    if (interleaved) {
                        repeat(component.h * component.v) { reader.read(bits, 0) }
                    } else {
                        reader.read(bits, y * mcuWide * component.h + x)
                    }
                }
                mcu++
            }
        }
        jpegCheck(readers.all { it.skip == 0 })
    }

    private class BlockReader(
        val component: Component, val dc: JpegHuffman?, val ac: JpegHuffman?,
        val start: Int, val end: Int, val refining: Boolean, val progressive: Boolean,
    ) {
        var skip = 0
            private set

        fun read(bits: JpegBits, block: Int) {
            if (start == 0) {
                if (refining) bits.read(1)
                else {
                    val size = checkNotNull(dc).read(bits)
                    jpegCheck(size <= 11)
                    bits.read(size)
                }
                if (end == 0) return
            }
            val table = checkNotNull(ac)
            val blocks = component.blocks
            var nonzero = blocks?.get(block) ?: 0
            var position = maxOf(start, 1)
            if (skip == 0) {
                while (position <= end) {
                    val symbol = table.read(bits)
                    val run = symbol ushr 4
                    val size = symbol and 15
                    if (size == 0 && run != 15) {
                        jpegCheck(progressive || run == 0)
                        skip = (1 shl run) + bits.read(run)
                        break
                    }
                    jpegCheck(size <= 10 && (!refining || size in 0..1))
                    val insert = size != 0
                    if (refining && insert) bits.read(1)
                    var zeros = if (insert) run else 16
                    while (position <= end) {
                        if (refining && (nonzero and (1L shl position)) != 0L) {
                            bits.read(1)
                        } else {
                            if (zeros == 0) break
                            zeros--
                            if (!insert && zeros == 0) {
                                position++
                                break
                            }
                        }
                        position++
                    }
                    jpegCheck(zeros == 0 && (!insert || position <= end))
                    if (insert) {
                        if (!refining) bits.read(size)
                        nonzero = nonzero or (1L shl position++)
                    }
                }
            }
            if (skip > 0) {
                if (refining) while (position <= end) {
                    if ((nonzero and (1L shl position++)) != 0L) bits.read(1)
                }
                skip--
            }
            if (blocks != null) blocks[block] = nonzero
        }
    }
}

internal class JpegHuffman(counts: ByteArray, private val values: ByteArray) {
    private val last = IntArray(16)
    private val offsets = IntArray(16)

    init {
        var code = 0
        var index = 0
        for (i in counts.indices) {
            val count = counts.u8(i)
            offsets[i] = index - code
            code += count
            index += count
            jpegCheck(code < (2 shl i))
            last[i] = if (count == 0) -1 else code - 1
            code = code shl 1
        }
    }

    fun read(bits: JpegBits): Int {
        var code = 0
        for (i in last.indices) {
            code = (code shl 1) or bits.read(1)
            if (code <= last[i]) return values.u8(code + offsets[i])
        }
        throw IOException("Invalid JPEG Huffman code")
    }
}

internal class JpegBits(private val source: DataInputStream, private val target: DataOutputStream) {
    private var byte = 0
    private var available = 0

    fun read(size: Int): Int {
        var remaining = size
        var value = 0
        while (remaining > 0) {
            if (available == 0) {
                byte = source.readUnsignedByte()
                target.write(byte)
                if (byte == 0xff) {
                    jpegCheck(source.readUnsignedByte() == 0)
                    target.write(0)
                }
                available = 8
            }
            val use = minOf(remaining, available)
            available -= use
            remaining -= use
            value = (value shl use) or ((byte ushr available) and ((1 shl use) - 1))
        }
        return value
    }

    fun restartMarker(): Int {
        available = 0
        jpegCheck(source.readUnsignedByte() == 0xff)
        var code = source.readUnsignedByte()
        var fill = 0
        while (code == 0xff) {
            if (fill++ % 65536 == 0) checkpoint()
            code = source.readUnsignedByte()
        }
        jpegCheck(code != 0)
        return code
    }
}
