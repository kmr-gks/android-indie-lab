package jp.androidindielab.denken3calc.drill

import kotlin.math.pow
import kotlin.math.sqrt

// The grammar is only for expressions shipped with the app. Compile each formula once.
internal class Expression(private val text: String) {
    private val tokens = tokenPattern.findAll(text).map { it.value }.toList()
    private var index = 0
    private val evaluate = sum()

    init {
        require(index == tokens.size && tokens.joinToString("") == text.filterNot(Char::isWhitespace)) { text }
    }

    operator fun invoke(values: Map<String, Double>) = evaluate(values)

    private fun sum(): Evaluation {
        var left = product()
        while (peek() == "+" || peek() == "-") {
            val operator = take()
            val previous = left
            val right = product()
            left = { if (operator == "+") previous(it) + right(it) else previous(it) - right(it) }
        }
        return left
    }

    private fun product(): Evaluation {
        var left = power()
        while (peek() == "*" || peek() == "/") {
            val operator = take()
            val previous = left
            val right = power()
            left = { if (operator == "*") previous(it) * right(it) else previous(it) / right(it) }
        }
        return left
    }

    private fun power(): Evaluation {
        val base = atom()
        if (peek() != "^") return base
        take()
        val exponent = power()
        return { base(it).pow(exponent(it)) }
    }

    private fun atom(): Evaluation {
        val token = take()
        token.toDoubleOrNull()?.let { constant -> return { constant } }
        if (token == "(") {
            val nested = sum()
            require(take() == ")") { text }
            return nested
        }
        if (token in setOf("sqrt", "max", "band")) {
            require(take() == "(") { text }
            val first = sum()
            val operation: Evaluation = when (token) {
                "sqrt" -> { values -> sqrt(first(values)) }
                "max" -> {
                    require(take() == ",") { text }
                    val second = sum()
                    val maximum: Evaluation = { values -> maxOf(first(values), second(values)) }
                    maximum
                }
                else -> { values ->
                    when (first(values)) {
                        in 0.0..1.0 -> 600.0
                        in 1.0..2.0 -> 300.0
                        else -> 150.0
                    }
                }
            }
            require(take() == ")") { text }
            return operation
        }
        require(token.first().isLetter()) { text }
        return { values -> values.getValue(token) }
    }

    private fun peek() = tokens.getOrNull(index)
    private fun take() = tokens[index++]

    private companion object {
        val tokenPattern = Regex("[0-9]+(?:\\.[0-9]+)?(?:e[+-]?[0-9]+)?|[A-Za-z][A-Za-z_0-9]*|[+*/^(),-]")
    }
}

private typealias Evaluation = (Map<String, Double>) -> Double
