package jp.androidindielab.colorsortfactory

import android.app.Activity
import android.content.res.ColorStateList
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.WindowInsets
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import kotlin.math.roundToInt

class FactoryActivity : Activity() {
    private lateinit var game: SortGame
    private lateinit var board: FactoryBoard
    private lateinit var status: TextView
    private lateinit var undo: Button
    private lateinit var reset: Button
    private var rejectedTube: Int? = null
    private val clearRejection = Runnable {
        rejectedTube = null
        render()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        game = SortGame.restore(savedInstanceState?.getIntArray(STATE_GAME))
        val screen = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(getColor(R.color.factory_background))
        }
        val horizontal = dp(12)
        val vertical = dp(6)
        screen.setPadding(horizontal, vertical, horizontal, vertical)
        if (Build.VERSION.SDK_INT >= 30) {
            if (Build.VERSION.SDK_INT < 35) {
                @Suppress("DEPRECATION")
                window.setDecorFitsSystemWindows(false)
            }
            screen.setOnApplyWindowInsetsListener { view, insets ->
                val safe = insets.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout())
                view.setPadding(safe.left + horizontal, safe.top + vertical, safe.right + horizontal, safe.bottom + vertical)
                WindowInsets.CONSUMED
            }
        }

        val title = label(24f, 0xFFEAF4F8.toInt()).apply {
            setText(R.string.app_name)
            typeface = Typeface.create("sans-serif-condensed", Typeface.BOLD)
            if (Build.VERSION.SDK_INT >= 28) isAccessibilityHeading = true
        }
        screen.addView(title)
        screen.addView(label(14f, 0xFFB4CFDC.toInt()).apply { setText(R.string.instructions) })
        status = label(16f, 0xFFFFD479.toInt()).apply {
            typeface = Typeface.DEFAULT_BOLD
            setPadding(0, dp(3), 0, 0)
            accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
        }
        screen.addView(status)
        board = FactoryBoard(this, ::tap)
        screen.addView(board, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))

        val controls = LinearLayout(this).apply { gravity = Gravity.CENTER }
        undo = control(R.string.undo) {
            clearFeedback()
            board.finishAnimation()
            game.undo()
            render()
        }
        reset = control(R.string.reset) {
            clearFeedback()
            board.finishAnimation()
            game.reset()
            render()
        }
        controls.addView(undo, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
            marginEnd = dp(8)
        })
        controls.addView(reset, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        screen.addView(controls)
        setContentView(screen)
        screen.requestApplyInsets()
        render()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putIntArray(STATE_GAME, game.save())
        super.onSaveInstanceState(outState)
    }

    override fun onDestroy() {
        clearFeedback()
        board.finishAnimation()
        super.onDestroy()
    }

    private fun tap(index: Int) {
        if (board.moving || game.cleared) return
        clearFeedback()
        when (val result = game.tap(index)) {
            is SortGame.Tap.Moved -> board.animateMove(result) { render() }
            is SortGame.Tap.Rejected -> {
                rejectedTube = result.tube
                board.postDelayed(clearRejection, 850L)
            }
            SortGame.Tap.SelectionChanged -> Unit
        }
        render()
    }

    private fun clearFeedback() {
        board.removeCallbacks(clearRejection)
        rejectedTube = null
    }

    private fun render() {
        board.show(game, rejectedTube)
        val cleared = game.cleared && !board.moving
        val message = when {
            cleared -> R.string.cleared
            rejectedTube != null -> R.string.rejected
            else -> R.string.moves
        }
        val feedback = getString(message, game.moves)
        if (status.text != feedback) status.text = feedback
        undo.isEnabled = game.moves > 0
        val resetLabel = getString(if (cleared) R.string.again else R.string.reset)
        if (reset.text != resetLabel) reset.text = resetLabel
    }

    private fun label(size: Float, color: Int) = TextView(this).apply {
        gravity = Gravity.CENTER
        textSize = size
        setTextColor(color)
    }

    private fun control(label: Int, action: () -> Unit) = Button(this).apply {
        setText(label)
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

    private fun dp(dips: Int): Int = (dips * resources.displayMetrics.density).roundToInt()

    private companion object {
        const val STATE_GAME = "factory.game"
    }
}
