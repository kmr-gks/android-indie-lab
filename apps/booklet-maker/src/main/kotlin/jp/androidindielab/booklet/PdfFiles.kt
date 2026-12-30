package jp.androidindielab.booklet

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix as ViewMatrix
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import com.tom_roush.pdfbox.cos.COSArray
import com.tom_roush.pdfbox.cos.COSDictionary
import com.tom_roush.pdfbox.cos.COSName
import com.tom_roush.pdfbox.cos.COSStream
import com.tom_roush.pdfbox.io.MemoryUsageSetting
import com.tom_roush.pdfbox.multipdf.PDFCloneUtility
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.PDResources
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.encryption.AccessPermission
import com.tom_roush.pdfbox.pdmodel.encryption.InvalidPasswordException
import com.tom_roush.pdfbox.pdmodel.font.PDType1Font
import com.tom_roush.pdfbox.pdmodel.graphics.form.PDFormXObject
import com.tom_roush.pdfbox.pdmodel.interactive.annotation.PDAnnotationLink
import com.tom_roush.pdfbox.util.Matrix
import java.io.File
import java.io.FilterOutputStream
import java.io.IOException
import java.util.concurrent.CancellationException
import kotlin.math.roundToInt

internal class PdfProblem(message: String) : IOException(message)

internal data class PageSize(val width: Double, val height: Double)
internal data class Manuscript(val file: File, val name: String, val sizes: List<PageSize>, val annotations: Boolean,
    val missingContents: List<Int> = emptyList(),
)
internal data class Proof(val layout: Layout, val full: File, val export: File) {
    fun delete() {
        full.delete()
        if (export != full) export.delete()
    }
}

internal fun checkpoint() {
    if (Thread.currentThread().isInterrupted) throw CancellationException()
}

private class PageGeometry(page: PDPage) {
    val crop: PDRectangle = page.cropBox
    private val x = crop.lowerLeftX
    private val y = crop.lowerLeftY
    private val w = crop.width
    private val h = crop.height
    private val rotation = page.rotation
    val unit = page.userUnit
    val size = if (rotation == 90 || rotation == 270) PageSize((h * unit).toDouble(), (w * unit).toDouble())
        else PageSize((w * unit).toDouble(), (h * unit).toDouble())

    init {
        if (!size.width.isFinite() || !size.height.isFinite() || size.width <= 0 || size.height <= 0 ||
            !x.isFinite() || !y.isFinite()
        ) throw PdfProblem("寸法が無効なページがあります。元のアプリでPDFを作り直してください。")
    }

    // PDF coordinates are y-up and /Rotate is clockwise. Translate the rotated crop to (0, 0).
    val upright = when (rotation) {
        90 -> Matrix(0f, -1f, 1f, 0f, -y, x + w)
        180 -> Matrix(-1f, 0f, 0f, -1f, x + w, y + h)
        270 -> Matrix(0f, 1f, -1f, 0f, y + h, -x)
        else -> Matrix(1f, 0f, 0f, 1f, -x, -y)
    }
}

internal class PdfFiles(private val scratch: File) {
    private fun memory() = MemoryUsageSetting.setupTempFileOnly().setTempDir(scratch)

    private fun read(file: File): PDDocument = try {
        PDDocument.load(file, "", memory())
    } catch (_: InvalidPasswordException) {
        throw PdfProblem("パスワード付きのPDFです。パスワードのない原稿を選んでください。")
    } catch (failure: IOException) {
        if (failure.message.orEmpty().startsWith("Error: Header doesn't contain versioninfo")) {
            throw PdfProblem("PDFの先頭が正しくありません。原稿が壊れていないか確認してください。")
        }
        throw failure
    }

    fun inspect(file: File, name: String): Manuscript = read(file).use { document ->
        val permission = document.encryption?.let { AccessPermission(it.permissions) }
            ?: document.currentAccessPermission
        if (!permission.canExtractContent() || !permission.canModify() || !permission.canPrint()) {
            throw PdfProblem("内容の取り出し、編集、または印刷が制限されています。許可された原稿を選んでください。")
        }
        val count = document.numberOfPages
        if (count <= 0) throw PdfProblem("ページがありません。1ページ以上のPDFを選んでください。")
        if (count > 200) throw PdfProblem("原稿が200ページを超えています。200ページ以内に分けてください。")
        var annotations = false
        val missing = mutableListOf<Int>()
        val sizes = document.pages.mapIndexed { index, page ->
            checkpoint()
            if (index >= 200) throw PdfProblem("原稿が200ページを超えています。200ページ以内に分けてください。")
            val dictionary = page.cosObject
            if (dictionary.getItem(COSName.CONTENTS) is com.tom_roush.pdfbox.cos.COSObject ||
                dictionary.getItem(COSName.CONTENTS) is COSArray) {
                val contents = dictionary.getDictionaryObject(COSName.CONTENTS)
                val broken = when (contents) {
                    is COSStream -> false
                    is COSArray -> (0 until contents.size()).any { contents.getObject(it) !is COSStream }
                    else -> true
                }
                if (broken) missing += index + 1
            }
            annotations = annotations || page.annotations.any { it !is PDAnnotationLink }
            PageGeometry(page).size
        }
        if (sizes.size < count) throw PdfProblem("PDFのページ数が一致しません。原稿が壊れていないか確認してください。")
        Manuscript(file, name, sizes, annotations, missing)
    }

    fun imageManuscript(file: File, images: List<ImagePage>, name: String): Manuscript =
        PDDocument(memory()).use { document ->
            document.version = 1.5f // 16-bit image samples are supported from PDF 1.5.
            val sizes = images.map {
                checkpoint()
                addImagePage(document, it)
            }
            save(document, file)
            Manuscript(file, name, sizes, annotations = false)
        }

    fun write(manuscript: Manuscript, layout: Layout, progress: (Int, Int) -> Unit): Proof {
        val full = File.createTempFile("proof-", ".pdf", scratch)
        var export = full
        try {
            read(manuscript.file).use { input ->
                PDDocument(memory()).use { output ->
                    if (input.version > output.version) output.version = input.version
                    val cloner = PDFCloneUtility(output)
                    copyLayers(input, output, cloner)
                    val pages = input.pages.toList()
                    layout.faces.forEachIndexed { index, face ->
                        checkpoint()
                        val paper = layout.options.paper
                        val sheet = PDPage(PDRectangle(paper.width.toFloat(), paper.height.toFloat()))
                        output.addPage(sheet)
                        PDPageContentStream(output, sheet).use { stream ->
                            face.slots.forEach { slot ->
                                checkpoint()
                                slot.sourcePage?.let { page ->
                                    draw(stream, output, cloner, pages[page - 1], slot, layout.options)
                                }
                            }
                            if (layout.options.guides) drawGuides(stream, layout)
                        }
                        progress(index + 1, layout.faces.size)
                    }
                    save(output, full)
                    if (layout.exportFaces.size != layout.faces.size) {
                        export = File.createTempFile("export-", ".pdf", scratch)
                        layout.faces.indices.reversed().filter { layout.faces[it] !in layout.exportFaces }
                            .forEach { output.removePage(it) }
                        save(output, export)
                    }
                }
            }
            checkpoint()
            return Proof(layout, full, export)
        } catch (failure: Throwable) {
            full.delete()
            export.delete()
            throw failure
        }
    }

    private fun copyLayers(input: PDDocument, output: PDDocument, cloner: PDFCloneUtility) {
        val catalog = input.documentCatalog.cosObject
        val key = COSName.OCPROPERTIES
        val properties = catalog.getDictionaryObject(key) as? COSDictionary ?: return
        if (properties is COSStream) return
        val defaults = properties.getDictionaryObject(COSName.D) as? COSDictionary
        // Deleted layers can leave unresolved references in these arrays.
        val groupLists = listOf(properties.getDictionaryObject(COSName.OCGS),
            defaults?.getDictionaryObject(COSName.ON), defaults?.getDictionaryObject(COSName.OFF))
        for (entry in groupLists) {
            val groups = entry as? COSArray ?: continue
            for (index in groups.size() - 1 downTo 0) {
                checkpoint()
                if (groups.getObject(index) == null) groups.remove(index)
            }
        }

        val message = "PDFのレイヤーの表示設定を引き継げません。元のアプリでレイヤーを統合して書き出してください。"
        // The same cloner interns OCGs shared by this dictionary and the pages' resources.
        val copy = try {
            cloner.cloneForNewDocument(properties)
        } catch (failure: CancellationException) {
            throw failure
        } catch (_: Exception) {
            throw PdfProblem(message)
        } catch (_: StackOverflowError) {
            throw PdfProblem(message)
        }
        output.documentCatalog.cosObject.setItem(key, copy)
    }

    private fun draw(
        stream: PDPageContentStream,
        output: PDDocument,
        cloner: PDFCloneUtility,
        page: PDPage,
        slot: Slot,
        options: Options,
    ) {
        val geometry = PageGeometry(page)
        val form = PDFormXObject(output)
        form.bBox = geometry.crop
        form.resources = page.resources?.let {
            PDResources(cloner.cloneForNewDocument(it) as COSDictionary)
        } ?: PDResources()
        page.cosObject.getDictionaryObject(COSName.GROUP)?.let {
            form.cosObject.setItem(COSName.GROUP, cloner.cloneForNewDocument(it))
        }
        form.cosObject.createOutputStream(COSName.FLATE_DECODE).use { target ->
            page.contents.use { copyPdf(it, target) }
        }

        val (clip, image, scale) = place(slot, geometry.size.width, geometry.size.height, options)
        val (x, y, w, h) = slot.box
        stream.saveGraphicsState()
        stream.transform(if (slot.upsideDown) {
            Matrix(-1f, 0f, 0f, -1f, (x + w).toFloat(), (options.paper.height - y).toFloat())
        } else {
            Matrix.getTranslateInstance(x.toFloat(), (options.paper.height - y - h).toFloat())
        })
        stream.addRect(clip.x.toFloat(), (h - clip.y - clip.h).toFloat(), clip.w.toFloat(), clip.h.toFloat())
        stream.clip()
        val factor = (scale * geometry.unit).toFloat()
        stream.transform(Matrix(factor, 0f, 0f, factor, image.x.toFloat(), (h - image.y - image.h).toFloat()))
        stream.transform(geometry.upright)
        stream.drawForm(form)
        stream.restoreGraphicsState()
    }

    private fun drawGuides(stream: PDPageContentStream, layout: Layout) {
        val height = layout.options.paper.height
        for (line in layout.guides.sortedBy { it.cut }) {
            val gray = if (line.cut) 0.28f else 0.7f
            stream.setStrokingColor(gray, gray, gray)
            stream.setLineWidth(if (line.cut) 0.8f else 0.55f)
            stream.setLineDashPattern(if (line.cut) floatArrayOf() else floatArrayOf(4f, 3f), 0f)
            stream.moveTo(line.x1.toFloat(), (height - line.y1).toFloat())
            stream.lineTo(line.x2.toFloat(), (height - line.y2).toFloat())
            stream.stroke()
        }
    }

    fun sample(file: File, binding: Binding) {
        PDDocument(memory()).use { document ->
            val w = points(148.0).toFloat()
            val h = points(210.0).toFloat()
            for (number in 1..8) {
                checkpoint()
                val page = PDPage(PDRectangle(w, h))
                document.addPage(page)
                PDPageContentStream(document, page).use { stream ->
                    val left = (number % 2 == 1) == (binding == Binding.LEFT)
                    stream.setNonStrokingColor(0.88f, 0.93f, 0.9f)
                    stream.addRect(if (left) 0f else w - 24, 0f, 24f, h)
                    stream.fill()
                    stream.setNonStrokingColor(0.08f, 0.32f, 0.29f)
                    stream.moveTo(w / 2, h - 35)
                    stream.lineTo(w / 2 - 16, h - 56)
                    stream.lineTo(w / 2 + 16, h - 56)
                    stream.closePath()
                    stream.fill()
                    fun label(value: String, size: Float, center: Float, y: Float) {
                        val font = PDType1Font.HELVETICA_BOLD
                        stream.beginText()
                        stream.setFont(font, size)
                        stream.newLineAtOffset(center - font.getStringWidth(value) * size / 2000, y)
                        stream.showText(value)
                        stream.endText()
                    }
                    label("TOP", 28f, w / 2, h - 95)
                    label(number.toString(), 175f, w / 2, h / 2 - 58)
                    label(if (left) "< BINDING" else "BINDING >", 22f, w / 2, 45f)
                }
            }
            save(document, file)
        }
    }

    private fun save(document: PDDocument, file: File) {
        file.outputStream().buffered().use { sink ->
            document.save(object : FilterOutputStream(sink) {
                override fun write(value: Int) {
                    checkpoint()
                    out.write(value)
                }

                override fun write(bytes: ByteArray, offset: Int, length: Int) {
                    checkpoint()
                    out.write(bytes, offset, length)
                }
            })
        }
    }
}

internal fun copyPdf(source: java.io.InputStream, target: java.io.OutputStream) {
    val buffer = ByteArray(64 * 1024)
    while (true) {
        checkpoint()
        val length = source.read(buffer)
        if (length < 0) return
        target.write(buffer, 0, length)
    }
}

internal object ProofRenderer {
    fun render(proof: Proof, book: Boolean, index: Int): Bitmap {
        val layout = proof.layout
        val paper = layout.options.paper
        if (!book) {
            val box = Box(0.0, 0.0, paper.width, paper.height)
            return withRenderer(proof.export) { renderBox(it, index, box, false, 1200) }
        }
        val slots = layout.spreads[index].map(layout.byPage::getValue)
        val exportIndices = layout.exportFaces.withIndex().associate { it.value to it.index }
        return withRenderer(proof.export) { exported ->
            val bitmaps = mutableListOf<Bitmap>()
            try {
                for ((faceIndex, slot) in slots) {
                    checkpoint()
                    val exportIndex = exportIndices[layout.faces[faceIndex]]
                    bitmaps += if (exportIndex != null) {
                        renderBox(exported, exportIndex, slot.box, slot.upsideDown, 620)
                    } else {
                        withRenderer(proof.full) { renderBox(it, faceIndex, slot.box, slot.upsideDown, 620) }
                    }
                }
                val spread = Bitmap.createBitmap(
                    bitmaps.sumOf { it.width }, bitmaps.first().height, Bitmap.Config.ARGB_8888,
                )
                val canvas = Canvas(spread)
                var left = 0f
                for (bitmap in bitmaps) {
                    canvas.drawBitmap(bitmap, left, 0f, null)
                    left += bitmap.width
                }
                spread
            } finally {
                bitmaps.forEach(Bitmap::recycle)
            }
        }
    }

    private fun renderBox(renderer: PdfRenderer, index: Int, box: Box, rotate: Boolean, width: Int): Bitmap =
        renderer.openPage(index).use { page ->
            val scale = width / box.w
            val height = (box.h * scale).roundToInt()
            val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            bitmap.eraseColor(Color.WHITE)
            val s = scale.toFloat()
            val matrix = ViewMatrix().apply {
                setValues(if (rotate) {
                    floatArrayOf(-s, 0f, (box.x * scale + width).toFloat(),
                        0f, -s, (box.y * scale + height).toFloat(), 0f, 0f, 1f)
                } else {
                    floatArrayOf(s, 0f, (-box.x * scale).toFloat(), 0f, s, (-box.y * scale).toFloat(), 0f, 0f, 1f)
                })
            }
            page.render(bitmap, null, matrix, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
            bitmap
        }

    private inline fun <T> withRenderer(file: File, block: (PdfRenderer) -> T): T {
        val descriptor = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
        val renderer = try {
            PdfRenderer(descriptor)
        } catch (failure: Throwable) {
            descriptor.close()
            throw failure
        }
        return renderer.use(block)
    }
}
