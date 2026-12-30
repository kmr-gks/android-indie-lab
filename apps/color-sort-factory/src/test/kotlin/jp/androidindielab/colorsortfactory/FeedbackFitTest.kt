package jp.androidindielab.colorsortfactory

import kotlin.math.ceil
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FeedbackFitTest {
    @Test
    fun landscapeKeepsLargeMoveCountEvenWhenWarningNeedsSmallerText() {
        // 640 x 360 dp, 2x, allowing 60 dp for system bars and padding.
        val budget = feedbackBudget(300, true, 178, 112, 110)
        assertEquals(26f, fittingSize(26f, 1f, budget) { ceil(it * 1.4).toInt() })
        assertEquals(19f, fittingSize(26f, 1f, budget) { (it * 4).toInt() })
    }

    @Test
    fun containerRowsButtonsAndWrappedWarningFitPhoneBudgets() {
        // Synthetic metrics in dp. Include both lanes, nine tubes and a separate warning line.
        val screens = listOf(320 to 568, 360 to 640, 411 to 800, 360 to 390,
            568 to 320, 640 to 360, 800 to 411)
        for ((width, height) in screens) for (scale in listOf(1f, 1.3f, 2f)) {
            val landscape = width > height
            val side = maxOf(168, ceil(120 * scale).toInt())
            val playWidth = width - 20 - if (landscape) side + 6 else 0
            val play = 82 + 48 * ceil(9.0 / (playWidth / 48)).toInt()
            val viewport = height - 60
            val budget = feedbackBudget(viewport, landscape, play,
                if (landscape) 104 else 52, if (landscape) 106 else 48)
            val labelWidth = if (landscape) side else width - 20
            fun warning(size: Float): Int {
                val lines = ceil(26 * size / labelWidth) + ceil(13 * size / labelWidth)
                return ceil(lines * size * 1.35).toInt()
            }
            val size = fittingSize(13 * scale, 1f, budget, ::warning)
            assertTrue("$width x $height at $scale", play <= viewport && warning(size) <= budget)
            if (size < 13 * scale) assertTrue(warning(size + 1) > budget)
        }
    }
}
