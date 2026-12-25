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

    @Test fun restoredCalculatorRetainsMemoryAndPendingOperand() {
        val restored = Calculator.restore(run(THREE, MEMORY_PLUS, TWO, TIMES, FOUR).save())
        restored.press(EQUALS)
        assertEquals("8", restored.display)
        restored.press(MEMORY_READ)
        assertEquals("3", restored.display)
    }
}
