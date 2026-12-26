package jp.androidindielab.rollescape

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RollProgressTest {
    @Test fun recordsUnlockOnlyTheNextStageAndKeepTheFastestTime() {
        val progress = RollProgress(emptyMap<String, Int>(), preview = false)
        assertTrue(progress.unlocked(0))
        assertFalse(progress.unlocked(1))
        assertFalse(progress.record(1, 100))
        assertFalse(progress.record(0, 0))
        assertTrue(progress.record(0, 2600))
        assertEquals(2, progress.stars(0))
        assertFalse(progress.record(0, 2700))
        assertEquals(2600, progress.best(0))
        assertTrue(progress.record(0, 1000))
        assertEquals(3, progress.stars(0))
        assertTrue(progress.unlocked(1))
        assertFalse(progress.unlocked(2))
    }

    @Test fun tenStageSaveRetainsTimesAndStarsAndUnlocksEleven() {
        val times = listOf(1200, 3000, 3700, 1100, 2100, 6600, 3000, 3800, 5500, 4200)
        val originalStars = listOf(3, 2, 1, 3, 2, 1, 3, 2, 1, 3)
        val saved = times.mapIndexed { index, ticks -> "stage_${index + 1}_ticks" to ticks }.toMap()
        val progress = RollProgress(saved, preview = false)
        assertEquals(times, (0..9).map(progress::best))
        assertEquals(originalStars, (0..9).map(progress::stars))
        assertTrue((0..10).all(progress::unlocked))
        assertEquals(0, progress.best(10))
        assertTrue((11..29).none(progress::unlocked))
    }

    @Test fun latestSavedRecordsRejectSlowerClearAndRestoreUnlocks() {
        val saved = mapOf(RollProgress.recordKey(0) to 940, RollProgress.recordKey(1) to 2100)
        val progress = RollProgress(saved, preview = false)
        assertFalse(progress.record(0, 1552))
        assertFalse(progress.record(0, 940))
        assertEquals(940, progress.best(0))
        assertEquals(2100, progress.best(1))
        assertTrue(progress.unlocked(2))
        assertTrue(progress.record(0, 939))
        assertEquals(939, progress.best(0))
    }

    @Test fun starsHaveInclusiveDeadlines() {
        val course = courses.first()
        assertEquals(3, course.stars(course.goldSeconds * TICKS_PER_SECOND))
        assertEquals(2, course.stars(course.goldSeconds * TICKS_PER_SECOND + 1))
        assertEquals(2, course.stars(course.silverSeconds * TICKS_PER_SECOND))
        assertEquals(1, course.stars(course.silverSeconds * TICKS_PER_SECOND + 1))
    }

    @Test fun previewUnlocksEveryStageAndRestoresRecordsAndSound() {
        val progress = RollProgress(mapOf(RollProgress.recordKey(3) to 500, RollProgress.SOUND_KEY to false), true)
        assertTrue(courses.indices.all(progress::unlocked))
        assertEquals(500, progress.best(3))
        assertEquals(3, progress.stars(3))
        assertFalse(progress.soundEnabled)
        assertFalse(progress.unlocked(-1))
        assertFalse(progress.unlocked(courses.size))
    }

    @Test fun mistypedAndInvalidValuesLoadAsDefaults() {
        val progress = RollProgress(mapOf(
            RollProgress.recordKey(0) to "100",
            RollProgress.recordKey(1) to -100,
            RollProgress.recordKey(2) to 100L,
            RollProgress.SOUND_KEY to "off",
        ), preview = false)
        assertEquals(0, progress.best(0))
        assertEquals(0, progress.best(1))
        assertEquals(0, progress.best(2))
        assertEquals(0, progress.stars(0))
        assertFalse(progress.unlocked(1))
        assertTrue(progress.soundEnabled)
    }
}
