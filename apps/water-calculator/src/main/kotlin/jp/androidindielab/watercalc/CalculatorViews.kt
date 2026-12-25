package jp.androidindielab.watercalc

import android.app.Activity
import android.view.Gravity
import jp.androidindielab.gameui.action
import jp.androidindielab.gameui.body
import jp.androidindielab.gameui.heading

internal const val INK = 0xFF182830.toInt()
internal const val MUTED_INK = 0xFF40535C.toInt()
internal const val ACCENT = 0xFF145868.toInt()
internal const val ERROR_INK = 0xFF8C2C22.toInt()

internal fun Activity.body(value: CharSequence = "", size: Float = 16f, color: Int = INK) =
    body(value, size, color = color, selectable = true)

internal fun Activity.heading(id: Int, size: Float = 20f) = heading(getString(id), size, INK)

internal fun Activity.action(id: Int, primary: Boolean = false, handler: () -> Unit) =
    action(getString(id), ACCENT, primary, handler)

internal fun Activity.backButton() = action(R.string.navigate_up) { finish() }.apply {
    gravity = Gravity.START or Gravity.CENTER_VERTICAL
}
