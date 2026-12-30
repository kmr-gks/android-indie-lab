package jp.androidindielab.watercalc.calc

import jp.androidindielab.watercalc.calc.MeasureUnit.*
import jp.androidindielab.watercalc.calc.StepKind.*
import java.math.BigDecimal

object Calculators {
    private const val OPERATING_HOURS = "operating_hours"
    private const val FLOW = "flow"
    private const val DENSITY = "density"
    private const val STOCK = "stock"
    private const val TARGET = "target"

    private fun field(
        key: String,
        vararg units: MeasureUnit,
        allowZero: Boolean = false,
        maximum: BigDecimal? = null,
        initialText: String = "",
        visibleWhen: (InputState) -> Boolean = { true },
    ) = InputField(key, "field_$key", units.toList(), visibleWhen, initialText, allowZero, maximum)

    private val dailyFields = listOf(
        field(FLOW, M3_PER_DAY, M3_PER_HOUR, L_PER_MINUTE),
        field(OPERATING_HOURS, HOUR_PER_DAY, maximum = hoursPerDay) {
            val unit = it.units[FLOW]
            unit == M3_PER_HOUR || unit == L_PER_MINUTE
        },
    )
    private val volume = field("volume", M3, L)
    private val mlss = field("mlss", MG_PER_L, G_PER_L)

    val pollutantLoad: Calculator = Definition(
        "pollutant_load", listOf(field("concentration", MG_PER_L, G_PER_L, allowZero = true)) + dailyFields,
    ) {
        notices += Notice.TOTAL_LOAD_REPORTING_METHOD
        val concentration = wastewaterConcentration("concentration")
        val flow = dailyFlow()
        finish(load(POLLUTANT_LOAD, concentration, flow))
    }

    private val bodFields = listOf(field("bod", MG_PER_L, G_PER_L, allowZero = true)) + dailyFields + volume

    val bodVolumeLoad: Calculator = Definition("bod_volume_load", bodFields) {
        notices += Notice.INFLUENT_BOD_AND_EXCLUDE_RETURN_SLUDGE
        val concentration = wastewaterConcentration("bod")
        val flow = dailyFlow()
        val capacity = capacityInM3()
        val load = load(BOD_LOAD, concentration, flow)
        finish(step(BOD_VOLUME_LOAD, KG_BOD_PER_M3_DAY, listOf(load), listOf(capacity)))
    }

    val bodMlssLoad: Calculator = Definition("bod_mlss_load", bodFields + mlss) {
        notices += Notice.INFLUENT_BOD_AND_EXCLUDE_RETURN_SLUDGE
        val concentration = wastewaterConcentration("bod")
        val flow = dailyFlow()
        val capacity = capacityInM3()
        val solids = mlss()
        finish(step(BOD_MLSS_LOAD, KG_BOD_PER_KG_MLSS_DAY, listOf(concentration, flow), listOf(solids, capacity)))
    }

    val svi: Calculator = Definition(
        "svi", listOf(field("sv30", ML_PER_L, VOLUME_PERCENT, allowZero = true), mlss),
    ) {
        notices += Notice.SV30_DEFINITION
        val sv30 = values.getValue("sv30")
        val settledVolume = if (sv30.unit == VOLUME_PERCENT) {
            step(SV30_IN_ML_PER_L, ML_PER_L, listOf(sv30, Amount(BigDecimal.TEN)))
        } else sv30
        finish(step(SVI, ML_PER_G, listOf(settledVolume, Amount(thousand)), listOf(mlss())))
    }

    val retentionTime: Calculator = Definition(
        "retention_time", listOf(volume, field(FLOW, M3_PER_DAY, M3_PER_HOUR, L_PER_MINUTE)),
    ) {
        notices += Notice.APPARENT_RETENTION_TIME
        val capacity = capacityInM3()
        val flow = hourlyFlow()
        val numerator = listOf(capacity)
        val days = step(RETENTION_DAYS, DAY, numerator, listOf(flow, Amount(hoursPerDay, HOUR_PER_DAY)))
        finish(step(RETENTION_HOURS, HOUR, numerator, listOf(flow)), days)
    }

    val chemicalDose: Calculator = Definition(
        "chemical_dose",
        listOf(
            field(FLOW, M3_PER_HOUR, L_PER_MINUTE, M3_PER_DAY),
            field("dose_rate", MG_PER_L),
            field("strength", MASS_PERCENT) { it.doseBasis == DoseBasis.ACTIVE_INGREDIENT },
            field(DENSITY, SPECIFIC_GRAVITY),
        ),
        DoseBasis.entries,
    ) {
        notices += listOf(
            requireNotNull(state.doseBasis).dilutionNotice, Notice.CHECK_ACTUAL_STRENGTH_AND_RESIDUAL,
            Notice.CHECK_MIXING_SAFETY,
        )
        val flow = hourlyFlow()
        if (values.getValue(FLOW).unit == M3_PER_DAY) notices += Notice.DOSE_USE_OPERATING_FLOW
        val rate = values.getValue("dose_rate")
        val density = density()
        val dose = if (state.doseBasis == DoseBasis.ACTIVE_INGREDIENT) {
            notices += Notice.ACTIVE_DOSE_EXCLUDES_EXISTING_AND_CONSUMED
            step(
                ACTIVE_DOSE, ML_PER_HOUR, listOf(flow, rate, Amount(hundred)),
                listOf(values.getValue("strength"), density),
            )
        } else {
            step(PRODUCT_DOSE, ML_PER_HOUR, listOf(flow, rate), listOf(density))
        }
        val perMinute = step(DOSE_ML_PER_MINUTE, ML_PER_MINUTE, listOf(dose), listOf(Amount(sixty, MINUTE_PER_HOUR)))
        finish(step(DOSE_L_PER_HOUR, L_PER_HOUR, listOf(dose), listOf(Amount(thousand, ML_PER_L))), perMinute)
    }

    val dilution: Calculator = Definition(
        "dilution",
        listOf(
            field(STOCK, MASS_PERCENT, MG_PER_L, G_PER_L),
            field(DENSITY, SPECIFIC_GRAVITY) { (it.units[STOCK] ?: MASS_PERCENT) == MASS_PERCENT },
            field(TARGET, MG_PER_L),
            field("volume", L, M3),
        ),
    ) {
        notices += listOf(Notice.DILUTE_TO_FINAL_VOLUME, Notice.DILUTION_TARGET_EXAMPLE, Notice.CHECK_MIXING_SAFETY)
        val stock = values.getValue(STOCK)
        val stockMg = if (stock.unit == MASS_PERCENT) {
            step(STOCK_IN_MG_PER_L, MG_PER_L, listOf(stock, Amount(tenThousand), density()))
        } else stockConcentration(stock)
        val target = values.getValue(TARGET)
        if (stockMg.ratio.compareTo(target.quantity().value) <= 0) {
            CalculationResult.Invalid(
                mapOf(TARGET to InputError(InputErrorKind.TARGET_NOT_BELOW_STOCK, stockMg.ratio.decimal())),
            )
        } else {
            val volume = values.getValue("volume")
            val liters = if (volume.unit == M3) {
                step(CAPACITY_IN_L, L, listOf(volume, Amount(thousand, L_PER_M3)))
            } else volume
            val numerator = listOf(liters, target)
            val denominator = listOf(stockMg)
            val stockMl = step(DILUTION_ML, ML, numerator + Amount(thousand, ML_PER_L), denominator)
            val stockLiters = step(DILUTION_L, L, numerator, denominator)
            // The target is strictly below the stock concentration, so the actual volumes differ.
            if (NumberFormat.format(stockLiters.quantity().value) == NumberFormat.format(liters.quantity().value)) {
                notices += Notice.ROUNDED_STOCK_VOLUME
            }
            finish(stockLiters, stockMl)
        }
    }

    val concentrationConversion: Calculator = Definition(
        "concentration_conversion",
        listOf(field("value", MASS_PERCENT, PPM, MG_PER_L, G_PER_L, allowZero = true), field(DENSITY, G_PER_ML, initialText = "1")),
    ) {
        notices += listOf(Notice.PPM_IS_MASS_RATIO, Notice.USE_ACTUAL_DENSITY_FOR_CONCENTRATED_SOLUTIONS)
        val input = values.getValue("value")
        val density = density()
        val ppmFactors = when (input.unit) {
            MASS_PERCENT -> listOf(input, Amount(tenThousand))
            G_PER_L -> listOf(input, Amount(thousand))
            else -> listOf(input)
        }
        val volumeBased = input.unit == MG_PER_L || input.unit == G_PER_L
        val ppmDivisors = if (volumeBased) listOf(density) else emptyList()
        val ppm = quotient(ppmFactors, ppmDivisors, PPM)
        if (ppm.ratio.compareTo(million) > 0) {
            CalculationResult.Invalid(mapOf("value" to InputError(InputErrorKind.MASS_PERCENT_ABOVE_MAXIMUM, hundred)))
        } else {
            val mgFactors = if (volumeBased) ppmFactors else ppmFactors + density
            val conversions = listOf(PPM, MASS_PERCENT, MG_PER_L, G_PER_L).filterNot { it == input.unit }
            // Add the primary conversion last while retaining the specified output order.
            val outputs = (conversions.drop(1) + conversions.first()).map { unit ->
                when (unit) {
                    PPM -> step(TO_PPM, unit, ppmFactors, ppmDivisors)
                    MASS_PERCENT -> step(TO_MASS_PERCENT, unit, ppmFactors, ppmDivisors + Amount(tenThousand))
                    MG_PER_L -> step(TO_MG_PER_L, unit, mgFactors)
                    G_PER_L -> step(TO_G_PER_L, unit, mgFactors, listOf(Amount(thousand)))
                    else -> error("Unsupported concentration unit")
                }
            }
            finish(outputs.last(), *outputs.dropLast(1).toTypedArray())
        }
    }

    val all: List<Calculator> = listOf(
        pollutantLoad, bodVolumeLoad, bodMlssLoad, svi, retentionTime, chemicalDose, dilution, concentrationConversion,
    )
}

private class Definition(
    override val id: String,
    override val fields: List<InputField>,
    override val doseBases: List<DoseBasis> = emptyList(),
    private val compute: Trace.() -> CalculationResult,
) : Calculator {
    override val formulaVersion = 1

    override fun calculate(state: InputState): CalculationResult {
        val errors = mutableMapOf<String, InputError>()
        val values = mutableMapOf<String, Amount>()
        if (doseBases.isNotEmpty() && state.doseBasis == null) {
            errors["dose_basis"] = InputError(InputErrorKind.DOSE_BASIS_REQUIRED)
        }
        for (field in fields.filter { it.visibleWhen(state) }) {
            val unit = state.units[field.key] ?: field.units.first()
            if (unit !in field.units) {
                errors[field.key] = InputError(InputErrorKind.INVALID_UNIT)
                continue
            }
            val maximum = when (unit) {
                ML_PER_L -> thousand
                VOLUME_PERCENT, MASS_PERCENT -> hundred
                else -> field.maximum
            }
            when (val parsed = NumberInput.parse(state.values[field.key] ?: field.initialText, field.allowZero, maximum)) {
                is NumberInput.Parsed.Valid -> values[field.key] = Amount(parsed.value, unit)
                is NumberInput.Parsed.Invalid -> errors[field.key] = parsed.error
            }
        }
        if (errors.isNotEmpty()) return CalculationResult.Invalid(errors)
        return Trace(state, values).compute()
    }
}

private class Trace(val state: InputState, val values: Map<String, Amount>) {
    private val steps = mutableListOf<Step>()
    private val warnings = mutableListOf<InputWarning>()
    val notices = mutableListOf(Notice.REFERENCE_VALUES)

    fun finish(primary: Amount, vararg secondary: Amount) = CalculationResult.Success(
        (listOf(primary) + secondary).map { Output(it.quantity()) }, steps.toList(), warnings.toList(), notices.toList(),
    )

    fun quotient(numerator: List<Amount>, denominator: List<Amount>, unit: MeasureUnit): Amount {
        val product = numerator.fold(Ratio(BigDecimal.ONE)) { ratio, amount -> ratio * amount.ratio }
        val result = denominator.fold(product) { ratio, amount -> ratio / amount.ratio }
        return Amount(result, unit)
    }

    fun step(
        kind: StepKind,
        unit: MeasureUnit,
        numerator: List<Amount>,
        denominator: List<Amount> = emptyList(),
    ): Amount {
        val result = quotient(numerator, denominator, unit)
        val top = numerator.map(Amount::quantity)
        val bottom = denominator.map(Amount::quantity)
        val quantity = result.quantity()
        val displayedProduct = top.fold(BigDecimal.ONE) { p, q -> p.multiply(NumberFormat.round(q.value)) }
        val displayedDivisor = bottom.fold(BigDecimal.ONE) { p, q -> p.multiply(NumberFormat.round(q.value)) }
        val displayedResult = NumberFormat.round(quantity.value)
        val exactDisplay = result.ratio.compareTo(displayedResult) == 0 &&
            displayedProduct.compareTo(displayedResult.multiply(displayedDivisor)) == 0
        val relation = if (exactDisplay) Relation.EQUAL else Relation.APPROXIMATE
        steps += Step(kind, top, bottom, quantity, relation)
        return result
    }

    fun stockConcentration(stock: Amount): Amount {
        val concentration = inMgPerL(stock)
        if (concentration.ratio.compareTo(BigDecimal("2000000")) > 0) {
            warnings += InputWarning(WarningKind.STOCK_ABOVE_RANGE, "stock", concentration.quantity())
        }
        return concentration
    }

    fun wastewaterConcentration(key: String): Amount {
        val concentration = inMgPerL(values.getValue(key))
        if (concentration.ratio.compareTo(BigDecimal("50000")) > 0) {
            warnings += InputWarning(WarningKind.CONCENTRATION_ABOVE_RANGE, key, concentration.quantity())
        }
        return concentration
    }

    fun mlss(): Amount {
        val mlss = inMgPerL(values.getValue("mlss"))
        if (mlss.ratio.compareTo(BigDecimal("500")) < 0 || mlss.ratio.compareTo(BigDecimal("20000")) > 0) {
            warnings += InputWarning(WarningKind.MLSS_OUTSIDE_RANGE, "mlss", mlss.quantity())
        }
        return mlss
    }

    fun inMgPerL(input: Amount): Amount =
        if (input.unit == G_PER_L) step(CONCENTRATION_IN_MG_PER_L, MG_PER_L, listOf(input, Amount(thousand)))
        else input

    fun density(): Amount {
        val density = values.getValue("density")
        if (density.ratio.compareTo(BigDecimal("0.8")) < 0 || density.ratio.compareTo(BigDecimal("2.0")) > 0) {
            warnings += InputWarning(WarningKind.DENSITY_OUTSIDE_RANGE, "density", density.quantity())
        }
        return density
    }

    fun dailyFlow(): Amount {
        val flow = values.getValue("flow")
        if (flow.unit == M3_PER_DAY) return flow
        val hours = values.getValue("operating_hours")
        return if (flow.unit == M3_PER_HOUR) step(DAILY_FLOW, M3_PER_DAY, listOf(flow, hours))
        else step(
            DAILY_FLOW, M3_PER_DAY, listOf(flow, Amount(sixty, MINUTE_PER_HOUR), hours),
            listOf(Amount(thousand, L_PER_M3)),
        )
    }

    fun hourlyFlow(): Amount {
        val flow = values.getValue("flow")
        return when (flow.unit) {
            M3_PER_HOUR -> flow
            M3_PER_DAY -> {
                notices += Notice.DAILY_FLOW_AVERAGE
                step(HOURLY_FLOW, M3_PER_HOUR, listOf(flow), listOf(Amount(hoursPerDay, HOUR_PER_DAY)))
            }
            else -> step(
                HOURLY_FLOW, M3_PER_HOUR, listOf(flow, Amount(sixty, MINUTE_PER_HOUR)),
                listOf(Amount(thousand, L_PER_M3)),
            )
        }
    }

    fun capacityInM3(): Amount {
        val capacity = values.getValue("volume")
        return if (capacity.unit == L) step(CAPACITY_IN_M3, M3, listOf(capacity), listOf(Amount(thousand, L_PER_M3)))
        else capacity
    }

    fun load(kind: StepKind, concentration: Amount, flow: Amount) = step(
        kind, KG_PER_DAY, listOf(concentration, flow, Amount(thousand, L_PER_M3)), listOf(Amount(million, MG_PER_KG)),
    )
}
