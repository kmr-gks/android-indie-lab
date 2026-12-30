package jp.androidindielab.colorsortfactory

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FactoryProgressTest {
    @Test
    fun refreshKeepsNewRecordsAndDetectsAnotherTasksBoard() {
        val old = FactoryProgress(mapOf("campaign2.best.2" to "1"))
        val game = old.open(1)
        solution(game).forEach { game.play(it) }
        old.record(game)
        val latest = old.refresh(mapOf(
            "campaign2.best.1" to "5", "campaign2.best.2" to "6", "campaign2.board.1" to "-1",
        ))
        assertTrue(old.boardChanged(1, latest))
        val writes = latest.record(latest.open(2))
        assertEquals("4", writes["campaign2.best.1"])
        assertEquals("6", writes["campaign2.best.2"])
        assertFalse(latest.boardChanged(2, latest))
        assertEquals(4, FactoryProgress(mapOf("campaign2.best.1" to "5")).refresh(writes).bestMoves(1))
    }

    @Test
    fun restoresBoardUndoHistoryAndResumeStageAcrossSessions() {
        val disk = mutableMapOf<String, String?>()
        val progress = FactoryProgress(disk)
        val game = progress.open(1)
        val route = solution(game)
        game.play(route[0])
        val first = game.snapshot()
        game.play(route[1])
        disk.putAll(progress.record(game))

        val restored = FactoryProgress(disk)
        assertEquals(1, restored.resumeStage())
        val draft = restored.open(1)
        assertEquals(game.snapshot(), draft.snapshot())
        assertEquals(2, draft.moves)
        draft.undo()
        assertEquals(first, draft.snapshot())
        draft.undo()
        assertEquals(Stages[1].tubes, draft.snapshot())
    }

    @Test
    fun clearsUnlockOnlyTheNextStageAndKeepTheBestAcrossReplays() {
        val disk = mutableMapOf<String, String?>()
        var progress = FactoryProgress(disk)
        assertTrue(progress.isUnlocked(1))
        assertFalse(progress.isUnlocked(2))
        for (stage in Stages.all) {
            val game = progress.open(stage.number)
            val route = solution(game)
            route.forEachIndexed { index, move ->
                game.play(move)
                if (index == 0 && stage.number == 1) {
                    val otherEmpty = game.snapshot().indexOfFirst { it.isEmpty() }
                    game.play(SortGame.Move(move.to, otherEmpty))
                    game.play(SortGame.Move(otherEmpty, move.to))
                }
            }
            disk.putAll(progress.record(game))
            progress = FactoryProgress(disk)
            assertEquals(game.moves, progress.bestMoves(stage.number))
            assertEquals((stage.number + 1).takeIf { stage.number < Stages.all.size }, progress.resumeStage())
            assertTrue(progress.isUnlocked(stage.number))
            assertFalse(progress.isUnlocked(stage.number + 2))
        }
        assertNull(progress.nextUncleared)
        assertFalse(progress.isUnlocked(61))

        val replay = progress.open(1)
        assertFalse(replay.cleared)
        assertEquals(0, replay.moves)
        solution(replay).forEach(replay::play)
        disk.putAll(progress.record(replay))
        progress = FactoryProgress(disk)
        assertEquals(4, progress.bestMoves(1))
        assertTrue(progress.open(1, keepClearedBoard = true).cleared)
        replay.undo()
        val offRoute = replay.snapshot().withIndex().first { it.value.isEmpty() }.index
        val from = replay.snapshot().withIndex().first { it.value.size == 1 }.index
        replay.play(SortGame.Move(from, offRoute))
        solution(replay).forEach(replay::play)
        assertTrue(replay.moves > 4)
        disk.putAll(progress.record(replay))
        assertEquals(4, FactoryProgress(disk).bestMoves(1))
    }

    @Test
    fun invalidRecordsFallBackAndCannotUnlockStages() {
        val disk = mutableMapOf<String, Any?>(
            "campaign2.active" to "2",
            "campaign2.best.1" to "2",
            "campaign2.best.2" to "20",
            "campaign2.board.1" to "-1,0",
            "campaign2.board.2" to true,
        )
        val progress = FactoryProgress(disk)
        assertEquals(1, progress.resumeStage())
        assertEquals(Stages[1].tubes, progress.open(1).snapshot())
        assertNull(progress.bestMoves(1))
        assertNull(progress.bestMoves(2))
        assertFalse(progress.isUnlocked(2))

        val game = progress.open(1)
        solution(game).forEach(game::play)
        disk.putAll(progress.record(game))
        assertEquals(2, FactoryProgress(disk).resumeStage())
        assertFalse(FactoryProgress(disk).isUnlocked(3))
        assertEquals(Stages[2].tubes, FactoryProgress(disk).open(2).snapshot())
        disk["campaign2.board.1"] = game.save().joinToString(",") + ",3"
        assertFalse(FactoryProgress(disk).open(1, keepClearedBoard = true).cleared)
    }

    @Test
    fun previewUnlocksEveryStageAndRestoresClearsAndDraftsAcrossGaps() {
        val disk = mutableMapOf<String, String?>()
        var progress = FactoryProgress(disk, preview = true)
        assertTrue((1..60).all(progress::isUnlocked))
        assertFalse(progress.isUnlocked(0))
        assertFalse(progress.isUnlocked(61))
        assertNull(progress.resumeStage())

        val cleared = listOf(60, Stages.firstCombined).map { number ->
            val game = progress.open(number)
            solution(game).forEach(game::play)
            assertTrue(game.cleared)
            disk.putAll(progress.record(game))
            progress = FactoryProgress(disk, preview = true)
            game
        }
        assertNull(progress.resumeStage())

        val draft = progress.open(51)
        solution(draft).take(2).forEach(draft::play)
        disk.putAll(progress.record(draft))

        val restored = FactoryProgress(disk, preview = true)
        assertEquals(2, restored.clearedCount)
        assertNull(restored.bestMoves(1))
        assertNull(restored.bestMoves(51))
        for (game in cleared) {
            assertEquals(game.moves, restored.bestMoves(game.stage.number))
            assertTrue(restored.open(game.stage.number, keepClearedBoard = true).cleared)
        }
        assertEquals(51, restored.resumeStage())
        assertEquals(draft.position(), restored.open(51).position())
        assertEquals(draft.moves, restored.open(51).moves)

        val normal = FactoryProgress(disk)
        assertEquals(0, normal.clearedCount)
        assertEquals(1, normal.resumeStage())
        assertFalse(normal.isUnlocked(2))
        assertFalse(normal.isUnlocked(51))
        assertNull(normal.bestMoves(60))
    }

    @Test
    fun legacyRecordsCannotUnlockOrRestoreIntoTheNewCampaign() {
        val legacy = mutableMapOf<String, Any?>(
            "active" to "2", "best.1" to "4", "board.1" to "-1,3",
            "board.2" to "-1,3",
        )
        val progress = FactoryProgress(legacy)
        assertEquals(1, progress.resumeStage())
        assertEquals(0, progress.open(1).moves)
        assertNull(progress.bestMoves(1))
        assertFalse(progress.isUnlocked(2))
        val game = progress.open(1)
        game.play(solution(game).first())
        legacy.putAll(progress.record(game))
        assertEquals(game.position(), FactoryProgress(legacy).open(1).position())
        assertEquals("4", legacy["best.1"])
    }

    @Test
    fun persistsCombinedStageSelectionAndUndoHistory() {
        val disk = mutableMapOf<String, String?>()
        for (number in 1 until Stages.firstCombined) {
            disk["campaign2.best.$number"] = Stages[number].minimumMoves.toString()
        }
        val progress = FactoryProgress(disk)
        val game = progress.open(Stages.firstCombined)
        val route = solution(game)
        val sourceMove = route.indexOfFirst { it.from == game.conveyorSource }
        route.take(sourceMove + 1).forEach(game::play)
        game.tap(game.conveyorSource)
        disk.putAll(progress.record(game))

        val restored = FactoryProgress(disk).open(Stages.firstCombined)
        assertEquals(game.position(), restored.position())
        assertEquals(game.conveyorSource, restored.selected)
        assertEquals(sourceMove + 1, restored.moves)
        restored.undo()
        assertEquals(game.conveyor.size + 1, restored.conveyor.size)

        for (bad in listOf("99", "0,999", "-1,broken", "-1,-1")) {
            disk["campaign2.board.${Stages.firstCombined}"] = bad
            val clean = FactoryProgress(disk).open(Stages.firstCombined)
            assertEquals(0, clean.moves)
            assertEquals(clean.stage.conveyor, clean.conveyor)
        }
    }

    private fun solution(game: SortGame) = (HintSolver.solve(game.position()) as HintSolver.Result.Solution).moves
}
