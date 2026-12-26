package jp.androidindielab.watercalc.calc

import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode

object NumberFormat {
    private val significantDigits = MathContext(4, RoundingMode.HALF_UP)

    internal fun round(value: BigDecimal): BigDecimal =
        if (value.abs() < thousand) value.round(significantDigits)
        else value.setScale(0, RoundingMode.HALF_UP)

    fun format(value: BigDecimal): String = formatExact(round(value))

    internal fun formatExact(value: BigDecimal): String {
        val plain = value.stripTrailingZeros().toPlainString()
        val sign = if (plain.startsWith('-')) "-" else ""
        val unsigned = plain.removePrefix("-")
        val integer = unsigned.substringBefore('.')
        val grouped = integer.reversed().chunked(3).joinToString(",").reversed()
        return sign + grouped + unsigned.removePrefix(integer)
    }
}
