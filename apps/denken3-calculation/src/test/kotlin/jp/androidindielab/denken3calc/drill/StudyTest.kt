package jp.androidindielab.denken3calc.drill

import org.junit.Assert.*
import org.junit.Test

class StudyTest {
    @Test fun reviewNeedsTwoConsecutiveCorrectAnswers() {
        val missed = Progress().record(false)
        val partial = missed.record(true)
        assertTrue(missed.needsReview)
        assertTrue(partial.needsReview)
        assertFalse(partial.record(true).needsReview)
        assertTrue(partial.record(false).record(true).needsReview)
        assertEquals(Progress(3, 2, "×○○", -1), partial.record(true))
    }

    @Test fun decodingHandlesCorruptedAndValidRecords() {
        for (invalid in listOf(null, "", "1|2|○|0", "3|1|!|0", "1|1|○|100", "-5|1|○|0")) {
            assertEquals(Progress(), Progress.decode(invalid))
        }
        val valid = Progress(4, 2, "○○××", 0)
        assertEquals(valid, Progress.decode(valid.encode()))
    }

    @Test fun readsRecordsWrittenByPublishedVersion016() {
        val progress = Progress.decode("17|11|○×××○|1")
        assertEquals(Progress(17, 11, "○×××○", 1), progress)
        assertTrue(progress.needsReview)
        assertFalse(progress.record(true).needsReview)
        assertEquals(Progress(8, 6, "××○○○", -1), Progress.decode("8|6|××○○○|-1"))
    }

    @Test fun tenQuestionsHaveUniqueIdsAndRetryChangesInputs() {
        for (seed in 0L..100L) {
            for (pool in listOf(Catalog.all) + Subject.entries.map { s -> Catalog.all.filter { it.subject == s } }) {
                val ten = sessionTemplates(pool, seed)
                assertEquals(10, ten.map(Template::id).distinct().size)
                assertTrue(ten.all { it in pool })
            }
        }
        for (template in Catalog.all) {
            val original = template.generate(Long.MIN_VALUE)
            assertNotEquals(original.inputs, differentQuestion(template, Long.MIN_VALUE, original).inputs)
        }
    }
}
