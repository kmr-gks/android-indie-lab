package jp.androidindielab.gameui

import android.app.Activity
import android.content.res.ColorStateList
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.os.Build
import android.view.Gravity
import android.view.View
import android.view.WindowInsets
import android.widget.Button
import android.widget.TextView
import kotlin.math.roundToInt

data class ControlColors(val disabled: Int, val text: Int, val fill: Int, val stroke: Int, val ripple: Int)

fun Activity.fitGameScreen(content: View, background: Int) {
    content.setBackgroundColor(background)
    val horizontal = dp(10)
    val vertical = dp(6)
    content.setPadding(horizontal, vertical, horizontal, vertical)
    if (Build.VERSION.SDK_INT >= 30) {
        if (Build.VERSION.SDK_INT < 35) {
            @Suppress("DEPRECATION")
            window.setDecorFitsSystemWindows(false)
        }
        content.setOnApplyWindowInsetsListener { view, insets ->
            val safe = insets.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout())
            view.setPadding(safe.left + horizontal, safe.top + vertical, safe.right + horizontal, safe.bottom + vertical)
            WindowInsets.CONSUMED
        }
    }
    setContentView(content)
    content.requestApplyInsets()
}

fun Activity.gameLabel(size: Float, color: Int) = TextView(this).apply {
    gravity = Gravity.CENTER
    textSize = size
    setTextColor(color)
}

fun Activity.gameHeading(color: Int) = gameLabel(24f, color).apply {
    typeface = Typeface.create("sans-serif-condensed", Typeface.BOLD)
    if (Build.VERSION.SDK_INT >= 28) isAccessibilityHeading = true
}

fun Activity.gameControl(label: Int, colors: ControlColors, action: () -> Unit) = Button(this).apply {
    if (label != 0) setText(label)
    textSize = 15f
    minHeight = dp(48)
    setPadding(dp(8), dp(5), dp(8), dp(5))
    setTextColor(ColorStateList(
        arrayOf(intArrayOf(-android.R.attr.state_enabled), intArrayOf()),
        intArrayOf(colors.disabled, colors.text),
    ))
    val plate = GradientDrawable().apply {
        cornerRadius = dp(8).toFloat()
        setColor(colors.fill)
        setStroke(dp(1), colors.stroke)
    }
    background = RippleDrawable(ColorStateList.valueOf(colors.ripple), plate, null)
    setOnClickListener { action() }
}

fun Activity.dp(dips: Int): Int = (dips * resources.displayMetrics.density).roundToInt()
