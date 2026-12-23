package jp.androidindielab.learning

internal class SubjectStudy private constructor(
    private val qualificationId: String,
    private val questions: List<StudyQuestion>,
    private val history: History,
    startIndex: Int,
) {
    constructor(qualificationId: String, questions: List<StudyQuestion>, history: History) :
        this(qualificationId, questions, history, 0)

    var index = startIndex
        private set
    var current = openQuestion()
        private set

    val total: Int get() = questions.size
    val hasNext: Boolean get() = index + 1 < total

    fun next() {
        check(current.isSubmitted && hasNext)
        index++
        current = openQuestion()
    }

    private fun openQuestion(): QuestionStudy = when (val question = questions[index]) {
        is Question -> QuestionStudy.Choice(StudySession(qualificationId, listOf(question), history))
        is BlankQuestion -> QuestionStudy.Blanks(question, BlankStudySession(qualificationId, question, history))
    }

    companion object {
        fun resume(qualificationId: String, questions: List<StudyQuestion>, history: History, questionId: String): SubjectStudy? {
            val index = questions.indexOfFirst { it.id == questionId }
            return if (index < 0) null else SubjectStudy(qualificationId, questions, history, index)
        }
    }
}

internal sealed interface QuestionStudy {
    val question: StudyQuestion
    val isSubmitted: Boolean

    class Choice(val session: StudySession) : QuestionStudy {
        override val question get() = session.question
        override val isSubmitted get() = session.answer != null
    }

    class Blanks(override val question: BlankQuestion, val session: BlankStudySession) : QuestionStudy {
        override val isSubmitted get() = session.result != null
    }
}
