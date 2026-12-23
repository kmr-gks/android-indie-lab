package jp.androidindielab.learning

internal data class Subject(val id: String, val name: String)

internal sealed interface StudyQuestion {
    val id: String
    val subjectId: String
    val prompt: String
    val explanation: String
    val isReviewed: Boolean
}

internal data class Question(
    override val id: String,
    override val subjectId: String,
    override val prompt: String,
    val choices: List<String>,
    val correctAnswer: Int,
    override val explanation: String,
    override val isReviewed: Boolean,
) : StudyQuestion {
    init {
        require(choices.size >= 2 && choices.all { it.isNotBlank() }) {
            "choices must contain at least two non-empty choices"
        }
        require(choices.distinct().size == choices.size) { "choices must be distinct" }
        require(correctAnswer in choices.indices) { "correctAnswer must be an index in choices" }
    }
}

internal data class Blank(val number: Long, val groupId: String, val correctOptionId: String)

internal data class AnswerOption(val id: String, val text: String)

// Match stray braces as well, including those adjacent to an otherwise valid marker.
internal val blankMarker = Regex("""\{\{([1-9][0-9]*)\}\}|[{}]""")

internal data class AnswerGroup(
    val id: String,
    val options: List<AnswerOption>,
    val allowReuse: Boolean,
) {
    init {
        require(options.size >= 2) { "options must contain at least two entries" }
        require(options.distinctBy { it.id }.size == options.size) { "options.id must be distinct" }
        require(options.distinctBy { it.text }.size == options.size) { "options.text must be distinct" }
    }
}

internal data class BlankQuestion(
    override val id: String,
    override val subjectId: String,
    override val prompt: String,
    val blanks: List<Blank>,
    val answerGroups: List<AnswerGroup>,
    override val explanation: String,
    override val isReviewed: Boolean,
) : StudyQuestion {
    init {
        require(blanks.isNotEmpty()) { "blanks must contain at least one entry" }
        require(answerGroups.isNotEmpty()) { "answerGroups must contain at least one entry" }

        val groupsById = answerGroups.associateBy { it.id }
        require(groupsById.size == answerGroups.size) { "answerGroups.id must be distinct" }

        val definedNumbers = blanks.map { it.number }.toSet()
        require(definedNumbers.size == blanks.size) { "blanks.number must be distinct" }
        val promptNumbers = blankMarker.findAll(prompt).map { marker ->
            requireNotNull(marker.groupValues[1].toLongOrNull()) {
                "prompt has an invalid blank marker at offset ${marker.range.first}"
            }
        }.toSet()
        require(promptNumbers == definedNumbers) {
            "blanks.number must match prompt markers (missing definitions: ${promptNumbers - definedNumbers}, " +
                "unused definitions: ${definedNumbers - promptNumbers})"
        }

        val correctOptionsByGroup = mutableMapOf<String, MutableSet<String>>()
        blanks.forEachIndexed { index, blank ->
            val group = requireNotNull(groupsById[blank.groupId]) {
                "blanks[$index].groupId references unknown group '${blank.groupId}'"
            }
            require(group.options.any { it.id == blank.correctOptionId }) {
                "blanks[$index].correctOptionId references unknown option '${blank.correctOptionId}' in group '${group.id}'"
            }
            val firstUse = correctOptionsByGroup.getOrPut(group.id) { mutableSetOf() }.add(blank.correctOptionId)
            require(group.allowReuse || firstUse) {
                "blanks[$index].correctOptionId repeats '${blank.correctOptionId}' in group '${group.id}' (allowReuse is false)"
            }
        }
        val unusedGroups = groupsById.keys - correctOptionsByGroup.keys
        require(unusedGroups.isEmpty()) { "answerGroups contains unused groups: $unusedGroups" }
    }

    fun groupFor(blank: Blank): AnswerGroup = answerGroups.first { it.id == blank.groupId }
}

internal data class Qualification(
    val id: String,
    val name: String,
    val examCategory: String,
    val subjects: List<Subject>,
    val questions: List<StudyQuestion>,
) {
    init {
        require(subjects.isNotEmpty()) { "subjects must contain at least one entry" }
        val subjectIds = subjects.map { it.id }.toSet()
        require(subjectIds.size == subjects.size) { "subjects.id must be distinct" }

        val questionIds = mutableSetOf<String>()
        for (question in questions) {
            require(questionIds.add(question.id)) { "question '${question.id}': duplicate questions.id" }
            require(question.subjectId in subjectIds) {
                "question '${question.id}': subjectId references unknown subject '${question.subjectId}'"
            }
        }
    }

    fun forSubject(subjectId: String): List<StudyQuestion> = questions.filter { it.subjectId == subjectId }
}

internal data class Attempt(
    val qualificationId: String,
    val questionId: String,
    val isCorrect: Boolean,
    val answeredAt: Long,
    val blankResult: BlankResult? = null,
)

internal interface History {
    fun save(attempt: Attempt)
    fun forQualification(qualificationId: String): List<Attempt>
}

internal data class HistorySummary(
    val correctCount: Long,
    val totalCount: Long,
    val unreadableCount: Int,
)

internal fun List<Attempt>.summarizeScores(): HistorySummary {
    var correct = 0L
    var total = 0L
    var unreadable = 0
    for (attempt in this) {
        when (val result = attempt.blankResult) {
            null -> {
                if (attempt.isCorrect) correct++
                total++
            }
            is BlankResult.Scored -> {
                correct += result.correctCount
                total += result.totalCount
            }
            BlankResult.Unreadable -> unreadable++
        }
    }
    return HistorySummary(correct, total, unreadable)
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
