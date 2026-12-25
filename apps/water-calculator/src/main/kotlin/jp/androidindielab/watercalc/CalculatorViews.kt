package jp.androidindielab.watercalc

import android.app.Activity
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import jp.androidindielab.gameui.dp
import jp.androidindielab.gameui.fitGameScreen
import java.util.Locale

internal const val INK = 0xFF182830.toInt()
internal const val MUTED_INK = 0xFF40535C.toInt()
internal const val ACCENT = 0xFF145868.toInt()
internal const val ERROR_INK = 0xFF8C2C22.toInt()

internal fun Activity.roundedSurface(fill: Int, border: Int? = null) = GradientDrawable().apply {
    setColor(fill)
    cornerRadius = dp(12).toFloat()
    if (border != null) setStroke(dp(1), border)
}

internal fun Activity.pageScroll() = ScrollView(this).apply {
    isFillViewport = true
    setBackgroundColor(Color.WHITE)
}

internal fun Activity.column(padding: Int = 0) = LinearLayout(this).apply {
    orientation = LinearLayout.VERTICAL
    setPadding(dp(padding), dp(padding), dp(padding), dp(padding))
}

internal fun Activity.showReadingPage(content: LinearLayout) {
    val viewport = pageScroll().apply { addView(content) }
    fitGameScreen(viewport, Color.WHITE)
}

internal fun Activity.body(value: CharSequence = "", size: Float = 16f, color: Int = INK) = TextView(this).apply {
    text = value
    textSize = size
    setTextColor(color)
    setTextIsSelectable(true)
}

internal fun Activity.heading(id: Int, size: Float = 20f) = body(getString(id), size).apply {
    setTextIsSelectable(false)
    setTypeface(typeface, Typeface.BOLD)
    if (Build.VERSION.SDK_INT >= 28) isAccessibilityHeading = true
}

internal fun Activity.action(id: Int, primary: Boolean = false, handler: () -> Unit) =
    Button(this, null, if (primary) android.R.attr.buttonStyle else android.R.attr.borderlessButtonStyle).apply {
        setText(id)
        isAllCaps = false
        minHeight = dp(48)
        minimumHeight = dp(48)
        textSize = 16f
        setTextColor(if (primary) Color.WHITE else ACCENT)
        if (primary) backgroundTintList = ColorStateList.valueOf(ACCENT)
        setOnClickListener { handler() }
    }

internal fun Activity.backButton() = action(R.string.navigate_up) { finish() }.apply {
    gravity = Gravity.START or Gravity.CENTER_VERTICAL
}

internal fun LinearLayout.append(view: View, top: Int = 0) {
    val activity = context as Activity
    view.useJapaneseGlyphs()
    addView(view, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
        topMargin = activity.dp(top)
    })
}

// Set the rendering locale on the view so it also applies when its text changes.
internal fun View.useJapaneseGlyphs() {
    when (this) {
        is TextView -> textLocale = Locale.JAPAN
        is ViewGroup -> for (index in 0 until childCount) getChildAt(index).useJapaneseGlyphs()
    }
}
