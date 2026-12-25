package jp.androidindielab.denken3calc

import android.content.SharedPreferences
import jp.androidindielab.denken3calc.drill.Progress

internal class ProgressStore(private val prefs: SharedPreferences) {
    fun progress(id: String) = Progress.decode(prefs.all["progress.$id"] as? String)

    fun recentAnswer(token: String, id: String): Int? = readAnswer(prefs.all["last.$id"], token)

    fun previousSeed(id: String) = prefs.all["seed.$id"] as? Long

    fun record(token: String, id: String, seed: Long, option: Int, isCorrect: Boolean): Boolean {
        if (recentAnswer(token, id) != null) return true
        // The confirmation and all counters become visible together, even after recreation.
        return prefs.edit()
            .putString("progress.$id", progress(id).record(isCorrect).encode())
            .putString("last.$id", "$token:$option")
            .putLong("seed.$id", seed)
            .commit()
    }

    fun clear() = prefs.edit().clear().commit()

    private fun readAnswer(value: Any?, token: String): Int? {
        val encoded = value as? String ?: return null
        if (encoded.substringBeforeLast(':') != token) return null
        return encoded.substringAfterLast(':').toIntOrNull()?.takeIf { it in 0..4 }
    }
}
