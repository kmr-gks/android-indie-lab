package jp.androidindielab.gameui

import android.app.Activity
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import java.util.Locale

fun Activity.roundedSurface(fill: Int, border: Int? = null) = GradientDrawable().apply {
    setColor(fill)
    cornerRadius = dp(12).toFloat()
    if (border != null) setStroke(dp(1), border)
}

fun Activity.pageScroll() = ScrollView(this).apply {
    isFillViewport = true
    setBackgroundColor(Color.WHITE)
}

fun Activity.column(padding: Int = 0) = LinearLayout(this).apply {
    orientation = LinearLayout.VERTICAL
    setPadding(dp(padding), dp(padding), dp(padding), dp(padding))
}

fun Activity.showReadingPage(content: LinearLayout) {
    val viewport = pageScroll().apply { addView(content) }
    fitGameScreen(viewport, Color.WHITE)
}

fun Activity.body(value: CharSequence = "", size: Float = 16f, color: Int, selectable: Boolean = true) = TextView(this).apply {
    text = value
    textSize = size
    setTextColor(color)
    setTextIsSelectable(selectable)
}

fun Activity.heading(value: CharSequence, size: Float = 20f, color: Int) = body(value, size, color).apply {
    setTextIsSelectable(false)
    setTypeface(typeface, Typeface.BOLD)
    if (Build.VERSION.SDK_INT >= 28) isAccessibilityHeading = true
}

private fun actionColors(enabled: Int, disabled: Int) = ColorStateList(
    arrayOf(intArrayOf(-android.R.attr.state_enabled), intArrayOf()),
    intArrayOf(disabled, enabled),
)

fun Activity.action(value: CharSequence, accent: Int, primary: Boolean = false, handler: () -> Unit) =
    Button(this, null, if (primary) android.R.attr.buttonStyle else android.R.attr.borderlessButtonStyle).apply {
        text = value
        isAllCaps = false
        minHeight = dp(48)
        minimumHeight = dp(48)
        textSize = 16f
        val disabledText = 0xFF616161.toInt()
        setTextColor(actionColors(if (primary) Color.WHITE else accent, disabledText))
        if (primary) backgroundTintList = actionColors(accent, 0xFFE0E0E0.toInt())
        setOnClickListener { handler() }
    }

fun LinearLayout.append(view: View, top: Int = 0) {
    val activity = context as Activity
    view.useJapaneseGlyphs()
    addView(view, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
        topMargin = activity.dp(top)
    })
}

// Set the rendering locale on the view so it also applies when its text changes.
fun View.useJapaneseGlyphs() {
    when (this) {
        is TextView -> textLocale = Locale.JAPAN
        is ViewGroup -> for (index in 0 until childCount) getChildAt(index).useJapaneseGlyphs()
    }
}
