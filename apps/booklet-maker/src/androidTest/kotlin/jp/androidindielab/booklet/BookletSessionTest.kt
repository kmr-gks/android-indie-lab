package jp.androidindielab.booklet

import android.app.Instrumentation
import android.net.Uri
import android.os.Bundle
import android.os.SystemClock
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.Locale

@RunWith(AndroidJUnit4::class)
class BookletSessionTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext

    @Test fun excessivelyNestedPdfReleasesBusyAndRemovesTheFailedCopy() = withSession { session ->
        val work = File(context.noBackupFilesDir, "imposition")
        fun files() = work.walkTopDown().filter(File::isFile).toSet()
        val before = files()
        val uri = instrumentation.testDocument("deep-pdf", nestedPdf())
        instrumentation.runOnMainSync { session.open(uri) }
        instrumentation.await { session.busy == null }
        instrumentation.runOnMainSync {
            assertTrue(session.error.orEmpty(), session.error.orEmpty().contains("構造が複雑すぎて"))
            assertNull(session.manuscript)
        }
        assertTrue((files() - before).isEmpty())
        instrumentation.runOnMainSync { session.open(null) }
        instrumentation.await { session.screen == Screen.SETTINGS && session.busy == null }
    }

    @Test fun savingWhileRenderingRedrawsThePageAndKeepsTheResultMessage() = withProof { session ->
        val regular = instrumentation.testDocument("empty")
        val pipe = instrumentation.testDocument("stale-size")
        val failing = instrumentation.testDocument("fail-empty")
        for ((uri, verified) in listOf(regular to true, pipe to false)) {
            instrumentation.runOnMainSync {
                session.showPage(book = false, index = 1)
                assertNull(session.bitmap)
                session.save(uri)
            }
            awaitPage(session)
            instrumentation.runOnMainSync {
                val expected = if (verified) "PDFを保存しました。"
                    else "書き込みは完了しました。保存先のファイルを開いて確認してください。"
                assertEquals(expected, session.status)
            }
        }
        instrumentation.runOnMainSync {
            session.showPage(book = false, index = 1)
            session.save(failing)
        }
        awaitPage(session)
        instrumentation.runOnMainSync {
            assertTrue(session.error.orEmpty().startsWith("保存先に書き込めませんでした。"))
        }
    }

    @Test fun sharingOrCancellingWhileRenderingRedrawsThePage() = withProof { session ->
        var delivered = false
        instrumentation.runOnMainSync {
            session.onShare = { delivered = true }
            session.showPage(book = false, index = 1)
            session.share()
        }
        awaitPage(session)
        instrumentation.runOnMainSync {
            assertTrue(delivered)
            delivered = false
            session.showPage(book = false, index = 1)
            session.share()
            session.cancel()
        }
        awaitPage(session)
        instrumentation.runOnMainSync {
            assertFalse(delivered)
            assertEquals("中止しました。", session.status)
        }
    }

    @Test fun missingProofRedrawKeepsSaveFailure() = withProof { session ->
        val uri = instrumentation.testDocument("existing", byteArrayOf(5))
        assertTrue(session.proof!!.full.delete())
        instrumentation.runOnMainSync {
            session.showPage()
            session.save(uri)
        }
        instrumentation.await { session.busy == null }
        assertTrue(session.error.orEmpty().contains("保存できませんでした"))
    }

    @Test fun failedReplacementKeepsOriginal() = withSession { session ->
        instrumentation.runOnMainSync { session.open(null) }
        instrumentation.await { session.screen == Screen.SETTINGS }
        val original = session.manuscript!!
        val uri = instrumentation.testDocument("bad-image", byteArrayOf(1))
        instrumentation.runOnMainSync { session.open(uri) }
        instrumentation.await { session.busy == null }
        assertSame(original, session.manuscript)
        assertTrue(original.file.exists())
        assertEquals(Screen.SETTINGS, session.screen)
    }

    @Test fun bindingChangesReplaceSampleInSettings() = withSession { session ->
        instrumentation.runOnMainSync { session.open(null) }
        instrumentation.await { session.screen == Screen.SETTINGS }
        val original = session.manuscript!!
        val initial = session.options.binding
        val other = if (initial == Binding.LEFT) Binding.RIGHT else Binding.LEFT
        instrumentation.runOnMainSync {
            for (binding in listOf(other, initial, other)) {
                session.change(session.options.copy(binding = binding))
                assertEquals(Screen.SETTINGS, session.screen)
            }
        }
        instrumentation.await { session.busy == null }
        assertNotEquals(original.file, session.manuscript!!.file)
        assertEquals(other, session.options.binding)
    }

    @Test fun stalledProviderDoesNotBlockNextOpen() = withSession { session ->
        val uri = instrumentation.testDocument("stall")
        instrumentation.runOnMainSync { session.open(uri) }
        awaitStall(uri)
        instrumentation.runOnMainSync {
            session.cancel()
            session.open(null)
        }
        instrumentation.await { session.screen == Screen.SETTINGS }
        instrumentation.await { context.contentResolver.call(uri, "probe", null, null)!!.getBoolean("cancelled") }
    }

    private fun awaitStall(uri: Uri) {
        instrumentation.await { context.contentResolver.call(uri, "probe", null, null)!!.getBoolean("started") }
    }

    @Test fun slowSaveCanBeCancelledAndLateCompletionIsIgnored() = withProof { session ->
        val uri = instrumentation.testDocument("stall-save")
        instrumentation.runOnMainSync { session.save(uri) }
        awaitStall(uri)
        instrumentation.await { session.canCancelSave }
        instrumentation.runOnMainSync { session.cancel() }
        assertTrue(session.status.orEmpty().contains("不完全"))
        instrumentation.runOnMainSync { session.save(uri) }
        instrumentation.await { session.busy == null }
        assertTrue(session.error.orEmpty().contains("前の保存"))
        instrumentation.runOnMainSync { session.settings(); session.open(null) }
        instrumentation.await { session.busy == null }
        val replacement = session.manuscript
        SystemClock.sleep(8500)
        assertNotNull(context.contentResolver.openInputStream(uri)?.use { it.read() })
        assertSame(replacement, session.manuscript)
        assertNull(session.error)
        assertNull(session.status)
        assertTrue(context.contentResolver.call(uri, "probe", null, null)!!.getBoolean("cancelled"))
    }

    @Test fun deferredShareDeliveredOnce() = withProof { session ->
        instrumentation.runOnMainSync { session.share() }
        instrumentation.await { session.busy == null }
        instrumentation.runOnMainSync {
            var count = 0
            session.onShare = { count++ }
            repeat(2) { session.deliverShare() }
            assertEquals(1, count)
        }
    }

    @Test fun namesRespectClustersAndByteLimit() {
        val suffix = "_中綴じ_A4_表紙.pdf"
        for (cluster in listOf("😀", "が", "👩‍💻")) {
            val prefix = "a".repeat(59) + cluster
            assertEquals(prefix + suffix, exportName(prefix + "b", suffix))
        }
        assertTrue(exportName("😀".repeat(70), suffix).toByteArray().size <= 255)
    }

    private fun awaitPage(session: BookletSession) {
        instrumentation.await { session.busy == null && session.bitmap != null }
        instrumentation.runOnMainSync {
            assertFalse(session.book)
            assertEquals(1, session.index)
        }
    }

    private fun withProof(test: (BookletSession) -> Unit) = withSession { session ->
        instrumentation.runOnMainSync { session.open(null) }
        instrumentation.await { session.screen == Screen.SETTINGS }
        instrumentation.runOnMainSync { session.makeProof() }
        instrumentation.await { session.bitmap != null && session.busy == null }
        test(session)
    }

    private fun withSession(test: (BookletSession) -> Unit) {
        lateinit var session: BookletSession
        instrumentation.runOnMainSync { session = BookletSession(context.applicationContext) }
        try {
            test(session)
        } finally {
            instrumentation.runOnMainSync { session.close() }
        }
    }

    private fun nestedPdf(): ByteArray {
        val pdf = StringBuilder("%PDF-1.4\n")
        val objects = listOf(
            "<< /Type /Catalog /Pages 2 0 R >>",
            "<< /Type /Pages /Kids [3 0 R] /Count 1 >>",
            "<< /Type /Page /Parent 2 0 R /MediaBox [0 0 100 100] /Resources 4 0 R >>",
            "<< /Nested ${"[".repeat(32_000)}0${"]".repeat(32_000)} >>",
        )
        val offsets = objects.mapIndexed { index, body ->
            pdf.length.also { pdf.append("${index + 1} 0 obj\n$body\nendobj\n") }
        }
        val xref = pdf.length
        pdf.append("xref\n0 5\n0000000000 65535 f \n")
        offsets.forEach { pdf.append(String.format(Locale.ROOT, "%010d 00000 n \n", it)) }
        pdf.append("trailer\n<< /Size 5 /Root 1 0 R >>\nstartxref\n$xref\n%%EOF\n")
        return pdf.toString().toByteArray(Charsets.US_ASCII)
    }
}

internal fun Instrumentation.testDocument(name: String, bytes: ByteArray = byteArrayOf()): Uri =
    Uri.parse("content://$TEST_DOCUMENT_AUTHORITY/document/$name").also {
        targetContext.contentResolver.call(it, "reset", name, Bundle().apply { putByteArray("bytes", bytes) })
    }

internal fun Instrumentation.await(condition: () -> Boolean) {
    val deadline = SystemClock.uptimeMillis() + 7_000
    while (SystemClock.uptimeMillis() < deadline) {
        var ready = false
        runOnMainSync { ready = condition() }
        if (ready) return
        SystemClock.sleep(40)
    }
    fail("Expected state did not appear")
}
