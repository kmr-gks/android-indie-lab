package jp.androidindielab.rollescape

import jp.androidindielab.rollescape.Direction.DOWN
import jp.androidindielab.rollescape.Direction.LEFT
import jp.androidindielab.rollescape.Direction.RIGHT
import jp.androidindielab.rollescape.Direction.UP

internal val advancedCourses = listOf(
    // 11: Use the fast lane, then brake for the hole inside the turn.
    Course(
        Point(10.0, 13.8), Point(9.8, 2.1), 22, 33,
        walls = listOf(Wall(4.4, 4.7, 12.0, 11.5)),
        holes = listOf(Hole(Point(2.8, 4.5), 0.85), Hole(Point(5.2, 2.9))),
        boosts = listOf(Boost(Wall(1.1, 7.0, 3.6, 11.4), 0.0, -1.0)),
    ),
    // 12: Move alongside the shuttle, then turn across its vertical track.
    Course(
        Point(2.0, 2.1), Point(10.2, 13.7), 22, 34,
        walls = listOf(Wall(0.0, 5.1, 4.1, 9.4), Wall(6.8, 0.0, 7.45, 10.5)),
        shuttles = listOf(Shuttle(Wall(4.15, 5.0, 5.2, 5.6), 4.6, 5.8, horizontal = false)),
        holes = listOf(Hole(Point(7.0, 12.9), 0.9)),
    ),
    // 13: Leave the current sideways before it points straight into a hole.
    Course(
        Point(2.0, 2.0), Point(9.8, 14.0), 20, 30,
        walls = listOf(Wall(4.2, 4.2, 8.4, 11.5), Wall(8.4, 8.3, 12.0, 9.0)),
        boosts = listOf(Boost(Wall(1.0, 2.8, 3.9, 8.1), 0.0, 1.0)),
        holes = listOf(Hole(Point(2.15, 9.5), 0.85), Hole(Point(5.5, 13.2))),
    ),
    // 14: Try a spring with a wide, hazard-free landing lane.
    Course(
        Point(2.0, 13.4), Point(2.0, 5.0), 21, 30,
        walls = listOf(Wall(0.0, 7.0, 7.2, 10.3)),
        springs = listOf(Spring(Wall(10.8, 3.5, 11.45, 7.1), LEFT)),
    ),
    // 15: Catch a sideways launch, then turn down around the corner.
    Course(
        Point(9.8, 13.8), Point(10.0, 7.3), 22, 33,
        walls = listOf(Wall(4.5, 9.5, 12.0, 11.4), Wall(4.5, 5.0, 7.8, 9.5)),
        springs = listOf(Spring(Wall(0.85, 2.15, 1.45, 4.8), RIGHT)),
        holes = listOf(Hole(Point(8.1, 3.0), 0.75)),
    ),
    // 16: Use a downward launch in the central chute and steer out before its end.
    Course(
        Point(1.8, 12.8), Point(10.0, 12.8), 23, 34,
        walls = listOf(Wall(3.8, 5.0, 4.55, 16.0), Wall(7.6, 4.3, 8.4, 10.2)),
        springs = listOf(Spring(Wall(4.6, 1.45, 7.55, 2.1), DOWN)),
        holes = listOf(Hole(Point(6.1, 13.7), 1.0)),
    ),
    // 17: Choose where to make contact along a spring that sends the ball back down.
    Course(
        Point(10.0, 12.7), Point(2.0, 11.8), 20, 30,
        walls = listOf(Wall(5.5, 6.3, 6.5, 16.0)),
        springs = listOf(Spring(Wall(1.4, 1.25, 7.7, 1.85), DOWN)),
        holes = listOf(Hole(Point(3.9, 7.2), 0.8)),
    ),
    // 18: Follow an arrow through the only opening in a wall, with room to stop.
    Course(
        Point(1.2, 1.15), Point(10.8, 14.85), 18, 27,
        walls = listOf(Wall(0.0, 7.5, 7.0, 8.2), Wall(10.9, 7.5, 12.0, 8.2)),
        gates = listOf(Gate(Wall(7.0, 7.5, 10.9, 8.2), DOWN)),
    ),
    // 19: Take the permitted side of a loop instead of approaching the exit backwards.
    Course(
        Point(2.0, 4.7), Point(1.9, 11.4), 23, 34,
        walls = listOf(Wall(0.0, 7.4, 0.9, 8.15), Wall(3.2, 7.4, 8.25, 8.15)),
        gates = listOf(Gate(Wall(0.9, 7.4, 3.2, 8.15), UP)),
        holes = listOf(Hole(Point(10.45, 8.0), 0.8)),
    ),
    // 20: Pick a high or low crossing, then line up for the return through the middle.
    Course(
        Point(2.0, 8.0), Point(3.85, 9.65), 24, 36,
        walls = listOf(Wall(4.8, 0.0, 5.55, 2.2), Wall(4.8, 4.9, 5.55, 8.0),
            Wall(4.8, 11.0, 5.55, 12.0), Wall(4.8, 14.7, 5.55, 16.0),
            Wall(2.85, 6.6, 3.15, 11.15), Wall(2.85, 6.6, 4.8, 7.1), Wall(2.85, 10.75, 4.8, 11.15)),
        gates = listOf(Gate(Wall(4.8, 2.2, 5.55, 4.9), RIGHT), Gate(Wall(4.8, 8.0, 5.55, 11.0), LEFT),
            Gate(Wall(4.8, 12.0, 5.55, 14.7), RIGHT)),
    ),
    // 21: Cross the paired gates in a U-turn around the tip of the divider.
    Course(
        Point(1.8, 13.65), Point(9.7, 13.55), 18, 27,
        walls = listOf(Wall(0.0, 9.1, 1.0, 9.75), Wall(4.1, 6.0, 7.4, 16.0), Wall(11.1, 9.1, 12.0, 9.75)),
        gates = listOf(Gate(Wall(1.0, 9.1, 4.1, 9.75), UP), Gate(Wall(7.4, 9.1, 11.1, 9.75), DOWN)),
    ),
    // 22: Use the spring to reverse between a pair of passages facing opposite ways.
    Course(
        Point(2.0, 13.7), Point(2.0, 4.1), 21, 31,
        walls = listOf(Wall(0.0, 7.2, 8.8, 9.5), Wall(5.85, 0.0, 6.35, 2.7),
            Wall(5.85, 5.65, 6.35, 7.2), Wall(5.85, 9.5, 6.35, 12.1), Wall(5.85, 15.2, 6.35, 16.0)),
        gates = listOf(Gate(Wall(5.85, 12.1, 6.35, 15.2), RIGHT), Gate(Wall(5.85, 2.7, 6.35, 5.65), LEFT)),
        springs = listOf(Spring(Wall(10.65, 2.6, 11.25, 5.65), LEFT)),
    ),
    // 23: Cross the moving opening before committing to the downward gate.
    Course(
        Point(1.8, 13.8), Point(9.9, 12.5), 23, 34,
        walls = listOf(Wall(5.3, 5.6, 6.4, 16.0), Wall(0.0, 8.5, 0.85, 9.15),
            Wall(4.35, 8.5, 5.3, 9.15), Wall(6.4, 8.5, 8.25, 9.15), Wall(11.25, 8.5, 12.0, 9.15)),
        shuttles = listOf(Shuttle(Wall(0.9, 8.5, 1.6, 9.15), 2.55, 4.6, phase = 0.25)),
        gates = listOf(Gate(Wall(8.25, 8.5, 11.25, 9.15), DOWN)),
        holes = listOf(Hole(Point(6.25, 2.35), 0.85)),
    ),
    // 24: Break away from a descending boost into a side gate before the hazard.
    Course(
        Point(2.0, 2.1), Point(10.2, 3.0), 20, 30,
        walls = listOf(Wall(4.4, 0.0, 7.65, 7.45), Wall(4.4, 11.1, 5.0, 16.0)),
        gates = listOf(Gate(Wall(4.4, 7.45, 5.0, 11.1), RIGHT)),
        boosts = listOf(Boost(Wall(1.0, 3.4, 4.1, 7.5), 0.0, 1.0)),
        holes = listOf(Hole(Point(2.0, 11.1), 0.9), Hole(Point(8.2, 8.8), 0.8)),
    ),
    // 25: Brake the spring's launch to change lanes between two staggered holes.
    Course(
        Point(2.0, 13.7), Point(2.0, 2.2), 26, 38,
        walls = listOf(Wall(0.0, 6.8, 7.4, 10.3), Wall(4.6, 0.0, 5.25, 3.85)),
        springs = listOf(Spring(Wall(10.75, 3.8, 11.35, 6.5), LEFT)),
        holes = listOf(Hole(Point(7.2, 5.2), 0.88), Hole(Point(4.15, 5.9), 0.75)),
    ),
    // 26: Let the fast lane feed into the upper gate, then drop down the outside.
    Course(
        Point(2.0, 13.7), Point(10.25, 14.1), 21, 31,
        walls = listOf(Wall(4.4, 5.4, 7.55, 16.0), Wall(4.4, 0.0, 5.05, 2.5)),
        gates = listOf(Gate(Wall(4.4, 2.5, 5.05, 5.4), RIGHT)),
        boosts = listOf(Boost(Wall(1.0, 5.1, 3.8, 12.3), 0.0, -1.0)),
    ),
    // 27: Launch out of the lower bay, wait for the upper crossing, then cut back left.
    Course(
        Point(2.0, 10.4), Point(1.9, 2.0), 25, 37,
        walls = listOf(Wall(0.0, 5.7, 7.15, 7.2), Wall(7.15, 5.7, 8.1, 6.25),
            Wall(11.55, 5.7, 12.0, 6.25)),
        shuttles = listOf(Shuttle(Wall(8.15, 5.7, 8.8, 6.25), 2.55, 4.8, phase = 0.4)),
        springs = listOf(Spring(Wall(8.0, 13.7, 11.55, 14.35), UP)),
        holes = listOf(Hole(Point(7.3, 3.6), 0.75)),
    ),
    // 28: Use the straight opening beyond the passing wall, then coast through the gate.
    Course(
        Point(10.0, 3.1), Point(1.8, 13.3), 18, 27,
        walls = listOf(Wall(0.0, 6.5, 6.9, 7.1), Wall(11.25, 6.5, 12.0, 7.1),
            Wall(4.6, 7.1, 5.2, 10.25), Wall(4.6, 13.5, 5.2, 16.0)),
        shuttles = listOf(Shuttle(Wall(6.95, 6.5, 7.7, 7.1), 3.1, 5.0, phase = 0.3)),
        gates = listOf(Gate(Wall(4.6, 10.25, 5.2, 13.5), LEFT)),
    ),
    // 29: Approach the spring from the middle bay and use it to climb into the return gate.
    Course(
        Point(1.8, 13.5), Point(2.0, 2.2), 25, 36,
        walls = listOf(Wall(0.0, 8.3, 6.8, 9.0), Wall(5.1, 0.0, 5.65, 2.0),
            Wall(5.1, 5.1, 5.65, 8.3)),
        springs = listOf(Spring(Wall(7.0, 10.5, 11.1, 11.1), UP)),
        gates = listOf(Gate(Wall(5.1, 2.0, 5.65, 5.1), LEFT)),
        boosts = listOf(Boost(Wall(2.6, 12.1, 8.4, 14.7), 1.0, 0.0)),
        holes = listOf(Hole(Point(9.55, 5.8), 0.74)),
    ),
    // 30: Read the moving opening, carry a spring launch across the final bend, and brake into the exit.
    Course(
        Point(2.0, 14.0), Point(10.0, 2.0), 32, 46,
        walls = listOf(Wall(0.0, 9.4, 7.5, 10.0), Wall(4.8, 5.7, 12.0, 6.4),
            Wall(0.0, 5.7, 0.85, 6.4)),
        shuttles = listOf(Shuttle(Wall(7.55, 9.4, 8.25, 10.0), 2.8, 4.8, phase = 0.3)),
        gates = listOf(Gate(Wall(0.85, 5.7, 4.8, 6.4), UP)),
        springs = listOf(Spring(Wall(1.0, 0.8, 4.25, 1.4), DOWN)),
        boosts = listOf(Boost(Wall(3.1, 12.8, 8.75, 15.0), 1.0, 0.0)),
        holes = listOf(Hole(Point(6.25, 8.65), 0.8), Hole(Point(6.6, 2.45), 0.8)),
    ),
)
