package jp.androidindielab.watercalc.calc

import java.math.BigDecimal

data class InputState(
    val values: Map<String, String> = emptyMap(),
    val units: Map<String, MeasureUnit> = emptyMap(),
    val doseBasis: DoseBasis? = null,
)

enum class DoseBasis(val dilutionNotice: Notice) {
    ACTIVE_INGREDIENT(Notice.USE_DILUTED_STRENGTH_AND_DENSITY),
    PRODUCT(Notice.DILUTED_PRODUCT),
}

data class InputField(
    val key: String,
    val label: String,
    val units: List<MeasureUnit>,
    val visibleWhen: (InputState) -> Boolean = { true },
    val initialText: String = "",
    val allowZero: Boolean = false,
    val maximum: BigDecimal? = null,
)

interface Calculator {
    val id: String
    val formulaVersion: Int
    val fields: List<InputField>
    val doseBases: List<DoseBasis> get() = emptyList()
    fun calculate(state: InputState): CalculationResult
}

enum class InputErrorKind {
    REQUIRED, INVALID_NUMBER, NEGATIVE, TOO_MANY_DIGITS, ZERO, ABOVE_MAXIMUM,
    INVALID_UNIT, DOSE_BASIS_REQUIRED, TARGET_NOT_BELOW_STOCK, MASS_PERCENT_ABOVE_MAXIMUM,
}

data class InputError(val kind: InputErrorKind, val limit: BigDecimal? = null)

enum class WarningKind { STOCK_ABOVE_RANGE, MLSS_OUTSIDE_RANGE, CONCENTRATION_ABOVE_RANGE, DENSITY_OUTSIDE_RANGE }

data class InputWarning(val kind: WarningKind, val field: String, val quantity: Quantity)

enum class Notice {
    REFERENCE_VALUES, TOTAL_LOAD_REPORTING_METHOD, INFLUENT_BOD_AND_EXCLUDE_RETURN_SLUDGE,
    SV30_DEFINITION, APPARENT_RETENTION_TIME, DAILY_FLOW_AVERAGE, DOSE_USE_OPERATING_FLOW,
    ACTIVE_DOSE_EXCLUDES_EXISTING_AND_CONSUMED, USE_DILUTED_STRENGTH_AND_DENSITY, DILUTED_PRODUCT,
    ROUNDED_STOCK_VOLUME, CHECK_ACTUAL_STRENGTH_AND_RESIDUAL, DILUTE_TO_FINAL_VOLUME, DILUTION_TARGET_EXAMPLE,
    PPM_IS_MASS_RATIO, USE_ACTUAL_DENSITY_FOR_CONCENTRATED_SOLUTIONS, CHECK_MIXING_SAFETY,
}

data class Quantity(val value: BigDecimal, val unit: MeasureUnit?)

data class Output(val quantity: Quantity)

enum class StepKind {
    CONCENTRATION_IN_MG_PER_L, DAILY_FLOW, HOURLY_FLOW, CAPACITY_IN_M3, CAPACITY_IN_L, SV30_IN_ML_PER_L,
    POLLUTANT_LOAD, BOD_LOAD, BOD_VOLUME_LOAD, BOD_MLSS_LOAD, SVI,
    RETENTION_HOURS, RETENTION_DAYS, ACTIVE_DOSE, PRODUCT_DOSE, DOSE_L_PER_HOUR, DOSE_ML_PER_MINUTE,
    STOCK_IN_MG_PER_L, DILUTION_L, DILUTION_ML, TO_PPM, TO_MASS_PERCENT, TO_MG_PER_L, TO_G_PER_L,
}

enum class Relation { EQUAL, APPROXIMATE }

// Each step displays a product divided by another product. A step kind identifies
// the symbolic formula and the label for its result.
data class Step(
    val kind: StepKind,
    val numerator: List<Quantity>,
    val denominator: List<Quantity>,
    val result: Quantity,
    val relation: Relation,
)

sealed interface CalculationResult {
    data class Invalid(val errors: Map<String, InputError>) : CalculationResult
    data class Success(
        val outputs: List<Output>,
        val steps: List<Step>,
        val warnings: List<InputWarning>,
        val notices: List<Notice>,
    ) : CalculationResult
}
