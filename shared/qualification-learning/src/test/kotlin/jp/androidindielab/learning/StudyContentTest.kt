package jp.androidindielab.learning

import java.io.File
import java.io.InputStream
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class StudyContentTest {
    private val contentDir = File(checkNotNull(System.getProperty("qualificationContentDir")))

    @Test
    fun loadsEveryQualificationJsonFromRepository() {
        val files = contentDir.walkTopDown().filter { it.isFile && it.extension == "json" }.toList()
        assertTrue("No qualification JSON files found in $contentDir", files.isNotEmpty())

        for (file in files) {
            try {
                loadQualification(file.nameWithoutExtension, file::inputStream)
            } catch (exception: Exception) {
                throw AssertionError("Invalid qualification data in ${file.relativeTo(contentDir)}", exception)
            }
        }
    }

    @Test
    fun loadsPrivacyPolicyUrlFromAppConfig() {
        val url = "https://example.org/privacy"
        val app = loadAppConfig(url)
        assertEquals(url, app.privacyPolicyUrl)
        assertEquals("pollution_control", app.qualifications.single().id)
    }

    @Test
    fun allowsAppConfigWithoutPrivacyPolicyUrl() {
        assertNull(loadAppConfig().privacyPolicyUrl)
    }

    @Test
    fun ignoresInvalidPrivacyPolicyUrls() {
        val invalidValues = listOf(
            "http://example.org/privacy",
            "javascript:alert(1)",
            "//example.org/privacy",
            "https:/privacy",
            "https://",
            "https://example.org/privacy policy",
            "",
            123,
            JSONObject.NULL,
        )
        for (value in invalidValues) {
            val app = loadAppConfig(value)
            assertNull("Expected an invalid URL for $value", app.privacyPolicyUrl)
            assertEquals("pollution_control", app.qualifications.single().id)
        }
    }

    @Test
    fun rejectsOutOfRangeCorrectAnswer() = assertInvalidContent {
        getJSONArray("questions").getJSONObject(0).put("correctAnswer", 2)
    }

    @Test
    fun rejectsDuplicateQuestionIds() = assertInvalidContent {
        val questions = getJSONArray("questions")
        questions.put(questions.getJSONObject(0))
    }

    @Test
    fun rejectsDuplicateSubjectIds() = assertInvalidContent {
        val subjects = getJSONArray("subjects")
        subjects.put(subjects.getJSONObject(0))
    }

    @Test
    fun rejectsUnknownSubjectReference() = assertInvalidContent {
        getJSONArray("questions").getJSONObject(0).put("subjectId", "missing")
    }

    private fun assertInvalidContent(change: JSONObject.() -> Unit) {
        val data = JSONObject(
            """
            {
              "id": "example",
              "name": "Example qualification",
              "examCategory": "Example exam",
              "subjects": [{"id": "subject", "name": "Subject"}],
              "questions": [{
                "id": "question",
                "subjectId": "subject",
                "prompt": "Choose the correct answer",
                "choices": ["A", "B"],
                "correctAnswer": 0,
                "explanation": "A is correct",
                "reviewStatus": "draft"
              }]
            }
            """.trimIndent(),
        )
        loadQualification("example") { data.toString().byteInputStream() }
        data.change()

        assertThrows(IllegalArgumentException::class.java) {
            loadQualification("example") { data.toString().byteInputStream() }
        }
    }

    private fun loadAppConfig(privacyPolicyUrl: Any? = null): StudyApp =
        loadApp("pollution_control", privacyPolicyUrl) {
            contentDir.resolve("pollution-control/pollution_control.json").inputStream()
        }

    private fun loadQualification(id: String, openContent: () -> InputStream): Qualification =
        loadApp(id, openContent = openContent).qualifications.single()

    private fun loadApp(id: String, privacyPolicyUrl: Any? = null, openContent: () -> InputStream): StudyApp {
        val config = JSONObject().put("qualificationIds", JSONArray().put(id))
        if (privacyPolicyUrl != null) config.put("privacyPolicyUrl", privacyPolicyUrl)
        return loadStudyApp { path ->
            when (path) {
                "study_app.json" -> config.toString().byteInputStream()
                "$id.json" -> openContent()
                else -> error("Unexpected asset: $path")
            }
        }
    }
}
