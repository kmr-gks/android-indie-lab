package jp.androidindielab.denken3calc.drill

import org.junit.Assert.assertEquals
import org.junit.Test
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.pow

class DisplayedSubstitutionTest {
    @Test fun displayedEquationsReproduceAnswersAndWorkingValues() {
        for (template in Catalog.all) for (seed in 0L until 300) {
            val question = template.generate(seed)
            val values = mutableMapOf<String, Double>()
            val substitution = question.solution.single { it.startsWith("代入\n") }
            val lines = substitution.lineSequence().drop(1)
                .filterNot { it.startsWith("単位換算") }
                .flatMap { it.split('、').asSequence() }.toList()
            val working = question.solution.firstOrNull { it.startsWith("途中の値\n") }
                ?.lineSequence()?.drop(1)?.toList() ?: listOf(lines.last())
            val equations = if (working.size == 1 && working[0] == lines.last()) lines.dropLast(1) else lines
            val context = "${template.id} seed=$seed\n$substitution"
            for (line in equations) {
                val (symbol, right) = line.split('=', '≈', limit = 2)
                values[identifier(symbol)] = evaluate(right.substringBefore('。').substringBefore('['), values)
            }
            val finalFactor = when (template.id) {
                "D3-T02" -> 1e12
                "D3-M38" -> 1e-3
                "D3-T04", "D3-T05" -> 1e3
                "D3-P20" -> 1 / 3.6e9
                "D3-M34", "D3-L48" -> 100.0
                "D3-L46" -> 1e3
                else -> 1.0
            }
            val finalSymbol = identifier(equations.last().substringBefore('=').substringBefore('≈'))
            values[finalSymbol] = values.getValue(finalSymbol) * finalFactor
            assertEquals(context, question.answer, values.getValue(finalSymbol), abs(question.answer) * 1e-9)
            for (line in working) {
                val (symbol, right) = line.split('=', '≈', limit = 2)
                val shown = evaluate(right.trim().substringBefore(' '), emptyMap())
                val exact = values.getValue(identifier(symbol))
                val halfLastDigit = if (exact == 0.0) 0.0 else 0.5 * 10.0.pow(floor(log10(abs(exact))) - 3)
                assertEquals("$context\n$line", exact, shown, halfLastDigit + abs(exact) * 1e-9)
            }
        }
    }

    private fun identifier(symbol: String) = symbol.trim().replace("ω", "omega")
        .replace("η", "eta").replace("ε", "epsilon")

    private fun evaluate(display: String, values: Map<String, Double>): Double {
        val expression = Regex("[⁻⁰¹²³⁴⁵⁶⁷⁸⁹]+").replace(identifier(display)) { match ->
            "^" + match.value.map { "-0123456789"["⁻⁰¹²³⁴⁵⁶⁷⁸⁹".indexOf(it)] }.joinToString("")
        }.replace(Regex("10\\^(-[0-9]+)"), "1e$1")
            .replace(Regex("√([0-9]+)"), "sqrt($1)")
            .replace("√", "sqrt").replace("π", "pi")
            .replace("×", "*").replace("÷", "/").replace("−", "-").replace(",", "")
        return Expression(expression)(values + ("pi" to Math.PI))
    }
}
