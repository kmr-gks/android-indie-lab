package jp.androidindielab.rollescape

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.PriorityQueue
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.sqrt

class CourseReachabilityTest {
    @Test fun narrowPocketsBehindSpringsAreUnreachableFromTheStart() {
        val failures = mutableListOf<Int>()
        val playable = Wall(BALL_RADIUS, BALL_RADIUS, BOARD_WIDTH - BALL_RADIUS, BOARD_HEIGHT - BALL_RADIUS)
        val padding = BALL_RADIUS / sqrt(2.0)
        for ((index, course) in courses.withIndex()) {
            if (course.springs.isEmpty()) continue
            // The square padding is contained in the ball's circular clearance. Ignoring gates,
            // holes and shuttles also makes this a superset of the centers the ball can reach.
            val solids = (course.walls + course.springs.map { it.wall }).map {
                Wall(it.left - padding, it.top - padding, it.right + padding, it.bottom + padding)
            }
            for (spring in course.springs) {
                val wall = spring.wall
                val pocket = when (spring.direction) {
                    Direction.LEFT -> wall.copy(left = wall.right, right = BOARD_WIDTH)
                    Direction.RIGHT -> wall.copy(left = 0.0, right = wall.left)
                    Direction.UP -> wall.copy(top = wall.bottom, bottom = BOARD_HEIGHT)
                    Direction.DOWN -> wall.copy(top = 0.0, bottom = wall.top)
                }
                val depth = if (spring.direction.horizontal) pocket.right - pocket.left else pocket.bottom - pocket.top
                // Preserve routes with room for at least four ball diameters behind the spring.
                if (depth <= 0.0 || depth >= 8 * BALL_RADIUS) continue
                val reachable = canReachCell(course.start, solids, playable) {
                    it.left < pocket.right && it.right > pocket.left &&
                        it.top < pocket.bottom && it.bottom > pocket.top
                }
                if (reachable) failures += index + 1
            }
        }
        assertTrue("Reachable narrow pockets behind springs on stages $failures", failures.isEmpty())
    }

    @Test fun everySpringIsNecessaryAndTheSameSearchCanClearWithIt() {
        val failures = mutableListOf<Int>()
        for ((index, course) in courses.withIndex()) {
            if (course.springs.isEmpty()) continue
            val ramp = course.boosts.single { it.strength > 1 }
            val inactive = course.copy(walls = course.walls + course.springs.map { it.wall }, springs = emptyList())
            checkMaximumRunUp(course, ramp)
            val with = fastRoute(course)
            val without = fastRoute(inactive)
            assertTrue("Stage ${index + 1} cleared with an inactive spring", without.ticks == null)
            assertFalse("Stage ${index + 1} has a way around the ramp",
                connected(inactive.start, inactive.exit, inactive.walls + ramp.area))
            println("Spring stage ${index + 1}: search=${with.ticks}, inactive=unreachable")
            if (with.ticks == null || !with.springFired) failures.add(index + 1)
        }
        assertTrue("Search could not clear $failures", failures.isEmpty())
    }

    @Test fun replacingGatesWithWallsBlocksTheRouteExceptForTheStage19Detour() {
        val failures = mutableListOf<String>()
        for ((index, course) in courses.withIndex()) {
            if (course.gates.isEmpty()) continue
            val sealed = course.copy(walls = course.walls + course.gates.map { it.wall }, gates = emptyList())
            val without = fastRoute(sealed)
            // The spring test already searches the unmodified board when both gimmicks are present.
            val with = if (course.springs.isEmpty()) fastRoute(course) else null
            println("Gate stage ${index + 1}: search=${with?.ticks}, wall=${without.ticks}, cut=${without.cutOff}")
            if (with != null && with.ticks == null) failures.add("Normal stage ${index + 1}")
            if (index == 18) {
                val open = fastRoute(course.copy(gates = emptyList()))
                println("Gate stage 19 with gate removed: search=${open.ticks}")
                if (open.ticks == null || without.ticks == null || without.ticks - open.ticks < TICKS_PER_SECOND) {
                    failures.add("Stage 19's closed gate must force a longer route than the open shortcut")
                }
            } else if (!without.cutOff) {
                failures.add("Stage ${index + 1} has a bypass around the sealed gates")
            }
        }
        assertTrue(failures.joinToString(), failures.isEmpty())
    }

    private fun checkMaximumRunUp(course: Course, ramp: Boost) {
        val ascentX = -ramp.x
        val ascentY = -ramp.y
        // Outside the ramp, none of the other surfaces can raise the uphill component above ordinary drag speed.
        assertTrue(course.boosts.filter { it != ramp }.all { it.x * ascentX + it.y * ascentY <= 0 })
        assertTrue(course.shuttles.all {
            val alongRamp = if (it.horizontal) ascentX != 0.0 else ascentY != 0.0
            !alongRamp || 2 * it.travel / it.period < 1.6
        })
        assertTrue(course.springs.all { it.direction.x == ascentX.toInt() && it.direction.y == ascentY.toInt() })
        val area = ramp.area
        assertFalse(course.start.x in area.left..area.right && course.start.y in area.top..area.bottom)
        val horizontal = ascentX != 0.0
        val near = if (horizontal) area.left else area.top
        val far = if (horizontal) area.right else area.bottom
        val sides = if (horizontal) listOf(area.top, area.bottom) else listOf(area.left, area.right)
        val crossLimit = if (horizontal) BOARD_HEIGHT else BOARD_WIDTH
        // Every transverse edge is on the rim or against a wall. This prevents entering partway up the ramp.
        for (edge in sides) {
            assertTrue("The ramp can be entered through its side at $edge", edge == 0.0 || edge == crossLimit ||
                course.walls.any {
                    val adjacent = if (horizontal) edge in it.top..it.bottom else edge in it.left..it.right
                    val start = if (horizontal) it.left else it.top
                    val end = if (horizontal) it.right else it.bottom
                    adjacent && start - BALL_RADIUS < near && end + BALL_RADIUS > far
                })
        }
        val width = far - near
        // Rotate an isolated copy of the ramp to one dimension and enter at the maximum ordinary speed.
        // With full uphill tilt and no lateral motion this bounds all possible tilted approaches.
        val runway = Course(Point(0.3, 8.0), Point(11.5, 8.0), 20, 30,
            boosts = listOf(Boost(Wall(8.0, 0.0, 8.0 + width, BOARD_HEIGHT), -1.0, 0.0, ramp.strength)))
        val run = RollRun(runway)
        run.tilt(1.0, 0.0)
        var max = run.x
        repeat(1500) {
            run.step()
            max = maxOf(max, run.x)
        }
        assertTrue("The maximum run-up must enter the ramp", max > 8.0)
        assertTrue("The maximum run-up crossed the ramp", max < 8.0 + width - 0.1)
        assertFalse(run.cleared)

        // Also start just before the edge at a speed above the discrete steady-state maximum.
        // Full uphill drag maximizes every subsequent velocity component along the climb.
        val bound = RollRun(runway.copy(start = Point(7.975, 8.0)))
        fields.single { it.name == "velocityX" }.setDouble(bound, 5.5 / 2.6)
        bound.tilt(1.0, 0.0)
        repeat(1500) {
            bound.step()
            assertTrue("The upper-bound entry speed crossed the ramp", bound.x < 8.0 + width - 0.1)
        }
    }

    private data class SearchResult(val ticks: Int?, val cutOff: Boolean = false, val springFired: Boolean = false)

    private fun fastRoute(course: Course): SearchResult {
        val solid = course.walls + course.springs.map { it.wall }
        // Before discretizing motion, certify disconnected layouts with exact rectangle edges.
        // This deliberately ignores the ball radius, holes, shuttles, and gate directions.
        if (!connected(course.start, course.exit, solid)) return SearchResult(null, cutOff = true)

        val navigation = Navigation(course, solid)
        val spring = course.springs.singleOrNull()
        val ramp = course.boosts.singleOrNull { it.strength > 1 }
        val exit = navigation.distances { x, y -> hypot(x - course.exit.x, y - course.exit.y) < 0.46 }
        val launch = spring?.let { navigation.distances { x, y -> nearLaunchFace(it, x, y) } }
        val springPenalty = if (spring == null) 0.0 else navigation.minimumOverLaunchFace(spring, exit) + 2
        var frontier = listOf(ScoredRun(RollRun(course), 0.0))
        val candidates = LinkedHashMap<MotionCell, ScoredRun>()
        val angles = (0 until 16).map { it * Math.PI / 8 }.map { Point(cos(it), sin(it)) } + Point(0.0, 0.0)
        repeat(course.silverSeconds * 5) {
            candidates.clear()
            for ((run) in frontier) {
                val seekingSpring = spring != null && ramp != null && needsLaunch(run, spring, ramp)
                val field = if (seekingSpring) launch!! else exit
                val guide = navigation.guide(run, field, if (seekingSpring) spring else null)
                for (input in angles + guide) {
                    val next = fork(run)
                    next.tilt(input.x, input.y)
                    repeat(TICKS_PER_SECOND / 5) {
                        next.step()
                        if (next.cleared) return SearchResult(next.ticks, springFired = next.lastSpring >= 0)
                    }
                    if (next.falls > 0) continue
                    val launching = spring != null && ramp != null && !needsLaunch(next, spring, ramp)
                    val path = navigation.at(if (launching || launch == null) exit else launch, next.x, next.y)
                    if (!path.isFinite()) continue
                    val cell = MotionCell((next.x / 0.27).toInt(), (next.y / 0.27).toInt(),
                        (next.velocityX / 0.65).toInt(), (next.velocityY / 0.65).toInt(), launching)
                    val score = path + (if (!launching) springPenalty else 0.0) -
                        0.08 * (next.velocityX * input.x + next.velocityY * input.y)
                    if (score < (candidates[cell]?.score ?: Double.POSITIVE_INFINITY)) {
                        candidates[cell] = ScoredRun(next, score)
                    }
                }
            }
            frontier = candidates.values.sortedBy { it.score }.take(84)
            if (frontier.isEmpty()) return SearchResult(null)
        }
        return SearchResult(null)
    }

    private fun needsLaunch(run: RollRun, spring: Spring, ramp: Boost): Boolean {
        val direction = spring.direction
        val exitEdge = when (direction) {
            Direction.LEFT -> ramp.area.left
            Direction.RIGHT -> ramp.area.right
            Direction.UP -> ramp.area.top
            Direction.DOWN -> ramp.area.bottom
        }
        val progress = if (direction.horizontal) (run.x - exitEdge) * direction.x else (run.y - exitEdge) * direction.y
        return run.lastSpring < 0 || (progress < 0 && direction.x * run.velocityX + direction.y * run.velocityY <= 0)
    }

    private data class MotionCell(val x: Int, val y: Int, val vx: Int, val vy: Int, val launching: Boolean)
    private data class ScoredRun(val run: RollRun, val score: Double)

    // Fork the live physics state in the test. Every successor is stepped by the production engine.
    private val fields = RollRun::class.java.declaredFields.filter {
        it.type.isPrimitive || it.type.isArray
    }.onEach { it.isAccessible = true }

    private fun fork(source: RollRun): RollRun {
        val next = RollRun(source.course)
        for (field in fields) {
            when (field.type) {
                Double::class.javaPrimitiveType -> field.setDouble(next, field.getDouble(source))
                Int::class.javaPrimitiveType -> field.setInt(next, field.getInt(source))
                Boolean::class.javaPrimitiveType -> field.setBoolean(next, field.getBoolean(source))
                DoubleArray::class.java -> (field.get(source) as DoubleArray).copyInto(field.get(next) as DoubleArray)
                BooleanArray::class.java -> (field.get(source) as BooleanArray).copyInto(field.get(next) as BooleanArray)
                else -> error("Unsupported simulation field: ${field.name}")
            }
        }
        return next
    }

    private fun connected(start: Point, exit: Point, solids: List<Wall>): Boolean =
        canReachCell(start, solids, Wall(0.0, 0.0, BOARD_WIDTH, BOARD_HEIGHT)) {
            val dx = exit.x - exit.x.coerceIn(it.left, it.right)
            val dy = exit.y - exit.y.coerceIn(it.top, it.bottom)
            hypot(dx, dy) <= EXIT_RADIUS
        }

    private fun canReachCell(start: Point, solids: List<Wall>, bounds: Wall, destination: (Wall) -> Boolean): Boolean {
        val xs = (listOf(bounds.left, bounds.right) + solids.flatMap { listOf(it.left, it.right) })
            .filter { it in bounds.left..bounds.right }.distinct().sorted()
        val ys = (listOf(bounds.top, bounds.bottom) + solids.flatMap { listOf(it.top, it.bottom) })
            .filter { it in bounds.top..bounds.bottom }.distinct().sorted()
        val width = xs.size - 1
        val height = ys.size - 1
        val startX = xs.indexOfLast { it <= start.x }.coerceAtMost(width - 1)
        val startY = ys.indexOfLast { it <= start.y }.coerceAtMost(height - 1)
        val startNode = startY * width + startX
        val queue = ArrayDeque<Int>()
        val seen = BooleanArray(width * height)
        queue.add(startNode)
        seen[startNode] = true
        while (queue.isNotEmpty()) {
            val cell = queue.removeFirst()
            val col = cell % width
            val row = cell / width
            if (destination(Wall(xs[col], ys[row], xs[col + 1], ys[row + 1]))) return true
            for ((x, y) in listOf(col - 1 to row, col + 1 to row, col to row - 1, col to row + 1)) {
                if (x !in 0 until width || y !in 0 until height || seen[y * width + x]) continue
                val cx = (xs[x] + xs[x + 1]) / 2
                val cy = (ys[y] + ys[y + 1]) / 2
                if (solids.any { cx in it.left..it.right && cy in it.top..it.bottom }) continue
                seen[y * width + x] = true
                queue.add(y * width + x)
            }
        }
        return false
    }

    private class Navigation(private val course: Course, solids: List<Wall>) {
        private val spacing = 0.2
        private val width = (BOARD_WIDTH / spacing).toInt()
        private val height = (BOARD_HEIGHT / spacing).toInt()
        private val points = List(width * height) { Point((it % width + 0.5) * spacing, (it / width + 0.5) * spacing) }
        private val clear = BooleanArray(points.size) { i ->
            val (x, y) = points[i]
            solids.none { hypot(x - x.coerceIn(it.left, it.right), y - y.coerceIn(it.top, it.bottom)) < 0.18 } &&
                course.holes.none { hypot(x - it.center.x, y - it.center.y) < it.radius }
        }

        private fun neighbors(i: Int) = sequence {
            for (dy in -1..1) for (dx in -1..1) {
                val x = i % width + dx
                val y = i / width + dy
                if ((dx != 0 || dy != 0) && x in 0 until width && y in 0 until height) yield(y * width + x)
            }
        }

        private fun allowed(from: Point, to: Point): Boolean = course.gates.none { gate ->
            val wall = gate.wall
            to.x in wall.left..wall.right && to.y in wall.top..wall.bottom &&
                !(from.x in wall.left..wall.right && from.y in wall.top..wall.bottom) &&
                (to.x - from.x) * gate.direction.x + (to.y - from.y) * gate.direction.y <= 0
        }

        fun distances(target: (Double, Double) -> Boolean): DoubleArray {
            val distance = DoubleArray(points.size) { Double.POSITIVE_INFINITY }
            val queue = PriorityQueue(compareBy<Pair<Int, Double>> { it.second })
            for ((i, point) in points.withIndex()) if (clear[i] && target(point.x, point.y)) {
                distance[i] = 0.0
                queue.add(i to 0.0)
            }
            while (queue.isNotEmpty()) {
                val (node, cost) = queue.remove()
                if (cost != distance[node]) continue
                for (prev in neighbors(node)) {
                    if (!clear[prev] || !allowed(points[prev], points[node])) continue
                    val nextCost = cost + hypot(points[node].x - points[prev].x, points[node].y - points[prev].y)
                    if (nextCost >= distance[prev]) continue
                    distance[prev] = nextCost
                    queue.add(prev to nextCost)
                }
            }
            return distance
        }

        fun minimumOverLaunchFace(spring: Spring, distance: DoubleArray): Double =
            points.indices.filter { nearLaunchFace(spring, points[it].x, points[it].y) }.minOf { distance[it] }

        private fun cell(x: Double, y: Double) = (y / spacing).toInt().coerceIn(0, height - 1) * width +
            (x / spacing).toInt().coerceIn(0, width - 1)

        fun at(distance: DoubleArray, x: Double, y: Double): Double {
            val cell = cell(x, y)
            return if (distance[cell].isFinite()) distance[cell]
            else (neighbors(cell).map { distance[it] }.minOrNull() ?: Double.POSITIVE_INFINITY) + spacing
        }

        fun guide(run: RollRun, distance: DoubleArray, spring: Spring?): Point {
            val node = cell(run.x, run.y)
            if (spring != null && distance[node] == 0.0) return Point(-spring.direction.x.toDouble(), -spring.direction.y.toDouble())
            val next = neighbors(node).filter { allowed(points[node], points[it]) }.minByOrNull { distance[it] }
                ?: return Point(0.0, 0.0)
            val point = points[next]
            return Point((point.x - run.x) * 4 - run.velocityX * 0.4,
                (point.y - run.y) * 4 - run.velocityY * 0.4)
        }
    }

    private companion object {
        fun nearLaunchFace(spring: Spring, x: Double, y: Double): Boolean {
            val wall = spring.wall
            val depth = when (spring.direction) {
                Direction.LEFT -> wall.left - x
                Direction.RIGHT -> x - wall.right
                Direction.UP -> wall.top - y
                Direction.DOWN -> y - wall.bottom
            }
            val across = if (spring.direction.horizontal) y in wall.top..wall.bottom else x in wall.left..wall.right
            return across && depth in 0.18..0.6
        }
    }
}
