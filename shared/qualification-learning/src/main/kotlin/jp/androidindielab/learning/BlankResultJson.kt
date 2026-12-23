package jp.androidindielab.learning

import android.util.JsonReader
import android.util.JsonToken
import java.io.IOException
import org.json.JSONArray
import org.json.JSONObject

internal fun BlankResult.Scored.toJson(): String {
    val entries = JSONArray()
    for (answer in answers) {
        entries.put(JSONObject()
            .put("number", answer.number)
            .put("selectedOptionId", answer.selectedOptionId ?: JSONObject.NULL)
            .put("correctOptionId", answer.correctOptionId)
            .put("isCorrect", answer.isCorrect))
    }
    return JSONObject()
        .put("answers", entries)
        .put("correctCount", correctCount)
        .put("totalCount", totalCount)
        .toString()
}

internal fun parseBlankResult(json: String, isFullyCorrect: Boolean): BlankResult = try {
    JsonReader(json.reader()).use { reader ->
        reader.readScore(isFullyCorrect)
    }
} catch (_: IOException) {
    BlankResult.Unreadable
} catch (_: IllegalArgumentException) {
    BlankResult.Unreadable
} catch (_: IllegalStateException) {
    BlankResult.Unreadable
}

private fun JsonReader.readScore(isFullyCorrect: Boolean): BlankResult.Scored {
    var answers = emptyList<BlankAnswer>()
    var correctCount: Long? = null
    var totalCount: Long? = null
    readObject { field ->
        when (field) {
            "answers" -> {
                beginArray()
                answers = buildList {
                    while (hasNext()) add(readAnswer())
                }
                endArray()
            }
            "correctCount" -> correctCount = readInteger()
            "totalCount" -> totalCount = readInteger()
            else -> throw IllegalArgumentException("Unknown result field '$field'")
        }
    }
    require(peek() == JsonToken.END_DOCUMENT)
    require(answers.any { it.selectedOptionId != null })
    require(answers.distinctBy { it.number }.size == answers.size)
    val score = BlankResult.Scored(answers)
    require(correctCount == score.correctCount.toLong() && totalCount == score.totalCount.toLong())
    require(score.isFullyCorrect == isFullyCorrect)
    return score
}

private fun JsonReader.readAnswer(): BlankAnswer {
    var number = 0L
    var selected: String? = null
    var correct: String? = null
    var isCorrect: Boolean? = null
    val fields = readObject { field ->
        when (field) {
            "number" -> number = readInteger()
            "selectedOptionId" -> if (peek() == JsonToken.NULL) nextNull() else selected = readOptionId()
            "correctOptionId" -> correct = readOptionId()
            "isCorrect" -> isCorrect = nextBoolean()
            else -> throw IllegalArgumentException("Unknown blank answer field '$field'")
        }
    }
    require(number > 0 && "selectedOptionId" in fields)
    val answer = BlankAnswer(number, selected, requireNotNull(correct))
    require(isCorrect == answer.isCorrect)
    return answer
}

private inline fun JsonReader.readObject(readField: (String) -> Unit): Set<String> {
    val fields = mutableSetOf<String>()
    beginObject()
    while (hasNext()) {
        val field = nextName()
        require(fields.add(field))
        readField(field)
    }
    endObject()
    return fields
}

private fun JsonReader.readInteger(): Long {
    require(peek() == JsonToken.NUMBER)
    return nextString().toLong()
}

private fun JsonReader.readOptionId(): String {
    require(peek() == JsonToken.STRING)
    return nextString().also { require(it.isNotBlank()) }
}
