package jp.androidindielab.denken3calc.drill

import java.io.File
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.abs

class QuestionsTest {
    private val scientificPower = Regex("×10([⁰¹²³⁴⁵⁶⁷⁸⁹⁻⁺]+)")
    // Prefixes and constants used by the catalog. Appending a power such as ² changes the exponent token.
    private val singleExponents = setOf(
        "⁻¹²", "⁻⁹", "⁻⁸", "⁻⁷", "⁻⁶", "⁻⁵", "⁻⁴", "⁻³", "⁻²", "⁶", "⁷", "⁸", "⁹",
    )
    private val ungroupedDivisor = Regex("÷\\s*\\d+(?:[.,]\\d+)*\\s*×\\s*10[⁻⁺]?[⁰¹²³⁴⁵⁶⁷⁸⁹]+")

    @Test fun releaseIncludesAll52ApprovedTemplates() {
        assertEquals(52, Catalog.available(includeDrafts = false).size)
        assertEquals(Catalog.all, Catalog.available(includeDrafts = false))
        assertEquals(Catalog.all, Catalog.available(includeDrafts = true))
    }

    @Test fun newTemplateDefaultsToDraftAndIsExcludedFromRelease() {
        val draft = template(
            id = "test-draft", subject = Subject.THEORY, field = "直流回路",
            title = "テスト用", scenario = "電流と抵抗を使う。",
            given = "I|電流|A|1 2\nR|抵抗|Ω|2", answer = "電圧",
            steps = "V|V|I*R", errors = "I/R|抵抗の掛け算を割り算にした。",
            note = "", formula = "V = I × R", substitution = "V = {I} × {R}",
        )
        val approved = Catalog.all.first()
        val mixed = listOf(draft, approved)

        assertEquals(ReviewStatus.draft, draft.reviewStatus)
        assertEquals(listOf(approved), mixed.availableForBuild(includeDrafts = false))
        assertEquals(mixed, mixed.availableForBuild(includeDrafts = true))
        assertTrue(listOf(draft).availableForBuild(includeDrafts = false).isEmpty())
    }

    @Test fun catalogInvariants() {
        assertEquals(listOf(16, 12, 14, 10), Subject.entries.map { s -> Catalog.all.count { it.subject == s } })
        assertEquals(52, Catalog.byId.size)
        val positions = IntArray(5)
        val means = sortedMapOf<String, Double>()
        var closestPair = 0
        val coverage = mutableMapOf<String, Int>()
        for (template in Catalog.all) {
            assertTrue(template.id, template.wrongRules.size >= if (template.id == "D3-T04") 2 else 3)
            val unique = mutableSetOf<List<Given>>()
            var explained = 0
            for (seed in 0L until 1000L) {
                val question = template.generate(seed)
                val case = "${template.id} seed $seed"
                assertEquals(case, question, template.generate(seed))
                unique += question.inputs
                positions[question.correctIndex]++
                assertTrue(case, template.allows(question.answer))
                assertEquals(case, 5, question.choices.size)
                assertEquals(case, 5, question.choices.map(Choice::display).distinct().size)
                assertEquals(case, 1, question.choices.count { it.value == question.answer })
                assertEquals(case, question.answer, question.choices[question.correctIndex].value, 0.0)
                val shown = question.choices.map { it.display.substringBefore(' ').replace(",", "").toDouble() }
                assertTrue(case, question.choices.all { template.allows(it.value) })
                assertTrue(case, question.choices.zipWithNext().all { (a,b) -> b.value - a.value >= template.gap * question.answer })
                assertTrue(case, shown.zipWithNext().all { (a,b) -> b - a >= template.gap * question.answer })
                assertEquals(case, "答え\n${question.choices[question.correctIndex].display}", question.solution.last())
                assertEquals(case, template.conversion.isNotEmpty(), question.solution[1].contains("単位換算"))
                val substitution = question.solution[1].lineSequence()
                    .filterNot { it.startsWith("単位換算") }.joinToString("\n")
                assertTrue("$case: $substitution", scientificPower.findAll(substitution).all {
                    it.groupValues[1] in singleExponents
                })
                assertFalse("$case: $substitution", ungroupedDivisor.containsMatchIn(substitution))
                val labels = (template.formula + "\n" + question.solution[1]).split('\n', '、')
                    .map { it.substringBefore('=').substringBefore('≈').trim() }.toSet()
                val work = question.solution.firstOrNull { it.startsWith("途中の値") }
                work?.lineSequence()?.drop(1)?.forEach {
                    assertTrue("$case: $it", it.substringBefore('=').substringBefore('≈').trim() in labels)
                }
                explained += question.choices.count { it.explanation != null }
                val gaps = shown.zipWithNext { a, b -> b - a }
                val closest = gaps.min()
                if (gaps.indices.any { (it == question.correctIndex || it + 1 == question.correctIndex) &&
                        gaps[it] <= closest + Math.ulp(shown.last()) * 4 }) closestPair++
                val numbers = question.inputs.map(Given::value)
                val approximated = template.computedAnswer(numbers, pi = 3.14, precision = 3)
                assertEquals(case, question.correctIndex, shown.indices.minBy { abs(shown[it] - approximated) })
                val values = template.evaluate(numbers)
                when (template.id) {
                    "D3-P24" -> assertTrue(case, question.answer <= values.getValue("V") / 10)
                    "D3-P25" -> assertTrue(case, question.answer <= values.getValue("P") * 100)
                    "D3-M29" -> assertTrue(case, values.getValue("V") - values.getValue("E") >= values.getValue("V") * 0.05)
                    "D3-M34" -> assertTrue(case, question.answer < 100)
                }
            }
            means[template.id] = explained / 1000.0
            val limited = template.id in setOf("D3-L43", "D3-L44", "D3-L49")
            if (unique.size < if (limited) 4 else 30) coverage[template.id] = unique.size
        }
        val count = positions.sum()
        val report = "positions=${positions.contentToString()}, closestPair=$closestPair/$count, means=$means, coverage=$coverage"
        println(report)
        assertTrue(report, positions.all { it in count / 10..count * 3 / 10 })
        assertTrue(report, closestPair <= count * 45 / 100)
        assertTrue(report, means.all { (id, mean) -> mean >= if (id == "D3-T04") 1 else 2 })
        assertTrue(report, coverage.isEmpty())
    }

    @Test fun substitutionsRetainTheGivenUnitPrefix() {
        val template = Catalog.byId.getValue("D3-T01")
        val sample = (0L..100L).map(template::generate).first { it.inputs[1].value == 10.0 }
        assertTrue(sample.solution[1], "10×10⁻⁶" in sample.solution[1])
        assertTrue(sample.solution[1], "÷ (${sample.inputs[2].value.toInt()}×10⁻²)²" in sample.solution[1])
        for (id in listOf("D3-T02", "D3-T05")) {
            val applied = Catalog.byId.getValue(id).generate(25).solution[1]
            assertTrue(applied, Regex("÷ \\(\\d+(?:\\.\\d+)?×10⁻[²³]\\)").containsMatchIn(applied))
        }
        assertEquals(listOf("公式", "代入", "答え"), sample.solution.map { it.substringBefore('\n') })
    }

    @Test fun independentlyCalculatedFixtures() {
        val lines = checkNotNull(javaClass.getResource("/hand-calculated.tsv")).readText().lineSequence()
            .filter { it.isNotBlank() && !it.startsWith('#') }.toList()
        assertEquals(Catalog.byId.keys, lines.map { it.substringBefore('\t') }.toSet())
        val failures = mutableListOf<String>()
        for (line in lines) {
            val (id, numbers, expected) = line.split('\t')
            val template = Catalog.byId.getValue(id)
            val values = numbers.split(' ').map(String::toDouble)
            val target = expected.toDouble()
            val actual = template.computedAnswer(values)
            if (abs(target - actual) > abs(target) * 1e-9) failures += "$id expected $target, got $actual"
        }
        assertTrue(failures.joinToString("\n"), failures.isEmpty())
    }

    @Test fun writeSamplesAndCheckReviewDocument() {
        val root = generateSequence(File(checkNotNull(System.getProperty("user.dir")))) { it.parentFile }
            .first { File(it, "settings.gradle").isFile }
        val review = File(root, "docs/denken3-calculation/question-review.md")
        val markdown = buildString {
            appendLine("# 電験三種 計算ドリルの確認用例題")
            appendLine()
            appendLine("各ひな型から1問を掲載しています。再生成は `./gradlew :denken3-calculation:testDebugUnitTest -PupdateQuestionReview=true` で行います。")
            for (template in Catalog.all) {
                val question = (25L..44L).map(template::generate)
                    .maxBy { q -> q.choices.count { it.explanation != null } }
                appendLine()
                appendLine("## ${template.id} ${template.title}（${template.subject.label}・${template.reviewStatus}）")
                appendLine()
                appendLine(question.prompt.replace("\n", "<br>\n"))
                appendLine()
                question.choices.forEachIndexed { index, choice -> appendLine("${index + 1}. ${choice.display}") }
                appendLine()
                appendLine("正答 **${question.correctIndex + 1}. ${question.choices[question.correctIndex].display}**")
                for (section in question.solution) {
                    appendLine()
                    appendLine(section.replace("\n", "<br>\n"))
                }
                question.choices.forEachIndexed { index, choice ->
                    choice.explanation?.let { appendLine("\n- ${index + 1}番　$it") }
                }
            }
        }
        val samples = File(root, "apps/denken3-calculation/build/reports/question-samples.json")
        checkNotNull(samples.parentFile).mkdirs()
        samples.writeText(Catalog.all.flatMap { template -> (0L until 20L).map(template::generate) }
            .joinToString(",\n", "[\n", "\n]\n", transform = ::jsonQuestion))
        if (System.getProperty("updateQuestionReview") == "true") review.writeText(markdown)
        assertTrue("確認用例題を再生成してください", review.isFile && review.readText() == markdown)
    }

    private fun jsonQuestion(q: Question): String {
        val inputs = q.inputs.joinToString(", ", "[", "]") {
            """{"symbol": ${json(it.symbol)}, "name": ${json(it.name)}, "value": ${it.label?.let(::json) ?: it.value}, "unit": ${json(it.unit)}}"""
        }
        val choices = q.choices.joinToString(", ", "[", "]") {
            """{"display": ${json(it.display)}, "explanation": ${it.explanation?.let(::json) ?: "null"}}"""
        }
        val solution = q.solution.joinToString(", ", "[", "]", transform = ::json)
        return """  {"templateId": ${json(q.key.templateId)}, "seed": ${q.key.seed}, "inputs": $inputs, "answer": ${q.answer}, "choices": $choices, "correctNumber": ${q.correctIndex + 1}, "prompt": ${json(q.prompt)}, "solution": $solution}"""
    }

    private fun json(value: String) = "\"" + value.replace("\\", "\\\\")
        .replace("\"", "\\\"").replace("\n", "\\n").replace("\r", "\\r").replace("\t", "\\t") + "\""
}
