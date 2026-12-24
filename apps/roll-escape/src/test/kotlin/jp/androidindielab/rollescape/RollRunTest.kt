package jp.androidindielab.rollescape

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.hypot

class RollRunTest {
    private val base = Course(Point(2.0, 8.0), Point(11.0, 15.0), 10, 20)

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

    @Test fun refreshRateAndUnevenFramesProduceIdenticalSimulation() {
        fun atRate(hz: Int, jitter: Boolean = false): RollRun {
            val run = RollRun(base)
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
