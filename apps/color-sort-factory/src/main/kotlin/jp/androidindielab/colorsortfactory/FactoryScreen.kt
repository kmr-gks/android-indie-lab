package jp.androidindielab.colorsortfactory

import android.app.Activity
import android.content.SharedPreferences
import android.graphics.Canvas
import android.graphics.Paint
import android.view.View
import jp.androidindielab.gameui.ControlColors
import jp.androidindielab.gameui.fitGameScreen
import jp.androidindielab.gameui.gameControl
import jp.androidindielab.gameui.gameHeading
import jp.androidindielab.gameui.gameLabel

internal fun Activity.progressPreferences(): SharedPreferences =
    getSharedPreferences("factory.progress", Activity.MODE_PRIVATE)

internal val Activity.isPreview: Boolean
    get() = resources.getBoolean(R.bool.factory_preview)

internal fun Activity.readProgress(preferences: SharedPreferences = progressPreferences()): FactoryProgress =
    FactoryProgress(preferences.all, preview = isPreview)

internal class KeyboardOutline(context: android.content.Context) {
    private val inset = 2f * context.resources.displayMetrics.density
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = inset
        color = 0xFF72F5FF.toInt()
    }

    fun draw(view: View, canvas: Canvas) {
        if (view.isFocused && !view.isInTouchMode) {
            canvas.drawRoundRect(inset, inset, view.width - inset, view.height - inset, inset, inset, line)
        }
    }
}

private val factoryControls = ControlColors(
    disabled = 0xFF8194A0.toInt(),
    text = 0xFFF4F8FA.toInt(),
    fill = 0xFF273D50.toInt(),
    stroke = 0xFF567080.toInt(),
    ripple = 0x55FFD479,
)

internal fun Activity.fitFactoryScreen(content: View) =
    fitGameScreen(content, getColor(R.color.factory_background))

internal fun Activity.factoryLabel(size: Float, color: Int = 0xFFEAF4F8.toInt()) = gameLabel(size, color)

internal fun Activity.factoryHeading() = gameHeading(0xFFEAF4F8.toInt())

internal fun Activity.factoryControl(label: Int, action: () -> Unit) =
    gameControl(label, factoryControls, action)
