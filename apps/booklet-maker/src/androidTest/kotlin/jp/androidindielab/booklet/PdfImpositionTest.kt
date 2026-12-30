package jp.androidindielab.booklet

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.Debug
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.cos.COSArray
import com.tom_roush.pdfbox.cos.COSDictionary
import com.tom_roush.pdfbox.cos.COSInteger
import com.tom_roush.pdfbox.cos.COSNull
import com.tom_roush.pdfbox.cos.COSObject
import com.tom_roush.pdfbox.cos.COSName
import com.tom_roush.pdfbox.io.MemoryUsageSetting
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.encryption.AccessPermission
import com.tom_roush.pdfbox.pdmodel.encryption.StandardProtectionPolicy
import com.tom_roush.pdfbox.pdmodel.font.PDType1Font
import com.tom_roush.pdfbox.pdmodel.graphics.form.PDFormXObject
import com.tom_roush.pdfbox.pdmodel.graphics.image.JPEGFactory
import com.tom_roush.pdfbox.pdmodel.graphics.optionalcontent.PDOptionalContentGroup
import com.tom_roush.pdfbox.pdmodel.graphics.optionalcontent.PDOptionalContentProperties
import com.tom_roush.pdfbox.pdmodel.interactive.annotation.PDAnnotationLink
import com.tom_roush.pdfbox.pdmodel.interactive.annotation.PDAnnotationText
import com.tom_roush.pdfbox.text.PDFTextStripper
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.io.IOException
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import kotlin.concurrent.thread
import kotlin.random.Random

@RunWith(AndroidJUnit4::class)
class PdfImpositionTest {
    private lateinit var directory: File
    private lateinit var files: PdfFiles

    @Before fun prepare() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        PDFBoxResourceLoader.init(context)
        directory = File.createTempFile("pdf-test-", "", context.cacheDir).apply {
            check(delete())
            check(mkdir())
        }
        files = PdfFiles(directory)
    }

    @After fun cleanup() { directory.deleteRecursively() }

    @Test fun mixedSizesCropOriginsAndAllRotationsKeepGeometryAndText() {
        val source = fixture(4, mixed = true)
        val proof = proof(source)
        // Paint a red square near the unrotated top-left of each crop. Each page has a
        // different aspect ratio. These bounds are measured in the 1200 px-wide preview.
        ProofRenderer.render(proof, book = false, index = 0).let { image ->
            bounds(image, Color.RED, 0, 600).check(50, 74, 150, 174)
            bounds(image, Color.RED, 600, 1200).check(723, 742, 794, 813)
            assertFalse(hasColor(image, Color.MAGENTA))
            image.recycle()
        }
        ProofRenderer.render(proof, book = false, index = 1).let { image ->
            bounds(image, Color.RED, 0, 600).check(450, 649, 550, 749)
            bounds(image, Color.RED, 600, 1200).check(1041, 47, 1136, 141)
            image.recycle()
        }
        PDDocument.load(proof.export).use { document ->
            val text = PDFTextStripper().getText(document).filterNot(Char::isWhitespace)
            for (i in 1..4) assertTrue(text, text.contains("Vectorpage$i"))
            document.pages.forEach { page ->
                val forms = page.resources.xObjectNames.map { page.resources.getXObject(it) }
                assertEquals(2, forms.size)
                assertTrue(forms.all { it is PDFormXObject && !it.resources.xObjectNames.iterator().hasNext() })
                assertTrue(page.annotations.isEmpty())
            }
        }
    }

    @Test fun longEdgeTurnsEntireBackAndBookViewReversesIt() {
        val source = fixture(4)
        val short = proof(source)
        val long = proof(source, Options(duplex = Duplex.LONG))
        val upright = ProofRenderer.render(short, book = false, index = 1)
        val flipped = ProofRenderer.render(long, book = false, index = 1)
        val marker = bounds(upright, Color.RED, 0, 600)
        bounds(flipped, Color.RED, 600, 1200).check(
            upright.width - marker.right, upright.height - marker.bottom,
            upright.width - marker.left, upright.height - marker.top,
        )
        val readShort = ProofRenderer.render(short, book = true, index = 1)
        val readLong = ProofRenderer.render(long, book = true, index = 1)
        for (start in listOf(0, 620)) {
            val expected = bounds(readShort, Color.RED, start, start + 620)
            bounds(readLong, Color.RED, start, start + 620).check(
                expected.left, expected.top, expected.right, expected.bottom,
            )
        }
        listOf(upright, flipped, readShort, readLong).forEach(Bitmap::recycle)
    }

    @Test fun foldSheetsRotateTopRowAndClipAtTheCorrectGutter() {
        val source = fixture(8, painted = true)
        val colors = listOf(Color.RED, Color.BLUE, Color.GREEN, Color.CYAN, Color.MAGENTA,
            0xFF446622.toInt(), 0xFF103570.toInt(), 0xFF924A19.toInt())
        for (binding in Binding.entries) {
            val folded = proof(source, Options(method = Method.FOLD, binding = binding,
                fit = Fit.FILL, outerMm = 4, gutterMm = 12, guides = true))
            val sheet = ProofRenderer.render(folded, book = false, index = 0)
            val positions = if (binding == Binding.RIGHT) listOf(4, 5, 6, 7, 3, 2, 1, 8)
                else listOf(7, 6, 5, 4, 8, 1, 2, 3)
            for ((index, page) in positions.withIndex()) {
                val x = index % 4 * 300
                val y = index / 4 * (sheet.height / 2)
                assertEquals("page $page", colors[page - 1], sheet.getPixel(x + 150, y + 250))
                val leftGutterOnSheet = if (binding == Binding.RIGHT) {
                    page % 2 == if (index < 4) 1 else 0
                } else page % 2 == if (index < 4) 0 else 1
                assertEquals(Color.WHITE, sheet.getPixel(x + if (leftGutterOnSheet) 30 else 270, y + 250))
                assertEquals(colors[page - 1], sheet.getPixel(x + if (leftGutterOnSheet) 270 else 30, y + 250))
                val markY = y + if (index < 4) 90 else 330
                assertEquals("top/bottom for page $page", Color.BLACK, sheet.getPixel(x + 150, markY))
            }
            val cut = sheet.getPixel(600, sheet.height / 2)
            assertTrue(Color.red(cut) < 150)
            sheet.recycle()
            folded.delete()
        }
    }

    @Test fun partialExportContainsOnlyTheSelectedPhysicalSheets() {
        val source = fixture(8)
        val cover = proof(source, Options(extent = Extent.COVER))
        val body = proof(source, Options(extent = Extent.BODY))
        for ((result, expected) in listOf(cover to listOf(1, 2, 7, 8), body to listOf(3, 4, 5, 6))) {
            PDDocument.load(result.export).use { reduced ->
                assertEquals(2, reduced.numberOfPages)
                val text = PDFTextStripper().getText(reduced)
                assertEquals(expected, (1..8).filter { text.contains("Vector page $it") })
            }
            PDDocument.load(result.full).use { assertEquals(4, it.numberOfPages) }
        }
    }

    @Test fun hiddenLayersAreExcludedFromFullAndPartialRenderedProofs() {
        val source = layeredPdf("layers") { _, properties, _ ->
            // A broken panel ordering does not prevent preservation of the visibility settings.
            (properties.getDictionaryObject(COSName.D) as COSDictionary).setName(COSName.ORDER, "Broken")
        }
        for (extent in Extent.entries) {
            val result = proof(source, Options(extent = extent))
            try {
                ParcelFileDescriptor.open(result.export, ParcelFileDescriptor.MODE_READ_ONLY).use { descriptor ->
                    PdfRenderer(descriptor).use { renderer ->
                        for (index in 0 until renderer.pageCount) renderer.openPage(index).use { page ->
                            val image = Bitmap.createBitmap(600, 425, Bitmap.Config.ARGB_8888)
                            try {
                                image.eraseColor(Color.WHITE)
                                page.render(image, null, null, PdfRenderer.Page.RENDER_MODE_FOR_PRINT)
                                assertTrue("$extent printed page=$index", hasColor(image, Color.RED))
                                assertFalse("$extent printed page=$index", hasColor(image, Color.MAGENTA))
                            } finally {
                                image.recycle()
                            }
                        }
                    }
                }
                val positions = result.layout.exportFaces.indices.map { false to it } +
                    result.layout.spreads.indices.map { true to it }
                for ((book, index) in positions) {
                    val image = ProofRenderer.render(result, book, index)
                    try {
                        assertTrue("$extent book=$book page=$index", hasColor(image, Color.RED))
                        assertFalse("$extent book=$book page=$index", hasColor(image, Color.MAGENTA))
                    } finally {
                        image.recycle()
                    }
                }
            } finally {
                result.delete()
            }
        }
    }

    @Test fun danglingLayerReferencesDoNotPreventExportOrShowHiddenContent() {
        val source = layeredPdf("dangling") { _, properties, visible ->
            val defaults = properties.getDictionaryObject(COSName.D) as COSDictionary
            val on = COSArray().apply { add(visible.cosObject) }
            defaults.setItem(COSName.ON, on)
            val arrays = listOf(properties.getDictionaryObject(COSName.OCGS), on,
                defaults.getDictionaryObject(COSName.OFF))
            arrays.forEach { (it as COSArray).add(COSInteger.get(987654321)) }
        }
        // Make the placeholder an unresolved indirect reference, keeping the xref offsets intact.
        val raw = source.readText(Charsets.ISO_8859_1)
        assertEquals(3, Regex("987654321").findAll(raw).count())
        source.writeText(raw.replace("987654321", "98765 0 R"), Charsets.ISO_8859_1)
        PDDocument.load(source).use { document ->
            val properties = document.documentCatalog.ocProperties.cosObject
            val defaults = properties.getDictionaryObject(COSName.D) as COSDictionary
            for (entry in listOf(properties.getDictionaryObject(COSName.OCGS),
                defaults.getDictionaryObject(COSName.ON), defaults.getDictionaryObject(COSName.OFF))) {
                val array = entry as COSArray
                assertTrue(array.get(array.size() - 1) is COSObject)
                assertNull(array.getObject(array.size() - 1))
            }
        }
        assertLayerRendering(source, hiddenVisible = false)
    }

    @Test fun unlistedOffGroupKeepsItsSettingAndMatchesTheSourceRendering() {
        val source = layeredPdf("unlisted") { _, properties, visible ->
            properties.setItem(COSName.OCGS, COSArray().apply { add(visible.cosObject) })
        }
        val original = Bitmap.createBitmap(296, 420, Bitmap.Config.ARGB_8888)
        val hiddenVisible = try {
            ParcelFileDescriptor.open(source, ParcelFileDescriptor.MODE_READ_ONLY).use { descriptor ->
                PdfRenderer(descriptor).use { renderer ->
                    renderer.openPage(0).use { page ->
                        original.eraseColor(Color.WHITE)
                        page.render(original, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    }
                }
            }
            assertTrue(hasColor(original, Color.RED))
            hasColor(original, Color.MAGENTA)
        } finally {
            original.recycle()
        }
        assertLayerRendering(source, hiddenVisible) { export ->
            PDDocument.load(export).use { document ->
                val properties = document.documentCatalog.ocProperties.cosObject
                val groups = properties.getDictionaryObject(COSName.OCGS) as COSArray
                val defaults = properties.getDictionaryObject(COSName.D) as COSDictionary
                val off = defaults.getDictionaryObject(COSName.OFF) as COSArray
                assertEquals(1, groups.size())
                assertEquals(1, off.size())
                assertEquals("Hidden", (off.getObject(0) as COSDictionary).getString(COSName.NAME))
            }
        }
    }

    @Test fun emptyNullNonDictionaryAndMissingDefaultLayerSettingsCanBeExported() {
        for (name in listOf("empty", "null", "name", "missing-default")) {
            val source = layeredPdf(name) { catalog, properties, _ ->
                when (name) {
                    "empty" -> catalog.setItem(COSName.OCPROPERTIES, COSDictionary())
                    "null" -> catalog.setItem(COSName.OCPROPERTIES, COSNull.NULL)
                    "name" -> catalog.setName(COSName.OCPROPERTIES, "Broken")
                    else -> properties.removeItem(COSName.D)
                }
            }
            assertLayerRendering(source, hiddenVisible = true)
        }
    }

    @Test fun defaultOffKeepsOnlyExplicitlyEnabledLayerVisible() {
        val source = layeredPdf("base-off") { _, properties, visible ->
            val defaults = properties.getDictionaryObject(COSName.D) as COSDictionary
            defaults.setName(COSName.getPDFName("BaseState"), "OFF")
            defaults.removeItem(COSName.OFF)
            defaults.setItem(COSName.ON, COSArray().apply { add(visible.cosObject) })
        }
        assertLayerRendering(source, hiddenVisible = false)
    }

    private fun assertLayerRendering(
        source: File,
        hiddenVisible: Boolean,
        checkExport: (File) -> Unit = {},
    ) {
        val result = proof(source)
        try {
            val image = ProofRenderer.render(result, book = false, index = 0)
            try {
                assertTrue(source.name, hasColor(image, Color.RED))
                assertEquals(source.name, hiddenVisible, hasColor(image, Color.MAGENTA))
                checkExport(result.export)
            } finally {
                image.recycle()
            }
        } finally {
            result.delete()
        }
    }

    private fun layeredPdf(
        name: String,
        configure: (COSDictionary, COSDictionary, PDOptionalContentGroup) -> Unit,
    ): File {
        val source = File(directory, "$name.pdf")
        PDDocument().use { document ->
            document.version = 1.5f
            val layers = PDOptionalContentProperties()
            val visible = PDOptionalContentGroup("Visible")
            val hidden = PDOptionalContentGroup("Hidden")
            layers.addGroup(visible)
            layers.addGroup(hidden)
            layers.setGroupEnabled(hidden, false)
            document.documentCatalog.ocProperties = layers
            configure(document.documentCatalog.cosObject, layers.cosObject, visible)
            repeat(8) {
                val page = PDPage(PDRectangle(148f, 210f))
                document.addPage(page)
                PDPageContentStream(document, page).use { stream ->
                    stream.beginMarkedContent(COSName.OC, visible)
                    stream.color(Color.RED)
                    stream.addRect(20f, 20f, 40f, 40f)
                    stream.fill()
                    stream.endMarkedContent()
                    stream.beginMarkedContent(COSName.OC, hidden)
                    stream.color(Color.MAGENTA)
                    stream.addRect(80f, 80f, 40f, 40f)
                    stream.fill()
                    stream.endMarkedContent()
                }
            }
            document.save(source)
        }
        return source
    }

    @Test fun checksActualPageCountAndBrokenContents() {
        val file = fixture(2)
        val bytes = file.readBytes().toString(Charsets.ISO_8859_1)
        fun inspect(text: String): Manuscript {
            assertNotEquals(bytes, text)
            file.writeBytes(text.toByteArray(Charsets.ISO_8859_1))
            return files.inspect(file, "test")
        }
        assertThrows(PdfProblem::class.java) { inspect(bytes.replace("/Count 2", "/Count 3")) }
        assertEquals(2, inspect(bytes.replace("/Count 2", "/Count 1")).sizes.size)
        val reference = Regex("/Contents [0-9]+ 0 R").find(bytes)!!.value
        val broken = bytes.replaceFirst(reference, "/Contents 99999 0 R")
        assertEquals(listOf(1), inspect(broken).missingContents)
        assertTrue(inspect(bytes.replaceFirst(reference, "/Contents null".padEnd(reference.length))).missingContents.isEmpty())
        assertTrue(inspect(bytes.replaceFirst(reference, " ".repeat(reference.length))).missingContents.isEmpty())
    }

    @Test fun inputErrorsAndAnnotationWarning() {
        val broken = File(directory, "broken.pdf").apply { writeText("%PDF-1.7\nbroken") }
        assertThrows(IOException::class.java) { files.inspect(broken, broken.name) }
        val empty = File(directory, "empty.pdf")
        PDDocument().use { it.save(empty) }
        assertTrue(assertThrows(PdfProblem::class.java) { files.inspect(empty, empty.name) }
            .message.orEmpty().contains("ページがありません"))
        val locked = protected("reader", AccessPermission())
        assertTrue(assertThrows(PdfProblem::class.java) { files.inspect(locked, locked.name) }
            .message.orEmpty().contains("パスワード"))
        val restricted = protected("", AccessPermission().apply { setCanExtractContent(false) })
        assertTrue(assertThrows(PdfProblem::class.java) { files.inspect(restricted, restricted.name) }
            .message.orEmpty().contains("制限"))
        val large = File(directory, "201-pages.pdf")
        PDDocument().use {
            repeat(201) { _ -> it.addPage(PDPage()) }
            it.save(large)
        }
        assertTrue(assertThrows(PdfProblem::class.java) { files.inspect(large, large.name) }
            .message.orEmpty().contains("200ページ"))
        val annotated = File(directory, "annotated.pdf")
        PDDocument().use {
            val page = PDPage()
            page.annotations = listOf(PDAnnotationLink(), PDAnnotationText())
            it.addPage(page)
            it.save(annotated)
        }
        assertTrue(files.inspect(annotated, annotated.name).annotations)
    }

    @Test fun impositionOf104PagesWithDistinctJpegsProduces52FacesWithin90Seconds() {
        val input = File(directory, "104-pages.pdf")
        PDDocument(MemoryUsageSetting.setupTempFileOnly().setTempDir(directory)).use { document ->
            val bitmap = Bitmap.createBitmap(768, 1024, Bitmap.Config.ARGB_8888)
            val pixels = IntArray(768 * 1024)
            val random = Random(489)
            repeat(104) {
                for (i in pixels.indices) pixels[i] = random.nextInt() or Color.BLACK
                bitmap.setPixels(pixels, 0, 768, 0, 0, 768, 1024)
                val page = PDPage(PDRectangle(420f, 595f))
                document.addPage(page)
                val image = JPEGFactory.createFromImage(document, bitmap, 0.75f)
                PDPageContentStream(document, page).use { it.drawImage(image, 0f, 0f, 420f, 595f) }
            }
            bitmap.recycle()
            document.save(input)
        }
        assertTrue(input.length() > 35_000_000)
        Runtime.getRuntime().gc()
        val baselinePss = Debug.getPss()
        val peakPss = AtomicLong(baselinePss)
        val running = AtomicBoolean(true)
        val watch = thread {
            while (running.get()) {
                peakPss.set(maxOf(peakPss.get(), Debug.getPss()))
                SystemClock.sleep(50)
            }
        }
        val start = SystemClock.elapsedRealtime()
        try {
            val result = proof(input)
            val elapsed = SystemClock.elapsedRealtime() - start
            Log.i("BookletStress", "104 pages, input=${input.length()} B, output=${result.export.length()} B, " +
                "elapsed=$elapsed ms, baselinePss=$baselinePss KiB, peakPss=${peakPss.get()} KiB")
            assertEquals(52, result.layout.faces.size)
            assertTrue(result.export.length() > 35_000_000)
            assertTrue("Imposition took $elapsed ms", elapsed < 90_000)
            ProofRenderer.render(result, book = false, index = 51).recycle()
        } finally {
            running.set(false)
            watch.join()
        }
    }

    private fun proof(file: File, options: Options = Options()): Proof {
        val source = files.inspect(file, file.name)
        return files.write(source, impose(source.sizes.size, options)) { _, _ -> }
    }

    private fun fixture(count: Int, mixed: Boolean = false, painted: Boolean = false): File {
        val file = File.createTempFile("fixture-", ".pdf", directory)
        val colors = listOf(Color.RED, Color.BLUE, Color.GREEN, Color.CYAN, Color.MAGENTA,
            0xFF446622.toInt(), 0xFF103570.toInt(), 0xFF924A19.toInt())
        PDDocument().use { document ->
            repeat(count) { index ->
                val w = if (mixed) listOf(120f, 180f, 120f, 240f)[index] else 120f
                val h = if (mixed) listOf(160f, 120f, 150f, 120f)[index] else 160f
                val x = 37f
                val y = 53f
                val page = PDPage(PDRectangle(w + 90f, h + 110f))
                page.cropBox = PDRectangle(x, y, w, h)
                if (mixed) page.rotation = listOf(0, 90, 180, 270)[index]
                document.addPage(page)
                PDPageContentStream(document, page).use { stream ->
                    if (painted) {
                        stream.color(colors[index])
                        stream.addRect(x, y, w, h)
                        stream.fill()
                        stream.color(Color.BLACK)
                        stream.addRect(x, y + 22, w, 13f)
                    } else {
                        stream.color(Color.MAGENTA)
                        stream.addRect(0f, 0f, w + 90, y - 1)
                        stream.fill()
                        stream.color(Color.RED)
                        stream.addRect(x + 10, y + h - 30, 20f, 20f)
                    }
                    stream.fill()
                    stream.color(Color.BLACK)
                    stream.beginText()
                    stream.setFont(PDType1Font.HELVETICA, 9f)
                    stream.newLineAtOffset(x + 15, y + h / 2)
                    stream.showText("Vector page ${index + 1}")
                    stream.endText()
                }
            }
            document.save(file)
        }
        return file
    }

    private fun PDPageContentStream.color(color: Int) =
        setNonStrokingColor(Color.red(color) / 255f, Color.green(color) / 255f, Color.blue(color) / 255f)

    private fun protected(userPassword: String, permissions: AccessPermission): File {
        val file = File.createTempFile("protected-", ".pdf", directory)
        PDDocument().use {
            it.addPage(PDPage())
            it.protect(StandardProtectionPolicy("owner", userPassword, permissions).apply { encryptionKeyLength = 128 })
            it.save(file)
        }
        return file
    }

    private data class Bounds(val left: Int, val top: Int, val right: Int, val bottom: Int) {
        fun check(x: Int, y: Int, right: Int, bottom: Int) {
            assertEquals("left in $this", x.toDouble(), left.toDouble(), 4.0)
            assertEquals("top in $this", y.toDouble(), top.toDouble(), 4.0)
            assertEquals("right in $this", right.toDouble(), this.right.toDouble(), 4.0)
            assertEquals("bottom in $this", bottom.toDouble(), this.bottom.toDouble(), 4.0)
        }
    }

    private fun hasColor(image: Bitmap, color: Int) = bounds(image, color, 0, image.width).right > 0

    private fun bounds(image: Bitmap, color: Int, minX: Int, maxX: Int): Bounds {
        var left = image.width
        var top = image.height
        var right = 0
        var bottom = 0
        val row = IntArray(image.width)
        for (y in 0 until image.height) {
            image.getPixels(row, 0, image.width, 0, y, image.width, 1)
            for (x in minX until maxX) if (row[x] == color) {
                left = minOf(left, x)
                top = minOf(top, y)
                right = maxOf(right, x + 1)
                bottom = y + 1
            }
        }
        return Bounds(left, top, right, bottom)
    }
}
