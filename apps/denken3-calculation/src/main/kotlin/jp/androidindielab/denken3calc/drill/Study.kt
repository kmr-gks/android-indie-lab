package jp.androidindielab.denken3calc.drill

internal data class Progress(
    val answered: Long = 0,
    val correct: Long = 0,
    val recent: String = "",
    val reviewStreak: Int = -1,
) {
    val needsReview get() = reviewStreak >= 0

    fun record(isCorrect: Boolean) = Progress(
        (answered + 1).coerceAtMost(MAX_COUNT),
        (correct + if (isCorrect) 1 else 0).coerceAtMost(MAX_COUNT),
        (recent + if (isCorrect) "○" else "×").takeLast(5),
        when {
            !isCorrect -> 0
            reviewStreak == 0 -> 1
            else -> -1
        },
    )

    fun encode() = "$answered|$correct|$recent|$reviewStreak"

    companion object {
        private const val MAX_COUNT = 1_000_000_000L

        fun decode(raw: String?): Progress {
            val fields = raw?.split('|') ?: return Progress()
            if (fields.size != 4) return Progress()
            val answered = fields[0].toLongOrNull() ?: return Progress()
            val correct = fields[1].toLongOrNull() ?: return Progress()
            val recent = fields[2]
            val streak = fields[3].toIntOrNull() ?: return Progress()
            if (answered !in 0..MAX_COUNT || correct !in 0..answered ||
                recent.length.toLong() > minOf(answered, 5) || recent.any { it != '○' && it != '×' } ||
                streak !in -1..1
            ) return Progress()
            return Progress(answered, correct, recent, streak)
        }
    }
}

internal fun sessionTemplates(templates: List<Template>, seed: Long, limit: Int = 10) =
    FixedRandom(seed).shuffled(templates.distinctBy(Template::id)).take(limit)

internal fun differentQuestion(template: Template, initialSeed: Long, vararg previous: Question?): Question {
    var seed = initialSeed
    while (true) {
        val generated = template.generate(seed)
        if (previous.none { it?.inputs == generated.inputs }) return generated
        seed++
    }
}
