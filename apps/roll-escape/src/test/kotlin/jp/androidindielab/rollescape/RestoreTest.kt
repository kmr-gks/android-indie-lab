package jp.androidindielab.rollescape

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RestoreTest {
    @Test fun everyCourseRoundTripsAtEveryTick() {
        val random = kotlin.random.Random(20261230)
        courses.forEachIndexed { stage, course ->
            var run = RollRun(course)
            repeat(3600) { tick ->
                if (run.cleared) run = RollRun(course)
                if (tick % 120 == 0) run.tilt(random.nextDouble(-1.0, 1.0), random.nextDouble(-1.0, 1.0))
                run.step()
                if (!run.cleared) {
                    val state = run.snapshot(stage)
                    val copy = checkNotNull(RollRun.restore(stage, state)) { "Stage ${stage + 1}, tick $tick" }
                    assertArrayEquals(state, copy.snapshot(stage), 0.0)
                    for (i in course.shuttles.indices) assertEquals(run.shuttleOffset(i), copy.shuttleOffset(i), 0.0)
                }
            }
        }
    }

    @Test fun acceptsRoundoffWithoutClamping() {
        val state = RollRun(courses[6]).snapshot(6)
        state[1] = BOARD_WIDTH - BALL_RADIUS + 9e-9
        state[3] = Math.nextUp(4.8)
        assertArrayEquals(state, checkNotNull(RollRun.restore(6, state)).snapshot(6), 0.0)
        state[1] += 1e-6
        assertNull(RollRun.restore(6, state))
    }

    private fun compare(stage: Int, original: RollRun) {
        val restored = checkNotNull(RollRun.restore(stage, original.snapshot(stage)))
        repeat(720) { tick ->
            assertArrayEquals(original.snapshot(stage), restored.snapshot(stage), 0.0)
            for (i in original.course.shuttles.indices) {
                assertEquals(original.shuttleOffset(i), restored.shuttleOffset(i), 0.0)
            }
            for (run in listOf(original, restored)) {
                if (tick % 90 == 45) run.tilt(if (tick % 180 == 45) -0.6 else 0.7, 0.5)
                run.step()
            }
        }
    }

    @Test fun immediatelyAfterLaunch() {
        val run = RollRun(courses[13].copy(start = Point(10.6, 5.0)))
        run.tilt(1.0, 0.0)
        while (run.lastSpring < 0 && run.ticks < 120) run.step()
        assertEquals(SPRING_GLIDE_TICKS, run.springGlideTicks)
        compare(13, run)
    }

    @Test fun waitingForRespawn() {
        val run = RollRun(courses[2])
        run.tilt(2.0, -3.0)
        while (run.falls == 0 && run.ticks < 480) run.step()
        assertTrue(run.respawnTicks > 0)
        compare(2, run)
    }

    @Test fun movingWalls() {
        val run = RollRun(courses[6])
        run.tilt(0.3, -1.0)
        repeat(175) { run.step() }
        compare(6, run)
    }

    @Test fun rejectsIncompleteOrInvalidState() {
        val state = RollRun(courses[13]).snapshot(13)
        assertNull(RollRun.restore(13, null))
        assertNull(RollRun.restore(13, state.dropLast(1).toDoubleArray()))
        assertNull(RollRun.restore(14, state))
        for (i in state.indices) for (invalid in listOf(Double.NaN, Double.POSITIVE_INFINITY, -999.0)) {
            assertNull(RollRun.restore(13, state.clone().also { it[i] = invalid }))
        }
    }
}
