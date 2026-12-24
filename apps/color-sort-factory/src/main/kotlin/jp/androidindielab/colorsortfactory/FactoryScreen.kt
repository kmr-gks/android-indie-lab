package jp.androidindielab.colorsortfactory

import android.app.Activity
import android.content.SharedPreferences
import android.content.res.ColorStateList
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.os.Build
import android.view.Gravity
import android.view.View
import android.view.WindowInsets
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import kotlin.math.roundToInt

internal fun Activity.progressPreferences(): SharedPreferences =
    getSharedPreferences("factory.progress", Activity.MODE_PRIVATE)

internal fun Activity.factoryScreen(content: LinearLayout): ScrollView {
    val scroll = ScrollView(this).apply {
        isFillViewport = true
        addView(content)
    }
    fitFactoryScreen(scroll)
    return scroll
}

internal fun Activity.fitFactoryScreen(content: View) {
    content.setBackgroundColor(getColor(R.color.factory_background))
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

internal fun Activity.factoryLabel(size: Float, color: Int = 0xFFEAF4F8.toInt()) = TextView(this).apply {
    gravity = Gravity.CENTER
    textSize = size
    setTextColor(color)
}

internal fun Activity.factoryHeading() = factoryLabel(24f).apply {
    typeface = Typeface.create("sans-serif-condensed", Typeface.BOLD)
    if (Build.VERSION.SDK_INT >= 28) isAccessibilityHeading = true
}

internal fun Activity.factoryControl(label: Int, action: () -> Unit) = Button(this).apply {
    if (label != 0) setText(label)
    textSize = 15f
    minHeight = dp(48)
    setPadding(dp(8), dp(5), dp(8), dp(5))
    setTextColor(ColorStateList(
        arrayOf(intArrayOf(-android.R.attr.state_enabled), intArrayOf()),
        intArrayOf(0xFF8194A0.toInt(), 0xFFF4F8FA.toInt()),
    ))
    val plate = GradientDrawable().apply {
        cornerRadius = dp(8).toFloat()
        setColor(0xFF273D50.toInt())
        setStroke(dp(1), 0xFF567080.toInt())
    }
    background = RippleDrawable(ColorStateList.valueOf(0x55FFD479), plate, null)
    setOnClickListener { action() }
}

internal fun Activity.dp(dips: Int): Int = (dips * resources.displayMetrics.density).roundToInt()
