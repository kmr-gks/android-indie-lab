package jp.androidindielab.booklet

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.cos.COSName
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.graphics.form.PDFormXObject
import com.tom_roush.pdfbox.pdmodel.graphics.image.PDImageXObject
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.zip.CRC32
import java.util.zip.DeflaterOutputStream
import kotlin.math.abs

@RunWith(AndroidJUnit4::class)
class ImageImpositionTest {
    private lateinit var work: File
    private lateinit var files: ImageFiles
    private lateinit var pdf: PdfFiles

    @Before fun setup() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        PDFBoxResourceLoader.init(context)
        work = File.createTempFile("image-test-", "", context.cacheDir).apply { delete(); mkdir() }
        files = ImageFiles(work)
        pdf = PdfFiles(work)
    }

    @After fun cleanup() {
        work.deleteRecursively()
    }

    @Test fun jpegOrientationsColorsAndMetadataSurviveImpositionAsIntended() {
        val original = createJpeg()
        val pages = (1..8).map { orientation ->
            val bytes = withExif(original, orientation)
            files.import("$orientation.jpg", bytes.inputStream())
        }
        val proof = write(pages)
        val corners = listOf(
            listOf(0, 1, 2, 3), listOf(1, 0, 3, 2), listOf(3, 2, 1, 0), listOf(2, 3, 0, 1),
            listOf(0, 2, 1, 3), listOf(2, 0, 3, 1), listOf(3, 1, 2, 0), listOf(1, 3, 0, 2),
        )
        val colors = listOf(Color.RED, Color.GREEN, Color.BLUE, Color.YELLOW)
        pages.forEachIndexed { index, page ->
            assertEquals(index + 1, page.data.orientation)
            val expected = corners[index].map(colors::get)
            for ((corner, point) in listOf(.25 to .25, .75 to .25, .25 to .75, .75 to .75).withIndex()) {
                closeColor(expected[corner], pixel(proof, index + 1, page.pixels, point.first, point.second))
            }
            // The part of the slot beyond a landscape image must still be white.
            if (index < 4) assertEquals(Color.WHITE, pixel(proof, index + 1, page.pixels, .5, -.1))
        }
        PDDocument.load(proof.export).use { output ->
            val embedded = embeddedImages(output)
            assertEquals(8, embedded.size)
            embedded.forEach { image ->
                assertEquals(COSName.DCT_DECODE, image.cosObject.filters)
                val raw = image.cosObject.createRawInputStream().use { it.readBytes() }
                assertArrayEquals(scan(original), scan(raw))
                assertFalse(raw.toString(Charsets.ISO_8859_1).contains("Exif"))
            }
        }
        val serialized = proof.export.readBytes().toString(Charsets.ISO_8859_1)
        assertFalse(serialized.contains("GPS-PRIVATE-LOCATION"))
        assertFalse(serialized.contains("XMP-PRIVATE"))
        assertFalse(serialized.contains("PRIVATE-COMMENT"))
    }

    @Test fun pngPixelsStayLosslessAndTransparencyPrintsOnWhite() {
        val width = 80
        val height = 120
        val raw = ByteArray(height * (1 + 3 * width))
        val alpha = ByteArray(height * (1 + 4 * width))
        repeat(height) { y ->
            repeat(width) { x ->
                val color = if (x < width / 2) byteArrayOf(0, 0, -1) else byteArrayOf(-1, 0, 0)
                color.copyInto(raw, y * (1 + 3 * width) + 1 + x * 3)
                val position = y * (1 + 4 * width) + 1 + x * 4
                color.copyInto(alpha, position)
                alpha[position + 3] = if (y < height / 2) 0 else 128.toByte()
            }
        }
        val opaque = files.import("opaque.png", png(width, height, 2, raw).inputStream())
        val transparent = files.import("alpha.png", png(width, height, 6, alpha).inputStream())
        val proof = write(listOf(opaque, transparent))
        closeColor(Color.BLUE, pixel(proof, 1, opaque.pixels, .25, .25))
        closeColor(Color.RED, pixel(proof, 1, opaque.pixels, .75, .75))
        assertEquals(Color.WHITE, pixel(proof, 2, transparent.pixels, .25, .25))
        closeColor(Color.rgb(127, 127, 255), pixel(proof, 2, transparent.pixels, .25, .75))
        PDDocument.load(proof.export).use { output ->
            val embedded = embeddedImages(output).associateBy { image ->
                image.createInputStream().use { it.readBytes()[0].toInt() and 255 }
            }
            val opaqueExpected = raw.indices.filter { it % (1 + 3 * width) != 0 }.map { raw[it] }.toByteArray()
            assertArrayEquals(opaqueExpected, embedded.getValue(0).createInputStream().use { it.readBytes() })
            val whiteExpected = ByteArray(width * height * 3) { i ->
                val x = i / 3 % width
                val y = i / 3 / width
                if (y < height / 2 || i % 3 == if (x < width / 2) 2 else 0) 255.toByte() else 127
            }
            assertArrayEquals(whiteExpected, embedded.getValue(255).createInputStream().use { it.readBytes() })
        }
    }

    @Test fun grayscaleJpegAndSixteenBitPngRender() {
        val grayJpeg = createJpeg(gray = true)
        val bytes = png(32, 32, 0, ByteArray(32 * 65) { i ->
            if (i % 65 == 0 || i % 65 < 33) 0 else 255.toByte()
        }, bits = 16)
        val gray = files.import("gray.jpg", grayJpeg.inputStream())
        val gray16 = files.import("gray16.png", bytes.inputStream())
        val proof = write(listOf(gray, gray16))
        closeColor(Color.rgb(64, 64, 64), pixel(proof, 1, gray.pixels, .25, .25))
        closeColor(Color.BLACK, pixel(proof, 2, gray16.pixels, .25, .5))
        closeColor(Color.WHITE, pixel(proof, 2, gray16.pixels, .75, .5))
        PDDocument.load(proof.export).use { output ->
            val raw = embeddedImages(output).single { it.bitsPerComponent == 16 }
            assertEquals(32 * 32 * 2, raw.createInputStream().use { it.readBytes().size })
        }
    }

    @Test fun unusableProfilesFallBackToDeviceColorSpacesInExport() {
        val jpeg = createJpeg(gray = true)
        val brokenProfile = ByteArrayOutputStream().also { buffer ->
            DataOutputStream(buffer).use { stream ->
                val part = "ICC_PROFILE\u0000".toByteArray() + byteArrayOf(1, 2, 42)
                stream.writeShort(0xffd8)
                stream.writeShort(0xffe2)
                stream.writeShort(part.size + 2)
                stream.write(part)
                stream.write(jpeg, 2, jpeg.size - 2)
            }
        }.toByteArray()
        val png = png(1, 1, 2, byteArrayOf(0, 40, 80, 120),
            extra = listOf("iCCP" to byteArrayOf(80, 0, 0, 1, 2, 3)))
        val pages = listOf(files.import("gray.jpg", brokenProfile.inputStream()),
            files.import("rgb.png", png.inputStream()))
        PDDocument.load(write(pages).export).use { output ->
            assertEquals(setOf(COSName.DEVICEGRAY, COSName.DEVICERGB),
                embeddedImages(output).map { it.cosObject.getDictionaryObject(COSName.COLORSPACE) }.toSet())
        }
    }

    @Test fun palettedAndGrayAlphaPngRenderWithWhitePaper() {
        val palette = byteArrayOf(0, 0, -1, -1, 0, 0)
        val indexed = png(8, 8, 3, ByteArray(16) { if (it % 2 == 0) 0 else 15 }, bits = 1,
            extra = listOf("PLTE" to palette, "tRNS" to byteArrayOf(0)))
        val gray = png(8, 8, 4, ByteArray(8 * 17) { i ->
            val column = i % 17
            if (column % 2 == 0 && column >= 10) 255.toByte() else 0
        })
        val pages = listOf(files.import("palette.png", indexed.inputStream()), files.import("alpha-gray.png", gray.inputStream()))
        val proof = write(pages)
        assertEquals(Color.WHITE, pixel(proof, 1, pages[0].pixels, .25, .5))
        closeColor(Color.RED, pixel(proof, 1, pages[0].pixels, .75, .5))
        assertEquals(Color.WHITE, pixel(proof, 2, pages[1].pixels, .25, .5))
        closeColor(Color.BLACK, pixel(proof, 2, pages[1].pixels, .75, .5))
    }

    private fun write(pages: List<ImagePage>): Proof {
        val manuscript = pdf.imageManuscript(File(work, "original.pdf"), pages, "画像")
        return pdf.write(manuscript, impose(pages.size, Options(keepBack = false))) { _, _ -> }
    }

    private fun pixel(proof: Proof, number: Int, size: PageSize, x: Double, y: Double): Int {
        val (face, slot) = proof.layout.byPage.getValue(number)
        val image = place(slot, size.width, size.height, proof.layout.options).image
        val bitmap = Bitmap.createBitmap(842, 596, Bitmap.Config.ARGB_8888)
        try {
            bitmap.eraseColor(Color.WHITE)
            ParcelFileDescriptor.open(proof.export, ParcelFileDescriptor.MODE_READ_ONLY).use { descriptor ->
                PdfRenderer(descriptor).use { renderer ->
                    renderer.openPage(face).use { page ->
                        page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    }
                }
            }
            return bitmap.getPixel((slot.box.x + image.x + image.w * x).toInt(),
                (slot.box.y + image.y + image.h * y).toInt())
        } finally {
            bitmap.recycle()
        }
    }

    private fun closeColor(expected: Int, actual: Int) {
        assertTrue("expected ${Integer.toHexString(expected)}, got ${Integer.toHexString(actual)}",
            abs(Color.red(expected) - Color.red(actual)) < 12 &&
                abs(Color.green(expected) - Color.green(actual)) < 12 &&
                abs(Color.blue(expected) - Color.blue(actual)) < 12)
    }

    private fun embeddedImages(document: PDDocument): List<PDImageXObject> =
        document.pages.flatMap { page ->
            page.resources.xObjectNames.flatMap { name ->
                val form = page.resources.getXObject(name) as PDFormXObject
                form.resources.xObjectNames.map { form.resources.getXObject(it) as PDImageXObject }
            }
        }

    private fun createJpeg(gray: Boolean = false): ByteArray {
        // Minimal baseline grayscale JPEG, 8×8, each sample 64 (one luminance block).
        if (gray) return android.util.Base64.decode(
            "/9j/4AAQSkZJRgABAQAAAQABAAD/2wBDAAgGBgcGBQgHBwcJCQgKDBQNDAsLDBkSEw8UHRofHh0aHBwgJC4nICIsIxwcKDcpLDAxNDQ0Hyc5PTgyPC4zNDL/wAALCAAIAAgBAREA/8QAHwAAAQUBAQEBAQEAAAAAAAAAAAECAwQFBgcICQoL/8QAtRAAAgEDAwIEAwUFBAQAAAF9AQIDAAQRBRIhMUEGE1FhByJxFDKBkaEII0KxwRVS0fAkM2JyggkKFhcYGRolJicoKSo0NTY3ODk6Q0RFRkdISUpTVFVWV1hZWmNkZWZnaGlqc3R1dnd4eXqDhIWGh4iJipKTlJWWl5iZmqKjpKWmp6ipqrKztLW2t7i5usLDxMXGx8jJytLT1NXW19jZ2uHi4+Tl5ufo6erx8vP09fb3+Pn6/9oACAEBAAA/APP6/9k=",
            android.util.Base64.DEFAULT,
        )
        val bitmap = Bitmap.createBitmap(96, 64, Bitmap.Config.ARGB_8888)
        try {
            for (y in 0 until bitmap.height) for (x in 0 until bitmap.width) {
                val color = if (y < 32) {
                    if (x < 48) Color.RED else Color.GREEN
                } else if (x < 48) Color.BLUE else Color.YELLOW
                bitmap.setPixel(x, y, color)
            }
            return ByteArrayOutputStream().also { bitmap.compress(Bitmap.CompressFormat.JPEG, 98, it) }.toByteArray()
        } finally {
            bitmap.recycle()
        }
    }

    private fun withExif(jpeg: ByteArray, orientation: Int): ByteArray {
        val tiff = ByteBuffer.allocate(140).order(ByteOrder.LITTLE_ENDIAN)
        tiff.putShort(0x4949).putShort(42).putInt(8).putShort(2)
        tiff.putShort(0x0112).putShort(3).putInt(1).putShort(orientation.toShort()).putShort(0)
        tiff.putShort(0x8825.toShort()).putShort(4).putInt(1).putInt(38)
        tiff.putInt(0).putShort(4)
        tiff.putShort(1).putShort(2).putInt(2).putInt('N'.code)
        tiff.putShort(2).putShort(5).putInt(3).putInt(92)
        tiff.putShort(3).putShort(2).putInt(2).putInt('E'.code)
        tiff.putShort(4).putShort(5).putInt(3).putInt(116)
        tiff.putInt(0)
        for (coordinate in listOf(35, 12, 34, 139, 56, 12)) tiff.putInt(coordinate).putInt(1)
        val metadata = "Exif\u0000\u0000".toByteArray() + tiff.array() + "GPS-PRIVATE-LOCATION".toByteArray()
        return ByteArrayOutputStream().also { bytes ->
            DataOutputStream(bytes).use {
                it.writeShort(0xffd8)
                for ((marker, value) in listOf(0xffe1 to metadata, 0xffe1 to "http://ns.adobe.com/xap/1.0/\u0000XMP-PRIVATE".toByteArray(),
                    0xfffe to "PRIVATE-COMMENT".toByteArray())) {
                    it.writeShort(marker)
                    it.writeShort(value.size + 2)
                    it.write(value)
                }
                it.write(jpeg, 2, jpeg.size - 2)
            }
        }.toByteArray()
    }

    private fun scan(data: ByteArray): ByteArray {
        var i = 2
        while (i + 4 <= data.size && (data[i + 1].toInt() and 255) != 0xda) {
            val length = ((data[i + 2].toInt() and 255) shl 8) + (data[i + 3].toInt() and 255)
            i += 2 + length
        }
        assertEquals(0xda, data[i + 1].toInt() and 255)
        return data.copyOfRange(i, data.size)
    }

    private fun png(
        w: Int, h: Int, colorType: Int, rows: ByteArray, bits: Int = 8,
        extra: List<Pair<String, ByteArray>> = emptyList(),
    ): ByteArray =
        ByteArrayOutputStream().also { bytes ->
            DataOutputStream(bytes).use { pdf ->
                fun chunk(tag: String, data: ByteArray) {
                    val name = tag.toByteArray()
                    pdf.writeInt(data.size)
                    pdf.write(name)
                    pdf.write(data)
                    pdf.writeInt(CRC32().apply { update(name); update(data) }.value.toInt())
                }
                pdf.write(pngSignature)
                val header = ByteBuffer.allocate(13).putInt(w).putInt(h).put(bits.toByte()).put(colorType.toByte())
                chunk("IHDR", header.array())
                extra.forEach { (name, value) -> chunk(name, value) }
                val compressed = ByteArrayOutputStream()
                DeflaterOutputStream(compressed).use { it.write(rows) }
                chunk("IDAT", compressed.toByteArray())
                chunk("IEND", byteArrayOf())
            }
        }.toByteArray()
}
