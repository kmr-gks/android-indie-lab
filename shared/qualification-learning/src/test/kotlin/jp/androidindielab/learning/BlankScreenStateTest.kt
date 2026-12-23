package jp.androidindielab.learning

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class BlankScreenStateTest {
    private val largeNumber = Long.MAX_VALUE
    private val group = AnswerGroup("group", listOf(AnswerOption("a", "A"), AnswerOption("b", "B")), true)
    private val question = BlankQuestion(
        "blank", "subject", "{{1}} と {{$largeNumber}} と {{1}}",
        listOf(Blank(largeNumber, group.id, "b"), Blank(1, group.id, "a")),
        listOf(group), "Explanation", false,
    )
    private val attempts = mutableListOf<Attempt>()
    private val history = object : History {
        override fun save(attempt: Attempt) {
            attempts.add(attempt)
        }

        override fun forQualification(qualificationId: String) = attempts.filter { it.qualificationId == qualificationId }
    }

    @Test
    fun displaysEveryOccurrenceOfTheNumberAndItsCurrentSelection() {
        val draft = blankStudy()
        assertEquals("【設問1】 と 【設問$largeNumber】 と 【設問1】", question.displayPrompt())
        draft.session.select(1, "b")
        draft.session.select(largeNumber, "a")
        assertEquals("【設問1：B】 と 【設問$largeNumber：A】 と 【設問1：B】", question.displayPrompt(draft.session.selections))
        draft.session.select(1, null)
        assertEquals("【設問1】 と 【設問$largeNumber：A】 と 【設問1】", question.displayPrompt(draft.session.selections))
    }

    @Test
    fun progressesThroughBothFormatsInSubjectOrderAndRequiresSubmission() {
        val first = Question("first", "subject", "Prompt", listOf("A", "B"), 0, "Explanation", true)
        val last = first.copy(id = "last")
        val study = SubjectStudy("qualification", listOf(first, question, last), history)
        assertEquals(3, study.total)
        assertEquals(first, study.current.question)
        assertEquals(0, study.index)
        assertThrows(IllegalStateException::class.java) { study.next() }
        (study.current as QuestionStudy.Choice).session.submit(0)
        study.next()

        val blank = study.current as QuestionStudy.Blanks
        assertEquals(question, blank.question)
        assertEquals(1, study.index)
        assertTrue(study.hasNext)
        blank.session.select(1, "a")
        assertThrows(IllegalStateException::class.java) { study.next() }
        blank.session.submit()
        study.next()

        val choice = study.current as QuestionStudy.Choice
        assertEquals(last, choice.question)
        assertNull(choice.session.answer)
        assertEquals(2, study.index)
        assertFalse(study.hasNext)
        choice.session.submit(1)
        assertEquals(listOf("first", "blank", "last"), attempts.map { it.questionId })
    }

    @Test
    fun resumesByIdAndRejectsRemovedQuestions() {
        val other = question.copy(id = "other")
        val resumed = SubjectStudy.resume("qualification", listOf(other, question), history, question.id)
        assertEquals(1, resumed?.index)
        assertEquals(question, resumed?.current?.question)
        assertNull(SubjectStudy.resume("qualification", listOf(other), history, question.id))
        assertTrue(attempts.isEmpty())
    }

    @Test
    fun restoresDraftAndDropsRemovedOptionsNumbersAndGroupReferences() {
        val draft = blankStudy()
        draft.session.select(1, "b")
        draft.session.select(largeNumber, "a")
        val state = draft.saveState()
        val restored = blankStudy()
        assertTrue(restored.restoreState(state))
        assertEquals(draft.session.selections, restored.session.selections)
        assertNull(restored.session.result)

        val updatedGroup = group.copy(options = listOf(AnswerOption("b", "B"), AnswerOption("c", "C")))
        val changed = question.copy(
            blanks = listOf(Blank(largeNumber, group.id, "b"), Blank(1, group.id, "c")),
            answerGroups = listOf(updatedGroup),
        )
        val retained = blankStudy(changed)
        assertTrue(retained.restoreState(state))
        assertEquals(mapOf(1L to "b"), retained.session.selections)

        val replaced = blankStudy(question.copy(
            prompt = "{{1}}", blanks = listOf(Blank(1, "new", "a")), answerGroups = listOf(group.copy(id = "new")),
        ))
        assertTrue(replaced.restoreState(state))
        assertTrue(replaced.session.selections.isEmpty())
        assertTrue(attempts.isEmpty())
    }

    @Test
    fun revalidatesReuseInNumberOrder() {
        val draft = blankStudy()
        draft.session.select(1, "a")
        draft.session.select(largeNumber, "a")
        val restored = blankStudy(question.copy(answerGroups = listOf(group.copy(allowReuse = false))))
        assertTrue(restored.restoreState(draft.saveState()))
        assertEquals(mapOf(1L to "a"), restored.session.selections)
        assertTrue(attempts.isEmpty())
    }

    @Test
    fun restoresPartialResultWithoutRegradingOrWritingHistory() {
        val original = blankStudy()
        original.session.select(1, "a")
        val result = original.session.submit()
        val changed = question.copy(blanks = question.blanks.map { it.copy(correctOptionId = "b") })
        val restored = blankStudy(changed)
        assertTrue(restored.restoreState(original.saveState()))
        assertEquals(result, restored.session.result)
        assertTrue(restored.isSubmitted)
        assertThrows(IllegalStateException::class.java) { restored.session.submit() }
        assertEquals(listOf(result), attempts.map { it.blankResult })
    }

    @Test
    fun rejectsBrokenStatesAndIgnoresMalformedDraftEntries() {
        for (state in listOf(
            "{broken",
            """{"submitted":false,"answers":[]} {}""",
            """{"submitted":"true","answers":[]}""",
            """{"submitted":true,"answers":[{"number":1,"correct":"a"}]}""",
            """{"submitted":true,"answers":[{"number":1,"correct":"a","selected":null}]}""",
            """{"submitted":true,"answers":[{"number":1,"correct":"a","selected":"a"},{"number":1,"correct":"a","selected":"a"}]}""",
        )) {
            val restored = blankStudy()
            assertFalse(state, restored.restoreState(state))
            assertTrue(restored.session.selections.isEmpty())
            assertNull(restored.session.result)
        }
        val draft = blankStudy()
        assertTrue(draft.restoreState(
            """{"submitted":false,"answers":[[],{"number":"1","group":"group","selected":"a"},{"number":1,"group":"group","selected":"b"}]}""",
        ))
        assertEquals(mapOf(1L to "b"), draft.session.selections)
        assertTrue(attempts.isEmpty())
    }

    private fun blankStudy(question: BlankQuestion = this.question): QuestionStudy.Blanks =
        QuestionStudy.Blanks(question, BlankStudySession("qualification", question, history))
}
