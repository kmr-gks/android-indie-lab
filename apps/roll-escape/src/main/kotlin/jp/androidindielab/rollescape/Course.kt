package jp.androidindielab.rollescape

import kotlin.math.abs

internal data class Point(val x: Double, val y: Double)

internal data class Wall(val left: Double, val top: Double, val right: Double, val bottom: Double)

internal data class Hole(val center: Point, val radius: Double = 0.66)

internal data class Boost(val area: Wall, val x: Double, val y: Double, val strength: Double = 1.0)

internal enum class Direction(val x: Int, val y: Int) {
    RIGHT(1, 0), LEFT(-1, 0), DOWN(0, 1), UP(0, -1);

    val horizontal get() = x != 0
    val positive get() = x + y > 0
}

internal data class Spring(val wall: Wall, val direction: Direction)

internal data class Gate(val wall: Wall, val direction: Direction)

internal data class Shuttle(
    val wall: Wall,
    val travel: Double,
    val period: Double,
    val horizontal: Boolean = true,
    val phase: Double = 0.0,
) {
    fun offset(seconds: Double): Double {
        val cycle = (seconds / period + phase) % 1.0
        return travel * (1.0 - abs(2.0 * cycle - 1.0))
    }
}

internal data class Course(
    val start: Point,
    val exit: Point,
    val goldSeconds: Int,
    val silverSeconds: Int,
    val walls: List<Wall> = emptyList(),
    val holes: List<Hole> = emptyList(),
    val shuttles: List<Shuttle> = emptyList(),
    val boosts: List<Boost> = emptyList(),
    val springs: List<Spring> = emptyList(),
    val gates: List<Gate> = emptyList(),
) {
    fun stars(ticks: Int): Int = when {
        ticks <= goldSeconds * TICKS_PER_SECOND -> 3
        ticks <= silverSeconds * TICKS_PER_SECOND -> 2
        else -> 1
    }
}

internal const val BOARD_WIDTH = 12.0
internal const val BOARD_HEIGHT = 16.0
internal const val TICKS_PER_SECOND = 120
internal const val EXIT_RADIUS = 0.5

internal val courses = listOf(
    Course(Point(2.0, 14.0), Point(10.0, 2.0), 15, 23),
    Course(
        Point(2.0, 14.0), Point(10.0, 2.0), 19, 29,
        walls = listOf(Wall(0.0, 7.0, 8.6, 8.0)),
    ),
    Course(
        Point(2.0, 14.0), Point(10.0, 2.0), 19, 30,
        holes = listOf(
            Hole(Point(4.0, 11.0)), Hole(Point(6.0, 8.0)), Hole(Point(8.0, 5.0)),
            Hole(Point(8.5, 11.3)), Hole(Point(3.8, 5.0)),
        ),
    ),
    Course(
        Point(2.0, 14.0), Point(10.0, 2.0), 21, 32,
        walls = listOf(Wall(0.0, 7.7, 4.0, 8.3), Wall(8.0, 7.7, 12.0, 8.3)),
        shuttles = listOf(Shuttle(Wall(4.1, 7.7, 4.85, 8.3), 3.05, 3.6)),
    ),
    Course(
        Point(2.0, 14.0), Point(10.0, 2.0), 17, 26,
        walls = listOf(
            Wall(2.8, 5.0, 4.2, 12.0), Wall(7.8, 5.0, 9.2, 12.0),
            Wall(3.7, 0.0, 4.4, 3.4),
        ),
        boosts = listOf(Boost(Wall(4.5, 4.4, 7.5, 12.8), 0.0, -1.0)),
    ),
    Course(
        Point(2.0, 14.0), Point(10.0, 2.0), 36, 52,
        walls = listOf(
            Wall(0.0, 11.0, 8.2, 11.6), Wall(3.8, 7.7, 12.0, 8.3),
            Wall(0.0, 4.4, 8.2, 5.0),
        ),
        holes = listOf(Hole(Point(10.9, 11.2)), Hole(Point(1.1, 8.2)), Hole(Point(10.9, 4.6))),
    ),
    Course(
        Point(9.8, 13.8), Point(2.0, 2.0), 25, 38,
        walls = listOf(
            Wall(4.4, 9.3, 12.0, 10.0), Wall(0.0, 5.6, 7.6, 6.3),
        ),
        holes = listOf(
            Hole(Point(6.2, 12.1)), Hole(Point(0.9, 9.7)), Hole(Point(11.0, 6.0)),
            Hole(Point(6.0, 3.3)),
        ),
        shuttles = listOf(
            Shuttle(Wall(0.2, 9.4, 1.0, 9.9), 3.2, 4.4),
            Shuttle(Wall(7.8, 5.7, 8.6, 6.2), 3.0, 4.0, phase = 0.5),
        ),
    ),
    Course(
        Point(2.0, 13.8), Point(2.0, 2.0), 27, 41,
        walls = listOf(Wall(0.0, 4.0, 7.8, 12.0), Wall(9.85, 13.0, 12.0, 13.5)),
        holes = listOf(Hole(Point(10.8, 8.0)), Hole(Point(8.1, 2.0)), Hole(Point(5.0, 0.65))),
        boosts = listOf(
            Boost(Wall(2.0, 13.1, 7.1, 15.0), 1.0, 0.0),
            Boost(Wall(8.0, 4.0, 9.9, 11.7), 0.0, -1.0),
        ),
    ),
    Course(
        Point(2.0, 14.0), Point(10.0, 2.0), 27, 42,
        walls = listOf(Wall(4.5, 4.2, 7.5, 11.8)),
        holes = listOf(
            Hole(Point(2.5, 8.0)), Hole(Point(9.5, 8.0)),
            Hole(Point(7.8, 3.0)), Hole(Point(4.2, 13.0)),
        ),
        shuttles = listOf(
            Shuttle(Wall(0.6, 5.5, 3.55, 6.05), 5.0, 5.6, horizontal = false),
            Shuttle(Wall(8.4, 5.3, 11.4, 5.85), 5.2, 4.8, horizontal = false, phase = 0.5),
        ),
        boosts = listOf(Boost(Wall(3.5, 0.9, 7.6, 2.3), 1.0, 0.0)),
    ),
    Course(
        Point(2.0, 14.0), Point(10.0, 2.0), 39, 57,
        walls = listOf(
            Wall(0.0, 10.1, 7.6, 10.8), Wall(4.5, 6.5, 12.0, 7.2),
            Wall(0.0, 3.8, 7.7, 4.4),
        ),
        holes = listOf(
            Hole(Point(10.9, 10.4)), Hole(Point(6.8, 9.0)), Hole(Point(1.0, 6.8)),
            Hole(Point(10.9, 4.2)), Hole(Point(7.55, 6.0)),
        ),
        shuttles = listOf(
            Shuttle(Wall(7.75, 10.1, 8.45, 10.8), 2.6, 4.0),
            Shuttle(Wall(0.25, 6.5, 0.95, 7.2), 2.8, 4.6, phase = 0.35),
        ),
        boosts = listOf(
            Boost(Wall(3.1, 12.8, 8.6, 15.0), 1.0, 0.0),
            Boost(Wall(3.4, 4.7, 5.5, 6.2), 1.0, 0.0),
        ),
    ),
) + advancedCourses
