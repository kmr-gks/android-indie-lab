package jp.androidindielab.rollescape

import org.junit.Assert.assertTrue
import org.junit.Test

class WallTest {
    @Test fun shuttleEndGapsAreNeverJustBelowBallDiameter() {
        val failures = mutableListOf<String>()
        courses.forEachIndexed { stage, course ->
            for (shuttle in course.shuttles) {
                // Align the travel axis with x so vertical shuttles use the same checks.
                fun Wall.aligned() = if (shuttle.horizontal) this else Wall(top, left, bottom, right)
                val wall = shuttle.wall.aligned()
                val limit = if (shuttle.horizontal) BOARD_WIDTH else BOARD_HEIGHT
                val end = wall.right + shuttle.travel
                val obstacles = course.walls.map { it.aligned() }
                    .filter { it.top < wall.bottom && it.bottom > wall.top }
                val before = obstacles.filter { it.right <= wall.left }.maxOfOrNull { it.right } ?: 0.0
                val after = obstacles.filter { it.left >= end }.minOfOrNull { it.left } ?: limit
                for (gap in listOf(wall.left - before, after - end)) {
                    val epsilon = 1e-9
                    if (gap >= 0.30 - epsilon && gap < 2 * BALL_RADIUS - epsilon) {
                        failures += "Stage ${stage + 1}: $shuttle gap=$gap"
                    }
                }
            }
        }
        assertTrue(failures.joinToString("\n"), failures.isEmpty())
    }

    @Test fun stage20SlidesPastLowerJunction() {
        val run = RollRun(courses[19])
        run.tilt(1.0, 1.0)
        repeat(3 * TICKS_PER_SECOND) { run.step() }
        assertTrue(run.y > 11.15)
    }

    @Test fun slideAcrossEveryInteriorWallEndUnderPressure() {
        // Extend each face with a flush neighbour to isolate both ends from other obstacles.
        courses.forEachIndexed { stage, course ->
            for (wall in course.walls) for (vertical in listOf(true, false)) {
                val low = if (vertical) wall.top else wall.left
                val high = if (vertical) wall.bottom else wall.right
                val limit = if (vertical) BOARD_HEIGHT else BOARD_WIDTH
                for (edge in listOf(low, high)) {
                    if (edge !in 0.4..limit - 0.4) continue
                    val a = if (edge == low) edge - 0.4 else edge
                    val b = if (edge == low) edge else edge + 0.4
                    val neighbour = if (vertical) wall.copy(top = a, bottom = b) else wall.copy(left = a, right = b)
                    for (push in listOf(-1.0, 1.0)) {
                        val near = if (vertical) wall.left else wall.top
                        val far = if (vertical) wall.right else wall.bottom
                        val across = if (push > 0) near - BALL_RADIUS else far + BALL_RADIUS
                        if (across !in BALL_RADIUS..(if (vertical) BOARD_WIDTH else BOARD_HEIGHT) - BALL_RADIUS) continue
                        val along = if (edge == low) 1.0 else -1.0
                        val from = edge - along * 0.1
                        val start = if (vertical) Point(across, from) else Point(from, across)
                        val run = RollRun(Course(start, Point(-1.0, -1.0), 1, 2, listOf(wall, neighbour)))
                        if (vertical) run.tilt(push, along) else run.tilt(along, push)
                        repeat(42) { run.step() }
                        val end = if (vertical) run.y else run.x
                        assertTrue("stage ${stage + 1} $wall at $edge", (end - edge) * along > 0.01)
                    }
                }
            }
        }
    }
}
