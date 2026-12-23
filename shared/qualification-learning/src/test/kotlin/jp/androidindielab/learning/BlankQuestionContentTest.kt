package jp.androidindielab.learning

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class BlankQuestionContentTest {
    @Test
    fun loadsTheDesignExampleInOrderWithSingleChoiceQuestions() {
        val example = blankQuestion()
        val qualification = load(
            singleChoice("before"),
            example,
            singleChoice("after"),
        )

        assertEquals(listOf("before", "EM-BL-001", "after"), qualification.questions.map { it.id })
        assertEquals(qualification.questions, qualification.forSubject("energy_management"))
        assertEquals(listOf("before", "after"), qualification.questions.filterIsInstance<Question>().map { it.id })

        val blank = qualification.questions[1] as BlankQuestion
        assertEquals("energy_management", blank.subjectId)
        assertEquals(example.getString("prompt"), blank.prompt)
        assertEquals(example.getString("explanation"), blank.explanation)
        assertFalse(blank.isReviewed)
        assertEquals(
            listOf(1L, 2L, 1L, 2L, 3L),
            Regex("""\{\{([1-9][0-9]*)\}\}""").findAll(blank.prompt)
                .map { it.groupValues[1].toLong() }.toList(),
        )
        assertEquals(
            listOf(Blank(1, "energy", "mid"), Blank(2, "energy", "low"), Blank(3, "change", "halve")),
            blank.blanks,
        )
        assertEquals(listOf("energy", "change"), blank.answerGroups.map { it.id })
        assertEquals(listOf("low", "mid", "high"), blank.answerGroups[0].options.map { it.id })
        assertEquals(listOf("0.1 kWh", "0.2 kWh", "0.3 kWh"), blank.answerGroups[0].options.map { it.text })
        assertEquals(listOf("halve", "double"), blank.answerGroups[1].options.map { it.id })
        assertEquals(listOf(false, false), blank.answerGroups.map { it.allowReuse })
    }

    @Test
    fun allowsSharedCorrectOptionAcrossNumbersWithExplicitReuse() {
        val example = blankQuestion().put("reviewStatus", "verified")
        example.group().put("allowReuse", true)
        example.blank(1).put("correctOptionId", "mid")

        val blank = load(example).questions.single() as BlankQuestion
        assertTrue(blank.isReviewed)
        assertTrue(blank.answerGroups[0].allowReuse)
        assertEquals(listOf("mid", "mid"), blank.blanks.take(2).map { it.correctOptionId })
    }

    @Test
    fun rejectsSharedCorrectOptionAcrossNumbersWithExplicitOrDefaultNoReuse() {
        for (allowReuse in listOf(false, null)) {
            assertInvalid("blanks[1].correctOptionId repeats 'mid' in group 'energy' (allowReuse is false)") {
                if (allowReuse == null) group().remove("allowReuse") else group().put("allowReuse", allowReuse)
                blank(1).put("correctOptionId", "mid")
            }
        }
    }

    @Test
    fun allowsOptionIdsAndTextToRepeatInDifferentGroups() {
        val example = blankQuestion()
        example.group(1).getJSONArray("options").put(0, example.group().option())
        example.blank(2).put("correctOptionId", "low")

        val blank = load(example).questions.single() as BlankQuestion
        assertEquals(blank.answerGroups[0].options.first(), blank.answerGroups[1].options.first())
        assertEquals("low", blank.blanks[2].correctOptionId)
    }

    @Test
    fun rejectsDuplicateIdsAcrossQuestionFormats() {
        val exception = assertThrows(IllegalArgumentException::class.java) {
            load(singleChoice("EM-BL-001"), blankQuestion())
        }
        assertEquals("qualification 'example': question 'EM-BL-001': duplicate questions.id", exception.message)
    }

    @Test
    fun rejectsExplicitUnknownOrInvalidTypes() {
        for (type in listOf("multipleChoice", "Blank", "", 1, JSONObject.NULL)) {
            assertInvalid("type must be omitted or set to blank") { put("type", type) }
        }
    }

    @Test
    fun rejectsUnknownSubjectAndReviewStatus() {
        assertInvalid("subjectId references unknown subject 'unknown'") { put("subjectId", "unknown") }
        assertInvalid("reviewStatus must be draft or verified") { put("reviewStatus", "pending") }
    }

    @Test
    fun rejectsMissingEmptyOrMistypedCommonText() {
        for (field in listOf("subjectId", "prompt", "explanation", "reviewStatus")) {
            assertInvalid("$field must be non-empty text") { remove(field) }
            assertInvalid("$field must be non-empty text") { put(field, 1) }
            assertInvalid("$field must be non-empty text") { put(field, " ") }
        }
        for (id in listOf(JSONObject.NULL, 1, "")) {
            assertInvalid("id must be non-empty text", "questions[0]") { put("id", id) }
        }
        assertInvalid("id must be non-empty text", "questions[0]") { remove("id") }
    }

    @Test
    fun rejectsInvalidOrIncompletePromptMarkers() {
        val invalidMarkers = listOf(
            "{{0}}", "{{01}}", "{{-1}}", "{{+1}}", "{{1.0}}", "{{ 1 }}", "{{１}}", "{{x}}", "{{}}",
            "{{1}", "{{1", "{1}}", "{{{1}}", "{1}",
        )
        val offsets = invalidMarkers.associateWith { 0 } + mapOf("1}}" to 1, "{{1}}}" to 5)
        for ((marker, offset) in offsets) {
            assertInvalid("prompt has an invalid blank marker at offset $offset") {
                put("prompt", "$marker " + getString("prompt"))
            }
        }
    }

    @Test
    fun rejectsMismatchBetweenPromptAndDefinitions() {
        assertInvalid("blanks.number must match prompt markers (missing definitions: [4], unused definitions: [])") {
            put("prompt", getString("prompt") + " {{4}}")
        }
        assertInvalid("blanks.number must match prompt markers (missing definitions: [], unused definitions: [3])") {
            put("prompt", getString("prompt").replace("{{3}}", "短くする"))
        }
    }

    @Test
    fun rejectsDuplicateBlankDefinitions() {
        assertInvalid("blanks.number must be distinct") { getJSONArray("blanks").put(blank()) }
    }

    @Test
    fun rejectsMissingOrInvalidBlankNumbers() {
        assertInvalid("blanks[0]: number must be a positive integer") { blank().remove("number") }
        for (number in listOf(0, -1, 1.5, "1", JSONObject.NULL)) {
            assertInvalid("blanks[0]: number must be a positive integer") { blank().put("number", number) }
        }
    }

    @Test
    fun acceptsPositiveBlankNumbersBeyondIntRange() {
        val example = blankQuestion()
        example.put("prompt", example.getString("prompt").replace("{{3}}", "{{${Long.MAX_VALUE}}}"))
        example.blank(2).put("number", Long.MAX_VALUE)

        val blank = load(example).questions.single() as BlankQuestion
        assertEquals(Long.MAX_VALUE, blank.blanks[2].number)
    }

    @Test
    fun rejectsEmptyOrMistypedBlankAndGroupArrays() {
        for (field in listOf("blanks", "answerGroups")) {
            assertInvalid("$field must contain at least one entry") { put(field, JSONArray()) }
            assertInvalid("$field must be an array") { remove(field) }
            assertInvalid("$field must be an array") { put(field, JSONObject()) }
            assertInvalid("$field[0]: expected an object") { getJSONArray(field).put(0, "invalid") }
        }
    }

    @Test
    fun rejectsMissingEmptyOrMistypedAnswerFields() {
        val fields = listOf(
            Triple("blanks[0]", "groupId", { question: JSONObject -> question.blank() }),
            Triple("blanks[0]", "correctOptionId", { question: JSONObject -> question.blank() }),
            Triple("answerGroups[0]", "id", { question: JSONObject -> question.group() }),
            Triple("answerGroups[0]: options[0]", "id", { question: JSONObject -> question.group().option() }),
            Triple("answerGroups[0]: options[0]", "text", { question: JSONObject -> question.group().option() }),
        )
        for ((path, field, entry) in fields) {
            val reason = "$path: $field must be non-empty text"
            assertInvalid(reason) { entry(this).remove(field) }
            for (value in listOf(" ", true, JSONArray().put("mid"))) {
                assertInvalid(reason) { entry(this).put(field, value) }
            }
        }
    }

    @Test
    fun rejectsMissingInvalidOrInsufficientOptions() {
        assertInvalid("answerGroups[0]: options must be an array") { group().remove("options") }
        assertInvalid("answerGroups[0]: options must be an array") { group().put("options", "invalid") }
        assertInvalid("answerGroups[0]: options[0]: expected an object") {
            group().getJSONArray("options").put(0, false)
        }
        assertInvalid("answerGroups[0]: options must contain at least two entries") {
            group().put("options", JSONArray().put(group().option()))
        }
    }

    @Test
    fun rejectsDuplicateGroupIdsAndDuplicateOptionIdsOrTextWithinAGroup() {
        assertInvalid("answerGroups.id must be distinct") { group(1).put("id", "energy") }
        assertInvalid("answerGroups[0]: options.id must be distinct") { group().option(1).put("id", "low") }
        assertInvalid("answerGroups[0]: options.text must be distinct") {
            group().option(1).put("text", "0.1 kWh")
        }
    }

    @Test
    fun rejectsUnusedGroupsAndDanglingReferences() {
        assertInvalid("answerGroups contains unused groups: [unused]") {
            getJSONArray("answerGroups").put(JSONObject(group().toString()).put("id", "unused"))
        }
        assertInvalid("blanks[0].groupId references unknown group 'missing'") {
            blank().put("groupId", "missing")
        }
        assertInvalid("blanks[0].correctOptionId references unknown option 'halve' in group 'energy'") {
            blank().put("correctOptionId", "halve")
        }
    }

    @Test
    fun rejectsNonBooleanReuseSettings() {
        for (reuse in listOf("true", "false", 0, JSONObject.NULL)) {
            assertInvalid("answerGroups[0]: allowReuse must be a boolean") { group().put("allowReuse", reuse) }
        }
    }

    private fun assertInvalid(
        reason: String,
        question: String = "question 'EM-BL-001'",
        change: JSONObject.() -> Unit,
    ) {
        val data = blankQuestion().apply(change)
        val exception = assertThrows(IllegalArgumentException::class.java) { load(data) }
        assertEquals("qualification 'example': $question: $reason", exception.message)
    }

    private fun load(vararg questions: JSONObject): Qualification {
        val data = JSONObject()
            .put("id", "example")
            .put("name", "Example")
            .put("examCategory", "Example exam")
            .put("subjects", JSONArray().put(JSONObject().put("id", "energy_management").put("name", "Energy")))
            .put("questions", JSONArray(questions.toList()))
        val config = JSONObject().put("qualificationIds", JSONArray().put("example"))
        return loadStudyApp { path ->
            when (path) {
                "study_app.json" -> config.toString().byteInputStream()
                "example.json" -> data.toString().byteInputStream()
                else -> error("Unexpected asset: $path")
            }
        }.qualifications.single()
    }

    private fun JSONObject.blank(index: Int = 0) = getJSONArray("blanks").getJSONObject(index)
    private fun JSONObject.group(index: Int = 0) = getJSONArray("answerGroups").getJSONObject(index)
    private fun JSONObject.option(index: Int = 0) = getJSONArray("options").getJSONObject(index)

    private fun singleChoice(id: String): JSONObject = JSONObject()
        .put("id", id)
        .put("subjectId", "energy_management")
        .put("prompt", "Choose the correct answer")
        .put("choices", JSONArray(listOf("A", "B", "C", "D", "E")))
        .put("correctAnswer", 0)
        .put("explanation", "A is correct")
        .put("reviewStatus", "draft")

    private fun blankQuestion() = JSONObject(
        """
        {
          "id": "EM-BL-001",
          "subjectId": "energy_management",
          "type": "blank",
          "prompt": "苗の観察棚で、点灯中に一定で0.6 kWを消費する照明を使った。消灯中の消費電力はゼロとする。20分だけ点灯した日の電力量は {{1}}、10分だけ点灯した日の電力量は {{2}} である。同じ照明で1日の電力量を {{1}} から {{2}} に減らすには、点灯時間を {{3}}。",
          "blanks": [
            {"number": 1, "groupId": "energy", "correctOptionId": "mid"},
            {"number": 2, "groupId": "energy", "correctOptionId": "low"},
            {"number": 3, "groupId": "change", "correctOptionId": "halve"}
          ],
          "answerGroups": [
            {
              "id": "energy",
              "allowReuse": false,
              "options": [
                {"id": "low", "text": "0.1 kWh"},
                {"id": "mid", "text": "0.2 kWh"},
                {"id": "high", "text": "0.3 kWh"}
              ]
            },
            {
              "id": "change",
              "options": [
                {"id": "halve", "text": "半分にする"},
                {"id": "double", "text": "2倍にする"}
              ]
            }
          ],
          "explanation": "電力量は電力と点灯時間の積。20分は1/3時間なので0.2 kWh、10分は1/6時間なので0.1 kWh。点灯時間を半分にすると電力量も半分になる。",
          "sourceType": "original",
          "reviewStatus": "draft"
        }
        """.trimIndent(),
    )
}
