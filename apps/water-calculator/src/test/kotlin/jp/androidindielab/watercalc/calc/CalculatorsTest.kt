package jp.androidindielab.watercalc.calc

import jp.androidindielab.watercalc.calc.Calculators.bodMlssLoad
import jp.androidindielab.watercalc.calc.Calculators.bodVolumeLoad
import jp.androidindielab.watercalc.calc.Calculators.chemicalDose
import jp.androidindielab.watercalc.calc.Calculators.concentrationConversion
import jp.androidindielab.watercalc.calc.Calculators.dilution
import jp.androidindielab.watercalc.calc.Calculators.pollutantLoad
import jp.androidindielab.watercalc.calc.Calculators.retentionTime
import jp.androidindielab.watercalc.calc.Calculators.svi
import jp.androidindielab.watercalc.calc.MeasureUnit.*
import java.math.RoundingMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CalculatorsTest {
    @Test fun pollutantLoadExamples1To4() {
        expect(pollutantLoad, load("200", "100"), "20" to KG_PER_DAY)
        expect(pollutantLoad, load("180", "2,000"), "360" to KG_PER_DAY)
        expect(pollutantLoad, load("250", "12.5", M3_PER_HOUR, "8"), "25" to KG_PER_DAY)
        expect(pollutantLoad, load("40", "80", L_PER_MINUTE, "24"), "4.608" to KG_PER_DAY)
    }

    @Test fun bodVolumeLoadExamples5And6() {
        expect(bodVolumeLoad, bod("200", "100", "50"), "0.4" to KG_BOD_PER_M3_DAY)
        expect(bodVolumeLoad, bod("180", "2,000", "1,200"), "0.3" to KG_BOD_PER_M3_DAY)
    }

    @Test fun bodMlssLoadExamples7And8() {
        expect(bodMlssLoad, bod("200", "100", "50", "2,000"), "0.2" to KG_BOD_PER_KG_MLSS_DAY)
        val grams = bod("180", "2,000", "1,200", "3").copy(units = mapOf("mlss" to G_PER_L))
        expect(bodMlssLoad, grams, "0.1" to KG_BOD_PER_KG_MLSS_DAY)
    }

    @Test fun sviExamples9And10() {
        expect(svi, settling("200", "2,000"), "100" to ML_PER_G)
        expect(svi, settling("30", "3,000", VOLUME_PERCENT), "100" to ML_PER_G)
    }

    @Test fun retentionExamples11And12() {
        expect(retentionTime, retention("1,200", "4,800"), "6" to HOUR, "0.25" to DAY)
        expect(retentionTime, retention("50", "100"), "12" to HOUR, "0.5" to DAY)
        assertEquals("12", primary(retentionTime, retention("50", "100")).value.stripTrailingZeros().toPlainString())
    }

    @Test fun chemicalDoseExamples13To15() {
        expect(chemicalDose, dose("1", "1"), "0.006944" to L_PER_HOUR, "0.1157" to ML_PER_MINUTE)
        expect(chemicalDose, dose("10", "10"), "0.6944" to L_PER_HOUR, "11.57" to ML_PER_MINUTE)
        expect(
            chemicalDose, dose("25", "60", basis = DoseBasis.PRODUCT),
            "1.25" to L_PER_HOUR, "20.83" to ML_PER_MINUTE,
        )
    }

    @Test fun dilutionExamples16And17() {
        expect(dilution, dilutionInput("6", "200", "10", MASS_PERCENT), "0.0303" to L, "30.3" to ML)
        expect(dilution, dilutionInput("5,000", "100", "20", MG_PER_L), "0.4" to L, "400" to ML)
    }

    @Test fun concentrationExamples18And19() {
        expect(
            concentrationConversion, conversion("12", MASS_PERCENT, "1.16"),
            "120,000" to PPM, "139,200" to MG_PER_L, "139.2" to G_PER_L,
        )
        expect(
            concentrationConversion, conversion("50", MG_PER_L),
            "50" to PPM, "0.005" to MASS_PERCENT, "0.05" to G_PER_L,
        )
    }

    @Test fun tceqAttachment4LiquidWeightExample() {
        val input = dose("227.1", "30", basis = DoseBasis.PRODUCT, density = "1.33")
        val output = success(chemicalDose, input).outputs.single { it.quantity.unit == ML_PER_MINUTE }
        assertEquals("85".toBigDecimal(), output.quantity.value.setScale(0, RoundingMode.HALF_UP))
    }

    @Test fun tceqAttachment3LiquidAndDryWeightExample() {
        for ((basis, expectedGpm) in listOf(DoseBasis.PRODUCT to "0.09", DoseBasis.ACTIVE_INGREDIENT to "0.18")) {
            val input = dose("454.2", "60", basis = basis, strength = "50", density = "1.34")
            val output = success(chemicalDose, input).outputs.single { it.quantity.unit == ML_PER_MINUTE }
            // TCEQ uses 3,785 mL per US gallon. Round directly to the table's precision.
            val actualGpm = output.quantity.value.divide("3785".toBigDecimal(), 2, RoundingMode.HALF_UP)
            assertEquals(basis.name, expectedGpm.toBigDecimal(), actualGpm)
        }
    }

    @Test fun viuSeawaterConcentrationExample() {
        val input = conversion("1.00", MG_PER_L, "1.035")
        val output = success(concentrationConversion, input).outputs.single { it.quantity.unit == PPM }
        assertEquals("0.966".toBigDecimal(), output.quantity.value.setScale(3, RoundingMode.HALF_UP))
    }

    @Test fun aktioPacFeedRateTableExample() {
        val input = dose("20", "100", basis = DoseBasis.PRODUCT, density = "1.2")
        val output = success(chemicalDose, input).outputs.single { it.quantity.unit == ML_PER_MINUTE }
        assertEquals("27.8".toBigDecimal(), output.quantity.value.setScale(1, RoundingMode.HALF_UP))
    }

    @Test fun equivalentUnitsPreserveExactLoadAndSviResults() {
        val base = load("200", "144")
        val alternative = load("0.2", "100", L_PER_MINUTE, "24").let {
            it.copy(units = it.units + ("concentration" to G_PER_L))
        }
        assertSameValue(primary(pollutantLoad, base), primary(pollutantLoad, alternative))

        val bodBase = bod("200", "144", "50", "2,000")
        val bodAlternative = InputState(
            bod("0.2", "12", "50,000", "2").values + ("operating_hours" to "12"),
            mapOf("bod" to G_PER_L, "flow" to M3_PER_HOUR, "volume" to L, "mlss" to G_PER_L),
        )
        for (calculator in listOf(bodVolumeLoad, bodMlssLoad)) {
            assertSameValue(primary(calculator, bodBase), primary(calculator, bodAlternative))
        }
        val sviAlternative = settling("20", "2", VOLUME_PERCENT).let { it.copy(units = it.units + ("mlss" to G_PER_L)) }
        assertSameValue(primary(svi, settling("200", "2,000")), primary(svi, sviAlternative))
    }

    @Test fun equivalentFlowAndVolumeUnitsPreserveRetentionAndDoseResults() {
        val base = retention("12", "144")
        val alternative = InputState(mapOf("volume" to "12,000", "flow" to "100"), mapOf("volume" to L, "flow" to L_PER_MINUTE))
        for (state in listOf(alternative, retention("12", "6", M3_PER_HOUR))) {
            assertSameOutputs(retentionTime, base, state)
        }
        for (basis in DoseBasis.entries) {
            val doseBase = dose("6", "10", basis = basis)
            for ((flow, unit) in listOf("144" to M3_PER_DAY, "100" to L_PER_MINUTE)) {
                assertSameOutputs(chemicalDose, doseBase, doseBase.copy(
                    values = doseBase.values + ("flow" to flow),
                    units = mapOf("flow" to unit),
                ))
            }
        }
    }

    @Test fun equivalentDilutionAndConcentrationUnitsPreserveResults() {
        val base = dilutionInput("6", "200", "10", MASS_PERCENT)
        for ((stock, unit) in listOf("66,000" to MG_PER_L, "66" to G_PER_L)) {
            val alternative = dilutionInput(stock, "200", "0.01", unit)
            assertSameOutputs(dilution, base, alternative.copy(units = alternative.units + ("volume" to M3)))
        }

        val equivalents = mapOf(MASS_PERCENT to "12", PPM to "120000", MG_PER_L to "139200", G_PER_L to "139.2")
        for ((source, input) in equivalents) {
            val outputs = success(concentrationConversion, conversion(input, source, "1.16")).outputs
            assertEquals(equivalents.keys - source, outputs.map { it.quantity.unit }.toSet())
            for ((quantity) in outputs) {
                assertEquals(0, equivalents.getValue(requireNotNull(quantity.unit)).toBigDecimal().compareTo(quantity.value))
            }
        }
    }

    @Test fun hiddenInputsAreNeitherValidatedNorUsed() {
        val invalid = "1e-3"
        val daily = load("200", "100")
        assertSameOutputs(pollutantLoad, daily, daily.copy(
            values = daily.values + ("operating_hours" to invalid),
            units = daily.units + ("operating_hours" to MASS_PERCENT),
        ))
        val product = dose("25", "60", basis = DoseBasis.PRODUCT)
        assertSameOutputs(chemicalDose, product, product.copy(
            values = product.values + ("strength" to invalid),
            units = product.units + ("strength" to G_PER_L),
        ))
        val stock = dilutionInput("5", "100", "20", G_PER_L)
        assertSameOutputs(dilution, stock, stock.copy(
            values = stock.values + ("density" to invalid),
            units = stock.units + ("density" to L),
        ))
    }

    @Test fun zeroIsAcceptedOnlyForTheSpecifiedFields() {
        expect(pollutantLoad, load("0", "100"), "0" to KG_PER_DAY)
        expect(bodVolumeLoad, bod("0", "100", "50"), "0" to KG_BOD_PER_M3_DAY)
        expect(bodMlssLoad, bod("0", "100", "50", "2,000"), "0" to KG_BOD_PER_KG_MLSS_DAY)
        expect(svi, settling("0", "2,000"), "0" to ML_PER_G)
        expect(concentrationConversion, conversion("0", PPM), "0" to MASS_PERCENT, "0" to MG_PER_L, "0" to G_PER_L)
        assertError(pollutantLoad, load("1", "0"), "flow", InputErrorKind.ZERO)
        assertError(bodVolumeLoad, bod("1", "1", "0"), "volume", InputErrorKind.ZERO)
        assertError(svi, settling("1", "0"), "mlss", InputErrorKind.ZERO)
        assertError(chemicalDose, dose("1", "0"), "dose_rate", InputErrorKind.ZERO)
        for ((key, calculator, state) in listOf(
            Triple("density", chemicalDose, dose("1", "1")),
            Triple("strength", chemicalDose, dose("1", "1")),
            Triple("target", dilution, dilutionInput("6", "200", "1", MASS_PERCENT)),
            Triple("stock", dilution, dilutionInput("6", "200", "1", MASS_PERCENT)),
            Triple("operating_hours", pollutantLoad, load("1", "1", M3_PER_HOUR, "1")),
        )) {
            assertError(calculator, state.copy(values = state.values + (key to "0")), key, InputErrorKind.ZERO)
        }
    }

    @Test fun checkedInputBoundariesAndRequiredBasis() {
        val hourly = load("1", "1", M3_PER_HOUR)
        assertError(pollutantLoad, hourly, "operating_hours", InputErrorKind.REQUIRED)
        assertError(pollutantLoad, load("1", "1", M3_PER_HOUR, "24.000000001"), "operating_hours", InputErrorKind.ABOVE_MAXIMUM)
        expect(pollutantLoad, load("1", "1", M3_PER_HOUR, ".000000000001"), "0.000000000000001" to KG_PER_DAY)
        expect(svi, settling("1,000", "2,000"), "500" to ML_PER_G)
        expect(svi, settling("100", "2,000", VOLUME_PERCENT), "500" to ML_PER_G)
        assertError(svi, settling("1000.0001", "2,000"), "sv30", InputErrorKind.ABOVE_MAXIMUM)
        assertError(svi, settling("100.0001", "2,000", VOLUME_PERCENT), "sv30", InputErrorKind.ABOVE_MAXIMUM)

        val active = dose("1", "1")
        assertError(chemicalDose, active.copy(doseBasis = null), "dose_basis", InputErrorKind.DOSE_BASIS_REQUIRED)
        assertError(chemicalDose, active.copy(values = active.values - "density"), "density", InputErrorKind.REQUIRED)
        assertError(chemicalDose, active.copy(values = active.values - "strength"), "strength", InputErrorKind.REQUIRED)
        assertError(chemicalDose, active.copy(values = active.values + ("strength" to "100.001")), "strength", InputErrorKind.ABOVE_MAXIMUM)
        assertEquals("0.0008333", NumberFormat.format(primary(
            chemicalDose, active.copy(values = active.values + ("strength" to "100")),
        ).value))

        assertError(dilution, dilutionInput("100.001", "100", "1", MASS_PERCENT), "stock", InputErrorKind.ABOVE_MAXIMUM)
        expect(dilution, dilutionInput("100", "100", "1", MASS_PERCENT), "0.00009091" to L, "0.09091" to ML)
        for (target in listOf("1000", "1000.0001")) {
            assertError(dilution, dilutionInput("1", target, "1", G_PER_L), "target", InputErrorKind.TARGET_NOT_BELOW_STOCK)
        }
        expect(dilution, dilutionInput("1", "999.999999999", "1", G_PER_L), "1" to L, "1,000" to ML)
        expect(concentrationConversion, conversion("100", MASS_PERCENT), "1,000,000" to PPM, "1,000,000" to MG_PER_L, "1,000" to G_PER_L)
        expect(concentrationConversion, conversion("1,000,000", PPM), "100" to MASS_PERCENT, "1,000,000" to MG_PER_L, "1,000" to G_PER_L)
        assertError(concentrationConversion, conversion("100.000000001", MASS_PERCENT), "value", InputErrorKind.ABOVE_MAXIMUM)
        for ((value, unit) in listOf("1000000.00001" to PPM, "1000000.00001" to MG_PER_L, "1000.00000001" to G_PER_L)) {
            assertError(concentrationConversion, conversion(value, unit), "value", InputErrorKind.MASS_PERCENT_ABOVE_MAXIMUM)
        }
    }

    @Test fun warningsUseUnroundedConvertedValuesAndDoNotPreventCalculation() {
        val expectedMlss = mapOf("0.49999999" to true, "0.5" to false, "20" to false, "20.00000001" to true)
        for ((input, warn) in expectedMlss) {
            val state = settling("100", input).copy(units = mapOf("mlss" to G_PER_L))
            assertWarning(svi, state, WarningKind.MLSS_OUTSIDE_RANGE, warn)
        }
        for ((input, warn) in mapOf("50" to false, "50.00001" to true)) {
            val state = load(input, "1").let { it.copy(units = it.units + ("concentration" to G_PER_L)) }
            assertWarning(pollutantLoad, state, WarningKind.CONCENTRATION_ABOVE_RANGE, warn)
            val bodState = bod(input, "1", "1", "2,000").copy(units = mapOf("bod" to G_PER_L))
            assertWarning(bodVolumeLoad, bodState, WarningKind.CONCENTRATION_ABOVE_RANGE, warn)
            assertWarning(bodMlssLoad, bodState, WarningKind.CONCENTRATION_ABOVE_RANGE, warn)
        }
        for ((input, warn) in mapOf("0.79999" to true, "0.8" to false, "2.0" to false, "2.00001" to true)) {
            assertWarning(concentrationConversion, conversion("50", MG_PER_L, input), WarningKind.DENSITY_OUTSIDE_RANGE, warn)
        }
        assertTrue(Notice.DAILY_FLOW_AVERAGE in success(retentionTime, retention("1", "1")).notices)
        val dailyDose = dose("1", "1").copy(units = mapOf("flow" to M3_PER_DAY))
        assertTrue(Notice.DOSE_USE_OPERATING_FLOW in success(chemicalDose, dailyDose).notices)
        assertFalse(Notice.DAILY_FLOW_AVERAGE in success(pollutantLoad, load("200", "100")).notices)
    }

    @Test fun dilutionDoesNotWarnAboutStockOrTargetConcentration() {
        for ((stock, unit) in listOf("6" to MASS_PERCENT, "66000" to MG_PER_L, "66" to G_PER_L)) {
            val state = dilutionInput(stock, "60000", "10", unit)
            assertWarning(dilution, state, WarningKind.CONCENTRATION_ABOVE_RANGE, false)
        }
    }

    @Test fun concentrationConversionDoesNotWarnAboutHighConcentration() {
        val equivalentInputs = listOf("12" to MASS_PERCENT, "120000" to PPM, "139200" to MG_PER_L, "139.2" to G_PER_L)
        for ((input, unit) in equivalentInputs) {
            val state = conversion(input, unit, "1.16")
            assertWarning(concentrationConversion, state, WarningKind.CONCENTRATION_ABOVE_RANGE, false)
        }
    }

    @Test fun intermediateRoundingIsOnlyForDisplay() {
        val roundedFlow = load("50000", "12.34567", M3_PER_HOUR, "8")
        val result = expect(pollutantLoad, roundedFlow, "4,938" to KG_PER_DAY)
        assertEquals(0, "4938.268".toBigDecimal().compareTo(result.outputs.first().quantity.value))
        assertEquals(Relation.APPROXIMATE, result.steps.first().relation)
        assertEquals(Relation.APPROXIMATE, result.steps.last().relation)

        val retention = success(retentionTime, retention("50", "100"))
        assertEquals("4.166666666666666666666666666666667", retention.steps.first().result.value.toPlainString())
        assertEquals(Relation.APPROXIMATE, retention.steps.last().relation)
        val exact = expect(pollutantLoad, load("200", "100"), "20" to KG_PER_DAY)
        assertEquals(Relation.EQUAL, exact.steps.last().relation)

        val unrounded = expect(chemicalDose, dose("10", "10"), "0.6944" to L_PER_HOUR, "11.57" to ML_PER_MINUTE)
        assertEquals("0.6944444444444444444444444444444444", unrounded.outputs.first().quantity.value.toPlainString())
    }

    private fun expect(calculator: Calculator, input: InputState, vararg expected: Pair<String, MeasureUnit>): CalculationResult.Success {
        val result = success(calculator, input)
        assertEquals(expected.toList(), result.outputs.map { (q) -> NumberFormat.format(q.value) to q.unit })
        return result
    }

    private fun success(calculator: Calculator, input: InputState): CalculationResult.Success {
        val result = calculator.calculate(input)
        assertTrue("${calculator.id}: $result", result is CalculationResult.Success)
        result as CalculationResult.Success
        assertSameValue(result.outputs.first().quantity, result.steps.last().result)
        assertEquals(
            NumberFormat.format(result.outputs.first().quantity.value),
            NumberFormat.format(result.steps.last().result.value),
        )
        return result
    }

    private fun assertError(calculator: Calculator, input: InputState, field: String, kind: InputErrorKind) {
        val result = calculator.calculate(input)
        assertTrue("${calculator.id}: $result", result is CalculationResult.Invalid)
        assertEquals(kind, (result as CalculationResult.Invalid).errors[field]?.kind)
    }

    private fun assertWarning(calculator: Calculator, state: InputState, kind: WarningKind, expected: Boolean) {
        assertEquals(expected, success(calculator, state).warnings.any { it.kind == kind })
    }

    private fun primary(calculator: Calculator, state: InputState) = success(calculator, state).outputs.first().quantity

    private fun assertSameOutputs(calculator: Calculator, first: InputState, second: InputState) {
        val expected = success(calculator, first).outputs
        val actual = success(calculator, second).outputs
        assertEquals(expected.size, actual.size)
        expected.zip(actual).forEach { (left, right) -> assertSameValue(left.quantity, right.quantity) }
    }

    private fun assertSameValue(expected: Quantity, actual: Quantity) {
        assertEquals(expected.unit, actual.unit)
        assertEquals(0, expected.value.compareTo(actual.value))
    }

    private fun load(concentration: String, flow: String, flowUnit: MeasureUnit = M3_PER_DAY, hours: String = "") =
        InputState(mapOf("concentration" to concentration, "flow" to flow, "operating_hours" to hours), mapOf("flow" to flowUnit))

    private fun bod(bod: String, flow: String, volume: String, mlss: String = "") =
        InputState(mapOf("bod" to bod, "flow" to flow, "volume" to volume, "mlss" to mlss))

    private fun settling(sv30: String, mlss: String, unit: MeasureUnit = ML_PER_L) =
        InputState(mapOf("sv30" to sv30, "mlss" to mlss), mapOf("sv30" to unit))

    private fun retention(volume: String, flow: String, unit: MeasureUnit = M3_PER_DAY) =
        InputState(mapOf("volume" to volume, "flow" to flow), mapOf("flow" to unit))

    private fun dose(
        flow: String,
        rate: String,
        basis: DoseBasis = DoseBasis.ACTIVE_INGREDIENT,
        strength: String = "12",
        density: String = "1.2",
    ) = InputState(
        mapOf("flow" to flow, "dose_rate" to rate, "strength" to strength, "density" to density),
        units = mapOf("flow" to M3_PER_HOUR),
        doseBasis = basis,
    )

    private fun dilutionInput(stock: String, target: String, volume: String, unit: MeasureUnit) =
        InputState(mapOf("stock" to stock, "density" to "1.1", "target" to target, "volume" to volume), mapOf("stock" to unit))

    private fun conversion(value: String, unit: MeasureUnit, density: String = "1") =
        InputState(mapOf("value" to value, "density" to density), mapOf("value" to unit))
}
