package jp.androidindielab.rollescape

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.hypot

class CourseTest {
    // A checkpoint route for each board. The controller uses the same bounded tilt as a drag,
    // updates 15 times per second, and has no access to obstacle timing or to private state.
    private val checkpoints = listOf(
        emptyList(),
        listOf(Point(10.0, 9.0), Point(10.0, 6.4)),
        listOf(Point(2.5, 9.7), Point(4.6, 6.3), Point(6.5, 4.1), Point(9.8, 3.1)),
        listOf(Point(6.0, 9.2), Point(6.0, 6.7)),
        listOf(Point(6.0, 13.3), Point(6.0, 5.0), Point(6.4, 3.6)),
        listOf(Point(9.5, 12.6), Point(9.5, 9.7), Point(2.5, 9.5), Point(2.5, 6.1),
            Point(9.45, 6.1), Point(9.45, 3.3)),
        listOf(Point(5.7, 10.9), Point(2.6, 10.9), Point(2.6, 8.6), Point(9.4, 8.6),
            Point(9.4, 4.8), Point(4.8, 4.6)),
        listOf(Point(8.8, 14.1), Point(9.15, 12.2), Point(9.15, 3.4),
            Point(9.25, 0.89), Point(6.85, 0.89), Point(5.95, 1.85), Point(4.8, 2.05)),
        listOf(Point(4.0, 11.9), Point(4.02, 3.6), Point(4.1, 1.65), Point(8.8, 1.65)),
        listOf(Point(8.0, 13.9), Point(9.6, 12.6), Point(9.6, 9.0), Point(8.5, 7.95),
            Point(2.55, 7.95), Point(2.55, 5.8), Point(5.7, 4.95), Point(9.4, 5.05), Point(9.4, 3.4)),
    )

    @Test fun allTenCoursesCanEarnThreeStarsWithTimeToSpare() {
        assertEquals(10, courses.size)
        assertEquals(courses.size, checkpoints.size)
        val failures = mutableListOf<String>()
        courses.forEachIndexed { index, course ->
            val run = RollRun(course)
            val route = checkpoints[index] + course.exit
            var waypoint = 0
            var lastFall: Point? = null
            while (!run.cleared && run.ticks < course.silverSeconds * TICKS_PER_SECOND) {
                if (run.ticks % 8 == 0) {
                    if (run.respawnTicks > 0) waypoint = 0
                    val destination = route[waypoint]
                    if (waypoint < route.lastIndex && hypot(destination.x - run.x, destination.y - run.y) < 0.43) {
                        waypoint++
                    }
                    val target = route[waypoint]
                    run.tilt(1.5 * (target.x - run.x) - 0.75 * run.velocityX,
                        1.5 * (target.y - run.y) - 0.75 * run.velocityY)
                }
                val falls = run.falls
                val previous = Point(run.x, run.y)
                run.step()
                if (run.falls != falls) lastFall = previous
            }
            val time = run.ticks.toDouble() / TICKS_PER_SECOND
            println("Stage ${index + 1}: ${"%.2f".format(time)}s, ${run.falls} falls")
            if (!run.cleared || time > course.goldSeconds - 3 || time > course.goldSeconds * 0.85) {
                failures += "Stage ${index + 1}: time=$time, gold=${course.goldSeconds}, " +
                    "checkpoint=$waypoint, position=(${run.x}, ${run.y}), falls=${run.falls}, lastFall=$lastFall"
            }
        }
        assertTrue(failures.joinToString("\n"), failures.isEmpty())
    }
}
