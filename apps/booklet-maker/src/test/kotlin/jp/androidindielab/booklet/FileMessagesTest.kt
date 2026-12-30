package jp.androidindielab.booklet

import org.junit.Assert.*
import org.junit.Test
import java.io.IOException

class FileMessagesTest {
    @Test fun damagedImageIsDistinctFromAnInterruptedDownload() {
        for (error in listOf(java.io.EOFException(), java.util.zip.ZipException())) {
            assertEquals(CORRUPT_IMAGE, fileMessage(Operation.IMPORT, error, ""))
            val wrapped = assertThrows(IOException::class.java) { providerStream { throw error } }
            assertNotEquals(CORRUPT_IMAGE, fileMessage(Operation.IMPORT, wrapped, ""))
        }
    }

    @Test fun adviceMatchesOperationAndSource() {
        fun message(error: Exception) = fileMessage(Operation.OPEN, error, "不明")
        assertEquals("不明", message(IOException()))
        assertTrue(message(SecurityException()).contains("権限"))
        val open = assertThrows(IOException::class.java) { providerStream { null } }
        assertTrue(message(open).contains("開けません"))
        val stream = providerStream { object : java.io.InputStream() {
            override fun read(): Int = throw java.net.SocketTimeoutException()
        } }
        assertTrue(message(assertThrows(IOException::class.java) { stream.read() }).contains("通信"))
        val messages = listOf(Operation.OPEN, Operation.IMPOSE, Operation.SAVE, Operation.SHARE)
            .map { fileMessage(it, IOException("ENOSPC"), "") }
        assertEquals(4, messages.distinct().size)
        assertEquals(listOf(messages[2]), messages.filter { "保存先" in it })
    }
}
