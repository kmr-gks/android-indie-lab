package jp.androidindielab.rollescape

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.os.Build
import android.view.MotionEvent
import android.view.View
import kotlin.math.min

private const val CHECKPOINT_INTERIOR = 0xFF26213B.toInt()
private const val GOAL_MINT = 0xFF83E3BC.toInt()

@SuppressLint("ViewConstructor") // Created in code with the run and input callback.
internal class RollBoard(
    context: Context,
    private val run: RollRun,
    private val clock: FixedClock,
    private val advanceBeforeInput: () -> Unit,
) : View(context) {
    private val ink = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeCap = Paint.Cap.ROUND }
    private val grid = Path().apply {
        for (x in 1 until BOARD_WIDTH.toInt()) {
            moveTo(x.toFloat(), 0f)
            lineTo(x.toFloat(), BOARD_HEIGHT.toFloat())
        }
        for (y in 1 until BOARD_HEIGHT.toInt()) {
            moveTo(0f, y.toFloat())
            lineTo(BOARD_WIDTH.toFloat(), y.toFloat())
        }
    }
    private var scale = 0f
    private var left = 0f
    private var top = 0f
    private var anchorX = 0f
    private var anchorY = 0f
    private var activePointer = MotionEvent.INVALID_POINTER_ID
    val hasPointer get() = activePointer != MotionEvent.INVALID_POINTER_ID
    var takesInput = true
        set(value) {
            field = value
            updateGestureEdges()
        }
    var showExit = false

    init {
        contentDescription = context.getString(R.string.board_description)
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_YES
    }

    override fun onSizeChanged(width: Int, height: Int, oldWidth: Int, oldHeight: Int) {
        updateGestureEdges()
        scale = min(width / 12.5f, height / 17.3f)
        left = (width - BOARD_WIDTH.toFloat() * scale) / 2f
        top = (height - 17f * scale) / 2f + scale
    }

    private fun updateGestureEdges() {
        if (Build.VERSION.SDK_INT < 29) return
        val density = resources.displayMetrics.density
        val edge = min(width / 2, (32 * density).toInt())
        val span = min(height, (200 * density).toInt())
        val y = (height - span) / 2
        systemGestureExclusionRects = if (takesInput && span > 0 && edge > 0) {
            listOf(Rect(0, y, edge, y + span), Rect(width - edge, y, width, y + span))
        } else emptyList()
    }

    override fun onDraw(canvas: Canvas) {
        if (scale <= 0f) return
        canvas.save()
        canvas.translate(left, top)
        canvas.scale(scale, scale)

        rectangle(canvas, -0.14f, -0.14f, 12.14f, 16.14f, 0xFF5D4E79.toInt())
        rectangle(canvas, 0f, 0f, 12f, 16f, 0xFF252038.toInt())
        ink.color = 0xFF332B49.toInt()
        ink.style = Paint.Style.STROKE
        ink.strokeWidth = 0.023f
        canvas.drawPath(grid, ink)
        ink.style = Paint.Style.FILL

        val course = run.course
        for (i in course.boosts.indices) drawBoost(canvas, course.boosts[i])
        checkpoint(canvas, course.start, 0xFF8270A4.toInt())
        drawGoal(canvas, course.exit)
        for (i in course.holes.indices) {
            val hole = course.holes[i]
            val x = hole.center.x.toFloat()
            val y = hole.center.y.toFloat()
            val r = hole.radius.toFloat()
            circle(canvas, x, y, r + 0.08f, 0xFFB377A0.toInt())
            circle(canvas, x, y, r, 0xFF0B0A14.toInt())
            line(canvas, x - r / 3, y - r / 3, x + r / 3, y + r / 3, 0xFFB377A0.toInt(), 0.045f)
            line(canvas, x - r / 3, y + r / 3, x + r / 3, y - r / 3, 0xFFB377A0.toInt(), 0.045f)
        }
        for (i in course.walls.indices) drawWall(canvas, course.walls[i], 0f, 0f, moving = false)
        for (i in course.shuttles.indices) {
            val shuttle = course.shuttles[i]
            val offset = clock.drawOffset(run, i)
            drawWall(canvas, shuttle.wall, if (shuttle.horizontal) offset else 0f,
                if (shuttle.horizontal) 0f else offset, moving = true)
        }

        for (gate in course.gates) drawGate(canvas, gate)
        for ((index, spring) in course.springs.withIndex()) {
            val glide = if (run.lastSpring == index) run.springGlideTicks.toFloat() / SPRING_GLIDE_TICKS else 0f
            drawSpring(canvas, spring, glide)
        }

        val ballX = if (showExit) course.exit.x.toFloat() else clock.drawX(run)
        val ballY = if (showExit) course.exit.y.toFloat() else clock.drawY(run)
        val radius = BALL_RADIUS.toFloat()
        if (run.respawnTicks == 0) {
            circle(canvas, ballX + 0.06f, ballY + 0.08f, radius + 0.03f, 0xFF100D1A.toInt())
            circle(canvas, ballX, ballY, radius, 0xFFF5AD73.toInt())
            circle(canvas, ballX - radius / 4, ballY - radius / 3, radius / 3, 0xFFFFECD2.toInt())
        }
        drawTilt(canvas)
        canvas.restore()
    }

    private fun drawTilt(canvas: Canvas) {
        val dx = run.tiltX.toFloat()
        val dy = run.tiltY.toFloat()
        // The fixed gauge shows both direction and magnitude, even near the edge of the board.
        circle(canvas, 6f, -0.57f, 0.37f, 0xFF58496E.toInt())
        circle(canvas, 6f, -0.57f, 0.32f, 0xFF252038.toInt())
        circle(canvas, 6f + dx * 0.22f, -0.57f + dy * 0.22f, 0.084f, 0xFFF5AD73.toInt())
        if (activePointer == MotionEvent.INVALID_POINTER_ID) return
        val x = (anchorX - left) / scale
        val y = (anchorY - top) / scale
        line(canvas, x, y, x + dx * 1.05f, y + dy * 1.05f, 0xBFFFE0BA.toInt(), 0.075f)
        circle(canvas, x, y, 0.11f, 0xBFFFE0BA.toInt())
    }

    private fun checkpoint(canvas: Canvas, point: Point, color: Int) {
        val x = point.x.toFloat()
        val y = point.y.toFloat()
        circle(canvas, x, y, 0.57f, color)
        circle(canvas, x, y, 0.47f, CHECKPOINT_INTERIOR)
    }

    private fun drawGoal(canvas: Canvas, point: Point) {
        checkpoint(canvas, point, GOAL_MINT)
        if (showExit) return // The ball sits inside the ring on the result screen.

        val x = point.x.toFloat()
        val y = point.y.toFloat()
        line(canvas, x - 0.26f, y - 0.27f, x - 0.26f, y + 0.29f, GOAL_MINT, 0.09f)
        rectangle(canvas, x - 0.26f, y - 0.29f, x + 0.30f, y + 0.09f, GOAL_MINT)
        rectangle(canvas, x + 0.03f, y - 0.24f, x + 0.25f, y - 0.10f, CHECKPOINT_INTERIOR)
        rectangle(canvas, x - 0.21f, y - 0.10f, x + 0.03f, y + 0.04f, CHECKPOINT_INTERIOR)
    }

    private fun drawBoost(canvas: Canvas, boost: Boost) {
        if (boost.strength > 1.0) {
            drawRamp(canvas, boost)
            return
        }
        val area = boost.area
        val left = area.left.toFloat()
        val top = area.top.toFloat()
        val right = area.right.toFloat()
        val bottom = area.bottom.toFloat()
        rectangle(canvas, left, top, right, bottom, 0xFF37466B.toInt())
        val dx = boost.x.toFloat()
        val dy = boost.y.toFloat()
        val horizontal = dx != 0f
        var x = if (horizontal) left + 0.5f else (left + right) / 2
        var y = if (horizontal) (top + bottom) / 2 else top + 0.5f
        while (x < right && y < bottom) {
            val color = 0xFFBDD9FF.toInt()
            line(canvas, x - dx * 0.21f - dy * 0.24f, y - dy * 0.21f + dx * 0.24f, x, y, color, 0.06f)
            line(canvas, x - dx * 0.21f + dy * 0.24f, y - dy * 0.21f - dx * 0.24f, x, y, color, 0.06f)
            if (horizontal) x += 0.72f else y += 0.72f
        }
    }

    private fun drawRamp(canvas: Canvas, boost: Boost) {
        val area = boost.area
        val x = ((area.left + area.right) / 2).toFloat()
        val y = ((area.top + area.bottom) / 2).toFloat()
        val dx = boost.x.toFloat()
        val dy = boost.y.toFloat()
        rectangle(canvas, area.left.toFloat(), area.top.toFloat(), area.right.toFloat(), area.bottom.toFloat(),
            0xFF624069.toInt())
        val span = (if (dx != 0f) area.bottom - area.top else area.right - area.left).toFloat()
        val groups = (span / 0.85f).toInt().coerceAtLeast(1)
        for (group in 0 until groups) {
            val across = span * ((group + 0.5f) / groups - 0.5f)
            for (chevron in -1..1) {
                val tipX = x - dy * across + dx * (chevron * 0.2f + 0.08f)
                val tipY = y + dx * across + dy * (chevron * 0.2f + 0.08f)
                for (side in -1..1 step 2) {
                    line(canvas, tipX - dx * 0.13f - dy * side * 0.23f, tipY - dy * 0.13f + dx * side * 0.23f,
                        tipX, tipY, 0xFFFFD1E8.toInt(), 0.045f)
                }
            }
        }
    }

    private fun drawGate(canvas: Canvas, gate: Gate) {
        val area = gate.wall
        val horizontal = gate.direction.horizontal
        val color = 0xFF94E9D2.toInt()
        val length = if (horizontal) area.bottom - area.top else area.right - area.left
        val count = (length / 0.65).toInt().coerceAtLeast(1)
        val depth = if (horizontal) area.right - area.left else area.bottom - area.top
        val size = (depth * 0.32).toFloat()
        for (i in 0 until count) {
            val across = ((i + 0.5) * length / count).toFloat()
            val x = if (horizontal) ((area.left + area.right) / 2).toFloat() else area.left.toFloat() + across
            val y = if (horizontal) area.top.toFloat() + across else ((area.top + area.bottom) / 2).toFloat()
            val dx = gate.direction.x * size
            val dy = gate.direction.y * size
            line(canvas, x - dx, y - dy, x + dx, y + dy, color, 0.055f)
            line(canvas, x - dy * 0.64f, y + dx * 0.64f, x + dx, y + dy, color, 0.055f)
            line(canvas, x + dy * 0.64f, y - dx * 0.64f, x + dx, y + dy, color, 0.055f)
            // A short bar on the blocked side distinguishes the gate from floor chevrons.
            line(canvas, x - dx - dy * 0.65f, y - dy + dx * 0.65f,
                x - dx + dy * 0.65f, y - dy - dx * 0.65f, color, 0.065f)
        }
    }

    private fun drawSpring(canvas: Canvas, spring: Spring, flash: Float) {
        val wall = spring.wall
        val left = wall.left.toFloat()
        val top = wall.top.toFloat()
        val right = wall.right.toFloat()
        val bottom = wall.bottom.toFloat()
        val horizontal = spring.direction.horizontal
        val dx = spring.direction.x.toFloat()
        val dy = spring.direction.y.toFloat()
        val color = if (flash > 0f) 0xFFFFF0CC.toInt() else 0xFFF5AD73.toInt()
        val length = if (horizontal) bottom - top else right - left
        val depth = if (horizontal) (right - left) / 2 else (bottom - top) / 2
        val cx = (left + right) / 2
        val cy = (top + bottom) / 2
        rectangle(canvas, left, top, right, bottom, 0xFF654058.toInt())
        var u = -length / 2
        var v = -depth * 0.55f
        val segments = (length * 3.6f).toInt().coerceAtLeast(2)
        for (i in 1..segments) {
            val nextU = -length / 2 + length * i / segments
            val nextV = -v
            line(canvas, cx - dy * u + dx * v, cy + dx * u + dy * v,
                cx - dy * nextU + dx * nextV, cy + dx * nextU + dy * nextV, color, 0.065f)
            u = nextU
            v = nextV
        }
        for (i in -1..1) {
            val across = length * i / 3
            val baseX = cx - dy * across + dx * (depth + (1f - flash) * 0.28f)
            val baseY = cy + dx * across + dy * (depth + (1f - flash) * 0.28f)
            val tipX = baseX + dx * (0.28f + flash * 0.55f)
            val tipY = baseY + dy * (0.28f + flash * 0.55f)
            line(canvas, baseX - dy * 0.15f, baseY + dx * 0.15f, tipX, tipY, color, 0.075f)
            line(canvas, baseX + dy * 0.15f, baseY - dx * 0.15f, tipX, tipY, color, 0.075f)
        }
    }

    private fun drawWall(canvas: Canvas, wall: Wall, dx: Float, dy: Float, moving: Boolean) {
        val left = wall.left.toFloat() + dx
        val right = wall.right.toFloat() + dx
        val top = wall.top.toFloat() + dy
        val bottom = wall.bottom.toFloat() + dy
        rectangle(canvas, left, top, right, bottom, if (moving) 0xFFB76650.toInt() else 0xFF6E5C93.toInt())
        rectangle(canvas, left, top, right, top + 0.08f, if (moving) 0xFFF5AD73.toInt() else 0xFFAA96CE.toInt())
        if (moving) {
            canvas.save()
            canvas.clipRect(left, top, right, bottom)
            var x = left - (bottom - top)
            while (x < right) {
                line(canvas, x, bottom, x + (bottom - top), top, 0xFFFFD6AD.toInt(), 0.085f)
                x += 0.34f
            }
            canvas.restore()
        }
    }

    private fun rectangle(canvas: Canvas, left: Float, top: Float, right: Float, bottom: Float, color: Int) {
        ink.color = color
        canvas.drawRect(left, top, right, bottom, ink)
    }

    private fun circle(canvas: Canvas, x: Float, y: Float, radius: Float, color: Int) {
        ink.color = color
        canvas.drawCircle(x, y, radius, ink)
    }

    private fun line(canvas: Canvas, x: Float, y: Float, endX: Float, endY: Float, color: Int, width: Float) {
        ink.color = color
        ink.strokeWidth = width
        canvas.drawLine(x, y, endX, endY, ink)
    }

    @SuppressLint("ClickableViewAccessibility") // This continuous drag has no equivalent click action.
    override fun onTouchEvent(event: MotionEvent): Boolean {
        // Keep the touch target so another pointer can still reach a sibling button.
        if (!takesInput) return true
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                if (!takePointer(event, event.actionIndex)) return false
                advanceBeforeInput()
            }
            MotionEvent.ACTION_POINTER_DOWN -> {
                if (activePointer == MotionEvent.INVALID_POINTER_ID && takePointer(event, event.actionIndex)) {
                    advanceBeforeInput()
                }
            }
            MotionEvent.ACTION_MOVE -> {
                val index = event.findPointerIndex(activePointer)
                if (index >= 0) {
                    advanceBeforeInput()
                    if (takesInput) {
                        val reach = 1.35 * scale
                        run.tilt((event.getX(index) - anchorX) / reach, (event.getY(index) - anchorY) / reach)
                        invalidate()
                    }
                }
            }
            MotionEvent.ACTION_POINTER_UP -> {
                val lifted = event.actionIndex
                if (event.getPointerId(lifted) == activePointer) {
                    advanceBeforeInput()
                    if (takesInput) {
                        for (index in 0 until event.pointerCount) {
                            if (index != lifted && takePointer(event, index)) return true
                        }
                    }
                    releaseTilt()
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> finishGesture()
        }
        return true
    }

    private fun takePointer(event: MotionEvent, index: Int): Boolean {
        val x = event.getX(index)
        val y = event.getY(index)
        parent.requestDisallowInterceptTouchEvent(true)
        activePointer = event.getPointerId(index)
        anchorX = x
        anchorY = y
        run.tilt(0.0, 0.0)
        invalidate()
        return true
    }

    private fun finishGesture() {
        if (activePointer != MotionEvent.INVALID_POINTER_ID) advanceBeforeInput()
        releaseTilt()
    }

    fun releaseTilt() {
        activePointer = MotionEvent.INVALID_POINTER_ID
        run.tilt(0.0, 0.0)
        parent?.requestDisallowInterceptTouchEvent(false)
        invalidate()
    }
}
