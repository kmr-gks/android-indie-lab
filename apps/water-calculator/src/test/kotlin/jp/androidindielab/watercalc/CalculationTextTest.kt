package jp.androidindielab.watercalc

import jp.androidindielab.watercalc.calc.CalculationResult
import jp.androidindielab.watercalc.calc.Calculators
import jp.androidindielab.watercalc.calc.DoseBasis
import jp.androidindielab.watercalc.calc.InputError
import jp.androidindielab.watercalc.calc.InputErrorKind
import jp.androidindielab.watercalc.calc.InputState
import jp.androidindielab.watercalc.calc.MeasureUnit
import java.io.File
import java.math.BigDecimal
import java.util.Locale
import javax.xml.parsers.DocumentBuilderFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element

class CalculationTextTest {
    private val text = CalculationText(resources)

    @Test fun equalRoundedLitersAreExplainedOnlyWhenNeeded() {
        val content = content("dilution")
        for (target in listOf("999.96", "999")) {
            val state = InputState(mapOf("stock" to "1", "target" to target, "volume" to "1"),
                mapOf("stock" to MeasureUnit.G_PER_L))
            val shared = text.share(content, state, success(content, state), "12:00")
            assertEquals(target == "999.96", shared.contains("四捨五入で同じ表示"))
        }
    }

    @Test fun shareUsesHourlyFlowLabel() {
        val content = content("bod_volume_load")
        val state = InputState(mapOf("bod" to "200", "flow" to "12.5", "operating_hours" to "8", "volume" to "50"),
            mapOf("flow" to MeasureUnit.M3_PER_HOUR))
        val shared = text.share(content, state, success(content, state), "12:00")
        assertTrue(shared.contains("流入水量 12.5 m³/h"))
        assertFalse(shared.contains("1日の流入水量"))
    }

    @Test fun referenceLabelsEachDoseFormula() {
        assertEquals(listOf(R.string.basis_active_ingredient, R.string.formula_active_dose,
            R.string.basis_product, R.string.formula_product_dose, R.string.formula_dose_units),
            content("chemical_dose").formulas())
    }

    @Test fun stockLimitIsExclusiveInBothUnits() {
        val content = content("dilution")
        for ((unit, limit) in listOf(MeasureUnit.G_PER_L to 2000, MeasureUnit.MG_PER_L to 2000000)) {
            for (stock in limit..limit + 1) {
                val state = InputState(mapOf("stock" to "$stock", "target" to "1", "volume" to "1"), mapOf("stock" to unit))
                val shared = text.share(content, state, success(content, state), "12:00")
                assertEquals(stock > limit, shared.contains("入力確認の上限は2,000,000 mg/L"))
            }
        }
    }

    @Test fun dilutedProductUsesItsMassFractionInTheInjectedSolution() {
        val content = content("chemical_dose")
        val product = InputState(
            values = mapOf("flow" to "20", "dose_rate" to "100", "density" to "1.02", "strength" to "11.76470588"),
            doseBasis = DoseBasis.PRODUCT,
        )
        val gravity = content.calculator.fields.single { it.key == "density" }
        val hint = R.string.notice_diluted_product
        assertEquals(hint, content.fieldHelp(gravity, product).last())
        val notices = success(content, product).notices.map { it.text }
        assertTrue(hint in notices)
        assertFalse(R.string.notice_use_diluted_strength_and_density in notices)
        val active = product.copy(doseBasis = DoseBasis.ACTIVE_INGREDIENT)
        assertEquals(R.string.notice_use_diluted_strength_and_density, content.fieldHelp(gravity, active).last())
        assertEquals("277.8 mL/min", text.output(success(content, active).outputs.last().quantity))
    }

    @Test fun volumeLoadMatchesTheDisplayExample() {
        val content = content("bod_volume_load")
        val state = InputState(
            values = mapOf("bod" to "200", "flow" to "12.5", "operating_hours" to "8", "volume" to "50"),
            units = mapOf("flow" to MeasureUnit.M3_PER_HOUR),
        )
        val result = success(content, state)

        assertEquals(listOf(
            "BOD容積負荷 ＝ BOD × 水量 ÷ 1000 ÷ 容量",
            "水量 12.5 m³/h × 8 h/日 ＝ 100 m³/日",
            "BOD負荷 200 mg/L × 100 m³/日 × 1,000 L/m³ ÷ 1,000,000 mg/kg ＝ 20 kg/日",
            "20 kg/日 ÷ 50 m³ ＝ 0.4 kg-BOD/(m³・日)",
        ), text.steps(content, state, result))
    }

    @Test fun roundedValuesUseApproximationAndPrimaryOutputMatchesLastStep() {
        val content = content("chemical_dose")
        val state = InputState(
            values = mapOf("flow" to "1", "dose_rate" to "1", "strength" to "12", "density" to "1.2"),
            doseBasis = DoseBasis.ACTIVE_INGREDIENT,
        )
        val result = success(content, state)
        val steps = text.steps(content, state, result)
        assertTrue(steps.contains("有効成分基準の注入量 1 m³/h × 1 mg/L × 100 ÷ (12 × 1.2 g/mL) ≒ 6.944 mL/h"))
        assertEquals("6.944 mL/h ÷ 1,000 mL/L ≒ 0.006944 L/h", steps.last())
        assertEquals("0.006944 L/h", text.output(result.outputs.first().quantity))
    }

    @Test fun shareUsesEnteredValuesAndOmitsHiddenFields() {
        val content = content("chemical_dose")
        val state = InputState(
            values = mapOf("flow" to "25.0000", "dose_rate" to "60", "strength" to "unused", "density" to "1.2"),
            doseBasis = DoseBasis.PRODUCT,
        )
        val shared = text.share(content, state, success(content, state), "2026/12/25 13:30:00 JST")

        assertTrue(shared.startsWith("薬品注入量\n\n入力値\n流量 25.0000 m³/h"))
        assertTrue(shared.contains("注入率の基準 製品（薬液）として\n\n結果\n1.25 L/h\n20.83 mL/min\n\n途中式"))
        assertTrue(shared.endsWith("計算日時 2026/12/25 13:30:00 JST\n\n$MIXING_SAFETY\n\n$REFERENCE_VALUES"))
        assertFalse(shared.contains("unused"))
        assertFalse(shared.contains("有効成分基準の注入量"))
    }

    @Test fun dilutionWithVolumeBasedStockDoesNotNeedDensity() {
        val content = content("dilution")
        val state = InputState(
            values = mapOf("stock" to "5", "density" to "unused", "target" to "100", "volume" to "20"),
            units = mapOf("stock" to MeasureUnit.G_PER_L),
        )
        val result = success(content, state)
        assertFalse(text.steps(content, state, result).any { it.startsWith("原液の濃度（mg/L）") })
        assertTrue(text.steps(content, state, result).contains("濃度の換算 5 g/L × 1,000 ＝ 5,000 mg/L"))
        val shared = text.share(content, state, result, "12:00")
        assertTrue(shared.endsWith("計算日時 12:00\n\n$MIXING_SAFETY\n\n$REFERENCE_VALUES"))
        assertFalse(shared.contains("unused"))
    }

    @Test fun shareIncludesAllInputWarningsAndTheirScope() {
        val content = content("bod_mlss_load")
        val state = InputState(values = mapOf("bod" to "50,000.40", "flow" to "100", "volume" to "50", "mlss" to "499.96"))
        val shared = text.share(content, state, success(content, state), "12:00")

        assertEquals(
            listOf(
                "入力値と単位を確認してください",
                "流入BOD 50,000.4 mg/L（入力確認の上限は50,000 mg/L）",
                "MLSS 499.96 mg/L（入力確認の目安は500〜20,000 mg/L）",
                "この範囲はアプリの入力確認用です。水質や運転の基準ではありません。",
                "",
                REFERENCE_VALUES,
            ).joinToString("\n"),
            shared.substringAfter("計算日時 12:00\n\n"),
        )
        assertFalse(shared.contains(MIXING_SAFETY))
    }

    @Test fun shareOmitsWarningsAndMixingNoticeForOrdinaryResult() {
        val content = content("pollutant_load")
        val state = InputState(values = mapOf("concentration" to "200", "flow" to "100"))
        val shared = text.share(content, state, success(content, state), "12:00")

        assertEquals(REFERENCE_VALUES, shared.substringAfter("計算日時 12:00\n\n"))
        assertFalse(shared.contains("入力値と単位を確認してください"))
        assertFalse(shared.contains(MIXING_SAFETY))
    }

    @Test fun formatsInputErrorsAndLabels() {
        assertEquals("24以下で入力してください。", text.error(InputError(InputErrorKind.ABOVE_MAXIMUM, BigDecimal("24"))))
        assertEquals("SV30（%）", text.inputLabel("SV30", MeasureUnit.VOLUME_PERCENT))
    }

    @Test fun mlssWarningsKeepUnroundedValuesInInternalUnits() {
        val content = content("svi")
        val cases = listOf(
            Triple("499.96", MeasureUnit.MG_PER_L, "MLSS 499.96 mg/L（入力確認の目安は500〜20,000 mg/L）"),
            Triple("20,000.4", MeasureUnit.MG_PER_L, "MLSS 20,000.4 mg/L（入力確認の目安は500〜20,000 mg/L）"),
            Triple("0.499960", MeasureUnit.G_PER_L, "MLSS 499.96 mg/L（入力確認の目安は500〜20,000 mg/L）"),
            Triple("0.000000001", MeasureUnit.G_PER_L, "MLSS 0.000001 mg/L（入力確認の目安は500〜20,000 mg/L）"),
        )
        for ((input, unit, expected) in cases) {
            val state = InputState(values = mapOf("sv30" to "200", "mlss" to input), units = mapOf("mlss" to unit))
            val warning = success(content, state).warnings.single()
            assertEquals(expected, text.warning(content, warning))
        }
    }

    @Test fun densityWarningKeepsUnroundedValue() {
        val content = content("concentration_conversion")
        val state = InputState(values = mapOf("value" to "1", "density" to "2.0001"))
        val warning = success(content, state).warnings.single()
        assertEquals("密度 2.0001 g/mL（入力確認の目安は0.8〜2.0）", text.warning(content, warning))
    }

    @Test fun everyCalculatorAndInputHasACatalogEntry() {
        assertEquals(Calculators.all.map { it.id }, CalculationContent.all.map { it.id })
        for (content in CalculationContent.all) {
            assertTrue(resources.get(content.name).isNotBlank())
            for (field in content.calculator.fields) {
                assertTrue(resources.get(content.fieldLabel(field)).isNotBlank())
            }
        }
    }

    private fun content(id: String) = CalculationContent.all.first { it.id == id }

    private fun success(content: CalculationContent, state: InputState) =
        content.calculator.calculate(state) as CalculationResult.Success

    companion object {
        private const val MIXING_SAFETY = "この計算は、混ぜても安全なことを示すものではありません。混合の順序、発熱、有毒ガスの危険をSDSで確認してください。"
        private const val REFERENCE_VALUES = "結果は参考値です。現場の管理基準、製品の表示とSDSを優先してください。"

        // Load the same templates used by Android without an Android runtime or a second copy of the strings.
        private val resources: TextResources by lazy {
            val xml = File("src/main/res/values/strings.xml")
            val nodes = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(xml).getElementsByTagName("string")
            val names = (0 until nodes.length).associate { index ->
                val element = nodes.item(index) as Element
                element.getAttribute("name") to element.textContent.removeSurrounding("\"").replace("\\n", "\n")
            }
            val strings = R.string::class.java.fields.associate { it.getInt(null) to names[it.name] }
            TextResources { id, args ->
                val value = requireNotNull(strings[id]) { "Missing string resource $id" }
                if (args.isEmpty()) value else String.format(Locale.JAPAN, value, *args)
            }
        }
    }
}
