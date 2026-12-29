package jp.androidindielab.watercalc.calc

import org.junit.Assert.assertEquals
import org.junit.Test

class NumbersTest {
    @Test fun parsesOnlyDecimalNumbersWithValidGrouping() {
        val valid = mapOf(
            " 　１，２３４．５　" to "1234.5",
            "1,234.5" to "1234.5",
            "0" to "0",
            ".5" to "0.5",
            "1." to "1",
            "999,999,999.999" to "999999999.999",
            "0.00000000001" to "0.00000000001",
        )
        for ((input, expected) in valid) {
            val parsed = NumberInput.parse(input, allowZero = true) as NumberInput.Parsed.Valid
            assertEquals(0, expected.toBigDecimal().compareTo(parsed.value))
        }
        val invalid = mapOf(
            "" to InputErrorKind.REQUIRED,
            "　 " to InputErrorKind.REQUIRED,
            "-1" to InputErrorKind.NEGATIVE,
            "－１" to InputErrorKind.NEGATIVE,
            "−1" to InputErrorKind.NEGATIVE,
            "0" to InputErrorKind.ZERO,
            "999,999,999.9999" to InputErrorKind.TOO_MANY_DIGITS,
            "0000000000001" to InputErrorKind.TOO_MANY_DIGITS,
            "0,125" to InputErrorKind.INVALID_NUMBER,
            "０，５００" to InputErrorKind.INVALID_NUMBER,
            "01,234" to InputErrorKind.INVALID_NUMBER,
            "1,23" to InputErrorKind.INVALID_NUMBER,
            "1234,567" to InputErrorKind.INVALID_NUMBER,
            "1,234.5,678" to InputErrorKind.INVALID_NUMBER,
            "1,,234" to InputErrorKind.INVALID_NUMBER,
            "12 345" to InputErrorKind.INVALID_NUMBER,
            "1e3" to InputErrorKind.INVALID_NUMBER,
            "1E-3" to InputErrorKind.INVALID_NUMBER,
            "NaN" to InputErrorKind.INVALID_NUMBER,
            "+1" to InputErrorKind.INVALID_NUMBER,
            "." to InputErrorKind.INVALID_NUMBER,
        )
        for ((input, kind) in invalid) {
            assertEquals(input, NumberInput.Parsed.Invalid(InputError(kind)), NumberInput.parse(input))
        }
    }

    @Test fun formatsWithHalfUpAndNoExponentOrTrailingZeroes() {
        val cases = mapOf(
            "0.12626" to "0.1263",
            "0.4" to "0.4",
            "0.0000000012345" to "0.000000001235",
            "999.94" to "999.9",
            "999.95" to "1,000",
            "999.96" to "1,000",
            "1000" to "1,000",
            "1000.49" to "1,000",
            "1000.5" to "1,001",
            "1234.5" to "1,235",
            "-1234.5" to "-1,235",
            "999999.5" to "1,000,000",
            "0.000" to "0",
        )
        for ((input, expected) in cases) {
            assertEquals(input, expected, NumberFormat.format(input.toBigDecimal()))
        }
    }
}
