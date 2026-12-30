package jp.androidindielab.denken3calc

import android.content.SharedPreferences
import jp.androidindielab.denken3calc.drill.Catalog
import jp.androidindielab.denken3calc.drill.Progress

internal class ProgressStore(private val prefs: SharedPreferences) {
    fun progress(id: String): Progress {
        val all = prefs.all
        val current = all["progress.$id"]
        val previous = Catalog.previousId[id]?.let { all["progress.$it"] }
        return Progress.decode((current ?: previous) as? String)
    }

    fun recentAnswer(token: String, id: String): Int? = readAnswer(prefs.all["last.$id"], token)

    fun previousSeed(id: String) = prefs.all["seed.$id"] as? Long

    fun record(token: String, id: String, seed: Long, option: Int, isCorrect: Boolean): Boolean {
        if (recentAnswer(token, id) != null) return true
        val progressKey = "progress.$id"
        val answerKey = "last.$id"
        val seedKey = "seed.$id"
        val before = prefs.all
        if (prefs.edit()
                .putString(progressKey, progress(id).record(isCorrect).encode())
                .putString(answerKey, "$token:$option")
                .putLong(seedKey, seed)
                .commit()
        ) return true

        // commit() updates the in-process preferences even when the disk write fails.
        // Restore the previous values before any screen can read the failed answer.
        prefs.edit()
            .putString(progressKey, before[progressKey] as? String)
            .putString(answerKey, before[answerKey] as? String)
            .apply {
                val previous = before[seedKey] as? Long
                if (previous == null) remove(seedKey) else putLong(seedKey, previous)
            }.commit()
        return false
    }

    fun clear() = prefs.edit().clear().commit()

    private fun readAnswer(value: Any?, token: String): Int? {
        val encoded = value as? String ?: return null
        if (encoded.substringBeforeLast(':') != token) return null
        return encoded.substringAfterLast(':').toIntOrNull()?.takeIf { it in 0..4 }
    }
}
