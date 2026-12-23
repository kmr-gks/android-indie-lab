package jp.androidindielab.learning

internal data class BlankAnswer(
    val number: Long,
    val selectedOptionId: String?,
    val correctOptionId: String,
) {
    val isCorrect: Boolean get() = selectedOptionId == correctOptionId
}

internal sealed interface BlankResult {
    data class Scored(val answers: List<BlankAnswer>) : BlankResult {
        val correctCount: Int get() = answers.count { it.isCorrect }
        val totalCount: Int get() = answers.size
        val isFullyCorrect: Boolean get() = correctCount == totalCount
    }

    data object Unreadable : BlankResult
}

internal class BlankStudySession(
    private val qualificationId: String,
    private val question: BlankQuestion,
    private val history: History,
    private val now: () -> Long = System::currentTimeMillis,
) {
    private val blanks = question.blanks.associateBy { it.number }
    private val groups = question.answerGroups.associateBy { it.id }
    private val selected = mutableMapOf<Long, String>()

    @Volatile
    var result: BlankResult.Scored? = null
        private set

    @get:Synchronized
    val selections: Map<Long, String> get() = selected.toMap()

    @Synchronized
    fun select(number: Long, optionId: String?) {
        check(result == null) { "The question has already been graded" }
        val blank = requireNotNull(blanks[number]) { "Unknown blank number $number" }
        if (optionId == null) {
            selected.remove(number)
            return
        }
        val group = groups.getValue(blank.groupId)
        require(group.options.any { it.id == optionId }) { "Unknown option '$optionId' in group '${group.id}'" }
        require(group.allowReuse || selected.none { (other, choice) ->
            other != number && choice == optionId && blanks.getValue(other).groupId == group.id
        }) { "Option '$optionId' is already in use in group '${group.id}'" }
        selected[number] = optionId
    }

    @Synchronized
    fun submit(): BlankResult.Scored {
        check(result == null) { "The question has already been graded" }
        check(selected.isNotEmpty()) { "At least one answer is required" }
        val scored = BlankResult.Scored(question.blanks.map { blank ->
            BlankAnswer(blank.number, selected[blank.number], blank.correctOptionId)
        })
        history.save(Attempt(qualificationId, question.id, scored.isFullyCorrect, now(), scored))
        result = scored
        return scored
    }

    @Synchronized
    fun restoreSubmitted(savedResult: BlankResult.Scored) {
        check(result == null) { "The question has already been graded" }
        selected.clear()
        for (answer in savedResult.answers) {
            answer.selectedOptionId?.let { selected[answer.number] = it }
        }
        result = savedResult
    }
}
