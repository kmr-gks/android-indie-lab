package jp.androidindielab.learning

import android.content.res.AssetManager
import java.io.InputStream
import java.net.URI
import java.net.URISyntaxException
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

internal data class StudyApp(
    val qualifications: List<Qualification>,
    val privacyPolicyUrl: String?,
)

internal fun loadStudyApp(assets: AssetManager): StudyApp =
    loadStudyApp { path -> assets.open(path) }

internal fun loadStudyApp(openAsset: (String) -> InputStream): StudyApp {
    fun readJson(path: String): JSONObject =
        openAsset(path).bufferedReader().use {
            try {
                JSONObject(it.readText())
            } catch (exception: JSONException) {
                throw IllegalArgumentException("$path: invalid JSON", exception)
            }
        }

    val config = readJson("study_app.json")
    val ids = config.items("qualificationIds") { requiredText(opt(it), "qualificationIds[$it]") }
    require(ids.isNotEmpty()) { "qualificationIds must contain at least one entry" }
    val seenIds = mutableSetOf<String>()
    val qualificationIdPattern = Regex("[a-z0-9_]+")
    val qualifications = ids.map { id ->
        withContentContext("qualification '$id'") {
            require(seenIds.add(id)) { "duplicate qualificationIds entry" }
            require(id.matches(qualificationIdPattern)) { "invalid qualificationIds entry" }
            val data = readJson("$id.json")
            require(data.text("id") == id) { "id does not match the file name" }
            Qualification(
                id = id,
                name = data.text("name"),
                examCategory = data.text("examCategory"),
                subjects = data.items("subjects") { index ->
                    withContentContext("subjects[$index]") {
                        val subject = objectAt(index)
                        Subject(subject.text("id"), subject.text("name"))
                    }
                },
                questions = data.items("questions") { index ->
                    val questionId = (opt(index) as? JSONObject)?.opt("id") as? String
                    val label = if (questionId.isNullOrBlank()) "questions[$index]" else "question '$questionId'"
                    withContentContext(label) {
                        objectAt(index).readQuestion()
                    }
                },
            )
        }
    }
    return StudyApp(qualifications, config.readPrivacyPolicyUrl())
}

private fun JSONObject.readPrivacyPolicyUrl(): String? {
    val url = opt("privacyPolicyUrl") as? String ?: return null
    val uri = try {
        URI(url)
    } catch (_: URISyntaxException) {
        return null
    }
    return url.takeIf { uri.scheme.equals("https", ignoreCase = true) && uri.host != null }
}

private fun JSONObject.readQuestion(): StudyQuestion {
    val id = text("id")
    val subjectId = text("subjectId")
    val prompt = text("prompt")
    val explanation = text("explanation")
    val status = text("reviewStatus")
    require(status == "draft" || status == "verified") { "reviewStatus must be draft or verified" }

    return when {
        !has("type") -> Question(
            id = id,
            subjectId = subjectId,
            prompt = prompt,
            choices = items("choices") { requiredText(opt(it), "choices[$it]") },
            correctAnswer = requireNotNull(opt("correctAnswer") as? Int) { "correctAnswer must be an integer" },
            explanation = explanation,
            isReviewed = status == "verified",
        )
        opt("type") == "blank" -> BlankQuestion(
            id = id,
            subjectId = subjectId,
            prompt = prompt,
            blanks = items("blanks") { index ->
                withContentContext("blanks[$index]") {
                    val blank = objectAt(index)
                    val number = when (val value = blank.opt("number")) {
                        is Int -> value.toLong()
                        is Long -> value
                        else -> throw IllegalArgumentException("number must be a positive integer")
                    }
                    require(number > 0) { "number must be a positive integer" }
                    Blank(number, blank.text("groupId"), blank.text("correctOptionId"))
                }
            },
            answerGroups = items("answerGroups") { index ->
                withContentContext("answerGroups[$index]") { objectAt(index).readAnswerGroup() }
            },
            explanation = explanation,
            isReviewed = status == "verified",
        )
        else -> throw IllegalArgumentException("type must be omitted or set to blank")
    }
}

private fun JSONObject.readAnswerGroup(): AnswerGroup = AnswerGroup(
    id = text("id"),
    options = items("options") { index ->
        withContentContext("options[$index]") {
            val option = objectAt(index)
            AnswerOption(option.text("id"), option.text("text"))
        }
    },
    allowReuse = if (has("allowReuse")) {
        requireNotNull(opt("allowReuse") as? Boolean) { "allowReuse must be a boolean" }
    } else {
        false
    },
)

private inline fun <T> withContentContext(context: String, read: () -> T): T =
    try {
        read()
    } catch (exception: IllegalArgumentException) {
        throw IllegalArgumentException("$context: ${exception.message}", exception)
    }

private fun JSONObject.text(key: String): String = requiredText(opt(key), key)

private fun requiredText(value: Any?, label: String): String {
    require(value is String && value.isNotBlank()) { "$label must be non-empty text" }
    return value
}

private fun JSONArray.objectAt(index: Int): JSONObject =
    requireNotNull(opt(index) as? JSONObject) { "expected an object" }

private inline fun <T> JSONObject.items(
    key: String,
    item: JSONArray.(Int) -> T,
): List<T> {
    val values = requireNotNull(opt(key) as? JSONArray) { "$key must be an array" }
    return List(values.length()) { values.item(it) }
}
