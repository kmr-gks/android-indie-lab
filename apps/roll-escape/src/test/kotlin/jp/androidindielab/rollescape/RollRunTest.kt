package jp.androidindielab.rollescape

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.hypot

class RollRunTest {
    private val base = Course(Point(2.0, 8.0), Point(11.0, 15.0), 10, 20)

    @Test fun drawingUsesHalfTickWithoutChangingRunAndSnapsOnPause() {
        val run = RollRun(courses[3])
        val clock = FixedClock()
        run.tilt(1.0, 0.0)
        val x = run.x
        val offset = run.shuttleOffset(0)
        clock.advance(0L, run)
        clock.advance(12_500_000L, run)
        assertEquals(1, run.ticks)
        assertEquals(((x + run.x) / 2).toFloat(), clock.drawX(run), 0f)
        assertEquals(((offset + run.shuttleOffset(0)) / 2).toFloat(), clock.drawOffset(run, 0), 0f)
        clock.pause()
        clock.advance(1_000_000_000L, run)
        assertEquals(run.x.toFloat(), clock.drawX(run), 0f)
        assertEquals(run.shuttleOffset(0).toFloat(), clock.drawOffset(run, 0), 0f)
        assertEquals(1, run.ticks)
    }

    @Test fun strongImpactReflectsAndCannotCrossThinWallAtBoostedSpeed() {
        val events = mutableListOf<RollEvent>()
        val run = RollRun(base.copy(
            walls = listOf(Wall(6.0, 0.0, 6.002, 16.0)),
            boosts = listOf(Boost(Wall(0.0, 0.0, 12.0, 16.0), 1.0, 0.0)),
        ), events::add)
        run.tilt(1.0, 0.0)
        var reflected = false
        var maxSpeed = 0.0
        repeat(500) {
            run.step()
            maxSpeed = maxOf(maxSpeed, run.velocityX)
            reflected = reflected || run.velocityX < -0.5
            assertTrue(run.x <= 6.0 - BALL_RADIUS)
        }
        assertTrue(maxSpeed > 3.5)
        assertTrue(reflected)
        assertTrue(RollEvent.IMPACT in events)
    }

    @Test fun diagonalMotionCannotClipThroughRectangleCornerOrOutsideBoard() {
        val run = RollRun(base.copy(
            start = Point(2.0, 2.0),
            walls = listOf(Wall(4.0, 4.0, 8.0, 8.0)),
        ))
        run.tilt(1.0, 1.0)
        repeat(700) {
            run.step()
            val closestX = run.x.coerceIn(4.0, 8.0)
            val closestY = run.y.coerceIn(4.0, 8.0)
            assertTrue(hypot(run.x - closestX, run.y - closestY) >= BALL_RADIUS - 1e-8)
            assertTrue(run.x in BALL_RADIUS..(BOARD_WIDTH - BALL_RADIUS))
            assertTrue(run.y in BALL_RADIUS..(BOARD_HEIGHT - BALL_RADIUS))
        }
        assertTrue(run.x < 4.0 || run.y < 4.0)
    }

    @Test fun releasedTiltSlowsBallToRest() {
        val run = RollRun(base)
        run.tilt(1.0, 0.0)
        repeat(100) { run.step() }
        val speed = run.velocityX
        run.tilt(0.0, 0.0)
        run.step()
        assertTrue(run.velocityX in 0.0..<speed)
        repeat(300) { run.step() }
        assertEquals(0.0, run.velocityX, 0.0)
        val resting = run.x
        run.step()
        assertEquals(resting, run.x, 0.0)
    }

    @Test fun fallingRespawnsAndConsumesTime() {
        val events = mutableListOf<RollEvent>()
        val run = RollRun(base.copy(holes = listOf(Hole(Point(3.0, 8.0)))), events::add)
        run.tilt(1.0, 0.0)
        while (run.ticks < 240 && run.falls == 0) run.step()
        assertEquals(listOf(RollEvent.FALL), events)
        val fallTime = run.ticks
        val delay = run.respawnTicks
        assertTrue(delay > 0)
        run.tilt(0.0, 0.0)
        repeat(delay) { run.step() }
        assertEquals(base.start.x, run.x, 0.0)
        assertEquals(base.start.y, run.y, 0.0)
        assertEquals(fallTime + delay, run.ticks)
    }

    @Test fun reachingExitRecordsExactlyOneClearAndFreezesTime() {
        val events = mutableListOf<RollEvent>()
        val run = RollRun(base.copy(exit = Point(4.0, 8.0)), events::add)
        run.tilt(1.0, 0.0)
        repeat(240) { run.step() }
        val ticks = run.ticks
        repeat(240) { run.step() }
        assertTrue(run.cleared)
        assertEquals(listOf(RollEvent.CLEAR), events)
        assertEquals(ticks, run.ticks)
    }

    @Test fun changingEventListenerKeepsRunAndSendsClearToNewListener() {
        val previousEvents = mutableListOf<RollEvent>()
        val currentEvents = mutableListOf<RollEvent>()
        val run = RollRun(base.copy(exit = Point(4.0, 8.0)), previousEvents::add)
        run.tilt(1.0, 0.0)
        repeat(45) { run.step() }
        val position = run.x

        run.onEvent = null
        run.tilt(0.0, 0.0)
        run.onEvent = currentEvents::add
        run.step()
        assertEquals(46, run.ticks)
        assertTrue(run.x > position)
        run.tilt(1.0, 0.0)
        repeat(240) { run.step() }

        assertTrue(previousEvents.isEmpty())
        assertEquals(listOf(RollEvent.CLEAR), currentEvents)
    }

    @Test fun boostLocallyAddsAccelerationEvenWithNoTilt() {
        val plain = RollRun(base)
        val boosted = RollRun(base.copy(boosts = listOf(Boost(Wall(1.0, 7.0, 4.0, 9.0), 1.0, 0.0))))
        repeat(90) {
            boosted.step()
            plain.step()
        }
        assertEquals(base.start.x, plain.x, 0.0)
        assertTrue(boosted.x > plain.x + 0.5)
    }

    @Test fun shuttlePushesBallAndTurnsAtEndOfItsTravel() {
        val run = RollRun(base.copy(shuttles = listOf(Shuttle(Wall(0.8, 7.0, 1.2, 9.0), 2.0, 2.0))))
        repeat(120) {
            run.step()
            val front = 1.2 + run.shuttleOffset(0)
            assertTrue(run.x + 1e-8 >= front + BALL_RADIUS)
        }
        assertEquals(2.0, run.shuttleOffset(0), 1e-8)
        assertTrue(run.x > base.start.x + 1.0)
        repeat(120) { run.step() }
        assertEquals(0.0, run.shuttleOffset(0), 1e-8)
        assertEquals(0, run.falls)
    }

    @Test fun crushRestartsAtSpawnWithoutLeavingAnInvalidPosition() {
        val course = base.copy(
            start = Point(4.0, 12.0),
            walls = listOf(Wall(4.8, 6.0, 5.3, 11.0)),
            shuttles = listOf(Shuttle(Wall(2.5, 7.5, 3.1, 10.5), 1.65, 5.0, phase = 0.92)),
        )
        val run = RollRun(course)
        run.tilt(0.0, -1.0)
        while (run.ticks < 600 && run.falls == 0) run.step()
        assertEquals(1, run.falls)
        assertFalse(run.cleared)
        run.tilt(0.0, 0.0)
        repeat(run.respawnTicks) {
            assertTrue(run.x.isFinite() && run.y.isFinite())
            run.step()
        }
        assertEquals(course.start.x, run.x, 0.0)
        assertEquals(course.start.y, run.y, 0.0)
    }

    @Test fun springSetsFixedSpeedOnItsMarkedFaceAndItsBackActsLikeAWall() {
        val spring = Spring(Wall(6.0, 6.0, 6.002, 10.0), Direction.LEFT)
        val front = RollRun(base.copy(springs = listOf(spring)))
        front.tilt(1.0, 0.0)
        while (front.lastSpring == -1 && front.ticks < 500) {
            front.step()
            assertTrue(front.x <= spring.wall.left - BALL_RADIUS)
        }
        assertEquals(0, front.lastSpring)
        assertEquals(-4.8, front.velocityX, 0.0)
        assertEquals(0.0, front.velocityY, 0.0)
        repeat(25) {
            front.step()
            assertTrue(hypot(front.velocityX, front.velocityY) <= 4.8)
        }
        assertTrue(front.x < 5.3)

        val back = RollRun(base.copy(start = Point(9.0, 8.0), springs = listOf(spring)))
        back.tilt(-1.0, 0.0)
        repeat(500) {
            back.step()
            assertTrue(back.x >= spring.wall.right + BALL_RADIUS)
        }
        assertEquals(-1, back.lastSpring)
    }

    @Test fun gateCanBeCrossedOnlyInItsMarkedDirectionAndAllowsStoppingMidway() {
        val gate = Gate(Wall(5.0, 6.0, 6.2, 10.0), Direction.RIGHT)
        val track = base.copy(gates = listOf(gate))
        val run = RollRun(track)
        run.tilt(1.0, 0.0)
        while (run.x < 5.0 && run.ticks < 500) run.step()
        run.tilt(0.0, 0.0)
        repeat(300) { run.step() }
        assertTrue(run.x in 5.0..6.2)
        val stopped = run.x
        run.tilt(-1.0, 0.0)
        repeat(120) { run.step() }
        assertEquals(stopped, run.x, 0.0)
        assertEquals(0.0, run.velocityX, 0.0)
        run.tilt(1.0, 0.0)
        repeat(150) { run.step() }
        assertTrue(run.x > 6.2 + BALL_RADIUS)
        run.tilt(-1.0, 0.0)
        repeat(400) { run.step() }
        assertTrue(run.x >= 6.2 + BALL_RADIUS)
    }

    @Test fun gateCornerStopsSideEntryButAllowsGoingAroundAndLeavingSideways() {
        val gate = Gate(Wall(5.0, 6.0, 6.0, 10.0), Direction.RIGHT)
        val side = RollRun(base.copy(start = Point(5.75, 4.0), gates = listOf(gate)))
        side.tilt(0.0, 1.0)
        repeat(200) { side.step() }
        assertTrue(side.y <= 6.0 - BALL_RADIUS)
        side.tilt(1.0, 1.0)
        repeat(180) { side.step() }
        assertTrue(side.x > 6.0 && side.y > 6.0)
        val inside = RollRun(base.copy(start = Point(4.0, 6.6), gates = listOf(gate)))
        inside.tilt(1.0, 0.0)
        while (inside.x < 5.02 && inside.ticks < 500) inside.step()
        inside.tilt(0.0, -1.0)
        repeat(110) { inside.step() }
        assertTrue(inside.x in 5.0..6.0 && inside.y < 6.0 - BALL_RADIUS)
    }

    @Test fun shuttlePushesThroughAllowedGateAndRestartsIfItCrushesAgainstReverseGate() {
        val shuttle = Shuttle(Wall(1.0, 7.0, 1.6, 9.0), 4.65, 6.0)
        val gate = Gate(Wall(4.0, 6.0, 4.7, 10.0), Direction.RIGHT)
        val track = base.copy(shuttles = listOf(shuttle), gates = listOf(gate))
        val allowed = RollRun(track)
        repeat(350) { allowed.step() }
        assertTrue(allowed.x > gate.wall.right + BALL_RADIUS)
        assertEquals(0, allowed.falls)
        val reversed = RollRun(track.copy(gates = listOf(gate.copy(direction = Direction.LEFT))))
        while (reversed.falls == 0 && reversed.ticks < 350) reversed.step()
        assertEquals(1, reversed.falls)
        assertEquals(track.start.x, reversed.x, 0.0)
    }

    @Test fun glideUsesNormalCollisionAndFallHandling() {
        val spring = Spring(Wall(5.0, 6.0, 5.5, 10.0), Direction.LEFT)
        val launchBay = base.copy(start = Point(4.05, 8.0), springs = listOf(spring))
        val wall = Wall(3.9, 6.0, 4.0, 10.0)
        val blocked = RollRun(launchBay.copy(start = Point(4.35, 8.0), walls = listOf(wall)))
        blocked.tilt(1.0, 0.0)
        while (blocked.lastSpring < 0 && blocked.ticks < TICKS_PER_SECOND) blocked.step()
        assertEquals(SPRING_GLIDE_TICKS, blocked.springGlideTicks)
        repeat(25) {
            blocked.step()
            assertTrue(blocked.x >= wall.right + BALL_RADIUS - 1e-8)
        }
        assertEquals(0, blocked.springGlideTicks)

        val falling = RollRun(launchBay.copy(start = Point(4.5, 8.0), holes = listOf(Hole(Point(3.25, 8.0), 0.32))))
        falling.tilt(1.0, 0.0)
        while (falling.falls == 0 && falling.ticks < 2 * TICKS_PER_SECOND) falling.step()
        assertEquals(1, falling.falls)
        assertTrue(falling.ticks - falling.springTick < SPRING_GLIDE_TICKS)
        assertEquals(0, falling.springGlideTicks)
        assertEquals(4.5, falling.x, 0.0)
    }

    @Test fun adjoiningSpringsAndGatesResolveNearestContactWithoutARepeatedLaunch() {
        val adjacent = base.copy(
            gates = listOf(Gate(Wall(5.0, 6.5, 6.8, 9.2), Direction.RIGHT)),
            springs = listOf(Spring(Wall(6.8, 6.5, 7.2, 9.2), Direction.LEFT)),
        )
        val run = RollRun(adjacent)
        run.tilt(1.0, 0.0)
        while (run.lastSpring == -1 && run.ticks < 500) run.step()
        assertEquals(0, run.lastSpring)
        val stamp = run.springTick
        repeat(100) { run.step() } // Keep pushing against the spring with the gate blocking its launch.
        assertEquals(stamp, run.springTick)
        run.tilt(Double.NaN, Double.POSITIVE_INFINITY)
        repeat(20) { run.step() }
        assertEquals(0.0, run.velocityX, 1e-8)
        assertEquals(6.8 - BALL_RADIUS, run.x, 1e-8)
        run.tilt(0.0, -1.0)
        repeat(200) { run.step() }
        assertTrue(run.y < adjacent.gates.single().wall.top - BALL_RADIUS)
        assertEquals(0, run.falls)
    }

    @Test fun refreshRateAndUnevenFramesProduceIdenticalSimulation() {
        val course = base.copy(
            gates = listOf(Gate(Wall(2.55, 7.4, 2.64, 8.35), Direction.RIGHT)),
            springs = listOf(Spring(Wall(2.75, 7.25, 2.85, 8.0), Direction.LEFT)),
        )
        fun atRate(hz: Int, jitter: Boolean = false): RollRun {
            val run = RollRun(course)
            val clock = FixedClock()
            val inputs = listOf(
                Triple(0L, 0.69, -0.31),
                Triple(913_000_000L, -0.22, -0.87),
                Triple(1_926_000_000L, 0.0, 0.0),
            )
            var change = 0
            for (frame in 0..hz * 3) {
                val perturbation = if (jitter && frame % 4 == 1) 3_000_000L else 0L
                val timestamp = frame * 1_000_000_000L / hz + perturbation
                while (change < inputs.size && inputs[change].first <= timestamp) {
                    val (instant, x, y) = inputs[change++]
                    clock.advance(instant, run)
                    run.tilt(x, y)
                }
                clock.advance(timestamp, run)
            }
            return run
        }
        val expected = atRate(60)
        assertEquals(360, expected.ticks)
        assertEquals(0, expected.lastSpring)
        for (actual in listOf(atRate(90), atRate(120), atRate(90, jitter = true))) {
            assertEquals(expected.ticks, actual.ticks)
            assertEquals(expected.x, actual.x, 0.0)
            assertEquals(expected.y, actual.y, 0.0)
            assertEquals(expected.velocityX, actual.velocityX, 0.0)
            assertEquals(expected.velocityY, actual.velocityY, 0.0)
        }
    }

    @Test fun longFrameDoesNotCatchUpOrSpendTimer() {
        val run = RollRun(base)
        val clock = FixedClock()
        clock.advance(0, run)
        clock.advance(16_666_667, run)
        assertEquals(2, run.ticks)
        clock.advance(3_000_000_000L, run)
        assertEquals(2, run.ticks)
        clock.advance(3_016_666_667L, run)
        assertEquals(4, run.ticks)
    }
}
