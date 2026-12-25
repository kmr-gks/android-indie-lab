package jp.androidindielab.booklet

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ImageDecoder
import android.graphics.Matrix as BitmapMatrix
import android.os.Build
import com.tom_roush.pdfbox.cos.COSArray
import com.tom_roush.pdfbox.cos.COSDictionary
import com.tom_roush.pdfbox.cos.COSInteger
import com.tom_roush.pdfbox.cos.COSName
import com.tom_roush.pdfbox.cos.COSString
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.common.PDStream
import com.tom_roush.pdfbox.pdmodel.graphics.image.PDImageXObject
import com.tom_roush.pdfbox.util.Matrix
import java.io.File
import java.io.IOException
import java.io.InputStream

internal data class ImagePage(
    val name: String,
    val data: ImageData,
    val encoded: File,
    val thumbnail: File,
    val profile: File?,
) {
    val pixels get() = PageSize(data.pixelWidth.toDouble(), data.pixelHeight.toDouble())

    fun delete() {
        encoded.delete()
        thumbnail.delete()
        profile?.delete()
    }
}

internal class ImageFiles(private val working: File) {
    fun import(name: String, source: InputStream): ImagePage {
        if (!working.isDirectory && !working.mkdirs()) throw IOException("Cannot create image cache")
        val original = File.createTempFile("image-", ".original", working)
        var encoded: File? = null
        var thumbnail: File? = null
        var profile: File? = null
        try {
            // Copy a single input to local cache, even for providers that don't report a size.
            original.outputStream().buffered().use { target ->
                var size = 0L
                val buffer = ByteArray(65536)
                while (true) {
                    checkpoint()
                    val count = source.read(buffer)
                    if (count < 0) break
                    size += count
                    if (size > MAX_IMAGE_BYTES) throw ImageProblem("画像が256 MiBを超えています。")
                    target.write(buffer, 0, count)
                }
            }
            encoded = File.createTempFile("page-", ".stream", working)
            val data = original.inputStream().use { readImage(it, encoded) }
            data.icc?.let { bytes ->
                val path = File(encoded.path + ".icc")
                profile = path
                path.writeBytes(bytes)
            }
            thumbnail = File.createTempFile("thumb-", ".png", working)
            thumbnail(original, encoded, data, thumbnail)
            return ImagePage(name, data.copy(icc = null), encoded, thumbnail, profile)
        } catch (failure: Throwable) {
            encoded?.delete()
            thumbnail?.delete()
            profile?.delete()
            throw failure
        } finally {
            original.delete()
        }
    }

    private fun thumbnail(original: File, encoded: File, data: ImageData, target: File) {
        val file = if (data.jpeg) encoded else original
        var sample = 1
        while (maxOf(data.width, data.height) / sample > 192) sample *= 2
        val bitmap = if (Build.VERSION.SDK_INT >= 28 && data.jpeg) {
            ImageDecoder.decodeBitmap(ImageDecoder.createSource(file)) { decoder, _, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                decoder.setTargetSampleSize(sample)
                decoder.setOnPartialImageListener { false }
            }
        } else {
            BitmapFactory.decodeFile(file.path, BitmapFactory.Options().apply { inSampleSize = sample })
                ?: throw ImageProblem("画像の画素を読み込めません。書き出し直してください。")
        }
        try {
            val swap = data.orientation >= 5
            val width = if (swap) bitmap.height else bitmap.width
            val height = if (swap) bitmap.width else bitmap.height
            val white = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            try {
                white.eraseColor(Color.WHITE)
                val (a, b, c, d, e, f) = orientation(data.orientation)
                // Convert the PDF's y-up unit-square mapping to Android's y-down pixels.
                val transform = BitmapMatrix().apply {
                    setValues(floatArrayOf(
                        a * width / bitmap.width, -c * width / bitmap.height, (c + e) * width,
                        -b * height / bitmap.width, d * height / bitmap.height, (1 - d - f) * height,
                        0f, 0f, 1f,
                    ))
                }
                Canvas(white).drawBitmap(bitmap, transform, null)
                target.outputStream().use {
                    if (!white.compress(Bitmap.CompressFormat.PNG, 100, it)) throw IOException("Thumbnail write failed")
                }
            } finally {
                white.recycle()
            }
        } finally {
            bitmap.recycle()
        }
    }
}

private data class Orientation(val a: Float, val b: Float, val c: Float, val d: Float, val e: Float, val f: Float)

private fun orientation(exif: Int): Orientation = when (exif) {
    2 -> Orientation(-1f, 0f, 0f, 1f, 1f, 0f)
    3 -> Orientation(-1f, 0f, 0f, -1f, 1f, 1f)
    4 -> Orientation(1f, 0f, 0f, -1f, 0f, 1f)
    5 -> Orientation(0f, -1f, -1f, 0f, 1f, 1f)
    6 -> Orientation(0f, -1f, 1f, 0f, 0f, 1f)
    7 -> Orientation(0f, 1f, 1f, 0f, 0f, 0f)
    8 -> Orientation(0f, 1f, -1f, 0f, 1f, 0f)
    else -> Orientation(1f, 0f, 0f, 1f, 0f, 0f)
}

internal fun addImagePage(document: PDDocument, source: ImagePage): PageSize {
    val image = source.data
    val objectStream = PDStream(document)
    val xObject = PDImageXObject(objectStream, null)
    xObject.width = image.width
    xObject.height = image.height
    xObject.bitsPerComponent = image.bits
    val colors = if (image.components == 1 && image.palette == null) COSName.DEVICEGRAY else COSName.DEVICERGB
    val colorSpace = source.profile?.let { profile ->
        val stream = PDStream(document).cosObject
        stream.setInt(COSName.N, if (colors == COSName.DEVICEGRAY) 1 else 3)
        stream.setItem(COSName.ALTERNATE, colors)
        stream.createOutputStream(COSName.FLATE_DECODE).use { output ->
            profile.inputStream().use { copyPdf(it, output) }
        }
        COSArray().apply {
            add(COSName.ICCBASED)
            add(stream)
        }
    } ?: colors
    val palette = image.palette
    xObject.cosObject.setItem(COSName.COLORSPACE, if (palette == null) colorSpace else COSArray().apply {
        add(COSName.INDEXED)
        add(colorSpace)
        add(COSInteger.get((palette.size / 3 - 1).toLong()))
        add(COSString(palette))
    })
    val parameters = COSDictionary()
    if (image.jpeg) {
        parameters.setInt(COSName.getPDFName("ColorTransform"), checkNotNull(image.jpegTransform))
    } else if (image.predictor) {
        parameters.setInt(COSName.PREDICTOR, 15)
        parameters.setInt(COSName.COLORS, image.components)
        parameters.setInt(COSName.COLUMNS, image.width)
        parameters.setInt(COSName.BITS_PER_COMPONENT, image.bits)
    }
    xObject.cosObject.setItem(COSName.DECODE_PARMS, parameters)
    xObject.cosObject.setItem(COSName.FILTER, if (image.jpeg) COSName.DCT_DECODE else COSName.FLATE_DECODE)
    xObject.cosObject.createRawOutputStream().use { target ->
        source.encoded.inputStream().use { copyPdf(it, target) }
    }

    // Only the aspect ratio matters. Keep the PDF page within conventional point dimensions.
    val factor = 720f / maxOf(image.pixelWidth, image.pixelHeight)
    val width = image.pixelWidth * factor
    val height = image.pixelHeight * factor
    val page = PDPage(PDRectangle(width, height))
    document.addPage(page)
    val (a, b, c, d, e, f) = orientation(image.orientation)
    PDPageContentStream(document, page).use { stream ->
        stream.drawImage(xObject, Matrix(a * width, b * height, c * width, d * height, e * width, f * height))
    }
    return PageSize(width.toDouble(), height.toDouble())
}
