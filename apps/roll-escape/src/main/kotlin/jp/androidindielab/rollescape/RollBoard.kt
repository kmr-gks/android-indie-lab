package jp.androidindielab.rollescape

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.view.MotionEvent
import android.view.View
import kotlin.math.min

@SuppressLint("ViewConstructor") // Created in code with the run and input callback.
internal class RollBoard(context: Context, private val run: RollRun, private val advanceBeforeInput: () -> Unit) : View(context) {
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
    var takesInput = true
    var showExit = false

    init {
        contentDescription = context.getString(R.string.board_description)
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_YES
    }

    override fun onSizeChanged(width: Int, height: Int, oldWidth: Int, oldHeight: Int) {
        scale = min(width / 12.5f, height / 17.3f)
        left = (width - BOARD_WIDTH.toFloat() * scale) / 2f
        top = (height - 17f * scale) / 2f + scale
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
        checkpoint(canvas, course.start, 0xFF8270A4.toInt(), exit = false)
        checkpoint(canvas, course.exit, 0xFF83E3BC.toInt(), exit = true)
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
            val offset = run.shuttleOffset(i).toFloat()
            drawWall(canvas, shuttle.wall, if (shuttle.horizontal) offset else 0f,
                if (shuttle.horizontal) 0f else offset, moving = true)
        }

        val ballX = if (showExit) course.exit.x.toFloat() else run.x.toFloat()
        val ballY = if (showExit) course.exit.y.toFloat() else run.y.toFloat()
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

    private fun checkpoint(canvas: Canvas, point: Point, color: Int, exit: Boolean) {
        val x = point.x.toFloat()
        val y = point.y.toFloat()
        circle(canvas, x, y, 0.57f, color)
        circle(canvas, x, y, 0.47f, 0xFF26213B.toInt())
        if (exit) {
            line(canvas, x - 0.24f, y, x + 0.22f, y, color, 0.064f)
            line(canvas, x + 0.03f, y - 0.17f, x + 0.22f, y, color, 0.064f)
            line(canvas, x + 0.03f, y + 0.17f, x + 0.22f, y, color, 0.064f)
        }
    }

    private fun drawBoost(canvas: Canvas, boost: Boost) {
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
        if (!takesInput) return false
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                if (event.x < left || event.x > left + 12 * scale ||
                    event.y < top || event.y > top + 16 * scale
                ) return false
                parent.requestDisallowInterceptTouchEvent(true)
                anchorX = event.x
                anchorY = event.y
                activePointer = event.getPointerId(0)
                advanceBeforeInput()
                invalidate()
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
                if (event.getPointerId(event.actionIndex) == activePointer) finishGesture()
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> finishGesture()
        }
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
