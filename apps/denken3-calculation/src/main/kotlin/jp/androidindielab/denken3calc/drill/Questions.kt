package jp.androidindielab.denken3calc.drill

import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode
import kotlin.math.PI
import kotlin.math.abs

internal enum class Subject(val label: String) {
    THEORY("理論"), POWER("電力"), MACHINES("機械"), LAW("法規")
}

internal enum class ReviewStatus { draft, verified }

internal data class Given(val symbol: String, val name: String, val unit: String, val value: Double, val label: String? = null) {
    fun display() = label ?: (number(value, 12, groupLarge = false) + if (unit.isEmpty()) "" else " $unit")
}

internal data class InputRule(val symbol: String, val name: String, val unit: String, val values: List<Double>, val labels: List<String> = emptyList(), val linked: Boolean = false)
internal data class WrongRule(val expression: Expression, val explanation: String)
internal data class Step(val symbol: String, val unit: String, val expression: Expression)
internal data class Choice(val value: Double, val display: String, val explanation: String? = null)
internal data class QuestionKey(val templateId: String, val seed: Long)

internal data class Question(
    val key: QuestionKey,
    val inputs: List<Given>,
    val prompt: String,
    val answer: Double,
    val choices: List<Choice>,
    val correctIndex: Int,
    val solution: List<String>,
)

internal class Template(
    val id: String,
    val subject: Subject,
    val field: String,
    val title: String,
    private val scenario: String,
    val inputs: List<InputRule>,
    val answerName: String,
    val terms: List<Step>,
    val wrongRules: List<WrongRule>,
    val conversion: String,
    val note: String,
    val formula: String,
    substitution: String,
    val reviewStatus: ReviewStatus = ReviewStatus.draft,
    val gap: Double = 0.05,
    val range: ClosedFloatingPointRange<Double> = 0.0..Double.MAX_VALUE,
    private val integer: Boolean = false,
) {
    private val result = terms.last()
    val unit = result.unit
    private val variant = inputs.indexOfFirst { it.labels.isNotEmpty() }
    private val substitutions = substitution.split('|').map { line ->
        val parts = substitutionPattern.findAll(line).map { it.value }.toList()
        parts.map { part -> part to part.takeIf { it.startsWith('{') }?.let { Expression(it.drop(1).dropLast(1)) } }
    }
    val symbols = inputs.filter { it.labels.isEmpty() }.joinToString("\n") {
        "${symbolText(it.symbol, id)}　${it.name}${if (it.unit.isEmpty()) "" else " [${it.unit}]"}"
    } + "\n${symbolText(result.symbol, id)}　$answerName [$unit]"

    fun allows(value: Double) = value.isFinite() && value > 0.0 && value in range
    fun display(value: Double) = "${number(value, integer = integer)} $unit"

    fun evaluate(input: List<Double>, pi: Double = PI, precision: Int? = null): Map<String, Double> {
        val values = inputs.map { it.symbol }.zip(input).toMap().toMutableMap()
        values["pi"] = pi
        for (step in terms) {
            val value = step.expression(values)
            values[step.symbol] = if (precision == null) value
                else BigDecimal.valueOf(value).round(MathContext(precision, RoundingMode.HALF_UP)).toDouble()
        }
        return values
    }

    fun generate(seed: Long): Question {
        val random = FixedRandom(seed)
        val target = random.index(5)
        var closest = candidate(seed, random, target)
        repeat(7) {
            if (closest.correctIndex == target) return closest
            val next = candidate(seed, random, target)
            if (abs(next.correctIndex - target) < abs(closest.correctIndex - target)) closest = next
        }
        return closest
    }

    private fun candidate(seed: Long, random: FixedRandom, target: Int): Question {
        var selection = 0
        val numbers = inputs.map {
            if (!it.linked) selection = random.index(it.values.size)
            it.values[selection]
        }
        val givens = inputs.zip(numbers).map { (rule, value) -> Given(symbolText(rule.symbol, id), rule.name, rule.unit, value, rule.labels.getOrNull(value.toInt() - 1)) }
        val values = evaluate(numbers)
        val exact = values.getValue(result.symbol)
        require(allows(exact)) { "$id: $exact" }
        val minGap = exact * gap
        val correct = Choice(exact, display(exact))
        val choices = mutableListOf(correct)
        fun add(value: Double, reason: String? = null) {
            if (!allows(value)) return
            val shown = display(value)
            val rounded = shown.substringBefore(' ').replace(",", "").toDouble()
            if (choices.any {
                val other = it.display.substringBefore(' ').replace(",", "").toDouble()
                shown == it.display || abs(it.value - value) < minGap || abs(rounded - other) < minGap
            }) return
            choices.add(Choice(value, shown, reason))
        }
        val errors = random.shuffled(wrongRules).map { it.expression(values) to it.explanation }
            .filter { (value, _) -> value in exact * 0.49..exact * 2.05 || id == "D3-T01" || id == "D3-T02" }
        for ((value, explanation) in errors) {
            val below = value < exact
            val quota = if (below) target else 4 - target
            if (choices.count { it.value != exact && (it.value < exact) == below } < quota)
                add(value, explanation)
        }
        for ((value, explanation) in errors) {
            if (choices.size == 5) break
            add(value, explanation)
        }
        // Fill gaps only when the typical errors cannot supply all four distractors.
        val increment = exact * maxOf(0.075, gap * 1.5)
        for (preferTarget in listOf(true, false)) {
            for (step in 1..16) {
                if (choices.size == 5) break
                val below = choices.count { it.value < exact }
                val above = choices.size - below - 1
                if (!preferTarget || below < target) add(exact - increment * step)
                if (choices.size < 5 && (!preferTarget || above < 4 - target)) add(exact + increment * step)
            }
        }
        check(choices.size == 5) { "選択肢を作れません: $id" }
        val sorted = choices.sortedBy(Choice::value)
        val inputText = givens.joinToString("\n") {
            if (it.label != null) "${it.name}　${it.label}" else "${it.name} ${it.symbol} = ${it.display()}"
        }
        val variantIndex = if (variant == -1 || substitutions.size == 1) 0 else numbers[variant].toInt() - 1
        val applied = substitutions[variantIndex].joinToString("") { (part, expression) ->
            if (expression == null) part else scientific(expression(values))
        }
        val intermediate = terms.joinToString("\n") { step ->
            "${symbolText(step.symbol, id)} ≈ ${scientific(values.getValue(step.symbol), 4)}${if (step.unit.isBlank()) "" else " ${step.unit}"}"
        }
        return Question(
            QuestionKey(id, seed), givens,
            "$scenario\n\n$inputText\n\n$answerName [$unit] に最も近いものを選べ。",
            exact, sorted, sorted.indexOf(correct),
            listOf(
                "公式\n$formula",
                "代入\n単位換算　$conversion\n" + applied,
                "途中の値\n$intermediate",
                "答え\n${correct.display}",
            ),
        )
    }

    fun computedAnswer(values: List<Double>, pi: Double = PI, precision: Int? = null) =
        evaluate(values, pi, precision).getValue(result.symbol)
}

// SplitMix64 with unsigned shifts and defined two's-complement overflow.
// Never replace its sequence for an existing catalog ID.
internal class FixedRandom(private var state: Long) {
    private fun next(): Long {
        state -= 7046029254386353131L
        var value = state
        value = (value xor (value ushr 30)) * -4658895280553007687L
        value = (value xor (value ushr 27)) * -7723592293110705685L
        return value xor (value ushr 31)
    }

    fun index(bound: Int) = ((next() ushr 1) % bound).toInt()

    fun <T> shuffled(source: List<T>) = source.toMutableList().apply {
        for (last in lastIndex downTo 1) {
            val index = index(last + 1)
            val previous = this[index]
            this[index] = this[last]
            this[last] = previous
        }
    }
}

internal fun number(value: Double, digits: Int = 3, integer: Boolean = false, groupLarge: Boolean = true): String {
    val raw = BigDecimal.valueOf(value)
    val rounded = if (integer || (groupLarge && abs(value) >= 1000)) raw.setScale(0, RoundingMode.HALF_UP)
        else raw.round(MathContext(digits, RoundingMode.HALF_UP))
    val plain = rounded.stripTrailingZeros().toPlainString()
    return if (groupLarge && rounded.abs() >= BigDecimal("1000"))
        plain.reversed().chunked(3).joinToString(",").reversed() else plain
}

private val substitutionPattern = Regex("\\{[^}]+\\}|[^{}]+")
private val superscript = "⁰¹²³⁴⁵⁶⁷⁸⁹"
private fun scientific(value: Double, digits: Int = 10): String {
    val decimal = BigDecimal.valueOf(value).round(MathContext(digits, RoundingMode.HALF_UP)).stripTrailingZeros()
    val exponent = decimal.precision() - decimal.scale() - 1
    if (value == 0.0 || exponent in -3..5) return decimal.toPlainString()
    val power = exponent.toString().map { if (it == '-') '⁻' else superscript[it.digitToInt()] }.joinToString("")
    return "${decimal.scaleByPowerOfTen(-exponent).toPlainString()}×10$power"
}

private fun symbolText(symbol: String, template: String) = when {
    symbol == "c" && template == "D3-M41" -> "cos α"
    symbol == "c" && template in setOf("D3-P24", "D3-P25", "D3-M34", "D3-M36") -> "cos θ"
    symbol == "s" && template == "D3-P23" -> "sin δ"
    symbol == "s" && template in setOf("D3-P24", "D3-M36") -> "sin θ"
    symbol == "a" && template in setOf("D3-M34", "D3-M35") -> "α"
    symbol == "e" && template == "D3-M36" -> "ε"
    symbol == "t_1" && template == "D3-L51" -> "tan θ_1"
    symbol == "t_2" && template == "D3-L51" -> "tan θ_2"
    else -> when (symbol) {
        "eta" -> "η"
        "eta_p" -> "η_p"
        "eta_m" -> "η_m"
        "Phi" -> "Φ"
        "e_r" -> "ε_r"
        "w" -> "ω"
        else -> symbol
    }
}
