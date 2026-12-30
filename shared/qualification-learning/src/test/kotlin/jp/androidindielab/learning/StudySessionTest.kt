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

        val second = newSession(secondQuestion)
        second.submit(0)
        assertEquals(0, second.answer)
        assertEquals(
            listOf(Attempt("qualification", "first", true, 123L), Attempt("qualification", "second", false, 123L)),
            history.attempts,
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
        val study = SubjectStudy("qualification", listOf(firstQuestion, secondQuestion), history)
        assertThrows(IllegalStateException::class.java) { study.next() }
        (study.current as QuestionStudy.Choice).session.submit(1)
        study.next()
        assertEquals(secondQuestion, study.current.question)
        assertFalse(study.current.isSubmitted)
        assertFalse(study.hasNext)
        assertThrows(IllegalStateException::class.java) { study.next() }
    }

    @Test
    fun restoresQuestionAndAnswerWithoutSavingAnotherAttempt() {
        session.restore("first", null)
        session.submit(1)

        val restored = newSession()
        restored.restore(session.question.id, session.answer)

        assertEquals(firstQuestion, restored.question)
        assertEquals(1, restored.answer)
        assertEquals(listOf(Attempt("qualification", "first", true, 123L)), history.attempts)
    }

    @Test
    fun discardsOutOfRangeSavedAnswersAndIgnoresUnknownQuestions() {
        session.restore("first", 3)
        assertEquals(firstQuestion, session.question)
        assertNull(session.answer)

        session.restore("missing", 1)
        assertEquals(firstQuestion, session.question)
        assertNull(session.answer)
        assertTrue(history.attempts.isEmpty())
    }

    @Test
    fun countsPartialScoresWithoutCountingUnreadableAnswers() {
        val scores = ScoreCounter()
        scores.add(true, null)
        scores.add(false, null)
        scores.add(false, BlankResult.Scored(listOf(BlankAnswer(1, "a", "a"), BlankAnswer(2, null, "b"))))
        scores.add(true, BlankResult.Unreadable)
        assertEquals(HistorySummary(2, 4, 1), scores.summary())
    }

    private fun newSession(question: Question = firstQuestion): StudySession =
        StudySession("qualification", question, history) { 123L }

    private class RecordingHistory : History {
        val attempts = mutableListOf<Attempt>()
        var failSave = false

        override fun save(attempt: Attempt) {
            check(!failSave) { "Simulated save failure" }
            attempts.add(attempt)
        }
    }
}
