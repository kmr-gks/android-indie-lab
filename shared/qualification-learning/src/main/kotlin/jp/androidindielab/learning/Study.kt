package jp.androidindielab.learning

internal data class Subject(val id: String, val name: String)

internal data class Question(
    val id: String,
    val subjectId: String,
    val prompt: String,
    val choices: List<String>,
    val correctAnswer: Int,
    val explanation: String,
    val isReviewed: Boolean,
) {
    init {
        require(choices.size >= 2 && choices.all { it.isNotBlank() })
        require(choices.distinct().size == choices.size)
        require(correctAnswer in choices.indices)
    }
}

internal data class Qualification(
    val id: String,
    val name: String,
    val examCategory: String,
    val subjects: List<Subject>,
    val questions: List<Question>,
) {
    init {
        require(subjects.isNotEmpty() && subjects.distinctBy { it.id }.size == subjects.size)
        require(questions.distinctBy { it.id }.size == questions.size)
        require(questions.all { question -> subjects.any { it.id == question.subjectId } })
    }

    fun forSubject(subjectId: String): List<Question> = questions.filter { it.subjectId == subjectId }
}

internal data class Attempt(
    val qualificationId: String,
    val questionId: String,
    val isCorrect: Boolean,
    val answeredAt: Long,
)

internal interface History {
    fun save(attempt: Attempt)
    fun forQualification(qualificationId: String): List<Attempt>
}

internal class StudySession(
    private val qualificationId: String,
    private val questions: List<Question>,
    private val history: History,
    private val now: () -> Long = System::currentTimeMillis,
) {
    var index = 0
        private set
    var answer: Int? = null
        private set

    val total: Int get() = questions.size
    val question: Question get() = questions[index]
    val hasNext: Boolean get() = index + 1 < total

    init {
        require(questions.isNotEmpty())
    }

    fun submit(choice: Int) {
        check(answer == null)
        require(choice in question.choices.indices)
        history.save(Attempt(qualificationId, question.id, choice == question.correctAnswer, now()))
        answer = choice
    }

    fun next() {
        check(answer != null && hasNext)
        index++
        answer = null
    }

    fun restore(questionId: String, savedAnswer: Int?) {
        val restoredIndex = questions.indexOfFirst { it.id == questionId }
        if (restoredIndex >= 0) {
            index = restoredIndex
            answer = savedAnswer?.takeIf { it in question.choices.indices }
        }
    }
}
