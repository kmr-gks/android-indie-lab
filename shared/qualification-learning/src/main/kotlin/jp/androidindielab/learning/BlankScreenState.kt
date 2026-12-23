package jp.androidindielab.learning

import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import org.json.JSONTokener

internal fun BlankQuestion.displayPrompt(selections: Map<Long, String> = emptyMap()): String {
    val labels = blanks.associate { blank ->
        val option = selections[blank.number]?.let { id -> groupFor(blank).options.firstOrNull { it.id == id } }
        blank.number to if (option == null) "【設問${blank.number}】" else "【設問${blank.number}：${option.text}】"
    }
    return blankMarker.replace(prompt) { labels.getValue(it.groupValues[1].toLong()) }
}

internal fun QuestionStudy.Blanks.saveState(): String {
    val entries = JSONArray()
    val result = session.result
    if (result == null) {
        val selections = session.selections
        for (blank in question.blanks) {
            val selected = selections[blank.number] ?: continue
            entries.put(JSONObject().put("number", blank.number).put("group", blank.groupId).put("selected", selected))
        }
    } else {
        for (answer in result.answers) {
            entries.put(JSONObject().put("number", answer.number)
                .put("selected", answer.selectedOptionId ?: JSONObject.NULL)
                .put("correct", answer.correctOptionId))
        }
    }
    return JSONObject().put("submitted", result != null).put("answers", entries).toString()
}

/** A malformed submitted state cannot safely reopen an already answered question for editing. */
internal fun QuestionStudy.Blanks.restoreState(saved: String): Boolean {
    val state = try {
        val reader = JSONTokener(saved)
        (reader.nextValue() as? JSONObject)?.takeIf { reader.nextClean() == '\u0000' }
    } catch (_: JSONException) {
        null
    } ?: return false
    val entries = state.optJSONArray("answers") ?: return false
    when (state.opt("submitted")) {
        true -> {
            val answers = (0 until entries.length()).map { index ->
                val entry = entries.optJSONObject(index) ?: return false
                val number = entry.blankNumber() ?: return false
                val correct = (entry.opt("correct") as? String)?.takeIf { it.isNotBlank() } ?: return false
                val selected = when (val value = entry.opt("selected")) {
                    JSONObject.NULL -> null
                    is String -> value.takeIf { it.isNotBlank() } ?: return false
                    else -> return false
                }
                BlankAnswer(number, selected, correct)
            }
            if (answers.none { it.selectedOptionId != null } || answers.distinctBy { it.number }.size != answers.size) {
                return false
            }
            session.restoreSubmitted(BlankResult.Scored(answers))
        }
        false -> restoreSelections(entries)
        else -> return false
    }
    return true
}

private fun QuestionStudy.Blanks.restoreSelections(entries: JSONArray) {
    val saved = (0 until entries.length()).mapNotNull { entries.optJSONObject(it) }
        .groupBy { it.blankNumber() }
    for (blank in question.blanks.sortedBy { it.number }) {
        val entry = saved[blank.number]?.singleOrNull() ?: continue
        if (entry.opt("group") != blank.groupId) continue
        val selected = entry.opt("selected") as? String ?: continue
        try {
            session.select(blank.number, selected)
        } catch (_: IllegalArgumentException) {
            // An option can disappear, or a group can stop allowing reuse.
        }
    }
}

private fun JSONObject.blankNumber(): Long? = when (val value = opt("number")) {
    is Int -> value.toLong()
    is Long -> value
    else -> null
}?.takeIf { it > 0 }
