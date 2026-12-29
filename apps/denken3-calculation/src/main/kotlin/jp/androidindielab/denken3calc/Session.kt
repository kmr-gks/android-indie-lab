package jp.androidindielab.denken3calc

import android.os.Bundle
import jp.androidindielab.denken3calc.drill.QuestionKey
import java.util.UUID

internal enum class Mode { TEN, SINGLE, REVIEW }

internal class Session(
    val mode: Mode,
    val keys: List<QuestionKey>,
    private val identity: String = UUID.randomUUID().toString(),
    val scores: IntArray = IntArray(keys.size),
    var index: Int = 0,
    var retry: QuestionKey? = null,
    var attempt: Int = 0,
    var choice: Int = -1,
    var answer: Int = -1,
    val scoredAnswers: IntArray = IntArray(keys.size) { -1 },
) {
    val finished get() = index == keys.size
    val key get() = retry ?: keys[index]
    val token get() = "$identity/$index/$attempt"

    fun confirm(option: Int, correct: Boolean) {
        answer = option
        if (retry == null) {
            scores[index] = if (correct) 1 else -1
            scoredAnswers[index] = option
        }
    }

    fun save() = Bundle().apply {
        putString("mode", mode.name)
        putString("identity", identity)
        putStringArrayList("ids", ArrayList(keys.map(QuestionKey::templateId)))
        putLongArray("seeds", keys.map(QuestionKey::seed).toLongArray())
        putIntArray("scores", scores)
        putIntArray("scoredAnswers", scoredAnswers)
        putInt("index", index)
        putInt("attempt", attempt)
        putInt("choice", choice)
        putInt("answer", answer)
        retry?.let {
            putString("retryId", it.templateId)
            putLong("retrySeed", it.seed)
        }
    }

    companion object {
        fun restore(bundle: Bundle?, allowed: Set<String>): Session? {
            bundle ?: return null
            val ids = bundle.getStringArrayList("ids") ?: return null
            val seeds = bundle.getLongArray("seeds") ?: return null
            val scores = bundle.getIntArray("scores") ?: return null
            if (ids.isEmpty() || ids.size != seeds.size || ids.size != scores.size || ids.any { it !in allowed }) return null
            val index = bundle.getInt("index")
            val retryId = bundle.getString("retryId")
            if (index !in 0..ids.size || (retryId != null && retryId !in allowed)) return null
            val mode = Mode.entries.firstOrNull { it.name == bundle.getString("mode") } ?: return null
            return Session(
                mode,
                ids.mapIndexed { at, id -> QuestionKey(id, seeds[at]) },
                bundle.getString("identity") ?: return null,
                scores, index, retryId?.let { QuestionKey(it, bundle.getLong("retrySeed")) },
                bundle.getInt("attempt"), bundle.getInt("choice", -1), bundle.getInt("answer", -1),
                bundle.getIntArray("scoredAnswers")?.takeIf { it.size == ids.size }
                    ?: IntArray(ids.size) { -1 },
            )
        }
    }
}
