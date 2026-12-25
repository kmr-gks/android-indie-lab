package jp.androidindielab.booklet

import android.os.Debug
import android.os.SystemClock
import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import org.junit.Assert.assertEquals
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.DataOutputStream
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import java.util.zip.CRC32
import java.util.zip.Deflater
import java.util.zip.DeflaterOutputStream
import kotlin.concurrent.thread

@RunWith(AndroidJUnit4::class)
class LargeImageTest {
    @Test fun importsAndImposesTwentyPagesPerFormat() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        assumeTrue(InstrumentationRegistry.getArguments().getString("largeImages") == "true")
        val context = instrumentation.targetContext
        PDFBoxResourceLoader.init(context)
        val work = File.createTempFile("large-images-", "", context.cacheDir).apply { delete(); mkdir() }
        try {
            val fixtures = File(work, "fixtures").apply { mkdir() }
            for (format in listOf("rgb-png", "rgba-png", "jpeg")) {
                val inputs = if (format == "jpeg") {
                    // Prepare these on the host: creating a full ARGB bitmap exceeds the API 24 heap.
                    (1..20).map { index ->
                        File(context.filesDir, "large-jpegs/$index.jpg").also { check(it.isFile) }
                    }
                } else {
                    (1..20).map { index ->
                        File(fixtures, "$format-$index").also { createPng(it, index, format == "rgba-png") }
                    }
                }
                // Fixture generation is outside the measured conversion and proof.
                Runtime.getRuntime().gc()
                val base = Debug.getPss()
                val peak = AtomicLong(base)
                val running = AtomicBoolean(true)
                val sampler = thread(name = "image-test-pss") {
                    while (running.get()) {
                        peak.updateAndGet { maxOf(it, Debug.getPss()) }
                        try {
                            Thread.sleep(50)
                        } catch (_: InterruptedException) {
                            break
                        }
                    }
                }
                val start = SystemClock.elapsedRealtime()
                var proof: Proof? = null
                var manuscript: Manuscript? = null
                val pages = mutableListOf<ImagePage>()
                try {
                    val importer = ImageFiles(work)
                    inputs.forEach { file -> pages += file.inputStream().use { importer.import(file.name, it) } }
                    val imported = SystemClock.elapsedRealtime()
                    val pdf = PdfFiles(work)
                    manuscript = pdf.imageManuscript(File(work, "$format.pdf"), pages, format)
                    assertEquals(20, pdf.inspect(manuscript.file, format).sizes.size)
                    proof = pdf.write(manuscript, impose(20, Options(paper = Paper.B4))) { _, _ -> }
                    val written = SystemClock.elapsedRealtime()
                    assertEquals(10, proof.layout.faces.size)
                    ProofRenderer.render(proof, true, 0).recycle()
                    ProofRenderer.render(proof, false, proof.layout.faces.lastIndex).recycle()
                    val total = SystemClock.elapsedRealtime() - start
                    Log.i("BookletLargeImages", "$format 20 x ${WIDTH}x$HEIGHT, input=${inputs.sumOf(File::length)} bytes, " +
                        "import=${imported - start} ms, manuscript+imposition=${written - imported} ms, " +
                        "total=$total ms, PSS base=$base KiB peak=${peak.get()} KiB")
                } finally {
                    running.set(false)
                    sampler.interrupt()
                    sampler.join()
                    proof?.delete()
                    manuscript?.file?.delete()
                    pages.forEach(ImagePage::delete)
                    if (format != "jpeg") inputs.forEach(File::delete)
                }
            }
        } finally {
            work.deleteRecursively()
        }
    }

    private fun createPng(file: File, seed: Int, alpha: Boolean) {
        val compressed = File(file.parentFile, "fixture.zlib")
        val channels = if (alpha) 4 else 3
        val deflater = Deflater(Deflater.BEST_SPEED)
        try {
            DeflaterOutputStream(compressed.outputStream().buffered(), deflater, 65536).use { stream ->
                val row = ByteArray(1 + WIDTH * channels)
                repeat(HEIGHT) { y ->
                    for (x in 0 until WIDTH) {
                        val position = 1 + x * channels
                        row[position] = (x / 32 + y / 32 + seed).toByte()
                        row[position + 1] = (x / 64 + seed * 3).toByte()
                        row[position + 2] = (y / 32 + seed * 9).toByte()
                        if (alpha) row[position + 3] = (x / 32 + y / 64 + 32).toByte()
                    }
                    stream.write(row)
                }
            }
            DataOutputStream(file.outputStream().buffered()).use { png ->
                png.write(pngSignature)
                val header = java.nio.ByteBuffer.allocate(13).putInt(WIDTH).putInt(HEIGHT)
                    .put(8).put(if (alpha) 6 else 2).array()
                png.chunk("IHDR", header)
                val buffer = ByteArray(65536)
                compressed.inputStream().use { data ->
                    while (true) {
                        val count = data.read(buffer)
                        if (count < 0) break
                        png.chunk("IDAT", buffer, count)
                    }
                }
                png.chunk("IEND", byteArrayOf())
            }
        } finally {
            deflater.end()
            compressed.delete()
        }
    }

    private fun DataOutputStream.chunk(tag: String, payload: ByteArray, length: Int = payload.size) {
        val name = tag.toByteArray()
        writeInt(length)
        write(name)
        write(payload, 0, length)
        writeInt(CRC32().apply { update(name); update(payload, 0, length) }.value.toInt())
    }

    private companion object {
        const val WIDTH = 4300
        const val HEIGHT = 6071
    }
}
