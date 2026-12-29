package jp.androidindielab.watercalc

import jp.androidindielab.watercalc.calc.CalculationResult
import jp.androidindielab.watercalc.calc.InputError
import jp.androidindielab.watercalc.calc.InputErrorKind
import jp.androidindielab.watercalc.calc.InputState
import jp.androidindielab.watercalc.calc.InputWarning
import jp.androidindielab.watercalc.calc.MeasureUnit
import jp.androidindielab.watercalc.calc.Notice
import jp.androidindielab.watercalc.calc.NumberFormat
import jp.androidindielab.watercalc.calc.Quantity
import jp.androidindielab.watercalc.calc.Relation
import jp.androidindielab.watercalc.calc.Step
import jp.androidindielab.watercalc.calc.StepKind
import jp.androidindielab.watercalc.calc.WarningKind

internal fun interface TextResources {
    fun get(id: Int, vararg arguments: String): String
}

internal class CalculationText(private val resources: TextResources) {
    fun inputLabel(label: String, unit: MeasureUnit): String {
        return if (unit.text == 0) label else resources.get(R.string.label_with_unit, label, resources.get(unit.text))
    }

    fun output(quantity: Quantity): String = withUnit(NumberFormat.format(quantity.value), quantity.unit)

    fun steps(content: CalculationContent, state: InputState, result: CalculationResult.Success): List<String> {
        val formulas = content.formulas(state.doseBasis).filterNot {
            it == R.string.formula_stock && state.units["stock"]?.let { unit -> unit != MeasureUnit.MASS_PERCENT } == true
        }
        return formulas.map { resources.get(it) } + result.steps.map(::equation)
    }

    fun share(
        content: CalculationContent,
        state: InputState,
        result: CalculationResult.Success,
        time: String,
    ): String {
        val inputs = content.calculator.fields.filter { it.visibleWhen(state) }.map { field ->
            val unit = state.units[field.key] ?: field.units.first()
            val value = state.values[field.key] ?: field.initialText
            resources.get(R.string.input_line, resources.get(content.fieldLabel(field, unit)), withUnit(value.trim(), unit))
        } + listOfNotNull(state.doseBasis?.let {
            resources.get(R.string.input_line, resources.get(R.string.field_dose_basis), resources.get(it.text))
        })

        return buildList {
            add(resources.get(content.name))
            add((listOf(resources.get(R.string.inputs)) + inputs).joinToString("\n"))
            add((listOf(resources.get(R.string.result)) + result.outputs.map { output(it.quantity) }).joinToString("\n"))
            if (Notice.ROUNDED_STOCK_VOLUME in result.notices) add(resources.get(R.string.rounded_stock_volume))
            add((listOf(resources.get(R.string.steps)) + steps(content, state, result)).joinToString("\n"))
            add(resources.get(R.string.calculated_at, time))
            if (result.warnings.isNotEmpty()) {
                val warningLines = listOf(resources.get(R.string.warning)) +
                    result.warnings.map { warning(content, it) } + resources.get(R.string.warning_scope)
                add(warningLines.joinToString("\n"))
            }
            if (Notice.CHECK_MIXING_SAFETY in result.notices) {
                add(resources.get(Notice.CHECK_MIXING_SAFETY.text))
            }
            add(resources.get(Notice.REFERENCE_VALUES.text))
        }.joinToString("\n\n")
    }

    fun error(error: InputError): String = when (error.kind) {
        InputErrorKind.REQUIRED -> resources.get(R.string.error_required)
        InputErrorKind.INVALID_NUMBER -> resources.get(R.string.error_invalid_number)
        InputErrorKind.NEGATIVE -> resources.get(R.string.error_negative)
        InputErrorKind.TOO_MANY_DIGITS -> resources.get(R.string.error_too_many_digits)
        InputErrorKind.ZERO -> resources.get(R.string.error_zero)
        InputErrorKind.ABOVE_MAXIMUM -> resources.get(R.string.error_above_maximum, NumberFormat.format(requireNotNull(error.limit)))
        InputErrorKind.INVALID_UNIT -> resources.get(R.string.error_invalid_unit)
        InputErrorKind.DOSE_BASIS_REQUIRED -> resources.get(R.string.error_dose_basis_required)
        InputErrorKind.TARGET_NOT_BELOW_STOCK -> resources.get(R.string.error_target_not_below_stock)
        InputErrorKind.MASS_PERCENT_ABOVE_MAXIMUM -> resources.get(R.string.error_mass_percent_above_maximum)
    }

    fun warning(content: CalculationContent, warning: InputWarning): String {
        val field = content.calculator.fields.first { it.key == warning.field }
        val template = when (warning.kind) {
            WarningKind.STOCK_ABOVE_RANGE -> R.string.warning_stock
            WarningKind.MLSS_OUTSIDE_RANGE -> R.string.warning_mlss
            WarningKind.CONCENTRATION_ABOVE_RANGE -> R.string.warning_concentration
            WarningKind.DENSITY_OUTSIDE_RANGE -> R.string.warning_density
        }
        val value = withUnit(NumberFormat.formatExact(warning.quantity.value), warning.quantity.unit)
        return resources.get(template, resources.get(content.fieldLabel(field)), value)
    }

    private fun withUnit(value: String, unit: MeasureUnit?): String {
        val symbol = unit?.text ?: 0
        return if (symbol == 0) value else resources.get(R.string.label_value, value, resources.get(symbol))
    }

    private fun operand(quantity: Quantity): String = when (quantity.unit) {
        MeasureUnit.MASS_PERCENT, MeasureUnit.VOLUME_PERCENT -> NumberFormat.format(quantity.value)
        MeasureUnit.SPECIFIC_GRAVITY -> output(quantity.copy(unit = MeasureUnit.G_PER_ML))
        else -> output(quantity)
    }

    private fun equation(step: Step): String {
        val multiply = resources.get(R.string.step_multiplication)
        val top = step.numerator.joinToString(multiply, transform = ::operand)
        val division = if (step.denominator.isEmpty()) top else {
            val bottom = step.denominator.joinToString(multiply, transform = ::operand)
            val divisor = if (step.denominator.size == 1) bottom else resources.get(R.string.step_parentheses, bottom)
            resources.get(R.string.step_division, top, divisor)
        }
        val rounded = step.relation == Relation.APPROXIMATE ||
            (step.numerator + step.denominator + step.result).any { NumberFormat.round(it.value).compareTo(it.value) != 0 }
        val relation = resources.get(if (rounded) R.string.step_approximate else R.string.step_equal)
        val equation = resources.get(R.string.step_equation, division, relation, output(step.result))
        val label = when (step.kind) {
            StepKind.CONCENTRATION_IN_MG_PER_L -> R.string.step_concentration_in_mg_per_l
            StepKind.DAILY_FLOW -> R.string.step_daily_flow
            StepKind.HOURLY_FLOW -> R.string.step_hourly_flow
            StepKind.CAPACITY_IN_M3 -> R.string.step_capacity_in_m3
            StepKind.CAPACITY_IN_L -> R.string.step_capacity_in_l
            StepKind.SV30_IN_ML_PER_L -> R.string.step_sv30_in_ml_per_l
            StepKind.BOD_LOAD -> R.string.step_bod_load
            StepKind.ACTIVE_DOSE -> R.string.step_active_dose
            StepKind.PRODUCT_DOSE -> R.string.step_product_dose
            StepKind.STOCK_IN_MG_PER_L -> R.string.step_stock_in_mg_per_l
            else -> 0
        }
        return if (label == 0) equation else resources.get(R.string.label_value, resources.get(label), equation)
    }
}
