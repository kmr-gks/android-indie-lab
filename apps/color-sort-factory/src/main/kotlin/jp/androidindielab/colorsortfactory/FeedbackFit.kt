package jp.androidindielab.colorsortfactory

internal fun feedbackBudget(viewport: Int, landscape: Boolean, play: Int, header: Int, controls: Int): Int =
    viewport - header - controls - if (landscape) 0 else play

// The last step may be fractional when the system scales fonts nonlinearly.
internal fun fittingSize(preferred: Float, step: Float, budget: Int, height: (Float) -> Int): Float {
    var size = preferred
    while (height(size) > budget && size > 12 * step) {
        size = maxOf(12 * step, size - step)
    }
    return size
}
