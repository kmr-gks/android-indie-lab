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
        listOf(Point(2.5, 13.5), Point(2.45, 7.05), Point(1.1, 6.05), Point(1.1, 3.0), Point(2.6, 1.8), Point(6.0, 1.55)),
        listOf(Point(5.5, 3.9), Point(5.5, 10.7), Point(5.45, 11.5), Point(8.6, 11.45)),
        listOf(Point(2.2, 6.45), Point(2.15, 7.4), Point(1.05, 9.05), Point(1.15, 12.9),
            Point(3.45, 14.15), Point(6.6, 14.45)),
        listOf(Point(8.95, 12.35), Point(9.1, 5.0), Point(10.85, 5.0)),
        listOf(Point(2.65, 12.65), Point(2.65, 3.9), Point(1.4, 3.9), Point(7.1, 4.35),
            Point(9.8, 4.45)),
        listOf(Point(1.9, 3.4), Point(6.0, 3.4), Point(6.0, 2.05), Point(6.0, 10.95), Point(9.3, 11.25)),
        listOf(Point(9.8, 4.8), Point(2.0, 4.1), Point(2.0, 1.8), Point(2.0, 9.1)),
        listOf(Point(8.2, 6.6), Point(8.5, 9.2)),
        listOf(Point(2.0, 6.65), Point(9.05, 6.25), Point(9.1, 9.55), Point(8.4, 11.3)),
        listOf(Point(1.65, 4.0), Point(3.2, 3.5), Point(6.9, 3.6), Point(7.0, 9.5), Point(5.9, 9.6)),
        listOf(Point(2.5, 5.0), Point(3.3, 4.3), Point(9.6, 4.4), Point(9.65, 10.85)),
        listOf(Point(9.65, 13.7), Point(9.65, 4.1), Point(10.7, 4.1), Point(5.0, 4.1)),
        listOf(Point(2.65, 7.5), Point(2.65, 4.25), Point(8.55, 4.1), Point(9.7, 6.1), Point(9.7, 10.4)),
        listOf(Point(2.0, 6.75), Point(3.0, 9.1), Point(6.35, 10.1), Point(7.2, 10.65), Point(9.55, 10.6), Point(9.65, 7.15)),
        listOf(Point(8.85, 12.85), Point(8.95, 5.7), Point(10.8, 5.7), Point(8.55, 5.7),
            Point(8.5, 3.3), Point(6.25, 3.1), Point(5.85, 4.9), Point(3.25, 4.35)),
        listOf(Point(2.25, 3.85), Point(6.25, 3.9), Point(9.6, 4.0), Point(10.2, 7.0)),
        listOf(Point(9.7, 11.4), Point(9.7, 13.75), Point(9.7, 4.6), Point(8.4, 2.45), Point(4.5, 2.0)),
        listOf(Point(9.0, 5.25), Point(9.0, 8.55), Point(6.45, 11.8), Point(3.4, 11.8)),
        listOf(Point(6.2, 13.0), Point(6.25, 10.0), Point(8.25, 9.7), Point(8.25, 10.55),
            Point(8.25, 4.2), Point(6.4, 3.55)),
        listOf(Point(9.3, 13.7), Point(9.65, 11.05), Point(9.65, 8.15), Point(8.3, 7.2),
            Point(2.8, 7.5), Point(2.75, 1.35), Point(3.5, 3.6), Point(6.6, 4.0), Point(8.2, 3.5)),
    )

    private fun playRoute(index: Int): List<Point> =
        if (index == 6) listOf(Point(7.9, 10.7)) + checkpoints[index] else checkpoints[index]

    private data class Input(val delay: Int = 0, val angle: Double = 0.0, val strength: Double = 1.0)
    private val variations = listOf(Input(5, 0.04, 0.96), Input(9, -0.04, 0.94))

    private data class Drive(val run: RollRun, val waypoint: Int, val trace: Long, val springs: Set<Int>, val lastFall: Point?)

    private fun drive(
        index: Int,
        course: Course = courses[index],
        input: Input = Input(),
        waypoints: List<Point> = checkpoints[index],
    ): Drive {
        val run = RollRun(course)
        val route = waypoints + course.exit
        val springTargets = route.map { target ->
            courses[index].springs.indexOfFirst {
                target.x in it.wall.left..it.wall.right && target.y in it.wall.top..it.wall.bottom
            }
        }
        val cos = kotlin.math.cos(input.angle)
        val sin = kotlin.math.sin(input.angle)
        var waypoint = 0
        var trace = 0L
        val springs = mutableSetOf<Int>()
        var lastFall: Point? = null
        val delayed = ArrayDeque<Pair<Int, Point>>()
        var pending = Point(0.0, 0.0)
        while (!run.cleared && run.ticks < course.silverSeconds * TICKS_PER_SECOND) {
            if (run.ticks % 8 == 0) {
                if (run.respawnTicks > 0) waypoint = 0
                val destination = route[waypoint]
                val spring = springTargets[waypoint]
                val dx = destination.x - run.x
                val dy = destination.y - run.y
                val reached = if (spring < 0) {
                    hypot(dx, dy) < 0.43
                } else if (course.springs.isNotEmpty()) {
                    run.lastSpring == spring && run.ticks - run.springTick < 8
                } else {
                    val horizontal = courses[index].springs[spring].direction.horizontal
                    (if (horizontal) kotlin.math.abs(dx) else kotlin.math.abs(dy)) <= BALL_RADIUS + 0.051 &&
                        (if (horizontal) kotlin.math.abs(dy) else kotlin.math.abs(dx)) < 0.35
                }
                if (waypoint < route.lastIndex && reached) waypoint++
                val target = route[waypoint]
                val x = 1.5 * (target.x - run.x) - 0.75 * run.velocityX
                val y = 1.5 * (target.y - run.y) - 0.75 * run.velocityY
                pending = Point(x, y)
            }
            if (run.ticks % 8 == 0 && input.delay == 0) {
                run.tilt(pending.x, pending.y)
            }
            // Queue an actual delayed tilt command, holding the previous input between updates.
            if (input.delay != 0 && run.ticks % 8 == 0) {
                delayed.addLast(run.ticks + input.delay to pending)
            }
            if (delayed.firstOrNull()?.first == run.ticks) {
                val (_, tilt) = delayed.removeFirst()
                val length = hypot(tilt.x, tilt.y).coerceAtLeast(1.0)
                run.tilt(input.strength * (tilt.x * cos - tilt.y * sin) / length,
                    input.strength * (tilt.x * sin + tilt.y * cos) / length)
            }
            val falls = run.falls
            val previous = Point(run.x, run.y)
            run.step()
            trace = (trace * 31 + run.x.toBits()) * 31 + run.y.toBits()
            if (run.springTick == run.ticks) springs.add(run.lastSpring)
            if (run.falls != falls) lastFall = previous
        }
        return Drive(run, waypoint, trace, springs, lastFall)
    }

    @Test fun allCoursesCanEarnThreeStarsWithTimeToSpareAndTwoStarsWithInputErrors() {
        assertEquals(30, courses.size)
        assertEquals(courses.size, checkpoints.size)
        val failures = mutableListOf<String>()
        courses.forEachIndexed { index, course ->
            for (input in listOf(Input()) + variations) {
                val (run, waypoint, _, springs, lastFall) = drive(index, course, input, playRoute(index))
                val time = run.ticks.toDouble() / TICKS_PER_SECOND
                val nominal = input.delay == 0
                println("Stage ${index + 1}: ${"%.2f".format(java.util.Locale.ROOT, time)}s, " +
                    "gold=${course.goldSeconds}, silver=${course.silverSeconds}, delay=${input.delay}, falls=${run.falls}, springs=$springs")
                if (!run.cleared || (nominal && (time > course.goldSeconds - 3 ||
                        time > course.goldSeconds * 0.85 || run.falls > 0 || springs.size != course.springs.size))) {
                    failures += "Stage ${index + 1}: time=$time, input=$input, " +
                        "checkpoint=$waypoint, position=(${run.x}, ${run.y}), falls=${run.falls}, lastFall=$lastFall"
                }
            }
        }
        assertTrue(failures.joinToString("\n"), failures.isEmpty())
    }

    @Test fun mainGimmickChangesEachNewCourse() {
        for (index in 10..courses.lastIndex) {
            val course = courses[index]
            if (index == 18) {
                // The gate denies the direct route in stage 19, forcing the open side of the loop.
                assertTrue(drive(index, course.copy(gates = emptyList()), waypoints = emptyList()).run.cleared)
                assertTrue(!drive(index, waypoints = emptyList()).run.cleared)
                continue
            }
            val modified = when {
                course.springs.isNotEmpty() -> course.copy(
                    walls = course.walls + course.springs.map { it.wall }, springs = emptyList())
                course.gates.isNotEmpty() -> course.copy(gates = course.gates.map { gate ->
                    gate.copy(direction = Direction.entries.first {
                        it.x == -gate.direction.x && it.y == -gate.direction.y
                    })
                })
                course.shuttles.isNotEmpty() -> course.copy(shuttles = emptyList())
                else -> course.copy(boosts = emptyList())
            }
            val normal = drive(index).run
            val changed = drive(index, modified).run
            assertTrue("Stage ${index + 1}: normal=${normal.ticks}, changed=${changed.ticks}",
                !changed.cleared || kotlin.math.abs(normal.ticks - changed.ticks) >= TICKS_PER_SECOND / 5 ||
                    changed.falls != normal.falls)
        }
    }

    @Test fun geometryKeepsSpawnExitAndTracksInsideTheBoard() {
        fun wallFits(wall: Wall) = wall.left >= 0 && wall.left < wall.right && wall.right <= BOARD_WIDTH &&
            wall.top >= 0 && wall.top < wall.bottom && wall.bottom <= BOARD_HEIGHT
        fun distance(point: Point, wall: Wall) = hypot(
            point.x - point.x.coerceIn(wall.left, wall.right), point.y - point.y.coerceIn(wall.top, wall.bottom),
        )
        courses.forEachIndexed { index, course ->
            val stage = "Stage ${index + 1}"
            val tracks = course.shuttles.map {
                assertTrue(stage, it.period > 0 && it.travel > 0 && it.phase in 0.0..1.0)
                it.wall.copy(right = it.wall.right + if (it.horizontal) it.travel else 0.0,
                    bottom = it.wall.bottom + if (it.horizontal) 0.0 else it.travel)
            }
            val solidAreas = course.walls + tracks + course.springs.map { it.wall } + course.gates.map { it.wall }
            assertTrue(stage, (solidAreas + course.boosts.map { it.area }).all(::wallFits))
            for ((point, padding) in listOf(course.start to BALL_RADIUS, course.exit to EXIT_RADIUS)) {
                assertTrue(stage, point.x in padding..(BOARD_WIDTH - padding) && point.y in padding..(BOARD_HEIGHT - padding))
                assertTrue(stage, solidAreas.all { distance(point, it) >= padding })
                assertTrue(stage, course.holes.all { hypot(point.x - it.center.x, point.y - it.center.y) >= it.radius + padding })
            }
            for (hole in course.holes) {
                // Stage 8's original upper hole clips the rim by 0.01 board units.
                val tolerance = if (index == 7) 0.010001 else 0.0
                val radius = hole.radius - tolerance
                assertTrue(stage, hole.radius > 0 && hole.center.x in radius..(BOARD_WIDTH - radius) &&
                    hole.center.y in radius..(BOARD_HEIGHT - radius))
            }
            assertTrue(stage, course.goldSeconds > 0 && course.silverSeconds > course.goldSeconds)
        }
    }

    @Test fun originalCoursesMatchBaselineAtEveryTick() {
        // Captured with the same inputs against 0.1.4 before adding the new physics.
        val baseline = listOf(
            881 to -1950744168183260267L,
            1133 to 8907990796033897169L,
            1213 to -1710098050523179408L,
            1130 to -5614504871319142682L,
            1023 to -4437651264173512645L,
            2271 to 2506226130550965492L,
            2217 to 5384930341922226774L,
            1727 to -612124034171650043L,
            1284 to -4483574904029992797L,
            2288 to 8819082280696408529L,
        )
        for ((index, expected) in baseline.withIndex()) {
            val actual = drive(index)
            assertEquals("Stage ${index + 1}", expected, actual.run.ticks to actual.trace)
        }
    }
}
