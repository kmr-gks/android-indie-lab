package jp.androidindielab.rollescape

import jp.androidindielab.rollescape.Direction.DOWN
import jp.androidindielab.rollescape.Direction.LEFT
import jp.androidindielab.rollescape.Direction.RIGHT
import jp.androidindielab.rollescape.Direction.UP

// Ramps push harder than a full drag. A launch carries the ball across the short opposing strip.
private fun ramp(area: Wall, downhill: Direction) = Boost(area, downhill.x.toDouble(), downhill.y.toDouble(), 1.48)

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
    // 14: Turn back from the spring to cross a ramp with no hazards.
    Course(
        Point(2.0, 13.4), Point(2.0, 5.0), 17, 25,
        walls = listOf(Wall(0.0, 7.2, 10.0, 9.75), Wall(11.45, 2.5, 12.0, 7.2)),
        springs = listOf(Spring(Wall(10.85, 2.5, 11.45, 7.2), LEFT)),
        boosts = listOf(ramp(Wall(9.22, 0.0, 10.0, 7.2), RIGHT)),
    ),
    // 15: Take the narrow side passage, then turn down after the spring clears the ramp.
    Course(
        Point(9.8, 13.8), Point(10.0, 7.3), 21, 31,
        walls = listOf(Wall(2.8, 9.5, 12.0, 11.4), Wall(4.5, 5.15, 7.8, 9.5), Wall(0.0, 2.15, 0.85, 4.8)),
        springs = listOf(Spring(Wall(0.85, 2.15, 1.95, 4.8), RIGHT)),
        boosts = listOf(ramp(Wall(2.58, 0.0, 3.36, 9.5), LEFT)),
        holes = listOf(Hole(Point(8.1, 3.0), 0.75)),
    ),
    // 16: Drop into a long central chute and pick a side of the hole after landing.
    Course(
        Point(1.8, 12.8), Point(6.4, 14.3), 22, 32,
        walls = listOf(Wall(3.8, 2.24, 4.55, 16.0), Wall(8.4, 0.0, 9.15, 16.0), Wall(5.9, 0.0, 8.2, 0.95)),
        springs = listOf(Spring(Wall(5.9, 0.95, 8.2, 1.6), DOWN)),
        boosts = listOf(ramp(Wall(4.55, 2.24, 8.4, 3.02), UP)),
        holes = listOf(Hole(Point(6.1, 10.25), 0.85)),
    ),
    // 17: Choose a high contact on the long spring to line up with the far-side corridor.
    Course(
        Point(10.0, 12.7), Point(1.8, 12.6), 20, 28,
        walls = listOf(Wall(5.3, 10.6, 6.08, 16.0), Wall(3.1, 6.05, 3.8, 16.0)),
        springs = listOf(Spring(Wall(6.75, 2.4, 7.45, 9.1), LEFT)),
        boosts = listOf(ramp(Wall(5.3, 0.0, 6.08, 10.6), RIGHT)),
        holes = listOf(Hole(Point(2.3, 8.7), 0.67)),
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
    // 22: Enter through the side gate, launch down the ramp, and pass the lower gate.
    Course(
        Point(1.7, 2.9), Point(10.3, 14.2), 17, 25,
        walls = listOf(Wall(5.0, 0.0, 5.7, 1.8), Wall(5.0, 4.08, 5.7, 16.0),
            Wall(5.7, 10.2, 6.5, 10.85), Wall(9.7, 10.2, 12.0, 10.85)),
        gates = listOf(Gate(Wall(5.0, 1.8, 5.7, 4.08), RIGHT), Gate(Wall(6.5, 10.2, 9.7, 10.85), DOWN)),
        springs = listOf(Spring(Wall(7.15, 2.9, 10.6, 3.68), DOWN)),
        boosts = listOf(ramp(Wall(5.7, 4.32, 12.0, 5.10), UP)),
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
    // 25: Launch down the ramp and switch sides between two offset holes.
    Course(
        Point(10.2, 2.1), Point(8.7, 14.0), 18, 26,
        walls = listOf(Wall(0.0, 5.2, 2.3, 10.35), Wall(8.9, 5.2, 12.0, 9.6)),
        springs = listOf(Spring(Wall(3.25, 3.65, 8.0, 4.50), DOWN)),
        boosts = listOf(ramp(Wall(2.3, 5.2, 8.9, 5.98), UP)),
        holes = listOf(Hole(Point(4.65, 9.70), 0.95), Hole(Point(7.5, 12.25), 1.02)),
    ),
    // 26: Let the fast lane feed into the upper gate, then drop down the outside.
    Course(
        Point(2.0, 13.7), Point(10.25, 14.1), 21, 31,
        walls = listOf(Wall(4.4, 5.4, 7.55, 16.0), Wall(4.4, 0.0, 5.05, 2.5)),
        gates = listOf(Gate(Wall(4.4, 2.5, 5.05, 5.4), RIGHT)),
        boosts = listOf(Boost(Wall(1.0, 5.1, 3.8, 12.3), 0.0, -1.0)),
    ),
    // 27: Enter the launch bay sideways, crest the ramp, and time the moving opening.
    Course(
        Point(2.0, 14.5), Point(1.9, 2.0), 22, 33,
        walls = listOf(Wall(0.0, 12.28, 7.0, 13.06), Wall(0.0, 5.7, 7.15, 7.2),
            Wall(7.15, 5.7, 8.1, 6.25), Wall(11.55, 5.7, 12.0, 6.25), Wall(8.25, 14.35, 11.55, 16.0)),
        shuttles = listOf(Shuttle(Wall(8.15, 5.7, 8.8, 6.25), 2.55, 4.8, phase = 0.4)),
        springs = listOf(Spring(Wall(8.25, 13.72, 11.55, 14.35), UP)),
        boosts = listOf(ramp(Wall(7.0, 12.28, 12.0, 13.06), DOWN)),
        holes = listOf(Hole(Point(7.3, 3.6), 0.75)),
    ),
    // 28: Use the straight opening beyond the passing wall, then coast through the gate.
    Course(
        Point(10.0, 3.1), Point(1.8, 13.3), 18, 27,
        walls = listOf(Wall(0.0, 6.5, 6.9, 7.1), Wall(11.25, 6.5, 12.0, 7.1),
            Wall(4.6, 7.1, 5.2, 10.25), Wall(4.6, 13.5, 5.2, 16.0)),
        shuttles = listOf(Shuttle(Wall(6.95, 6.5, 7.7, 7.1), 3.05, 5.0, phase = 0.3)),
        gates = listOf(Gate(Wall(4.6, 10.25, 5.2, 13.5), LEFT)),
    ),
    // 29: Leave the horizontal boost early to line up for the uphill launch and return gate.
    Course(
        Point(1.8, 13.5), Point(2.0, 2.2), 18, 27,
        walls = listOf(Wall(0.0, 7.78, 6.8, 8.56), Wall(5.1, 0.0, 5.65, 2.0),
            Wall(5.1, 5.1, 5.65, 7.78)),
        springs = listOf(Spring(Wall(7.75, 9.24, 11.1, 9.84), UP)),
        gates = listOf(Gate(Wall(5.1, 2.0, 5.65, 5.1), LEFT)),
        boosts = listOf(Boost(Wall(2.6, 12.1, 8.4, 14.7), 1.0, 0.0),
            ramp(Wall(6.8, 7.78, 12.0, 8.56), DOWN)),
        holes = listOf(Hole(Point(10.25, 4.05), 0.74)),
    ),
    // 30: Thread the shuttle and gate, then launch sideways into the final room.
    Course(
        Point(2.0, 14.0), Point(10.0, 2.0), 28, 42,
        walls = listOf(Wall(0.0, 9.4, 7.5, 10.0), Wall(4.8, 5.7, 12.0, 6.4),
            Wall(0.0, 5.7, 0.85, 6.4)),
        shuttles = listOf(Shuttle(Wall(7.55, 9.4, 8.25, 10.0), 2.8, 4.8, phase = 0.3)),
        gates = listOf(Gate(Wall(0.85, 5.7, 4.8, 6.4), UP)),
        springs = listOf(Spring(Wall(3.8, 1.05, 4.42, 3.7), RIGHT)),
        boosts = listOf(Boost(Wall(2.7, 10.5, 8.75, 13.6), 0.0, 1.0),
            ramp(Wall(5.04, 0.0, 5.82, 5.7), LEFT)),
        holes = listOf(Hole(Point(6.25, 8.65), 0.8), Hole(Point(8.1, 4.55), 0.8)),
    ),
)
