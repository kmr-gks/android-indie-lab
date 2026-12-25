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
        assertTrue(shared.contains("計算日時 2026/12/25 13:30:00 JST"))
        assertTrue(shared.endsWith("結果は参考値です。現場の管理基準、製品の表示とSDSを優先してください。"))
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
        assertFalse(text.share(content, state, result, "12:00").contains("unused"))
    }

    @Test fun formatsInputErrorsAndWarningsInInternalUnits() {
        assertEquals("24以下で入力してください。", text.error(InputError(InputErrorKind.ABOVE_MAXIMUM, BigDecimal("24"))))
        assertEquals("SV30（%）", text.inputLabel("SV30", MeasureUnit.VOLUME_PERCENT))
        val content = content("svi")
        val state = InputState(
            values = mapOf("sv30" to "30", "mlss" to "0.4"),
            units = mapOf("sv30" to MeasureUnit.VOLUME_PERCENT, "mlss" to MeasureUnit.G_PER_L),
        )
        val warning = success(content, state).warnings.single()
        assertEquals("MLSS 400 mg/L（入力確認の目安は500〜20,000 mg/L）", text.warning(content, warning))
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
