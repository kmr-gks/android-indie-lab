package jp.androidindielab.denken3calc.drill

import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.ln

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
internal data class Choice(val value: Double, val display: String, val explanation: String? = null) {
    val shownValue = display.substringBefore(' ').replace(",", "").toDouble()
}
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
    extraSymbols: String = "",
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
    } + "\n${symbolText(result.symbol, id)}　$answerName [$unit]" + if (extraSymbols.isEmpty()) "" else "\n$extraSymbols"

    fun allows(value: Double) = value.isFinite() && value > 0.0 && value in range
    fun display(value: Double) = "${number(value, integer = integer)} $unit"
    private fun selectionDisplay(value: Double) = "${number(value, integer = integer, normalize = false)} $unit"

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

    private val prioritizePosition = id in setOf("D3-P21-2", "D3-P23-2", "D3-M31-2", "D3-L49-2")
    private val avoidMisleadingChoices = id in setOf("D3-L52-2", "D3-M42-2", "D3-P21-2")

    private fun safeChoices(question: Question): Boolean {
        if (!avoidMisleadingChoices) return true
        val values = evaluate(question.inputs.map(Given::value))
        val correct = question.choices[question.correctIndex].shownValue
        return wrongRules.none { rule ->
            val wrong = rule.expression(values)
            question.choices.none { abs(it.shownValue - wrong) < abs(correct - wrong) }
        }
    }

    fun generate(seed: Long): Question {
        val random = FixedRandom(seed)
        // A slight preference for the outer slots compensates for valid errors on both sides.
        val target = when (random.index(100)) {
            in 0..20 -> 0
            in 21..41 -> 1
            in 42..57 -> 2
            in 58..78 -> 3
            else -> 4
        }
        val balanced = when (id) {
            "D3-M30-2" -> setOf("p", "k")
            "D3-L49-2" -> setOf("k")
            else -> emptySet()
        }
        // Keep these categories when comparing candidate questions for the same seed.
        val fixedInputs = inputs.filter { it.symbol in balanced }.associate {
            it.symbol to it.values[random.index(it.values.size)]
        }
        var best: Question? = null
        repeat(if (avoidMisleadingChoices) 64 else 8) {
            val next = candidate(seed, random, target, fixedInputs)
            if (safeChoices(next)) {
                if (best == null || next.rank(target) > checkNotNull(best).rank(target)) best = next
                val preferred = checkNotNull(best)
                if (preferred.correctIndex == target && preferred.explainedCount >= 3) return preferred
            }
            if (it >= 7 && best != null) return checkNotNull(best)
        }
        // Seed zero is covered by the catalog tests and provides a safe fallback.
        if (avoidMisleadingChoices && seed != 0L) return generate(0L).copy(key = QuestionKey(id, seed))
        error("誤りと正答を区別できる選択肢を作れません: $id / $seed")
    }

    private fun Question.rank(target: Int) =
        explainedCount * 3 - abs(correctIndex - target) * if (prioritizePosition) 12 else 4

    private val Question.explainedCount get() = choices.count { it.explanation != null }

    private fun candidate(seed: Long, random: FixedRandom, target: Int, fixedInputs: Map<String, Double>): Question {
        var selection = 0
        val numbers = inputs.map {
            if (!it.linked) selection = random.index(it.values.size)
            fixedInputs[it.symbol] ?: it.values[selection]
        }
        val givens = inputs.zip(numbers).map { (rule, value) -> Given(symbolText(rule.symbol, id), rule.name, rule.unit, value, rule.labels.getOrNull(value.toInt() - 1)) }
        val values = evaluate(numbers)
        val exact = values.getValue(result.symbol)
        require(allows(exact)) { "$id: $exact" }
        val correct = Choice(exact, selectionDisplay(exact))
        val ranked = options(correct, values, target, random)
        val correctIndex = ranked.indexOf(correct)
        val sorted = ranked.map { it.copy(display = display(it.value)) }
        val inputText = givens.joinToString("\n") {
            if (it.label != null) "${it.name}　${it.label}" else "${it.name} ${it.symbol} = ${it.display()}"
        }
        val variantIndex = if (variant == -1 || substitutions.size == 1) 0 else numbers[variant].toInt() - 1
        val parts = substitutions[variantIndex]
        val applied = buildString {
            for ((index, entry) in parts.withIndex()) {
                val (part, expression) = entry
                if (expression == null) {
                    append(part)
                } else {
                    val rendered = substitute(part, expression(values), values)
                    val afterDivision = parts.getOrNull(index - 1)?.first?.trimEnd()?.endsWith('÷') == true
                    val powerBase = parts.getOrNull(index + 1)?.first?.trimStart()?.firstOrNull()
                        ?.let { it in superscript } == true
                    append(if ("×10" in rendered && (afterDivision || powerBase)) "($rendered)" else rendered)
                }
            }
        }
        val assigned = assignment.findAll("$formula\n$applied").map { it.groupValues[1] }.toSet()
        val intermediate = terms.filter { it != result && symbolText(it.symbol, id) in assigned }
            .joinToString("\n") { workingValue(it, values.getValue(it.symbol)) }
        val finalValue = workingValue(result, exact)
        val conversionLine = if (conversion.isEmpty()) "" else "単位換算　$conversion\n"
        val solution = buildList {
            add("公式\n$formula")
            add("代入\n$conversionLine$applied" + if (intermediate.isEmpty()) "\n$finalValue" else "")
            if (intermediate.isNotEmpty()) add("途中の値\n$intermediate\n$finalValue")
            add("答え\n${sorted[correctIndex].display}")
        }
        return Question(
            QuestionKey(id, seed), givens,
            "$scenario\n\n$inputText\n\n$answerName [$unit] に最も近いものを選べ。",
            exact, sorted, correctIndex,
            solution,
        )
    }

    private fun substitute(part: String, value: Double, values: Map<String, Double>): String {
        val scaledInput = scaledInputPattern.matchEntire(part) ?: return scientific(value)
        val (symbol, divisor) = scaledInput.destructured
        val unit = inputs.firstOrNull { it.symbol == symbol }?.unit ?: return scientific(value)
        val exponent = when {
            divisor == "1e6" && (unit.startsWith("μ") || unit == "mg") -> "⁻⁶"
            divisor == "1000" && unit in setOf("mH", "mWb", "mm") -> "⁻³"
            divisor == "10000" && unit == "cm²" -> "⁻⁴"
            divisor == "100" && unit == "cm" -> "⁻²"
            else -> return scientific(value)
        }
        return "${number(values.getValue(symbol), 12, groupLarge = false)}×10$exponent"
    }

    private fun workingValue(step: Step, value: Double): String {
        val rounded = displayDecimal(value).round(MathContext(4, RoundingMode.HALF_UP)).toDouble()
        val relation = if (abs(value - rounded) <= Math.ulp(value) * 4) "=" else "≈"
        val unitSuffix = if (step.unit.isBlank()) "" else " ${step.unit}"
        return "${symbolText(step.symbol, id)} $relation ${scientific(rounded, 4)}$unitSuffix"
    }

    private fun options(correct: Choice, values: Map<String, Double>, target: Int, random: FixedRandom): List<Choice> {
        val exact = correct.value
        val minGap = exact * gap
        val lower = maxOf(range.start, exact * 0.15)
        val physicalUpper = if (id in setOf("D3-T03-2", "D3-P28-2")) values.getValue(if (subject == Subject.THEORY) "V" else "S")
            else Double.MAX_VALUE
        val upper = minOf(range.endInclusive, exact * 7, physicalUpper)
        fun candidate(value: Double, reason: String? = null) = Choice(value, selectionDisplay(value), reason)
        fun compatible(choice: Choice, selected: List<Choice>) = choice.shownValue <= physicalUpper && selected.none {
            abs(it.value - choice.value) < minGap || abs(it.shownValue - choice.shownValue) < minGap
        }

        val errors = random.shuffled(wrongRules).mapNotNull {
            val value = it.expression(values)
            if (value in lower..upper) candidate(value, it.explanation) else null
        }
        fun joinedExplanation(choice: Choice): String? {
            val reasons = errors.filter {
                abs(it.value - choice.value) <= 4 * Math.ulp(choice.value)
            }.mapNotNull(Choice::explanation).distinct()
            return reasons.takeIf { it.isNotEmpty() }?.sorted()?.joinToString(" または ")
        }
        val anchors = if (avoidMisleadingChoices) {
            // The nearest error on either side protects every error farther in that direction.
            errors.filter { compatible(it, listOf(correct)) }
                .groupBy { it.value < exact }.values.map { side -> side.minBy { abs(it.value - exact) } }
        } else emptyList()
        fun select(honorTarget: Boolean): MutableList<Choice> {
            val selected = mutableListOf(correct).apply { addAll(anchors) }
            for (choice in errors) {
                if (selected.size == 5) break
                val below = choice.value < exact
                val quota = if (below) target else 4 - target
                if (honorTarget && selected.count { it !== correct && (it.value < exact) == below } >= quota) continue
                if (compatible(choice, selected)) selected.add(choice)
            }
            return selected
        }

        val unconstrained = select(false)
        val targeted = select(true)
        val isHeiWind = id == "D3-L49-2" && values.getValue("k") == 3.0
        val maxOmitted = when {
            isHeiWind -> 3
            prioritizePosition || target == 0 || target == 4 -> 2
            else -> 1
        }
        val minimum = minOf(unconstrained.size, maxOf(if (isHeiWind) 2 else 3, unconstrained.size - maxOmitted))
        val selected = if (targeted.size >= minimum) targeted else unconstrained

        while (selected.size < 5) {
            val below = selected.count { it.value < exact }
            val above = selected.size - below - 1
            val preferred = preferredBounds(lower, exact, upper, below, above, target)
            val filler = filler(selected, preferred, minGap, random, ::candidate, ::compatible)
                ?: filler(selected, lower..upper, minGap, random, ::candidate, ::compatible)
            checkNotNull(filler) { "選択肢を作れません: $id" }
            selected.add(filler)
        }
        return selected.sortedBy(Choice::value).map {
            if (it.explanation == null || id !in setOf("D3-L49-2", "D3-M39")) it else {
                val reasons = joinedExplanation(it)
                it.copy(explanation = reasons?.replace("。 または ", "、または "))
            }
        }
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

    fun fraction() = (next() ushr 11) * (1.0 / 9007199254740992.0)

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

// Remove floating-point noise only at the presentation boundary.
private fun displayDecimal(value: Double) =
    BigDecimal.valueOf(value).round(MathContext(15, RoundingMode.HALF_UP))

internal fun number(
    value: Double, digits: Int = 3, integer: Boolean = false, groupLarge: Boolean = true,
    normalize: Boolean = true,
): String {
    val raw = if (normalize) displayDecimal(value) else BigDecimal.valueOf(value)
    val rounded = if (integer || (groupLarge && abs(value) >= 1000)) raw.setScale(0, RoundingMode.HALF_UP)
        else raw.round(MathContext(digits, RoundingMode.HALF_UP))
    val plain = rounded.stripTrailingZeros().toPlainString()
    return if (groupLarge && rounded.abs() >= BigDecimal("1000"))
        plain.reversed().chunked(3).joinToString(",").reversed() else plain
}

private fun preferredBounds(lower: Double, exact: Double, upper: Double, below: Int, above: Int, target: Int) =
    when {
        below >= target -> exact..upper
        above >= 4 - target -> lower..exact
        else -> lower..upper
    }

private fun filler(
    selected: List<Choice>, bounds: ClosedFloatingPointRange<Double>, minGap: Double, random: FixedRandom,
    candidate: (Double, String?) -> Choice, compatible: (Choice, List<Choice>) -> Boolean,
): Choice? {
    val sorted = selected.sortedBy(Choice::value)
    val spans = buildList {
        var lower = bounds.start
        for (choice in sorted) {
            val upper = minOf(bounds.endInclusive, choice.value - minGap)
            if (upper > lower) add(lower..upper)
            lower = maxOf(lower, choice.value + minGap)
        }
        if (bounds.endInclusive > lower) add(lower..bounds.endInclusive)
    }
    // Sample in proportion to the width of gaps on a ratio scale, including both outer gaps.
    return spans.flatMap { span ->
        val width = ln(span.endInclusive / span.start)
        List(4) {
            val value = exp(ln(span.start) + width * (0.08 + 0.84 * random.fraction()))
            candidate(value, null) to width * (0.35 + random.fraction())
        }
    }.filter { compatible(it.first, selected) }.maxByOrNull { it.second }?.first
}

private val assignment = Regex("(?:^|[、\n])([A-Za-zαεηω][A-Za-z0-9_]*) +[=≈]")
private val scaledInputPattern = Regex("\\{([A-Za-z0-9_]+)/([A-Za-z0-9]+)\\}")
private val substitutionPattern = Regex("\\{[^}]+\\}|[^{}]+")
private val superscript = "⁰¹²³⁴⁵⁶⁷⁸⁹"
private fun scientific(value: Double, digits: Int = 10): String {
    val decimal = displayDecimal(value).round(MathContext(digits, RoundingMode.HALF_UP)).stripTrailingZeros()
    val exponent = decimal.precision() - decimal.scale() - 1
    if (value == 0.0 || exponent in -3..5) return decimal.toPlainString()
    val power = exponent.toString().map { if (it == '-') '⁻' else superscript[it.digitToInt()] }.joinToString("")
    return "${decimal.scaleByPowerOfTen(-exponent).toPlainString()}×10$power"
}

private fun symbolText(symbol: String, template: String) = when {
    symbol == "c" && template == "D3-M41" -> "cos α"
    symbol == "c" && template in setOf("D3-P24", "D3-P25", "D3-M34", "D3-M36") -> "cos θ"
    symbol == "s" && template == "D3-P23-2" -> "sin δ"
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
