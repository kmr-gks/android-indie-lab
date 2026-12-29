package jp.androidindielab.booklet

import android.net.Uri
import android.os.Bundle
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.io.FileNotFoundException

internal const val TEST_DOCUMENT_AUTHORITY = "jp.androidindielab.booklet.test.documents"

@RunWith(AndroidJUnit4::class)
class PdfDestinationTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext
    private val resolver = context.contentResolver
    private val destination = PdfDestination(resolver)
    private lateinit var export: File

    @Before fun prepare() {
        export = File.createTempFile("destination-", ".pdf", context.cacheDir)
        export.writeText("%PDF-1.4\nsmall test output\n%%EOF\n")
    }

    @After fun cleanup() { export.delete() }

    @Test fun missingOrEmptyExportLeavesEveryByteIntact() {
        for (missing in listOf(true, false)) {
            val uri = prepareDocument("existing", 4577)
            val before = read(uri)
            if (missing) export.delete() else export.writeBytes(byteArrayOf())
            assertThrows(java.io.IOException::class.java) { destination.write(uri, export) }
            assertArrayEquals(before, read(uri))
            val empty = prepareDocument("empty", 0)
            assertThrows(java.io.IOException::class.java) { destination.write(empty, export) }
            assertThrows(FileNotFoundException::class.java) { read(empty) }
        }
    }

    @Test fun replacingLargerDocumentTruncatesTheOldTail() {
        val uri = prepareDocument("existing", 301_056)
        destination.write(uri, export)
        assertArrayEquals(export.readBytes(), read(uri))
    }

    @Test fun staleSizeOnPipeDoesNotDeleteSuccessfullyWrittenDocument() {
        val uri = prepareDocument("stale-size", 0)
        assertFalse(destination.write(uri, export))
        assertArrayEquals(export.readBytes(), read(uri))
    }

    @Test fun providerIgnoringTruncationCannotReportSuccessWithAnOldTail() {
        val uri = prepareDocument("no-truncate", 301_056)
        val failure = assertThrows(DestinationFailure::class.java) { destination.write(uri, export) }
        assertFalse(failure.wasEmpty)
        assertFalse(failure.removed)
        assertEquals(301_056, read(uri).size)
    }

    @Test fun returningWithoutProofKeepsAReplacementAndRemovesAnEmptyDocument() {
        val nonempty = prepareDocument("existing", 301_056)
        val before = read(nonempty)
        deliverSaveResult(nonempty)
        assertArrayEquals(before, read(nonempty))

        val empty = prepareDocument("empty", 0)
        deliverSaveResult(empty)
        assertThrows(FileNotFoundException::class.java) { read(empty) }
    }

    @Test fun absentProofDoesNotDeleteUnreadableDocument() {
        val uri = prepareDocument("unreadable", 301_056)
        destination.recoverWithoutProof(uri)
        val result = resolver.call(uri, "size", null, Bundle().apply { putParcelable("uri", uri) })
        assertEquals(301_056L, result?.getLong("size"))
    }

    @Test fun failedWriteRemovesOnlyPreviouslyEmptyDestination() {
        val empty = prepareDocument("fail-empty", 0)
        val emptyFailure = assertThrows(DestinationFailure::class.java) { destination.write(empty, export) }
        assertTrue(emptyFailure.wasEmpty)
        assertTrue(emptyFailure.removed)
        assertThrows(FileNotFoundException::class.java) { read(empty) }

        val existing = prepareDocument("fail-existing", 301_056)
        val existingFailure = assertThrows(DestinationFailure::class.java) { destination.write(existing, export) }
        assertFalse(existingFailure.wasEmpty)
        assertFalse(existingFailure.removed)
        assertArrayEquals(byteArrayOf(42), read(existing))
    }

    private fun deliverSaveResult(uri: Uri) {
        val finished = java.util.concurrent.CountDownLatch(1)
        lateinit var session: BookletSession
        instrumentation.runOnMainSync {
            session = BookletSession(context.applicationContext)
            session.onChange = {
                if (session.error?.startsWith("保存できませんでした。原稿を選び直してください。") == true) {
                    finished.countDown()
                }
            }
            session.save(uri)
        }
        try {
            assertTrue("Missing save failure message", finished.await(5, java.util.concurrent.TimeUnit.SECONDS))
        } finally {
            instrumentation.runOnMainSync { session.close() }
        }
    }

    private fun prepareDocument(name: String, length: Int): Uri =
        Uri.parse("content://$TEST_DOCUMENT_AUTHORITY/document/$name").also {
            resolver.call(it, "reset", name, Bundle().apply { putInt("length", length) })
        }

    private fun read(uri: Uri): ByteArray = resolver.openInputStream(uri)!!.use { it.readBytes() }
}
