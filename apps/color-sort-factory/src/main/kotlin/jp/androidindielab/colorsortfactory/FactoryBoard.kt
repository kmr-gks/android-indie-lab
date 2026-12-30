package jp.androidindielab.colorsortfactory

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Typeface
import android.os.Build
import android.view.View
import android.view.ViewGroup
import android.view.animation.AccelerateDecelerateInterpolator
import android.widget.Button
import kotlin.math.ceil
import kotlin.math.min
import kotlin.math.roundToInt

@SuppressLint("ViewConstructor") // Built in code with its container click listener.
internal class FactoryBoard(context: Context, tubeCount: Int, onTap: (Int) -> Unit) : ViewGroup(context) {
    private val tubes = List(tubeCount) { index ->
        TubeView(context, index).also { tube ->
            addView(tube)
            tube.setOnClickListener { onTap(index) }
        }
    }
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val crayons = BallPainter()
    private var columns = 3
    private var cellWidth = 0
    private var cellHeight = 0
    private var flight: SortGame.Tap.Moved? = null
    private var fraction = 0f
    private var animator: ValueAnimator? = null
    val moving: Boolean get() = flight != null

    fun show(game: SortGame, rejected: Int?, hint: SortGame.Move?) {
        tubes.forEachIndexed { index, tube ->
            val marker = when (index) {
                hint?.from -> HintMarker.SOURCE
                hint?.to -> HintMarker.DESTINATION
                else -> null
            }
            tube.show(
                game.contents(index), game.selected == index, rejected == index,
                flight?.move?.to == index, marker, game.isShipped(index),
            )
        }
        invalidate()
    }

    fun animateMove(move: SortGame.Tap.Moved, complete: () -> Unit) {
        if (move.move.from !in tubes.indices || !isLaidOut || (Build.VERSION.SDK_INT >= 26 && !ValueAnimator.areAnimatorsEnabled())) {
            complete()
            return
        }
        flight = move
        fraction = 0f
        animator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 230L
            interpolator = AccelerateDecelerateInterpolator()
            addUpdateListener {
                fraction = it.animatedFraction
                invalidate()
            }
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    flight = null
                    animator = null
                    complete()
                }
            })
        }
        animator?.start()
    }

    fun finishAnimation() {
        animator?.end()
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val width = MeasureSpec.getSize(widthMeasureSpec)
        val density = resources.displayMetrics.density
        val minimumWidth = ceil(48 * density).toInt()
        val maximumColumns = (width / minimumWidth).coerceIn(1, tubes.size)
        val minimumHeight = rowsFor(maximumColumns) * minimumWidth
        val height = resolveSize(minimumHeight, heightMeasureSpec)
        val maximumCellWidth = (108 * density).roundToInt()

        // Fit the largest playable tubes inside the space left by the heading and controls.
        val byArtScale = compareBy<Int> { count ->
            val availableWidth = min(width / count, maximumCellWidth)
            min(availableWidth / ART_WIDTH, height / rowsFor(count) / ART_HEIGHT)
        }
        val fitsTouchTargets = (1..maximumColumns).filter { height / rowsFor(it) >= minimumWidth }
        columns = fitsTouchTargets.ifEmpty { listOf(maximumColumns) }
            .maxWith(byArtScale.thenBy { -rowsFor(it) }.thenBy { -it })
        cellWidth = min(width / columns, maximumCellWidth)
        cellHeight = min(maxOf(minimumWidth, (cellWidth * ART_HEIGHT / ART_WIDTH).roundToInt()), height / rowsFor(columns))
        val childWidth = MeasureSpec.makeMeasureSpec(cellWidth, MeasureSpec.EXACTLY)
        val childHeight = MeasureSpec.makeMeasureSpec(cellHeight, MeasureSpec.EXACTLY)
        tubes.forEach { it.measure(childWidth, childHeight) }
        setMeasuredDimension(width, height)
    }

    override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
        val startY = (height - rowsFor(columns) * cellHeight) / 2
        tubes.forEachIndexed { index, tube ->
            val rowSize = min(columns, tubes.size - index / columns * columns)
            val startX = (width - rowSize * cellWidth) / 2
            val x = startX + index % columns * cellWidth
            val y = startY + index / columns * cellHeight
            tube.layout(x, y, x + cellWidth, y + cellHeight)
        }
    }

    private fun rowsFor(count: Int): Int = (tubes.size + count - 1) / count

    override fun dispatchDraw(canvas: Canvas) {
        for (index in tubes.indices step columns) {
            val first = tubes[index]
            val end = min(index + columns, tubes.size)
            val last = tubes[end - 1]
            val scale = first.artScale
            val x = first.left.toFloat()
            val right = last.right.toFloat()
            val y = first.boardY(158f)
            paint.color = 0xFF273D50.toInt()
            canvas.drawRoundRect(x, y, right, y + 24f * scale, 6f * scale, 6f * scale, paint)
            paint.color = 0xFF567080.toInt()
            canvas.drawRect(x + 5f * scale, y, right - 5f * scale, y + 2f * scale, paint)
            paint.color = 0xFF7896A3.toInt()
            for (column in index until end) {
                val tube = tubes[column]
                val center = tube.centerX
                canvas.drawCircle(center - 27f * scale, y + 12f * scale, 3f * scale, paint)
                canvas.drawCircle(center + 27f * scale, y + 12f * scale, 3f * scale, paint)
            }
        }
        super.dispatchDraw(canvas)
        flight?.let { move ->
            val from = tubes[move.move.from]
            val to = tubes[move.move.to]
            val startY = from.boardY(LIFTED_Y)
            val endY = to.boardY(ballY(to.ballCount - 1))
            val arc = 44f * from.artScale * fraction * (1f - fraction)
            crayons.draw(
                canvas, move.ball,
                from.centerX + (to.centerX - from.centerX) * fraction,
                startY + (endY - startY) * fraction - arc,
                from.artScale,
            )
        }
    }

    private enum class HintMarker(val spoken: Int, val color: Int, val arrow: Float) {
        SOURCE(R.string.hint_source, 0xFFFFD479.toInt(), -1f),
        DESTINATION(R.string.hint_destination, 0xFF83E4FA.toInt(), 1f),
    }

    private class TubeView(context: Context, private val index: Int) : View(context) {
        private val outline = KeyboardOutline(context)
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val crayons = BallPainter()
        private val shell = Path().apply {
            moveTo(23f, 51f)
            lineTo(23f, 139f)
            quadTo(23f, 153f, 37f, 153f)
            lineTo(53f, 153f)
            quadTo(67f, 153f, 67f, 139f)
            lineTo(67f, 51f)
        }
        private val label = context.getString(R.string.container_number, index + 1)
        private var balls = emptyList<Ball>()
        private var rejected = false
        private var shipped = false
        private var marker: HintMarker? = null
        private var hideTop = false
        val ballCount: Int get() = balls.size
        val artScale: Float get() = min(width / ART_WIDTH, height / ART_HEIGHT)
        val centerX: Float get() = left + width / 2f
        fun boardY(y: Float): Float = top + (height - ART_HEIGHT * artScale) / 2f + y * artScale

        init {
            isFocusable = true
            importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_YES

            if (Build.VERSION.SDK_INT >= 26) defaultFocusHighlightEnabled = false
        }

        override fun getAccessibilityClassName(): CharSequence = Button::class.java.name

        fun show(
            contents: List<Ball>, selected: Boolean, rejected: Boolean, hideTop: Boolean,
            hint: HintMarker?, shipped: Boolean,
        ) {
            if (balls != contents || marker != hint || this.shipped != shipped || contentDescription == null) {
                val spoken = if (contents.isEmpty()) {
                    context.getString(R.string.container_empty)
                } else {
                    val order = contents.asReversed().joinToString(context.getString(R.string.ball_separator)) {
                        context.getString(it.description)
                    }
                    context.getString(R.string.container_contents, order)
                }
                val description = context.getString(
                    if (shipped) R.string.container_shipped else R.string.container, index + 1, spoken,
                )
                contentDescription = if (hint == null) description
                else context.getString(R.string.hint_container, context.getString(hint.spoken), description)
            }
            marker = hint
            balls = contents
            isSelected = selected
            this.rejected = rejected
            this.hideTop = hideTop
            this.shipped = shipped
            invalidate()
        }

        override fun drawableStateChanged() {
            super.drawableStateChanged()
            invalidate()
        }

        override fun onDraw(canvas: Canvas) {
            outline.draw(this, canvas)
            val scale = artScale
            if (scale <= 0f) return
            canvas.save()
            canvas.translate((width - ART_WIDTH * scale) / 2f, (height - ART_HEIGHT * scale) / 2f)
            canvas.scale(scale, scale)

            if (isFocused || isPressed) {
                paint.color = 0xFF223547.toInt()
                canvas.drawRoundRect(5f, 5f, 85f, 156f, 10f, 10f, paint)
            }
            paint.color = 0xFF0C1520.toInt()
            canvas.drawPath(shell, paint)
            paint.color = when {
                rejected -> 0xFFFF846E.toInt()
                marker != null -> requireNotNull(marker).color
                isSelected -> 0xFFFFD479.toInt()
                shipped -> 0xFF80E0AA.toInt()
                else -> 0xFF7896A3.toInt()
            }
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = if (isSelected || rejected || marker != null) 3.5f else 2.5f
            paint.strokeCap = Paint.Cap.ROUND
            canvas.drawPath(shell, paint)
            canvas.drawLine(19f, 51f, 28f, 51f, paint)
            canvas.drawLine(62f, 51f, 71f, 51f, paint)
            if (isSelected && !rejected) {
                paint.strokeWidth = 1.5f
                canvas.drawLine(41f, 43f, 45f, 40f, paint)
                canvas.drawLine(45f, 40f, 49f, 43f, paint)
            }
            if (shipped) {
                canvas.drawLine(23f, 51f, 67f, 51f, paint)
                paint.strokeWidth = 4f
                canvas.drawLine(34f, 30f, 42f, 38f, paint)
                canvas.drawLine(42f, 38f, 56f, 22f, paint)
            }
            marker?.let { cue ->
                paint.color = cue.color
                paint.strokeWidth = 3f
                val tip = 27f + 8f * cue.arrow
                val tail = 27f - 8f * cue.arrow
                val wing = tip - 6f * cue.arrow
                canvas.drawLine(68f, tail, 68f, tip, paint)
                canvas.drawLine(62f, wing, 68f, tip, paint)
                canvas.drawLine(74f, wing, 68f, tip, paint)
            }
            paint.style = Paint.Style.FILL

            balls.forEachIndexed { index, ball ->
                val atTop = index == balls.lastIndex
                if (!atTop || !hideTop) {
                    val y = if (isSelected && atTop) LIFTED_Y else ballY(index)
                    crayons.draw(canvas, ball, ART_WIDTH / 2, y, 1f)
                }
            }
            paint.color = 0xFFE0EAF0.toInt()
            paint.typeface = Typeface.MONOSPACE
            paint.textSize = 12f * resources.configuration.fontScale.coerceAtMost(1.5f)
            paint.textAlign = Paint.Align.CENTER
            canvas.drawText(label, ART_WIDTH / 2, 174f, paint)
            canvas.restore()
        }
    }

    companion object {
        private const val ART_WIDTH = 90f
        private const val ART_HEIGHT = 184f
        private const val LIFTED_Y = 25f
        private fun ballY(index: Int): Float = 136f - 23f * index
    }
}

internal class BallPainter {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val triangle = Path().apply {
        moveTo(0f, -5f)
        lineTo(5f, 4f)
        lineTo(-5f, 4f)
        close()
    }

    private val diamond = Path().apply {
        moveTo(0f, -6f)
        lineTo(5f, 0f)
        lineTo(0f, 6f)
        lineTo(-5f, 0f)
        close()
    }

    fun draw(canvas: Canvas, ball: Ball, x: Float, y: Float, scale: Float) {
        canvas.save()
        canvas.translate(x, y)
        canvas.scale(scale, scale)
        paint.color = when (ball) {
            Ball.RED -> 0xFFFF8A80.toInt()
            Ball.BLUE -> 0xFF7BD6FF.toInt()
            Ball.YELLOW -> 0xFFFFD479.toInt()
            Ball.GREEN -> 0xFF80E0AA.toInt()
            Ball.PURPLE -> 0xFFCC9BF7.toInt()
            Ball.ORANGE -> 0xFFF79B43.toInt()
            Ball.WHITE -> 0xFFF0F4F7.toInt()
        }
        canvas.drawCircle(0f, 0f, RADIUS, paint)
        paint.color = 0xFF101A24.toInt()
        when (ball) {
            Ball.RED -> canvas.drawCircle(0f, 0f, 4.2f, paint)
            Ball.BLUE -> canvas.drawPath(triangle, paint)
            Ball.YELLOW -> canvas.drawRect(-3.8f, -3.8f, 3.8f, 3.8f, paint)
            Ball.PURPLE -> canvas.drawPath(diamond, paint)
            Ball.ORANGE -> {
                canvas.drawRect(-4.5f, -4f, 4.5f, -1.5f, paint)
                canvas.drawRect(-4.5f, 1.5f, 4.5f, 4f, paint)
            }
            Ball.WHITE -> {
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = 2.3f
                canvas.drawCircle(0f, 0f, 4.3f, paint)
                paint.style = Paint.Style.FILL
            }
            Ball.GREEN -> {
                canvas.drawRect(-5f, -1.5f, 5f, 1.5f, paint)
                canvas.drawRect(-1.5f, -5f, 1.5f, 5f, paint)
            }
        }
        canvas.restore()
    }

    companion object {
        const val RADIUS = 10.5f
    }
}

internal val Ball.description: Int
    get() = when (this) {
        Ball.RED -> R.string.ball_red
        Ball.BLUE -> R.string.ball_blue
        Ball.YELLOW -> R.string.ball_yellow
        Ball.GREEN -> R.string.ball_green
        Ball.PURPLE -> R.string.ball_purple
        Ball.ORANGE -> R.string.ball_orange
        Ball.WHITE -> R.string.ball_white
    }
