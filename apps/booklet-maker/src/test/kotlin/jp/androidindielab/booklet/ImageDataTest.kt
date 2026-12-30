package jp.androidindielab.booklet

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.awt.color.ColorSpace
import java.awt.color.ICC_Profile
import java.awt.image.BufferedImage
import javax.imageio.IIOImage
import javax.imageio.ImageIO
import javax.imageio.ImageWriteParam
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.io.IOException
import java.nio.ByteBuffer
import java.util.zip.CRC32
import java.util.zip.DeflaterOutputStream
import java.util.zip.InflaterInputStream

class ImageDataTest {
    @get:Rule val temporary = TemporaryFolder()

    @Test fun naturalOrderAndEditing() {
        val names = listOf("p10.png", "p100000000000000000000.png", "p02.png", "p2.png", "P1.png")
            .sortedWith(naturalFileOrder)
        assertEquals(listOf("P1.png", "p2.png", "p02.png", "p10.png", "p100000000000000000000.png"), names)
        assertEquals(listOf("p02.png", "p2.png", "p10.png", "p100000000000000000000.png"),
            names.movePage(2, 0).removePage(1))
        assertEquals(names, names.movePage(0, -1).removePage(20))
    }

    @Test fun consecutivePagesAreGroupedIntoRanges() {
        assertEquals("", formatPageRanges(emptyList()))
        assertEquals("7", formatPageRanges(listOf(7)))
        assertEquals("1〜3、7", formatPageRanges(listOf(1, 2, 3, 7)))
        assertEquals("1、3〜4、6〜9", formatPageRanges(listOf(1, 3, 4, 6, 7, 8, 9)))
        assertEquals("1〜200", formatPageRanges((1..200).toList()))
    }

    @Test fun pngStopsReadingAtIendAndDoesNotCopyTheTrailer() {
        val output = temporary.newFile()
        val rows = byteArrayOf(0, 42)
        val valid = png(1, 1, 8, 0, rows)
        val source = ByteArrayInputStream(valid + byteArrayOf(100, 101, 102))
        val thumbnail = ByteArrayOutputStream()
        readImage(source, output, thumbnail)
        assertEquals(3, source.available())
        assertArrayEquals(valid, thumbnail.toByteArray())
        assertArrayEquals(zip(rows), output.readBytes())
    }

    @Test fun pngIgnoresUnusableIccButKeepsCompatibleProfiles() {
        val output = temporary.newFile()
        val rgb = ICC_Profile.getInstance(ColorSpace.CS_sRGB).data
        val gray = ICC_Profile.getInstance(ColorSpace.CS_GRAY).data
        val prefix = byteArrayOf(80, 0, 0)
        val rows = byteArrayOf(0, 42)
        val valid = png(1, 1, 8, 0, rows, "iCCP" to (prefix + zip(gray)))
        assertArrayEquals(gray, readImage(valid.inputStream(), output).icc)
        val oversized = ByteArray(MAX_ICC_BYTES + 1025)
        val badChunks = listOf(
            prefix + zip(rgb),
            prefix + zip(gray.clone().apply { this[0] = 99 }),
            prefix + zip(ByteArray(MAX_ICC_BYTES + 1)),
            prefix + zip(gray).dropLast(2).toByteArray(),
            prefix + byteArrayOf(1, 2, 3),
            oversized,
        )
        for (payload in badChunks) {
            val input = png(1, 1, 8, 0, rows, "iCCP" to payload)
            val thumbnail = ByteArrayOutputStream()
            val image = readImage(input.inputStream(), output, thumbnail)
            assertEquals(1, image.components)
            assertNull(image.icc)
            assertArrayEquals(png(1, 1, 8, 0, rows), thumbnail.toByteArray())
            assertArrayEquals(zip(rows), output.readBytes())
        }
        val badCrc = valid.clone().apply {
            val chunkStart = pngSignature.size + 25 // First chunk after IHDR.
            val crcStart = chunkStart + 8 + ByteBuffer.wrap(this).getInt(chunkStart)
            this[crcStart] = (this[crcStart].toInt() xor 1).toByte()
        }
        assertNull(readImage(badCrc.inputStream(), output).icc)
    }

    @Test fun jpegIgnoresIncompatibleCorruptAndIncompleteIcc() {
        val output = temporary.newFile()
        val original = jpegStructure(1, metadata = false)
        val rgb = ICC_Profile.getInstance(ColorSpace.CS_sRGB).data
        val gray = ICC_Profile.getInstance(ColorSpace.CS_GRAY).data
        val tag = "ICC_PROFILE\u0000".toByteArray()
        fun jpegWithIcc(parts: List<ByteArray>) = bytes {
            writeShort(0xffd8)
            parts.forEach { segment(0xe2, tag + it) }
            write(original, 2, original.size - 2)
        }
        val valid = jpegWithIcc(listOf(byteArrayOf(1, 1) + gray))
        assertArrayEquals(gray, readImage(valid.inputStream(), output).icc)
        val badProfiles = listOf(
            listOf(byteArrayOf(1, 1) + rgb),
            listOf(byteArrayOf(1, 1) + gray.clone().apply { this[0] = 99 }),
            listOf(byteArrayOf(1, 2) + gray),
            listOf(byteArrayOf(1, 2) + gray, byteArrayOf(1, 2) + gray),
            listOf(byteArrayOf(1)),
            (1..65).map { byteArrayOf(it.toByte(), 65) + ByteArray(65530 - tag.size) },
        )
        for (parts in badProfiles) {
            val image = readImage(jpegWithIcc(parts).inputStream(), output)
            assertEquals(1, image.components)
            assertNull(image.icc)
            assertArrayEquals(original, output.readBytes())
        }
    }

    @Test fun dpiUsesTheSamePaperFitAndMarginsAsImposition() {
        val image = PageSize(1000.0, 2000.0)
        fun dpi(options: Options) = imageDpi(impose(1, options), listOf(image)).single()
        val defaults = Options()
        assertEquals(2000 * 25.4 / 210, dpi(defaults), 0.01)
        assertEquals(1000 * 25.4 / 148.5, dpi(defaults.copy(fit = Fit.FILL)), 0.01)
        assertEquals(2000 * 25.4 / 190, dpi(defaults.copy(outerMm = 10)), 0.01)
        assertEquals(2000 * 25.4 / 257, dpi(defaults.copy(paper = Paper.B4)), 0.01)
    }

    @Test fun keepsOpaquePngIdatAndFlattensAlphaAndTransparencyKeys() {
        val output = temporary.newFile()
        val opaque = byteArrayOf(1, 10, 20, 30, 30, 30, 30)
        val data = readImage(png(2, 1, 8, 2, opaque).inputStream(), output)
        assertEquals(3, data.components)
        assertArrayEquals(zip(opaque), output.readBytes())
        val alpha = png(2, 1, 8, 6, byteArrayOf(0, 0, 0, 0, 0, 0, 0, 0, -128))
        readImage(alpha.inputStream(), output)
        assertArrayEquals(byteArrayOf(1, -1, -1, -1, -128, -128, -128), inflate(output.readBytes()))
        val gray16 = png(2, 1, 16, 0, byteArrayOf(0, 1, 2, 3, 4), "tRNS" to byteArrayOf(1, 2))
        readImage(gray16.inputStream(), output)
        assertArrayEquals(byteArrayOf(1, -1, -1, 4, 5), inflate(output.readBytes()))
        val indexed = png(2, 1, 1, 3, byteArrayOf(0, 64),
            "PLTE" to byteArrayOf(0, 0, 0, 10, 20, 30), "tRNS" to byteArrayOf(0))
        val palette = readImage(indexed.inputStream(), output).palette
        assertArrayEquals(byteArrayOf(-1, -1, -1, 10, 20, 30), palette)
        assertArrayEquals(byteArrayOf(0, 64), inflate(output.readBytes()))
    }

    @Test fun adam7PassesReconstructThePixelGrid() {
        val output = temporary.newFile()
        // 3 x 3 grayscale. Passes contain (0,0), (2,0), (0,2),(2,2), (1,0),(1,2), then row 1.
        val passes = byteArrayOf(0, 1, 0, 3, 0, 7, 9, 0, 2, 0, 8, 0, 4, 5, 6)
        val data = readImage(png(3, 3, 8, 0, passes, interlace = 1).inputStream(), output)
        assertEquals(3, data.height)
        assertArrayEquals(byteArrayOf(0, 1, 2, 3, 0, 4, 5, 6, 0, 7, 8, 9), inflate(output.readBytes()))
    }

    @Test fun rejectsMalformedPngWithoutWritingAPage() {
        val output = temporary.newFile()
        val valid = png(1, 1, 8, 0, byteArrayOf(0, 5))
        val invalid = listOf(
            valid.copyOf(valid.size - 1),
            valid.clone().apply { this[lastIndex] = 0 },
            png(1, 1, 8, 0, byteArrayOf(0)),
            png(1, 1, 8, 0, byteArrayOf(0, 5, 0, 5)),
            png(1, 1, 8, 0, byteArrayOf(5, 0)),
            png(Int.MAX_VALUE, Int.MAX_VALUE, 16, 6, byteArrayOf()),
            png(4300, 6071, 8, 2, byteArrayOf(), interlace = 1),
            png(1, 1, 2, 3, byteArrayOf(0, -64), "PLTE" to byteArrayOf(0, 0, 0)),
        )
        invalid.forEach { raw -> assertThrows(IOException::class.java) { readImage(raw.inputStream(), output) } }
        assertThrows(ImageProblem::class.java) { readImage("RIFFexampleWEBP".byteInputStream(), output) }
    }

    @Test fun jpegStructureRemovesMetadataAndKeepsScanDataAndOrientation() {
        val output = temporary.newFile()
        val original = jpegStructure(1)
        val data = readImage(original.inputStream(), output)
        assertEquals(6, data.orientation)
        assertEquals(2, data.pixelWidth)
        assertEquals(3, data.pixelHeight)
        assertEquals(0, data.jpegTransform)
        assertArrayEquals(jpegStructure(1, metadata = false), output.readBytes())
        assertFalse(output.readBytes().toString(Charsets.ISO_8859_1).contains("GPS"))
        val earlyEoi = original.copyOf(original.size - 3) + byteArrayOf(-1, -39)
        assertThrows(IOException::class.java) { readImage(earlyEoi.inputStream(), output) }
        val cmyk = assertThrows(ImageProblem::class.java) { readImage(jpegStructure(4).inputStream(), output) }
        assertTrue(cmyk.message.orEmpty().startsWith("CMYK"))
    }

    @Test fun jpegDiscardsBytesBetweenMarkersAndRestoresMissingEoi() {
        val output = temporary.newFile()
        val original = jpegStructure(1, metadata = false)
        val withoutEoi = original.copyOf(original.size - 2)
        val eoi = original.takeLast(2).toByteArray()
        val junk = byteArrayOf(12, -1, 0, 3, -1)
        val extraRestarts = byteArrayOf(-1, -48, -1, -43)
        val withGap = withoutEoi.copyOfRange(0, 2) + junk + withoutEoi.copyOfRange(2, withoutEoi.size)
        for (variant in listOf(withGap + junk + eoi, withoutEoi, withoutEoi + junk,
            withoutEoi + extraRestarts + eoi, withoutEoi + extraRestarts)) {
            readImage(variant.inputStream(), output)
            assertArrayEquals(original, output.readBytes())
        }
        assertThrows(IOException::class.java) {
            readImage(withoutEoi.copyOf(withoutEoi.size - 1).inputStream(), output)
        }
    }

    @Test fun validatesProgressiveScansAndCollectsIccWithoutKeepingAppMarkers() {
        val image = BufferedImage(79, 65, BufferedImage.TYPE_INT_RGB)
        for (y in 0 until image.height) for (x in 0 until image.width) {
            image.setRGB(x, y, ((x * 71 + y * 7919) xor (x * y * 137)) and 0xffffff)
        }
        val writer = ImageIO.getImageWritersByFormatName("jpeg").next()
        val jpeg = ByteArrayOutputStream()
        try {
            ImageIO.createImageOutputStream(jpeg).use { stream ->
                writer.output = stream
                val settings = writer.defaultWriteParam.apply { progressiveMode = ImageWriteParam.MODE_DEFAULT }
                writer.write(null, IIOImage(image, null, null), settings)
            }
        } finally {
            writer.dispose()
        }
        val icc = ICC_Profile.getInstance(ColorSpace.CS_sRGB).data
        val midpoint = icc.size / 2
        val original = jpeg.toByteArray()
        fun adobe(payload: ByteArray) = bytes {
            writeShort(0xffd8)
            segment(0xee, payload)
            write(original, 2, original.size - 2)
        }
        val marker = "Adobe".toByteArray() + ByteArray(6) + byteArrayOf(1)
        val cleaned = temporary.newFile()
        readImage(adobe(marker).inputStream(), cleaned)
        val expected = cleaned.readBytes()
        readImage(adobe(marker + byteArrayOf(42)).inputStream(), cleaned)
        assertArrayEquals(expected, cleaned.readBytes())
        for (bad in listOf(marker.copyOf(11), marker.copyOf(11) + byteArrayOf(3))) {
            assertThrows(IOException::class.java) { readImage(adobe(bad).inputStream(), cleaned) }
        }
        val withProfile = bytes {
            writeShort(0xffd8)
            val tag = "ICC_PROFILE\u0000".toByteArray()
            segment(0xe2, tag + byteArrayOf(2, 2) + icc.copyOfRange(midpoint, icc.size))
            segment(0xe2, tag + byteArrayOf(1, 2) + icc.copyOfRange(0, midpoint))
            write(original, 2, original.size - 2)
        }
        val output = temporary.newFile()
        val parsed = readImage(withProfile.inputStream(), output)
        assertEquals(3, parsed.components)
        assertEquals(79, parsed.width)
        assertArrayEquals(icc, parsed.icc)
        assertFalse(output.readBytes().toString(Charsets.ISO_8859_1).contains("ICC_PROFILE"))
        assertEquals(79, ImageIO.read(output).width)
        val normalized = output.readBytes()
        val withoutEoi = original.copyOf(original.size - 2)
        readImage(withoutEoi.inputStream(), output)
        assertArrayEquals(normalized, output.readBytes())

        val lastScan = (0 until original.lastIndex).last {
            original[it] == 0xff.toByte() && original[it + 1] == 0xda.toByte()
        }
        assertThrows(IOException::class.java) {
            readImage(original.copyOf(lastScan).inputStream(), output)
        }
        assertThrows(IOException::class.java) {
            readImage(withoutEoi.copyOf(withoutEoi.size - 1).inputStream(), output)
        }
    }

    @Test fun pngOrientation() {
        for (value in 0..9) {
            val tag = byteArrayOf(73,73,42,0,8,0,0,0,1,0,18,1,3,0,1,0,0,0,value.toByte(),0,0,0,0,0,0,0)
            val png = png(1, 1, 8, 0, byteArrayOf(0,0), "eXIf" to tag)
            assertEquals(if (value in 1..8) value else 1, readImage(png.inputStream(), temporary.newFile()).orientation)
        }
    }

    @Test fun mixedDigits() {
        val names = listOf("原稿２", "原稿1０", "原稿２1", "原稿１００")
        assertEquals(names, names.reversed().sortedWith(naturalFileOrder))
    }

    // A one-block JPEG with one DC and one AC Huffman symbol. Real JPEGs are tested on device.
    private fun jpegStructure(channels: Int, metadata: Boolean = true): ByteArray = bytes {
        writeShort(0xffd8)
        if (metadata) {
            segment(0xe1, "Exif\u0000\u0000".toByteArray() + byteArrayOf(
                77, 77, 0, 42, 0, 0, 0, 8, 0, 1, 1, 18, 0, 3, 0, 0, 0, 1, 0, 6, 0, 0,
            ) + "GPS".toByteArray())
            segment(0xfe, "private description".toByteArray())
        }
        if (channels == 4) segment(0xee, "Adobe".toByteArray() + ByteArray(6) + byteArrayOf(2))
        segment(0xc0, bytes {
            writeByte(8)
            writeShort(2)
            writeShort(3)
            writeByte(channels)
            repeat(channels) { write(byteArrayOf((it + 1).toByte(), 17, 0)) }
        })
        segment(0xdb, byteArrayOf(0) + ByteArray(64) { 1 })
        segment(0xc4, byteArrayOf(0, 1) + ByteArray(16) + byteArrayOf(16, 1) + ByteArray(16))
        segment(0xda, byteArrayOf(1, 1, 0, 0, 63, 0))
        writeByte(0x3f)
        writeShort(0xffd9)
    }

    private fun DataOutputStream.segment(marker: Int, payload: ByteArray) {
        writeShort(0xff00 or marker)
        writeShort(payload.size + 2)
        write(payload)
    }

    private fun png(w: Int, h: Int, bits: Int, type: Int, rows: ByteArray,
                    vararg extra: Pair<String, ByteArray>, interlace: Int = 0): ByteArray = bytes {
        write(pngSignature)
        chunk("IHDR", bytes {
            writeInt(w); writeInt(h); write(byteArrayOf(bits.toByte(), type.toByte(), 0, 0, interlace.toByte()))
        })
        extra.forEach { (tag, value) -> chunk(tag, value) }
        chunk("IDAT", zip(rows))
        chunk("IEND", byteArrayOf())
    }

    private fun DataOutputStream.chunk(tag: String, payload: ByteArray) {
        val name = tag.toByteArray()
        writeInt(payload.size)
        write(name)
        write(payload)
        writeInt(CRC32().apply { update(name); update(payload) }.value.toInt())
    }

    private fun bytes(write: DataOutputStream.() -> Unit) =
        ByteArrayOutputStream().also { DataOutputStream(it).use(write) }.toByteArray()

    private fun zip(value: ByteArray) =
        ByteArrayOutputStream().also { DeflaterOutputStream(it).use { zip -> zip.write(value) } }.toByteArray()

    private fun inflate(value: ByteArray) = InflaterInputStream(value.inputStream()).use { it.readBytes() }
}
