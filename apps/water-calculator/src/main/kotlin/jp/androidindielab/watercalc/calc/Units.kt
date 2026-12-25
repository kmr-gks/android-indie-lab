package jp.androidindielab.watercalc.calc

import java.math.BigDecimal
import java.math.MathContext

enum class MeasureUnit {
    MG_PER_L, G_PER_L, MASS_PERCENT, PPM, G_PER_ML, SPECIFIC_GRAVITY,
    M3_PER_DAY, M3_PER_HOUR, L_PER_MINUTE, HOUR_PER_DAY,
    M3, L, ML, ML_PER_L, VOLUME_PERCENT,
    KG_PER_DAY, KG_BOD_PER_M3_DAY, KG_BOD_PER_KG_MLSS_DAY, ML_PER_G,
    HOUR, DAY, ML_PER_HOUR, L_PER_HOUR, ML_PER_MINUTE,
    L_PER_M3, MG_PER_KG, MINUTE_PER_HOUR,
}

internal val thousand = BigDecimal("1000")
internal val hundred = BigDecimal("100")
internal val tenThousand = BigDecimal("10000")
internal val sixty = BigDecimal("60")
internal val hoursPerDay = BigDecimal("24")
internal val million = BigDecimal("1000000")

// Keep exact ratios between steps so a recurring unit conversion cannot
// introduce error into a later quotient that would otherwise terminate.
internal data class Ratio(
    val numerator: BigDecimal,
    val denominator: BigDecimal = BigDecimal.ONE,
) {
    operator fun times(other: Ratio) =
        Ratio(numerator.multiply(other.numerator), denominator.multiply(other.denominator))

    operator fun div(other: Ratio) =
        Ratio(numerator.multiply(other.denominator), denominator.multiply(other.numerator))

    fun decimal(): BigDecimal = try {
        numerator.divide(denominator)
    } catch (_: ArithmeticException) {
        numerator.divide(denominator, MathContext.DECIMAL128)
    }

    fun compareTo(value: BigDecimal): Int = numerator.compareTo(value.multiply(denominator))
}

internal data class Amount(val ratio: Ratio, val unit: MeasureUnit? = null) {
    constructor(value: BigDecimal, unit: MeasureUnit? = null) : this(Ratio(value), unit)

    fun quantity() = Quantity(ratio.decimal(), unit)
}
