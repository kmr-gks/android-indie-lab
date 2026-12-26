package jp.androidindielab.denken3calc.drill

import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode

internal enum class Key(val label: String, val spoken: String = label) {
    ZERO("0"), ONE("1"), TWO("2"), THREE("3"), FOUR("4"), FIVE("5"), SIX("6"),
    SEVEN("7"), EIGHT("8"), NINE("9"), POINT(".", "小数点"),
    DIVIDE("÷", "割る"), TIMES("×", "掛ける"), MINUS("−", "引く"), PLUS("+", "足す"),
    EQUALS("=", "イコール"), ROOT("√", "平方根"), SIGN("±", "符号を切り替える"),
    CLEAR("C", "入力を消去"), ALL_CLEAR("AC", "計算を消去"),
    MEMORY_PLUS("M+", "メモリに加える"), MEMORY_MINUS("M−", "メモリから引く"),
    MEMORY_READ("MR", "メモリを呼び出す"), MEMORY_CLEAR("MC", "メモリを消去"),
}

internal class Calculator {
    private val arithmetic = MathContext.DECIMAL128
    private val viewPrecision = MathContext(12, RoundingMode.HALF_UP)
    private val decimalDisplayMinimum = BigDecimal("0.000001")
    private var entry = "0"
    private var value = BigDecimal.ZERO
    private var entering = false
    private var replaceEntry = false
    private var pending: Key? = null
    private var left = BigDecimal.ZERO
    private var repeat: Key? = null
    private var right = BigDecimal.ZERO
    private var memory = BigDecimal.ZERO
    private var memoryActive = false
    private var error = false

    val display: String
        get() = if (error) "エラー" else if (entering) entry else format(value)
    val hasMemory get() = memoryActive

    fun press(key: Key) {
        if (key == Key.ALL_CLEAR) {
            entry = "0"
            value = BigDecimal.ZERO
            entering = false
            error = false
            pending = null
            repeat = null
            return
        }
        if (key == Key.MEMORY_CLEAR) {
            memory = BigDecimal.ZERO
            memoryActive = false
            return
        }
        if (error) return
        try {
            when (key) {
                Key.ZERO, Key.ONE, Key.TWO, Key.THREE, Key.FOUR, Key.FIVE, Key.SIX,
                Key.SEVEN, Key.EIGHT, Key.NINE, Key.POINT -> type(key.label)
                Key.PLUS, Key.MINUS, Key.TIMES, Key.DIVIDE -> {
                    if (pending != null && entering) calculate(pending!!, left, value)
                    left = value
                    pending = key
                    repeat = null
                    entering = false
                }
                Key.EQUALS -> equalsKey()
                Key.ROOT -> unary(squareRoot(value))
                Key.SIGN -> {
                    if (entering && !replaceEntry) {
                        entry = if (entry.startsWith('-')) entry.drop(1) else "-$entry"
                        value = BigDecimal(entry)
                    } else unary(value.negate())
                }
                Key.CLEAR -> {
                    entry = "0"
                    replaceEntry = false
                    value = BigDecimal.ZERO
                    entering = true
                    repeat = null
                }
                Key.MEMORY_PLUS, Key.MEMORY_MINUS -> {
                    if (pending != null) equalsKey()
                    entering = false
                    repeat = null
                    val change = if (key == Key.MEMORY_PLUS) value else value.negate()
                    memory = checked(memory.add(change, arithmetic))
                    memoryActive = true
                }
                Key.MEMORY_READ -> unary(memory)
                Key.MEMORY_CLEAR, Key.ALL_CLEAR -> Unit
            }
        } catch (_: ArithmeticException) {
            error = true
        }
    }

    private fun type(symbol: String) {
        if (!entering || replaceEntry) entry = "0"
        replaceEntry = false
        if (symbol == ".") {
            if (!entry.contains('.')) entry += "."
        } else if (entry == "0" || entry == "-0") {
            entry = entry.dropLast(1) + symbol
        } else if (entry.count(Char::isDigit) < 12) {
            entry += symbol
        }
        value = BigDecimal(entry)
        entering = true
        if (pending == null) repeat = null
    }

    private fun equalsKey() {
        val operator = pending
        if (operator != null) {
            right = value
            calculate(operator, left, right)
            pending = null
            repeat = operator
        } else repeat?.let { calculate(it, value, right) }
        entering = false
    }

    private fun unary(result: BigDecimal) {
        value = checked(result)
        entry = format(value)
        replaceEntry = true
        // A unary result also supplies the right operand of a pending operation.
        entering = true
        if (pending == null) repeat = null
    }

    private fun calculate(operator: Key, a: BigDecimal, b: BigDecimal) {
        value = checked(when (operator) {
            Key.PLUS -> a.add(b, arithmetic)
            Key.MINUS -> a.subtract(b, arithmetic)
            Key.TIMES -> a.multiply(b, arithmetic)
            Key.DIVIDE -> a.divide(b, arithmetic)
            else -> error("Unknown operator")
        })
    }

    private fun checked(result: BigDecimal): BigDecimal {
        if (result.abs().round(viewPrecision) >= BigDecimal("1e12")) throw ArithmeticException()
        return result.stripTrailingZeros()
    }

    // BigDecimal.sqrt is unavailable on Android API 24.
    private fun squareRoot(input: BigDecimal): BigDecimal {
        if (input.signum() < 0) throw ArithmeticException()
        if (input.signum() == 0) return input
        val exponent = input.precision() - input.scale() - 1
        var estimate = BigDecimal.ONE.scaleByPowerOfTen(exponent / 2)
        repeat(12) {
            estimate = estimate.add(input.divide(estimate, arithmetic), arithmetic)
                .divide(BigDecimal("2"), arithmetic)
        }
        return estimate
    }

    private fun format(result: BigDecimal): String {
        val rounded = result.round(viewPrecision).stripTrailingZeros()
        if (rounded.signum() == 0) return "0"
        val magnitude = result.abs()
        if (magnitude < BigDecimal.ONE) {
            if (magnitude >= decimalDisplayMinimum || result.stripTrailingZeros().scale() <= 11) {
                return result.setScale(11, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString()
            }
        } else {
            val plain = rounded.toPlainString()
            if (plain.count(Char::isDigit) <= 12) return plain
        }
        val exponent = rounded.precision() - rounded.scale() - 1
        return rounded.round(MathContext(8, RoundingMode.HALF_UP)).stripTrailingZeros().toString().let {
            if ('E' in it) it else "${rounded.scaleByPowerOfTen(-exponent).round(MathContext(8))}E$exponent"
        }
    }

    fun save() = arrayListOf(
        entry, value.toString(), entering.toString(), pending?.name.orEmpty(), left.toString(),
        repeat?.name.orEmpty(), right.toString(), memory.toString(), memoryActive.toString(), error.toString(), replaceEntry.toString(),
    )

    companion object {
        fun restore(data: List<String>?): Calculator {
            if (data?.size != 11) return Calculator()
            return try {
                Calculator().apply {
                    entry = data[0]
                    value = BigDecimal(data[1])
                    entering = data[2].toBoolean()
                    pending = data[3].takeIf(String::isNotEmpty)?.let(Key::valueOf)
                    left = BigDecimal(data[4])
                    repeat = data[5].takeIf(String::isNotEmpty)?.let(Key::valueOf)
                    right = BigDecimal(data[6])
                    memory = BigDecimal(data[7])
                    memoryActive = data[8].toBoolean()
                    error = data[9].toBoolean()
                    replaceEntry = data[10].toBoolean()
                }
            } catch (_: IllegalArgumentException) {
                Calculator()
            }
        }
    }
}
