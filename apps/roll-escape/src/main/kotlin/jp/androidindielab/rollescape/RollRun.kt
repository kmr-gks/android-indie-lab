package jp.androidindielab.rollescape

import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.sqrt

internal const val BALL_RADIUS = 0.23
private const val STEP_SECONDS = 1.0 / TICKS_PER_SECOND
private const val MAX_SPEED = 4.8
private const val REBOUND = 0.32
internal const val SPRING_GLIDE_TICKS = TICKS_PER_SECOND * 2 / 5
private const val SPRING_RESET_CLEARANCE = BALL_RADIUS + 0.04
private const val CONTACT_EPSILON = 1e-8
private const val RESPAWN_TICKS = TICKS_PER_SECOND / 2

internal enum class RollEvent { IMPACT, FALL, CLEAR }

internal class RollRun(val course: Course, var onEvent: ((RollEvent) -> Unit)? = null) {
    var x = course.start.x
        private set
    var y = course.start.y
        private set
    var velocityX = 0.0
        private set
    var velocityY = 0.0
        private set
    var tiltX = 0.0
        private set
    var tiltY = 0.0
        private set
    var ticks = 0
        private set
    var cleared = false
        private set
    var respawnTicks = 0
        private set
    var falls = 0
        private set
    var lastSpring = -1
        private set
    var springTick = -TICKS_PER_SECOND
        private set

    var springGlideTicks = 0
        private set

    private var lastImpact = -TICKS_PER_SECOND
    private var springContact = -1
    private var gateHold = false
    private val springArmed = BooleanArray(course.springs.size) { true }
    private val shuttleOffsets = DoubleArray(course.shuttles.size) { course.shuttles[it].offset(0.0) }

    // A single primitive array keeps the Bundle independent of class names and makes truncation detectable.
    fun snapshot(stage: Int): DoubleArray = doubleArrayOf(
        stage.toDouble(), x, y, velocityX, velocityY, tiltX, tiltY, ticks.toDouble(),
        respawnTicks.toDouble(), falls.toDouble(), lastSpring.toDouble(), springTick.toDouble(),
        springGlideTicks.toDouble(), lastImpact.toDouble(),
    ) + DoubleArray(springArmed.size) { if (springArmed[it]) 1.0 else 0.0 }

    companion object {
        fun restore(stage: Int, state: DoubleArray?): RollRun? {
            val course = courses.getOrNull(stage) ?: return null
            if (state == null || state.size != 14 + course.springs.size || state.any { !it.isFinite() }) return null
            // A shuttle push can end just outside the board within the contact tolerance.
            val edge = BALL_RADIUS - CONTACT_EPSILON
            val speedLimit = Math.nextUp(MAX_SPEED)
            if (state[0] != stage.toDouble() || state[1] !in edge..BOARD_WIDTH - edge ||
                state[2] !in edge..BOARD_HEIGHT - edge ||
                abs(state[3]) > speedLimit || abs(state[4]) > speedLimit ||
                hypot(state[5], state[6]) > 1.0 + CONTACT_EPSILON
            ) return null
            for (i in 7..13) if (state[i].toInt().toDouble() != state[i]) return null
            return RollRun(course).apply {
                x = state[1]
                y = state[2]
                velocityX = state[3]
                velocityY = state[4]
                tiltX = state[5]
                tiltY = state[6]
                ticks = state[7].toInt()
                respawnTicks = state[8].toInt()
                falls = state[9].toInt()
                lastSpring = state[10].toInt()
                springTick = state[11].toInt()
                springGlideTicks = state[12].toInt()
                lastImpact = state[13].toInt()
                if (ticks !in 0..Int.MAX_VALUE - TICKS_PER_SECOND ||
                    respawnTicks !in 0..RESPAWN_TICKS || falls !in 0..ticks ||
                    lastSpring !in -1..course.springs.lastIndex ||
                    (if (lastSpring == -1) springTick != -TICKS_PER_SECOND else springTick !in 1..ticks) ||
                    springGlideTicks !in 0..SPRING_GLIDE_TICKS ||
                    (springGlideTicks > 0 && (respawnTicks > 0 || ticks - springTick != SPRING_GLIDE_TICKS - springGlideTicks)) ||
                    (lastImpact != -TICKS_PER_SECOND && lastImpact !in 1..ticks)
                ) return null
                if (respawnTicks > 0 && (falls == 0 || x != course.start.x || y != course.start.y ||
                        velocityX != 0.0 || velocityY != 0.0)) return null
                for (i in springArmed.indices) {
                    springArmed[i] = when (state[14 + i]) {
                        0.0 -> false
                        1.0 -> true
                        else -> return null
                    }
                }
                for (i in shuttleOffsets.indices) shuttleOffsets[i] = course.shuttles[i].offset(ticks * STEP_SECONDS)
            }
        }
    }

    fun tilt(horizontal: Double, vertical: Double) {
        if (!horizontal.isFinite() || !vertical.isFinite()) {
            tiltX = 0.0
            tiltY = 0.0
            return
        }
        val length = hypot(horizontal, vertical).coerceAtLeast(1.0)
        tiltX = horizontal / length
        tiltY = vertical / length
    }

    fun shuttleOffset(index: Int): Double = shuttleOffsets[index]

    fun step() {
        if (cleared) return
        ticks++
        val seconds = ticks * STEP_SECONDS
        if (respawnTicks > 0) {
            for (index in course.shuttles.indices) shuttleOffsets[index] = course.shuttles[index].offset(seconds)
            respawnTicks--
            return
        }

        if (advanceShuttles(seconds)) {
            fall()
            return
        }

        for ((index, spring) in course.springs.withIndex()) {
            if (springArmed[index]) continue
            val wall = spring.wall
            val dx = x - x.coerceIn(wall.left, wall.right)
            val dy = y - y.coerceIn(wall.top, wall.bottom)
            if (dx * dx + dy * dy > SPRING_RESET_CLEARANCE * SPRING_RESET_CLEARANCE) springArmed[index] = true
        }

        if (springGlideTicks > 0) {
            springGlideTicks--
        } else {
            applyAcceleration()
        }

        move(horizontal = true)
        move(horizontal = false)

        for (index in course.holes.indices) {
            val (center, radius) = course.holes[index]
            if (inside(center, radius)) {
                fall()
                return
            }
        }
        if (inside(course.exit, EXIT_RADIUS)) {
            cleared = true
            onEvent?.invoke(RollEvent.CLEAR)
        }
    }

    private fun applyAcceleration() {
        var accelerationX = tiltX * 5.5
        var accelerationY = tiltY * 5.5
        for (index in course.boosts.indices) {
            val (area, boostX, boostY, strength) = course.boosts[index]
            if (x in area.left..area.right && y in area.top..area.bottom) {
                accelerationX += boostX * 4.8 * strength
                accelerationY += boostY * 4.8 * strength
            }
        }
        velocityX = (velocityX + accelerationX * STEP_SECONDS) * (1.0 - 2.6 * STEP_SECONDS)
        velocityY = (velocityY + accelerationY * STEP_SECONDS) * (1.0 - 2.6 * STEP_SECONDS)
        val speed = hypot(velocityX, velocityY)
        if (speed > MAX_SPEED) {
            velocityX *= MAX_SPEED / speed
            velocityY *= MAX_SPEED / speed
        } else if (speed < 0.015 && accelerationX == 0.0 && accelerationY == 0.0) {
            velocityX = 0.0
            velocityY = 0.0
        }
    }

    private fun move(horizontal: Boolean) {
        val from = if (horizontal) x else y
        val across = if (horizontal) y else x
        val speed = if (horizontal) velocityX else velocityY
        val target = from + speed * STEP_SECONDS
        springContact = -1
        gateHold = false
        val end = sweep(from, across, target, horizontal)
        if (horizontal) x = end else y = end
        if (end == target) return
        // The glide preserves launch velocity, but a solid contact ends it before applying the response.
        springGlideTicks = 0
        if (springContact >= 0) {
            // Replace both components. The launch uses the same speed cap as the rest of the run.
            val direction = course.springs[springContact].direction
            velocityX = direction.x * MAX_SPEED
            velocityY = direction.y * MAX_SPEED
            springArmed[springContact] = false
            lastSpring = springContact
            springTick = ticks
            springGlideTicks = SPRING_GLIDE_TICKS
            impact(MAX_SPEED)
        } else {
            impact(speed)
            val rebound = if (gateHold) 0.0 else -REBOUND
            if (horizontal) velocityX *= rebound else velocityY *= rebound
        }
    }

    private fun inside(center: Point, radius: Double): Boolean {
        val dx = x - center.x
        val dy = y - center.y
        return dx * dx + dy * dy <= radius * radius
    }

    private fun impact(speed: Double) {
        if (abs(speed) >= 1.0 && ticks - lastImpact >= TICKS_PER_SECOND / 8) {
            lastImpact = ticks
            onEvent?.invoke(RollEvent.IMPACT)
        }
    }

    private fun fall() {
        falls++
        respawnTicks = RESPAWN_TICKS
        springGlideTicks = 0
        x = course.start.x
        y = course.start.y
        velocityX = 0.0
        velocityY = 0.0
        onEvent?.invoke(RollEvent.FALL)
    }

    private fun advanceShuttles(seconds: Double): Boolean {
        var crushed = false
        for (index in course.shuttles.indices) {
            val shuttle = course.shuttles[index]
            val offset = shuttle.offset(seconds)
            val previous = shuttleOffsets[index]
            shuttleOffsets[index] = offset
            val horizontal = shuttle.horizontal
            val position = if (horizontal) x else y
            val across = if (horizontal) y else x
            val wall = shuttle.wall
            val padding = clearance(across, if (horizontal) wall.top else wall.left, if (horizontal) wall.bottom else wall.right)
            if (padding <= 0.0 || crushed) continue
            val forward = offset > previous
            val edge = if (forward) {
                (if (horizontal) wall.right else wall.bottom) + padding
            } else {
                (if (horizontal) wall.left else wall.top) - padding
            }
            val before = edge + previous
            val after = edge + offset
            val hit = if (forward) {
                position >= before - CONTACT_EPSILON && position < after
            } else {
                position <= before + CONTACT_EPSILON && position > after
            }
            if (!hit) continue
            springGlideTicks = 0

            // Move with the leading face. If a second surface blocks the push, restart at the safe spawn.
            val pushed = sweep(position, across, after, horizontal, ignoredShuttle = index)
            if (abs(pushed - after) > CONTACT_EPSILON) {
                crushed = true
            } else {
                val wallSpeed = (offset - previous) / STEP_SECONDS
                if (horizontal) {
                    impact(velocityX - wallSpeed)
                    x = after
                    velocityX = wallSpeed.coerceIn(-MAX_SPEED, MAX_SPEED)
                } else {
                    impact(velocityY - wallSpeed)
                    y = after
                    velocityY = wallSpeed.coerceIn(-MAX_SPEED, MAX_SPEED)
                }
            }
        }
        return crushed
    }

    private fun sweep(
        from: Double,
        across: Double,
        target: Double,
        horizontal: Boolean,
        ignoredShuttle: Int = -1,
    ): Double {
        if (target == from) return from
        val limit = if (horizontal) BOARD_WIDTH else BOARD_HEIGHT
        var end = target.coerceIn(BALL_RADIUS, limit - BALL_RADIUS)
        for (index in course.walls.indices) {
            end = stopAt(course.walls[index], 0.0, 0.0, from, across, end, horizontal)
        }
        for (index in course.shuttles.indices) {
            if (index == ignoredShuttle) continue
            val shuttle = course.shuttles[index]
            val offset = shuttleOffsets[index]
            val dx = if (shuttle.horizontal) offset else 0.0
            val dy = if (shuttle.horizontal) 0.0 else offset
            end = stopAt(shuttle.wall, dx, dy, from, across, end, horizontal)
        }
        for (gate in course.gates) {
            val stop = stopAtGate(gate, from, across, end, horizontal)
            if (stop == from && stop != end) gateHold = true
            end = stop
        }
        for ((index, spring) in course.springs.withIndex()) {
            val stop = stopAt(spring.wall, 0.0, 0.0, from, across, end, horizontal)
            if (stop == end) continue
            val direction = spring.direction
            // A ball held against the spring by another surface must separate before it can fire again.
            val launch = springGlideTicks == 0 && springArmed[index] &&
                direction.horizontal == horizontal && direction.positive == (target < from)
            // Shuttles treat springs as solid. A blocked push restarts the run at the spawn.
            if (ignoredShuttle < 0) springContact = if (launch) index else -1
            end = stop
        }
        return end
    }

    private fun stopAtGate(gate: Gate, from: Double, across: Double, end: Double, horizontal: Boolean): Double {
        if (end == from) return end
        val wall = gate.wall
        val alongArrow = horizontal == gate.direction.horizontal
        if (alongArrow && (end > from) == gate.direction.positive) return end
        val padding = if (horizontal) clearance(across, wall.top, wall.bottom)
        else clearance(across, wall.left, wall.right)
        val near = if (horizontal) wall.left else wall.top
        val far = if (horizontal) wall.right else wall.bottom
        if (padding > 0.0 && from > near - padding + CONTACT_EPSILON && from < far + padding - CONTACT_EPSILON) {
            // After entering in the permitted direction, the ball can stop or leave sideways.
            return if (alongArrow) from else end
        }
        return stopAt(wall, 0.0, 0.0, from, across, end, horizontal)
    }

    private fun stopAt(
        wall: Wall,
        dx: Double,
        dy: Double,
        from: Double,
        across: Double,
        end: Double,
        horizontal: Boolean,
    ): Double {
        // Intersect the axis of movement with the rectangle expanded by the ball's circular radius.
        val padding = if (horizontal) clearance(across - dy, wall.top, wall.bottom)
        else clearance(across - dx, wall.left, wall.right)
        if (padding <= 0.0) return end
        val low = (if (horizontal) wall.left + dx else wall.top + dy) - padding
        val high = (if (horizontal) wall.right + dx else wall.bottom + dy) + padding
        return when {
            from <= low + CONTACT_EPSILON && end > low -> low
            from >= high - CONTACT_EPSILON && end < high -> high
            else -> end
        }
    }

    private fun clearance(across: Double, near: Double, far: Double): Double {
        val distance = maxOf(near - across, across - far, 0.0)
        if (distance >= BALL_RADIUS - 1e-9) return 0.0
        return sqrt(BALL_RADIUS * BALL_RADIUS - distance * distance)
    }
}

internal class FixedClock {
    private var previous = Long.MIN_VALUE
    private var remainder = 0L

    private var previousX = 0.0
    private var previousY = 0.0
    private var previousOffsets = DoubleArray(0)
    private var interpolate = false

    private fun blend(before: Double, current: Double): Float =
        if (interpolate) (before + (current - before) * (remainder / 1_000_000_000.0)).toFloat()
        else current.toFloat()

    fun drawX(run: RollRun) = blend(previousX, run.x)
    fun drawY(run: RollRun) = blend(previousY, run.y)
    fun drawOffset(run: RollRun, index: Int) =
        if (interpolate) blend(previousOffsets[index], run.shuttleOffset(index)) else run.shuttleOffset(index).toFloat()

    fun pause() {
        interpolate = false
        previous = Long.MIN_VALUE
    }

    fun advance(now: Long, run: RollRun) {
        val last = previous
        previous = now
        if (last == Long.MIN_VALUE) return
        val elapsed = now - last
        // Treat frame gaps over 100 ms as suspended time, including for the star timer.
        if (elapsed <= 0 || elapsed > 100_000_000L) return
        remainder += elapsed * TICKS_PER_SECOND
        while (remainder >= 1_000_000_000L && !run.cleared) {
            remainder -= 1_000_000_000L
            previousX = run.x
            previousY = run.y
            if (previousOffsets.size != run.course.shuttles.size) previousOffsets = DoubleArray(run.course.shuttles.size)
            for (i in previousOffsets.indices) previousOffsets[i] = run.shuttleOffset(i)
            val waiting = run.respawnTicks > 0
            run.step()
            interpolate = !run.cleared && previous != Long.MIN_VALUE
            if (waiting || run.respawnTicks > 0) {
                previousX = run.x
                previousY = run.y
            }
        }
    }
}
