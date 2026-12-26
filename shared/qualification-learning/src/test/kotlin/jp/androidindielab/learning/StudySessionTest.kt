package jp.androidindielab.learning

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class StudySessionTest {
    private val firstQuestion = Question(
        id = "first",
        subjectId = "subject",
        prompt = "First question",
        choices = listOf("A", "B", "C"),
        correctAnswer = 1,
        explanation = "B is correct",
        isReviewed = false,
    )
    private val secondQuestion = firstQuestion.copy(id = "second", prompt = "Second question")
    private val history = RecordingHistory()
    private val session = newSession()

    @Test
    fun savesCorrectAndIncorrectAttemptsWithQuestionIdsAndTimestamp() {
        session.submit(1)
        assertEquals(1, session.answer)
        assertThrows(IllegalStateException::class.java) { session.submit(0) }

        session.next()
        session.submit(0)
        assertEquals(0, session.answer)
        assertEquals(
            listOf(Attempt("qualification", "first", true, 123L), Attempt("qualification", "second", false, 123L)),
            history.forQualification("qualification"),
        )
    }

    @Test
    fun leavesAnswerUnsubmittedWhenSavingFailsAndAllowsRetry() {
        history.failSave = true
        assertThrows(IllegalStateException::class.java) { session.submit(1) }
        assertNull(session.answer)
        assertTrue(history.attempts.isEmpty())

        history.failSave = false
        session.submit(1)
        assertEquals(1, session.answer)
        assertEquals(listOf(Attempt("qualification", "first", true, 123L)), history.attempts)
    }

    @Test
    fun movesToNextQuestionOnlyAfterAnsweringAndClearsAnswer() {
        assertEquals(firstQuestion, session.question)
        assertEquals(0, session.index)
        assertEquals(2, session.total)
        assertTrue(session.hasNext)
        assertThrows(IllegalStateException::class.java) { session.next() }

        session.submit(1)
        session.next()

        assertEquals(secondQuestion, session.question)
        assertEquals(1, session.index)
        assertNull(session.answer)
        assertFalse(session.hasNext)
        session.submit(1)
        assertThrows(IllegalStateException::class.java) { session.next() }
    }

    @Test
    fun restoresQuestionAndAnswerWithoutSavingAnotherAttempt() {
        session.restore("second", null)
        session.submit(1)

        val restored = newSession()
        restored.restore(session.question.id, session.answer)

        assertEquals(secondQuestion, restored.question)
        assertEquals(1, restored.index)
        assertEquals(1, restored.answer)
        assertEquals(listOf(Attempt("qualification", "second", true, 123L)), history.attempts)
    }

    @Test
    fun discardsOutOfRangeSavedAnswersAndIgnoresUnknownQuestions() {
        session.restore("second", 3)
        assertEquals(secondQuestion, session.question)
        assertNull(session.answer)

        session.restore("missing", 1)
        assertEquals(secondQuestion, session.question)
        assertNull(session.answer)
        assertTrue(history.attempts.isEmpty())
    }

    private fun newSession(): StudySession =
        StudySession("qualification", listOf(firstQuestion, secondQuestion), history) { 123L }

    private class RecordingHistory : History {
        val attempts = mutableListOf<Attempt>()
        var failSave = false

        override fun save(attempt: Attempt) {
            check(!failSave) { "Simulated save failure" }
            attempts.add(attempt)
        }

        override fun forQualification(qualificationId: String): List<Attempt> =
            attempts.filter { it.qualificationId == qualificationId }
    }
}
