package jp.androidindielab.denken3calc

import android.app.Activity
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.RippleDrawable
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.TextPaint
import android.text.style.MetricAffectingSpan
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import jp.androidindielab.gameui.action
import jp.androidindielab.gameui.body
import jp.androidindielab.gameui.dp
import jp.androidindielab.gameui.heading
import jp.androidindielab.gameui.roundedSurface
import kotlin.math.roundToInt

internal const val ACCENT = 0xFF35478F.toInt()
internal const val INK = 0xFF1D263A.toInt()
internal const val MUTED = 0xFF46516A.toInt()
internal const val BORDER = 0xFFD7DEEE.toInt()
internal const val TINT = 0xFFEFF2FA.toInt()
internal const val CORRECT = 0xFF205F45.toInt()
internal const val WRONG = 0xFF90382B.toInt()

internal fun Activity.title(text: CharSequence, size: Float = 25f) = heading(text, size, INK)
internal fun Activity.label(text: CharSequence, size: Float = 16f, color: Int = INK) =
    body(text, size, color, selectable = false).apply { setLineSpacing(dp(3).toFloat(), 1f) }

internal fun Activity.control(text: CharSequence, primary: Boolean = false, onClick: () -> Unit) =
    action(text, ACCENT, primary, onClick).apply {
        setPadding(dp(10), dp(8), dp(10), dp(8))
    }

internal fun Activity.row(text: CharSequence, onClick: () -> Unit) = control(text, onClick = onClick).apply {
    gravity = Gravity.START or Gravity.CENTER_VERTICAL
    setPadding(dp(13), dp(10), dp(13), dp(10))
    background = RippleDrawable(
        ColorStateList.valueOf(0x2935478F),
        roundedSurface(Color.WHITE, BORDER),
        null,
    )
    stateListAnimator = null
}

internal fun LinearLayout.rule(top: Int = 16) {
    val activity = context as Activity
    addView(View(context).apply { setBackgroundColor(BORDER) },
        LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, activity.dp(1)).apply {
            topMargin = activity.dp(top)
        })
}

internal fun Activity.backControl(onClick: () -> Unit) =
    control("戻る", onClick = onClick).apply { gravity = Gravity.START or Gravity.CENTER_VERTICAL }

internal fun Activity.calculatorKey(text: String, primary: Boolean, onClick: () -> Unit) =
    control(text, primary, onClick).apply {
        backgroundTintList = null
        background = RippleDrawable(ColorStateList.valueOf(0x2935478F),
            roundedSurface(if (primary) ACCENT else Color.WHITE, BORDER), null)
        stateListAnimator = null
        textSize = 17f
        setPadding(dp(2), dp(5), dp(2), dp(5))
    }

private val subscripts = Regex("(?<=[A-Za-zηΦεωθδπα])_([A-Za-z0-9]+)")

internal fun mathText(text: String): CharSequence {
    val result = SpannableStringBuilder()
    var from = 0
    for (match in subscripts.findAll(text)) {
        result.append(text.substring(from, match.range.first))
        val start = result.length
        result.append(match.groupValues[1])
        result.setSpan(FormulaSubscriptSpan(), start, result.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        from = match.range.last + 1
    }
    result.append(text.substring(from))
    return result
}

internal class FormulaSubscriptSpan : MetricAffectingSpan() {
    override fun updateMeasureState(paint: TextPaint) = applyTo(paint)
    override fun updateDrawState(paint: TextPaint) = applyTo(paint)

    private fun applyTo(paint: TextPaint) {
        val base = paint.fontMetricsInt
        val preferredShift = (paint.textSize * 0.12f).roundToInt()
        paint.textSize *= 0.78f
        val reduced = paint.fontMetricsInt
        // Keep the lowered glyph within the full-size run's descent and font padding.
        val shift = minOf(preferredShift, base.descent - reduced.descent, base.bottom - reduced.bottom)
        paint.baselineShift += shift.coerceAtLeast(0)
    }
}

internal fun Activity.monoLabel(text: CharSequence, size: Float) =
    label(text, size, ACCENT).apply { typeface = Typeface.MONOSPACE }


// The question uses the remaining height. Reserve space for it before measuring the keypad
// at its natural height, so the keypad scrolls only when both panes cannot fit.
internal class StackedQuestionPanes(activity: Activity) : LinearLayout(activity) {
    private val questionHeight = activity.dp(144)

    init {
        orientation = VERTICAL
    }

    override fun measureChildWithMargins(
        child: View, parentWidthMeasureSpec: Int, widthUsed: Int,
        parentHeightMeasureSpec: Int, heightUsed: Int,
    ) {
        val reserve = if (child === getChildAt(1)) {
            minOf(questionHeight, View.MeasureSpec.getSize(parentHeightMeasureSpec) / 5)
        } else 0
        super.measureChildWithMargins(child, parentWidthMeasureSpec, widthUsed,
            parentHeightMeasureSpec, heightUsed + reserve)
    }
}
