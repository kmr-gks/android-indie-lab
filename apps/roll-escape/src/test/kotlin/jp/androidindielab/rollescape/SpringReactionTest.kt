package jp.androidindielab.rollescape

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

class SpringReactionTest {
    private enum class Approach(val delayTicks: Int) {
        PRESS(TICKS_PER_SECOND * 3 / 10),
        RELEASE(TICKS_PER_SECOND * 2 / 5),
    }

    @Test fun fullPressureAndCoastingLeaveTimeToReactOnEveryRamp() {
        val samplePositions = listOf(0.1, 0.3, 0.5, 0.7, 0.9)
        val failures = mutableListOf<String>()
        for ((index, course) in courses.withIndex()) {
            val spring = course.springs.singleOrNull() ?: continue
            val ramp = course.boosts.single { it.strength > 1.0 }
            for (approach in Approach.entries) {
                var successes = 0
                for (position in samplePositions) {
                    val idle = approachSpring(course, spring, position, approach)
                    finishDelay(idle, approach)
                    idle.tilt(0.0, 0.0)
                    // Include the unattended coast after the glide, until surface friction has stopped the ball.
                    repeat(2 * TICKS_PER_SECOND) { idle.step() }
                    assertEquals("Stage ${index + 1}, $approach, position=$position: unattended fall", 0, idle.falls)

                    for (degrees in listOf(-20, 0, 20)) for (strength in listOf(0.8, 1.0)) {
                        val run = approachSpring(course, spring, position, approach)
                        var crossed = finishDelay(run, approach) { hasCrossed(it, spring.direction, ramp.area) }
                        val angle = degrees * PI / 180.0
                        val dx = spring.direction.x
                        val dy = spring.direction.y
                        run.tilt(strength * (dx * cos(angle) - dy * sin(angle)),
                            strength * (dx * sin(angle) + dy * cos(angle)))
                        repeat(TICKS_PER_SECOND) {
                            if (!crossed && run.falls == 0) {
                                run.step()
                                crossed = hasCrossed(run, spring.direction, ramp.area)
                            }
                        }
                        if (crossed && run.falls == 0) successes++
                    }
                }
                println("Stage ${index + 1}: ${approach.name}=$successes/30")
                if (successes < 27) failures.add("Stage ${index + 1}, $approach: $successes/30")
            }
        }
        assertTrue(failures.joinToString(), failures.isEmpty())
    }

    private fun approachSpring(course: Course, spring: Spring, position: Double, approach: Approach): RollRun {
        val wall = spring.wall
        val direction = spring.direction
        val face = when (direction) {
            Direction.LEFT -> wall.left
            Direction.RIGHT -> wall.right
            Direction.UP -> wall.top
            Direction.DOWN -> wall.bottom
        }
        val distance = BALL_RADIUS + 0.34
        val start = if (direction.horizontal) Point(face + direction.x * distance, wall.top + position * (wall.bottom - wall.top))
            else Point(wall.left + position * (wall.right - wall.left), face + direction.y * distance)
        val run = RollRun(course.copy(start = start))
        run.tilt(-direction.x.toDouble(), -direction.y.toDouble())
        var released = false
        while (run.lastSpring < 0 && run.ticks < 2 * TICKS_PER_SECOND && run.falls == 0) {
            val along = if (direction.horizontal) (run.x - face) * direction.x else (run.y - face) * direction.y
            if (approach == Approach.RELEASE && !released && along <= BALL_RADIUS + 0.075) {
                run.tilt(0.0, 0.0)
                released = true
            }
            run.step()
        }
        assertEquals("Spring contact at $position on ${course.start}", 0, run.lastSpring)
        assertEquals(approach == Approach.RELEASE, released)
        assertEquals(0, run.falls)
        return run
    }

    private fun finishDelay(run: RollRun, approach: Approach, crossed: (RollRun) -> Boolean = { false }): Boolean {
        var completed = crossed(run)
        repeat(approach.delayTicks) {
            run.step()
            completed = completed || crossed(run)
        }
        return completed
    }

    private fun hasCrossed(run: RollRun, direction: Direction, area: Wall): Boolean = when (direction) {
        Direction.LEFT -> run.x <= area.left - BALL_RADIUS
        Direction.RIGHT -> run.x >= area.right + BALL_RADIUS
        Direction.UP -> run.y <= area.top - BALL_RADIUS
        Direction.DOWN -> run.y >= area.bottom + BALL_RADIUS
    }
}
