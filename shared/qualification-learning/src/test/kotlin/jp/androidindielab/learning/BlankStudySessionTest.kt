package jp.androidindielab.learning

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class BlankStudySessionTest {
    private val question = BlankQuestion(
        id = "blank",
        subjectId = "subject",
        prompt = "{{1}} {{2}} {{1}} {{3}} {{2}}",
        blanks = listOf(Blank(1, "first", "a"), Blank(2, "first", "b"), Blank(3, "second", "a")),
        answerGroups = listOf(
            AnswerGroup("first", listOf(AnswerOption("a", "A"), AnswerOption("b", "B")), false),
            AnswerGroup("second", listOf(AnswerOption("a", "A"), AnswerOption("c", "C")), false),
        ),
        explanation = "Explanation",
        isReviewed = false,
    )
    private val history = RecordingHistory()
    private val session = newSession()

    @Test
    fun confirmsDiscardOnlyWhileSelectionsArePending() {
        assertFalse(session.hasUnsubmittedAnswers)
        session.select(1, "a")
        assertTrue(session.hasUnsubmittedAnswers)
        session.select(1, null)
        assertFalse(session.hasUnsubmittedAnswers)
        session.select(2, "b")
        session.submit()
        assertFalse(session.hasUnsubmittedAnswers)
    }

    @Test
    fun scoresEachNumberOnceAndSavesOnePartialResultWithUnansweredAndWrongAnswers() {
        session.select(1, "a")
        session.select(3, "c")

        val result = session.submit()

        assertEquals(
            listOf(BlankAnswer(1, "a", "a"), BlankAnswer(2, null, "b"), BlankAnswer(3, "c", "a")),
            result.answers,
        )
        assertEquals(listOf(true, false, false), result.answers.map { it.isCorrect })
        assertEquals(1, result.correctCount)
        assertEquals(3, result.totalCount)
        assertEquals(listOf(Attempt("qualification", "blank", false, 123L, result)), history.attempts)
    }

    @Test
    fun marksAnAttemptCorrectOnlyWhenEveryNumberIsCorrect() {
        session.select(1, "a")
        session.select(2, "b")
        session.select(3, "a")

        assertTrue(session.submit().isFullyCorrect)
        assertTrue(history.attempts.single().isCorrect)
    }

    @Test
    fun refusesAnEntirelyUnansweredSubmission() {
        assertThrows(IllegalStateException::class.java) { session.submit() }
        assertNull(session.result)
        assertTrue(history.attempts.isEmpty())
    }

    @Test
    fun changesAndClearsSelectionsAndReleasesTheirOptions() {
        session.select(1, "a")
        session.select(1, "b")
        session.select(2, "a")
        session.select(1, null)
        session.select(2, "b")
        assertEquals(mapOf(2L to "b"), session.selections)

        session.select(2, null)
        assertTrue(session.selections.isEmpty())
        assertThrows(IllegalStateException::class.java) { session.submit() }
    }

    @Test
    fun appliesReuseRulesWithinEachGroup() {
        session.select(1, "a")
        session.select(1, "a")
        session.select(2, "b")
        assertThrows(IllegalArgumentException::class.java) { session.select(2, "a") }
        session.select(3, "a")
        assertEquals(mapOf(1L to "a", 2L to "b", 3L to "a"), session.selections)

        val reusable = newSession(question.copy(answerGroups = listOf(
            question.answerGroups.first().copy(allowReuse = true),
            question.answerGroups.last(),
        )))
        reusable.select(1, "a")
        reusable.select(2, "a")
        assertEquals(mapOf(1L to "a", 2L to "a"), reusable.selections)
    }

    @Test
    fun refusesAnUnknownNumberOrAnOptionFromAnotherGroup() {
        assertThrows(IllegalArgumentException::class.java) { session.select(4, "a") }
        assertThrows(IllegalArgumentException::class.java) { session.select(1, "c") }
        assertTrue(session.selections.isEmpty())
    }

    @Test
    fun restoresGradedResultsWithoutSavingAgainAndKeepsThemLocked() {
        session.select(1, "a")
        val submitted = session.submit()
        assertThrows(IllegalStateException::class.java) { session.select(1, "b") }
        assertThrows(IllegalStateException::class.java) { session.submit() }

        val changed = question.copy(blanks = listOf(Blank(1, "first", "b"), Blank(2, "first", "a"), question.blanks.last()))
        val restored = newSession(changed)
        restored.restoreSubmitted(submitted)

        assertEquals(submitted, restored.result)
        assertEquals(1, restored.result?.correctCount)
        assertEquals(mapOf(1L to "a"), restored.selections)
        assertThrows(IllegalStateException::class.java) { restored.select(1, null) }
        assertThrows(IllegalStateException::class.java) { restored.submit() }
        assertEquals(1, history.attempts.size)
    }

    @Test
    fun leavesTheAnswersEditableAndCanRetryAfterSaveFails() {
        session.select(1, "a")
        history.failSave = true

        assertThrows(IllegalStateException::class.java) { session.submit() }
        assertNull(session.result)
        assertEquals(mapOf(1L to "a"), session.selections)
        assertTrue(history.attempts.isEmpty())

        session.select(2, "b")
        history.failSave = false
        val result = session.submit()
        assertEquals(2, result.correctCount)
        assertFalse(history.attempts.single().isCorrect)
        assertEquals(result, history.attempts.single().blankResult)
    }

    private fun newSession(question: BlankQuestion = this.question): BlankStudySession =
        BlankStudySession("qualification", question, history) { 123L }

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
