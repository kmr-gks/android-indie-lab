package jp.androidindielab.denken3calc

import android.app.Activity
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.RippleDrawable
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.RelativeSizeSpan
import android.text.style.SubscriptSpan
import android.view.Gravity
import android.widget.LinearLayout
import jp.androidindielab.gameui.action
import jp.androidindielab.gameui.append
import jp.androidindielab.gameui.body
import jp.androidindielab.gameui.dp
import jp.androidindielab.gameui.heading
import jp.androidindielab.gameui.roundedSurface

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
    append(android.view.View(context).apply {
        minimumHeight = activity.dp(1)
        setBackgroundColor(BORDER)
    }, top)
}

private val subscripts = Regex("(?<=[A-Za-zηΦεω])_([A-Za-z0-9]+)")
private val symbols = Regex("\\b(eta|Phi|pi|sqrt|K_s)\\b")

internal fun mathText(text: String): CharSequence {
    val normalized = symbols.replace(text) {
        when (it.value) {
            "eta" -> "η"
            "Phi" -> "Φ"
            "pi" -> "π"
            "sqrt" -> "√"
            else -> it.value
        }
    }.replace("eta_", "η_")
    val result = SpannableStringBuilder()
    var from = 0
    for (match in subscripts.findAll(normalized)) {
        result.append(normalized.substring(from, match.range.first))
        val start = result.length
        result.append(match.groupValues[1])
        result.setSpan(SubscriptSpan(), start, result.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        result.setSpan(RelativeSizeSpan(0.75f), start, result.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        from = match.range.last + 1
    }
    result.append(normalized.substring(from))
    return result
}

internal fun Activity.monoLabel(text: CharSequence, size: Float) =
    label(text, size, ACCENT).apply { typeface = Typeface.MONOSPACE }
