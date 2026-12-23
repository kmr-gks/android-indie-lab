package jp.androidindielab.learning

import android.content.res.AssetManager
import java.io.InputStream
import org.json.JSONArray
import org.json.JSONObject

internal fun loadQualifications(assets: AssetManager): List<Qualification> =
    loadQualifications { path -> assets.open(path) }

internal fun loadQualifications(openAsset: (String) -> InputStream): List<Qualification> {
    fun readJson(path: String): JSONObject =
        openAsset(path).bufferedReader().use { JSONObject(it.readText()) }

    val config = readJson("study_app.json")
    val ids = config.items("qualificationIds") { text(it) }
    require(ids.isNotEmpty() && ids.distinct().size == ids.size)
    return ids.map { id ->
        require(id.matches(Regex("[a-z0-9_]+"))) { "Invalid qualification ID" }
        val data = readJson("$id.json")
        require(data.text("id") == id) { "Qualification ID does not match the file name" }
        Qualification(
            id = id,
            name = data.text("name"),
            examCategory = data.text("examCategory"),
            subjects = data.items("subjects") {
                val subject = getJSONObject(it)
                Subject(subject.text("id"), subject.text("name"))
            },
            questions = data.items("questions") {
                val question = getJSONObject(it)
                val status = question.text("reviewStatus")
                require(status in setOf("draft", "verified"))
                Question(
                    id = question.text("id"),
                    subjectId = question.text("subjectId"),
                    prompt = question.text("prompt"),
                    choices = question.items("choices") { text(it) },
                    correctAnswer = question.get("correctAnswer") as? Int
                        ?: error("correctAnswer must be an integer"),
                    explanation = question.text("explanation"),
                    isReviewed = status == "verified",
                )
            },
        )
    }
}

private fun JSONObject.text(key: String): String =
    requiredText(get(key), key)

private fun JSONArray.text(index: Int): String = requiredText(get(index), index.toString())

private fun requiredText(value: Any, label: String): String {
    require(value is String && value.isNotBlank()) { "Expected non-empty text: $label" }
    return value
}

private inline fun <T> JSONObject.items(
    key: String,
    item: JSONArray.(Int) -> T,
): List<T> {
    val values = getJSONArray(key)
    return List(values.length()) { values.item(it) }
}
