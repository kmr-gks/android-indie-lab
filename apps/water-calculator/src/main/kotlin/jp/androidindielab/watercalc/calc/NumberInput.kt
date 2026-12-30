package jp.androidindielab.watercalc.calc

import java.math.BigDecimal

object NumberInput {
    private val decimal = Regex("(?:[0-9]+|[1-9][0-9]{0,2}(?:,[0-9]{3})+)(?:\\.[0-9]*)?|\\.[0-9]+")
    private const val maxDigits = 12

    sealed interface Parsed {
        data class Valid(val value: BigDecimal) : Parsed
        data class Invalid(val error: InputError) : Parsed
    }

    fun parse(raw: String, allowZero: Boolean = false, maximum: BigDecimal? = null): Parsed {
        val text = raw.trim().map { character ->
            when (character) {
                in '０'..'９' -> '0' + (character - '０')
                '．' -> '.'
                '，' -> ','
                else -> character
            }
        }.joinToString("")
        val negative = text.startsWith('-') || text.startsWith('－') || text.startsWith('−')
        val unsigned = if (negative) text.drop(1) else text
        val error = when {
            text.isEmpty() -> InputErrorKind.REQUIRED
            unsigned.count { it in '0'..'9' } > maxDigits -> InputErrorKind.TOO_MANY_DIGITS
            !decimal.matches(unsigned) -> InputErrorKind.INVALID_NUMBER
            negative -> InputErrorKind.NEGATIVE
            else -> null
        }
        if (error != null) return Parsed.Invalid(InputError(error))
        val value = unsigned.replace(",", "").toBigDecimal()
        return when {
            !allowZero && value.signum() == 0 -> Parsed.Invalid(InputError(InputErrorKind.ZERO))
            maximum != null && value > maximum ->
                Parsed.Invalid(InputError(InputErrorKind.ABOVE_MAXIMUM, maximum))
            else -> Parsed.Valid(value)
        }
    }
}
