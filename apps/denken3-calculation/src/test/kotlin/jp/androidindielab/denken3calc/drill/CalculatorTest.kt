package jp.androidindielab.denken3calc.drill

import jp.androidindielab.denken3calc.drill.Key.*
import org.junit.Assert.*
import org.junit.Test

class CalculatorTest {
    private fun run(vararg keys: Key) = Calculator().apply { keys.forEach(::press) }

    @Test fun immediateExecutionOperatorCorrectionAndRepeatedEquals() {
        assertEquals("20", run(TWO, PLUS, THREE, TIMES, FOUR, EQUALS).display)
        assertEquals("6", run(TWO, PLUS, TIMES, THREE, EQUALS).display)
        assertEquals("11", run(TWO, PLUS, THREE, EQUALS, EQUALS, EQUALS).display)
        assertEquals("8", run(TWO, TIMES, NINE, CLEAR, FOUR, EQUALS).display)
        assertEquals("5", run(TWO, PLUS, EQUALS, ONE, PLUS, FOUR, EQUALS).display)
    }

    @Test fun reciprocalOfEnteredValueAndCalculationResult() {
        assertEquals("0.125", run(EIGHT, DIVIDE, DIVIDE, EQUALS, EQUALS).display)
        assertEquals("0.125", run(THREE, PLUS, FIVE, EQUALS, DIVIDE, DIVIDE, EQUALS, EQUALS).display)
        assertEquals("1", run(THREE, PLUS, FIVE, EQUALS, DIVIDE, EQUALS).display)
    }

    @Test fun memoryFinishesCalculationAndCanBeUsedAsOperand() {
        val calculator = run(FIVE, TIMES, THREE, MEMORY_PLUS, TWO, TIMES, FOUR, MEMORY_PLUS, MEMORY_READ)
        assertEquals("23", calculator.display)
        assertTrue(calculator.hasMemory)
        assertEquals("6", run(TWO, TIMES, THREE, MEMORY_PLUS, MEMORY_READ).display)
        assertEquals("15", run(THREE, TIMES, FIVE, MEMORY_PLUS, TWO, TIMES, THREE, MEMORY_MINUS, MEMORY_READ,
            PLUS, SIX, EQUALS).display)
        assertEquals("5", run(THREE, TIMES, THREE, MEMORY_PLUS, FOUR, TIMES, FOUR, MEMORY_PLUS,
            MEMORY_READ, ROOT).display)
        assertFalse(run(TWO, MEMORY_PLUS, MEMORY_CLEAR).hasMemory)
        assertEquals("4", run(FOUR, MEMORY_PLUS, ALL_CLEAR, MEMORY_READ).display)
    }

    @Test fun unaryAndRecallReplaceEntryOnNextDigit() {
        assertEquals("5", run(NINE, ROOT, FIVE).display)
        assertEquals("5", run(THREE, MEMORY_PLUS, MEMORY_READ, FIVE).display)
        assertEquals("10", run(TWO, TIMES, NINE, ROOT, FIVE, EQUALS).display)
        assertEquals("6", run(TWO, TIMES, NINE, ROOT, EQUALS).display)
        assertEquals("0.5", run(NINE, ROOT, POINT, FIVE).display)
    }

    @Test fun errorsAndSmallValues() {
        assertEquals("エラー", run(TWO, DIVIDE, ZERO, EQUALS).display)
        assertEquals("エラー", run(THREE, SIGN, ROOT).display)
        assertEquals("0", run(ONE, DIVIDE, ZERO, EQUALS, ALL_CLEAR).display)
        val max = List(12) { NINE }.toTypedArray()
        assertEquals("エラー", run(*max, PLUS, ONE, EQUALS).display)
        val tiny = run(ONE, DIVIDE, *max, EQUALS, DIVIDE, *max, EQUALS)
        assertTrue(tiny.display, tiny.display.contains("E-"))
        assertEquals(1e-24, tiny.display.toDouble(), 1e-30)
        assertEquals("999999999999", run(*max, NINE).display)
    }

    private fun digits(number: String) =
        number.map { digit -> Key.entries.single { it.label == digit.toString() } }.toTypedArray()

    @Test fun fractionsUseElevenDecimalPlaces() {
        assertEquals("0.33333333333", run(ONE, DIVIDE, THREE, EQUALS).display)
        assertEquals("-0.33333333333", run(ONE, SIGN, DIVIDE, THREE, EQUALS).display)
        assertEquals("0.03333333333", run(ONE, DIVIDE, THREE, ZERO, EQUALS).display)
        assertEquals("0.00024414063", run(ONE, DIVIDE, *digits("4096"), EQUALS).display)
        assertEquals("1", run(*digits("999999999998"), DIVIDE, *digits("999999999999"), EQUALS).display)
        assertEquals("1.33333333333", run(FOUR, DIVIDE, THREE, EQUALS).display)
    }

    @Test fun scientificNotationIsReservedForTinyValuesThatNeedIt() {
        assertEquals("0.000001", run(ONE, DIVIDE, *digits("1000000"), EQUALS).display)
        assertEquals("0.000001", run(ONE, DIVIDE, *digits("999999"), EQUALS).display)
        assertTrue(run(ONE, DIVIDE, *digits("1000001"), EQUALS).display.contains("E-"))
        assertTrue(run(ONE, DIVIDE, *digits("999999999999"), EQUALS).display.contains("E-"))
        assertEquals("0.00000000001", run(*digits("0.00000000001"), EQUALS).display)
        assertEquals("-0.0000005", run(ONE, SIGN, DIVIDE, *digits("2000000"), EQUALS).display)
    }

    @Test fun squareRootAndMemoryRecallKeepPrecisionAfterRestore() {
        val root = run(ZERO, POINT, FIVE, ROOT)
        assertEquals("0.70710678119", root.display)
        assertEquals(root.display, Calculator.restore(root.save()).display)

        val calculator = run(ONE, DIVIDE, THREE, MEMORY_PLUS, ALL_CLEAR, MEMORY_READ)
        assertEquals("0.33333333333", calculator.display)
        val restored = Calculator.restore(calculator.save())
        assertEquals("0.33333333333", restored.display)
        listOf(TIMES, THREE, EQUALS).forEach(restored::press)
        assertEquals("1", restored.display)
    }

    @Test fun restoredCalculatorRetainsMemoryAndPendingOperand() {
        val restored = Calculator.restore(run(THREE, MEMORY_PLUS, TWO, TIMES, FOUR).save())
        restored.press(EQUALS)
        assertEquals("8", restored.display)
        restored.press(MEMORY_READ)
        assertEquals("3", restored.display)
    }
}
