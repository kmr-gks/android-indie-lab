package jp.androidindielab.rollescape

internal class RollProgress(
    private val stored: Map<String, *>,
    private val preview: Boolean,
) {
    private val records = IntArray(courses.size) { index ->
        (stored[recordKey(index)] as? Int)?.takeIf { it > 0 } ?: 0
    }

    val soundEnabled: Boolean get() = stored[SOUND_KEY] as? Boolean ?: true

    fun best(index: Int): Int = records[index]
    fun stars(index: Int): Int = best(index).let { if (it == 0) 0 else courses[index].stars(it) }

    fun unlocked(index: Int): Boolean =
        index in courses.indices && (preview || index == 0 || records[index - 1] > 0)

    fun record(index: Int, ticks: Int): Boolean {
        if (ticks <= 0 || !unlocked(index)) return false
        val previous = records[index]
        if (previous != 0 && previous <= ticks) return false
        records[index] = ticks
        return true
    }

    companion object {
        const val SOUND_KEY = "sound"
        fun recordKey(index: Int): String = "stage_${index + 1}_ticks"
    }
}
