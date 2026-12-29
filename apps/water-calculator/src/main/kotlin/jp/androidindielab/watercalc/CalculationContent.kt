package jp.androidindielab.watercalc

import jp.androidindielab.watercalc.calc.Calculator
import jp.androidindielab.watercalc.calc.Calculators
import jp.androidindielab.watercalc.calc.DoseBasis
import jp.androidindielab.watercalc.calc.InputField
import jp.androidindielab.watercalc.calc.InputState
import jp.androidindielab.watercalc.calc.MeasureUnit
import jp.androidindielab.watercalc.calc.Notice
import jp.androidindielab.watercalc.calc.Notice.*

internal class CalculationContent(
    val calculator: Calculator,
    val name: Int,
    val description: Int,
    private val formula: Int,
    val ranges: List<Int> = emptyList(),
) {
    val id get() = calculator.id

    fun formulas(basis: DoseBasis? = null) = when (formula) {
        R.string.formula_active_dose -> when (basis) {
            DoseBasis.ACTIVE_INGREDIENT -> listOf(formula, R.string.formula_dose_units)
            DoseBasis.PRODUCT -> listOf(R.string.formula_product_dose, R.string.formula_dose_units)
            null -> listOf(
                DoseBasis.ACTIVE_INGREDIENT.text, formula,
                DoseBasis.PRODUCT.text, R.string.formula_product_dose, R.string.formula_dose_units,
            )
        }
        R.string.formula_dilution -> listOf(R.string.formula_stock, formula)
        else -> listOf(formula)
    }

    fun fieldLabel(field: InputField, unit: MeasureUnit = field.units.first()) = when (field.label) {
        "field_concentration" -> R.string.field_concentration
        "field_flow" -> when (id) {
            "pollutant_load" -> if (unit == MeasureUnit.M3_PER_DAY) R.string.field_daily_flow else R.string.field_water
            "bod_volume_load", "bod_mlss_load" ->
                if (unit == MeasureUnit.M3_PER_DAY) R.string.field_bod_flow else R.string.field_inflow
            else -> R.string.field_flow
        }
        "field_volume" -> when (id) {
            "bod_volume_load", "bod_mlss_load" -> R.string.field_aeration_volume
            "dilution" -> R.string.field_final_volume
            else -> R.string.field_volume
        }
        "field_density" -> if (id == "concentration_conversion") R.string.field_density else R.string.field_specific_gravity
        "field_operating_hours" -> R.string.field_operating_hours
        "field_bod" -> R.string.field_bod
        "field_mlss" -> R.string.field_mlss
        "field_sv30" -> R.string.field_sv30
        "field_dose_rate" -> R.string.field_dose_rate
        "field_strength" -> R.string.field_strength
        "field_stock" -> R.string.field_stock
        "field_target" -> R.string.field_target
        "field_value" -> R.string.field_value
        else -> error("Missing label for ${field.label}")
    }

    fun fieldHelp(field: InputField, state: InputState): List<Int> = when (field.key) {
        "bod" -> listOf(INFLUENT_BOD_AND_EXCLUDE_RETURN_SLUDGE.text)
        "sv30" -> listOf(SV30_DEFINITION.text)
        "operating_hours" -> listOf(R.string.hours_help)
        "flow" -> when (id) {
            "retention_time", "chemical_dose" -> buildList {
                if (state.units[field.key] == MeasureUnit.M3_PER_DAY) add(DAILY_FLOW_AVERAGE.text)
                if (id == "chemical_dose") add(DOSE_USE_OPERATING_FLOW.text)
            }
            else -> emptyList()
        }
        "strength" -> listOf(R.string.strength_help, ACTIVE_DOSE_EXCLUDES_EXISTING_AND_CONSUMED.text)
        "density" -> when (id) {
            "concentration_conversion" -> listOf(USE_ACTUAL_DENSITY_FOR_CONCENTRATED_SOLUTIONS.text)
            "chemical_dose" -> listOfNotNull(R.string.gravity_help, state.doseBasis?.dilutionNotice?.text)
            else -> listOf(R.string.gravity_help)
        }
        "stock" -> if (state.units[field.key] == MeasureUnit.MASS_PERCENT) listOf(R.string.stock_strength_help) else emptyList()
        "target" -> listOf(DILUTION_TARGET_EXAMPLE.text)
        "value" -> listOf(PPM_IS_MASS_RATIO.text)
        else -> emptyList()
    }

    val introductoryNotices: List<Notice>
        get() = when (id) {
            "pollutant_load" -> listOf(TOTAL_LOAD_REPORTING_METHOD)
            "retention_time" -> listOf(APPARENT_RETENTION_TIME)
            "chemical_dose", "dilution" -> listOf(CHECK_MIXING_SAFETY)
            else -> emptyList()
        }

    companion object {
        val groups = listOf(
            R.string.group_load to listOf(
                CalculationContent(
                    Calculators.pollutantLoad,
                    R.string.name_pollutant_load,
                    R.string.description_pollutant_load,
                    R.string.formula_pollutant_load,
                ),
                CalculationContent(
                    Calculators.bodVolumeLoad,
                    R.string.name_bod_volume_load,
                    R.string.description_bod_volume_load,
                    R.string.formula_bod_volume_load,
                    listOf(R.string.range_volume, R.string.range_source),
                ),
                CalculationContent(
                    Calculators.bodMlssLoad,
                    R.string.name_bod_mlss_load,
                    R.string.description_bod_mlss_load,
                    R.string.formula_bod_mlss_load,
                    listOf(R.string.range_mlss, R.string.range_source),
                ),
            ),
            R.string.group_sludge to listOf(
                CalculationContent(
                    Calculators.svi,
                    R.string.name_svi,
                    R.string.description_svi,
                    R.string.formula_svi,
                    listOf(R.string.range_svi, R.string.range_source),
                ),
                CalculationContent(
                    Calculators.retentionTime,
                    R.string.name_retention_time,
                    R.string.description_retention_time,
                    R.string.formula_retention_time,
                    listOf(R.string.range_retention, R.string.range_source, R.string.range_retention_scope),
                ),
            ),
            R.string.group_chemistry to listOf(
                CalculationContent(
                    Calculators.chemicalDose,
                    R.string.name_chemical_dose,
                    R.string.description_chemical_dose,
                    R.string.formula_active_dose,
                ),
                CalculationContent(
                    Calculators.dilution,
                    R.string.name_dilution,
                    R.string.description_dilution,
                    R.string.formula_dilution,
                ),
                CalculationContent(
                    Calculators.concentrationConversion,
                    R.string.name_concentration_conversion,
                    R.string.description_concentration_conversion,
                    R.string.formula_concentration_conversion,
                ),
            ),
        )
        val all = groups.flatMap { it.second }
    }
}

internal val DoseBasis.text: Int
    get() = when (this) {
        DoseBasis.ACTIVE_INGREDIENT -> R.string.basis_active_ingredient
        DoseBasis.PRODUCT -> R.string.basis_product
    }

internal val Notice.text: Int
    get() = when (this) {
        Notice.REFERENCE_VALUES -> R.string.notice_reference_values
        Notice.TOTAL_LOAD_REPORTING_METHOD -> R.string.notice_total_load_reporting_method
        Notice.INFLUENT_BOD_AND_EXCLUDE_RETURN_SLUDGE -> R.string.notice_influent_bod_and_exclude_return_sludge
        Notice.SV30_DEFINITION -> R.string.notice_sv30_definition
        Notice.APPARENT_RETENTION_TIME -> R.string.notice_apparent_retention_time
        Notice.DAILY_FLOW_AVERAGE -> R.string.notice_daily_flow_average
        Notice.DOSE_USE_OPERATING_FLOW -> R.string.notice_dose_use_operating_flow
        Notice.ACTIVE_DOSE_EXCLUDES_EXISTING_AND_CONSUMED -> R.string.notice_active_dose_excludes_existing_and_consumed
        Notice.ROUNDED_STOCK_VOLUME -> R.string.rounded_stock_volume
        Notice.DILUTED_PRODUCT -> R.string.notice_diluted_product
        Notice.USE_DILUTED_STRENGTH_AND_DENSITY -> R.string.notice_use_diluted_strength_and_density
        Notice.CHECK_ACTUAL_STRENGTH_AND_RESIDUAL -> R.string.notice_check_actual_strength_and_residual
        Notice.DILUTE_TO_FINAL_VOLUME -> R.string.notice_dilute_to_final_volume
        Notice.DILUTION_TARGET_EXAMPLE -> R.string.notice_dilution_target_example
        Notice.PPM_IS_MASS_RATIO -> R.string.notice_ppm_is_mass_ratio
        Notice.USE_ACTUAL_DENSITY_FOR_CONCENTRATED_SOLUTIONS -> R.string.notice_use_actual_density_for_concentrated_solutions
        Notice.CHECK_MIXING_SAFETY -> R.string.notice_check_mixing_safety
    }

internal val MeasureUnit.text: Int
    get() = when (this) {
        MeasureUnit.MG_PER_L -> R.string.unit_mg_per_l
        MeasureUnit.G_PER_L -> R.string.unit_g_per_l
        MeasureUnit.MASS_PERCENT -> R.string.unit_mass_percent
        MeasureUnit.PPM -> R.string.unit_ppm
        MeasureUnit.G_PER_ML -> R.string.unit_g_per_ml
        MeasureUnit.SPECIFIC_GRAVITY -> 0
        MeasureUnit.M3_PER_DAY -> R.string.unit_m3_per_day
        MeasureUnit.M3_PER_HOUR -> R.string.unit_m3_per_hour
        MeasureUnit.L_PER_MINUTE -> R.string.unit_l_per_minute
        MeasureUnit.HOUR_PER_DAY -> R.string.unit_hour_per_day
        MeasureUnit.M3 -> R.string.unit_m3
        MeasureUnit.L -> R.string.unit_l
        MeasureUnit.ML -> R.string.unit_ml
        MeasureUnit.ML_PER_L -> R.string.unit_ml_per_l
        MeasureUnit.VOLUME_PERCENT -> R.string.unit_volume_percent
        MeasureUnit.KG_PER_DAY -> R.string.unit_kg_per_day
        MeasureUnit.KG_BOD_PER_M3_DAY -> R.string.unit_kg_bod_per_m3_day
        MeasureUnit.KG_BOD_PER_KG_MLSS_DAY -> R.string.unit_kg_bod_per_kg_mlss_day
        MeasureUnit.ML_PER_G -> R.string.unit_ml_per_g
        MeasureUnit.HOUR -> R.string.unit_hour
        MeasureUnit.DAY -> R.string.unit_day
        MeasureUnit.ML_PER_HOUR -> R.string.unit_ml_per_hour
        MeasureUnit.L_PER_HOUR -> R.string.unit_l_per_hour
        MeasureUnit.ML_PER_MINUTE -> R.string.unit_ml_per_minute
        MeasureUnit.L_PER_M3 -> R.string.unit_l_per_m3
        MeasureUnit.MG_PER_KG -> R.string.unit_mg_per_kg
        MeasureUnit.MINUTE_PER_HOUR -> R.string.unit_minute_per_hour
    }
