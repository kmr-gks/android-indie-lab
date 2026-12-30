package jp.androidindielab.colorsortfactory

import android.annotation.SuppressLint
import android.app.Activity
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import jp.androidindielab.gameui.dp

@SuppressLint("ViewConstructor") // Created in code with the lane type and action.
internal class FactoryLane(
    private val activity: Activity,
    private val isConveyor: Boolean,
    action: (() -> Unit)? = null,
) : LinearLayout(activity) {
    private val outline = KeyboardOutline(activity)
    private val tokens = LaneTokens()
    private val plate = GradientDrawable().apply { cornerRadius = activity.dp(7).toFloat() }

    init {
        gravity = Gravity.CENTER_VERTICAL
        background = plate
        minimumHeight = activity.dp(if (isConveyor) 48 else 32)
        setPadding(activity.dp(8), 0, activity.dp(6), 0)
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_YES
        isFocusable = true
        addView(activity.factoryLabel(12f).apply {
            setText(if (isConveyor) R.string.conveyor else R.string.shipping_order)
            importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
        })
        addView(tokens, LayoutParams(0, LayoutParams.MATCH_PARENT, 1f))
        if (action != null) setOnClickListener { action() }
    }

    override fun drawableStateChanged() {
        super.drawableStateChanged()
        invalidate()
    }

    override fun dispatchDraw(canvas: Canvas) {
        super.dispatchDraw(canvas)
        outline.draw(this, canvas)
    }

    override fun getAccessibilityClassName(): CharSequence =
        if (isConveyor) Button::class.java.name else super.getAccessibilityClassName()

    fun show(game: SortGame, isHint: Boolean = false, moving: Boolean = false) {
        if (visibility != VISIBLE) return
        val balls = if (isConveyor) game.conveyor else game.stage.shipping
        val shipped = if (isConveyor) 0 else game.shipped
        val selected = isConveyor && game.selected == game.conveyorSource
        tokens.show(balls, shipped)
        isSelected = selected
        if (isConveyor) {
            isEnabled = moving || (balls.isNotEmpty() && !game.cleared)
        }
        val accent = when {
            selected || isHint -> 0xFFFFD479.toInt()
            else -> 0xFF567080.toInt()
        }
        plate.setColor(0xFF223547.toInt())
        plate.setStroke(activity.dp(if (selected || isHint) 2 else 1), accent)
        val ordered = balls.joinToString(context.getString(R.string.ball_separator)) {
            context.getString(it.description)
        }
        val spoken = if (isConveyor) {
            if (balls.isEmpty()) context.getString(R.string.conveyor_empty)
            else context.getString(R.string.conveyor_contents, ordered)
        } else {
            val next = balls.getOrNull(shipped)?.let { context.getString(it.description) }
            val progress = context.getString(R.string.shipping_progress, ordered, shipped, balls.size)
            if (next == null) progress else context.getString(R.string.shipping_next, progress, next)
        }
        val description = if (isHint) {
            context.getString(R.string.hint_container, context.getString(R.string.hint_source), spoken)
        } else spoken
        if (contentDescription != description) contentDescription = description
    }

    private inner class LaneTokens : View(activity) {
        private val painter = BallPainter()
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.DEFAULT_BOLD
            textAlign = Paint.Align.CENTER
        }
        private var balls = emptyList<Ball>()
        private var shipped = 0

        fun show(balls: List<Ball>, shipped: Int) {
            this.balls = balls
            this.shipped = shipped
            invalidate()
        }

        override fun onDraw(canvas: Canvas) {
            paint.color = 0xFFEAF4F8.toInt()
            if (balls.isEmpty()) {
                paint.textSize = activity.dp(15).toFloat()
                canvas.drawText("—", width / 2f, height / 2f - (paint.ascent() + paint.descent()) / 2, paint)
                return
            }
            val expanded = height >= activity.dp(58)
            val slot = (width.toFloat() / balls.size).coerceAtMost(activity.dp(if (expanded) 44 else 36).toFloat())
            val left = (width - slot * balls.size) / 2
            val centerY = if (isConveyor) height * 0.54f else height * 0.37f
            val radiusDp = when {
                expanded -> 12
                isConveyor -> 10
                else -> 7
            }
            val radius = minOf(activity.dp(radiusDp).toFloat(), slot * 0.34f)
            paint.textSize = minOf(activity.dp(if (expanded) 16 else 12).toFloat(), slot * 0.45f)
            balls.forEachIndexed { index, ball ->
                val x = left + (index + 0.5f) * slot
                val isNext = !isConveyor && index == shipped
                if (isNext) {
                    paint.color = 0xFFFFD479.toInt()
                    paint.style = Paint.Style.STROKE
                    paint.strokeWidth = activity.dp(1).toFloat()
                    canvas.drawCircle(x, centerY, radius + activity.dp(2), paint)
                    paint.style = Paint.Style.FILL
                }
                val saved = if (!isConveyor && index < shipped) {
                    canvas.saveLayerAlpha(x - radius, centerY - radius, x + radius, centerY + radius, 140)
                } else null
                painter.draw(canvas, ball, x, centerY, radius / BallPainter.RADIUS)
                if (saved != null) canvas.restoreToCount(saved)
                if (!isConveyor) {
                    val mark = if (index < shipped) "✓" else (index + 1).toString()
                    if (!isNext) paint.color = if (index < shipped) 0xFFB4CFDC.toInt() else 0xFFEAF4F8.toInt()
                    canvas.drawText(mark, x, height - activity.dp(if (expanded) 6 else 2).toFloat(), paint)
                } else if (index == 0) {
                    canvas.drawText("▼", x, centerY - radius - activity.dp(2), paint)
                }
            }
        }
    }
}
