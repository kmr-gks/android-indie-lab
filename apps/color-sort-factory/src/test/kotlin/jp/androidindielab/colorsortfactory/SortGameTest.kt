package jp.androidindielab.colorsortfactory

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SortGameTest {
    private val originalStage = Stage(0, 0, listOf(
        listOf(Ball.RED, Ball.BLUE, Ball.YELLOW, Ball.GREEN),
        listOf(Ball.BLUE, Ball.GREEN, Ball.RED, Ball.YELLOW),
        listOf(Ball.YELLOW, Ball.RED, Ball.GREEN, Ball.BLUE),
        listOf(Ball.GREEN, Ball.YELLOW, Ball.BLUE, Ball.RED),
        emptyList(),
        emptyList(),
    ))

    @Test
    fun fixedStageStartsWithFourOfEachColorAndNoCompletedTubes() {
        val game = SortGame(originalStage)
        val board = board(game)
        assertEquals(6, board.size)
        assertEquals(listOf(4, 4, 4, 4, 0, 0), board.map { it.size })
        assertEquals(Ball.entries.take(4).associateWith { 4 }, board.flatten().groupingBy { it }.eachCount())
        assertTrue(board.filter { it.isNotEmpty() }.all { it.distinct().size > 1 })
        assertFalse(game.cleared)
    }

    @Test
    fun tapSelectsDeselectsAndSwitchesSelectionOnRejectedMoves() {
        val game = SortGame(originalStage)
        val initial = board(game)
        game.tap(4)
        assertNull(game.selected)
        game.tap(0)
        assertEquals(0, game.selected)
        game.tap(0)
        assertNull(game.selected)

        game.tap(0)
        assertEquals(SortGame.Tap.Rejected(1), game.tap(1))
        assertEquals(1, game.selected)
        assertEquals(initial, board(game))
        assertEquals(0, game.moves)

        assertEquals(SortGame.Tap.Moved(SortGame.Move(1, 4), Ball.YELLOW), game.tap(4))
        assertNull(game.selected)
        assertEquals(initial[1].dropLast(1), game.contents(1))
        assertEquals(listOf(Ball.YELLOW), game.contents(4))
        assertEquals(1, game.moves)
    }

    @Test
    fun checksSpaceAndTopColorBeforeMoving() {
        val game = SortGame(originalStage)
        assertFalse(game.canMove(4, 5))
        assertFalse(game.canMove(0, 0))
        assertTrue(game.canMove(0, 4))
        play(game, 0, 4)
        assertFalse(game.canMove(1, 4)) // Space is available, but the top colors differ.
        assertFalse(game.canMove(4, 0))
        play(game, 1, 5)
        assertTrue(game.canMove(0, 5))
        play(game, 0, 5)
        assertEquals(listOf(Ball.YELLOW, Ball.YELLOW), game.contents(5))
        game.undo()
        game.undo()
        play(game, 0, 5)
        assertFalse(game.canMove(5, 1)) // Matching yellow, but the target is full.
    }

    @Test
    fun undoReversesAllMovesAndResetClearsSelectionAndHistory() {
        val game = SortGame(originalStage)
        val initial = board(game)
        game.undo()
        play(game, 0, 4)
        val afterFirst = board(game)
        play(game, 1, 5)
        game.tap(2)
        game.undo()
        assertEquals(afterFirst, board(game))
        assertEquals(1, game.moves)
        assertNull(game.selected)
        game.undo()
        game.undo()
        assertEquals(initial, board(game))
        assertEquals(0, game.moves)
        play(game, 0, 4)
        game.tap(1)
        game.reset()
        game.undo()
        assertEquals(initial, board(game))
        assertEquals(0, game.moves)
        assertNull(game.selected)
    }

    @Test
    fun restoresBoardSelectionAndUndoHistory() {
        val game = SortGame(originalStage)
        val initial = board(game)
        play(game, 0, 4)
        val afterFirst = board(game)
        play(game, 1, 5)
        game.tap(2)

        val restored = SortGame.restore(originalStage, game.save())
        assertEquals(board(game), board(restored))
        assertEquals(2, restored.moves)
        assertEquals(2, restored.selected)
        restored.undo()
        assertEquals(afterFirst, board(restored))
        restored.undo()
        assertEquals(initial, board(restored))
        assertEquals(0, restored.moves)
    }

    @Test
    fun searchFindsACompleteSolutionAndClearedStateCanBeRestoredAndUndone() {
        val game = SortGame(originalStage)
        val solution = findSolution(game)
        assertFalse(game.cleared)
        solution.forEachIndexed { index, move ->
            assertFalse(game.cleared)
            play(game, move.from, move.to)
            assertEquals(index + 1, game.moves)
        }
        assertTrue(game.cleared)
        val full = board(game).indices.first { game.contents(it).isNotEmpty() }
        assertNull(game.selected)
        game.tap(full)
        assertNull(game.selected)
        assertEquals(solution.size, game.moves)

        val restored = SortGame.restore(originalStage, game.save())
        assertTrue(restored.cleared)
        restored.undo()
        assertFalse(restored.cleared)
        val lastMove = solution.last()
        play(restored, lastMove.from, lastMove.to)
        assertTrue(restored.cleared)
        restored.reset()
        assertFalse(restored.cleared)
        assertEquals(board(SortGame(originalStage)), board(restored))
    }

    @Test
    fun shippingRejectsAnEarlyCompletionAndLocksOnlyTheShippedTube() {
        val stage = Stage(
            0, 0, listOf(List(3) { Ball.RED }, List(3) { Ball.BLUE },
                listOf(Ball.RED), listOf(Ball.BLUE), emptyList()),
            shipping = listOf(Ball.BLUE, Ball.RED),
        )
        val game = SortGame(stage)
        game.tap(2)
        assertEquals(SortGame.Tap.Rejected(0, Ball.BLUE), game.tap(0))
        assertEquals(stage.tubes, game.snapshot())
        assertEquals(0, game.moves)
        assertEquals(2, game.selected)
        assertTrue(game.canMove(2, 4))
        game.clearSelection()
        game.play(SortGame.Move(3, 1))
        assertTrue(game.isShipped(1))
        assertEquals(1, game.shipped)
        assertFalse(game.canMove(1, 4))
        game.tap(1)
        assertNull(game.selected)
        assertTrue(game.canMove(2, 0))
        game.undo()
        assertFalse(game.isShipped(1))
        assertEquals(0, game.shipped)
        assertFalse(game.canMove(2, 0))

        val basic = SortGame(stage.copy(shipping = emptyList()))
        basic.play(SortGame.Move(3, 1))
        assertTrue(basic.canMove(1, 4))
    }

    @Test
    fun conveyorIsOneWayAndUndoRestoresTheHeadAndTheShipment() {
        val stage = Stage(
            0, 3, listOf(List(3) { Ball.RED }, List(3) { Ball.BLUE }, emptyList(), emptyList()),
            shipping = listOf(Ball.BLUE, Ball.RED), conveyor = listOf(Ball.RED, Ball.BLUE),
        )
        val game = SortGame(stage)
        val feed = game.conveyorSource
        assertFalse(game.canMove(1, feed))
        assertFalse(game.canMove(feed, 1))
        game.tap(feed)
        assertEquals(SortGame.Tap.Rejected(0, Ball.BLUE), game.tap(0))
        assertEquals(stage.conveyor, game.conveyor)
        assertEquals(0, game.moves)
        game.clearSelection()
        game.play(SortGame.Move(feed, 2))
        assertEquals(listOf(Ball.BLUE), game.conveyor)
        assertFalse(game.cleared)
        game.play(SortGame.Move(feed, 1))
        assertTrue(game.conveyor.isEmpty())
        assertFalse(game.cleared)
        assertFalse(game.canMove(feed, 3))
        game.play(SortGame.Move(2, 0))
        assertTrue(game.cleared)
        assertEquals(2, game.shipped)

        val restored = SortGame.restore(stage, game.save())
        assertEquals(game.position(), restored.position())
        restored.undo()
        assertEquals(1, restored.shipped)
        restored.undo()
        assertEquals(listOf(Ball.BLUE), restored.conveyor)
        assertEquals(0, restored.shipped)
        assertEquals(listOf(Ball.RED), restored.contents(2))
        restored.undo()
        assertEquals(stage.conveyor, restored.conveyor)
        assertEquals(stage.tubes, restored.snapshot())
        restored.play(SortGame.Move(feed, 2))
        restored.reset()
        assertEquals(SortGame(stage).position(), restored.position())
        assertEquals(0, restored.moves)
        assertNull(SortGame.replay(stage, intArrayOf(-1, feed * game.tubeCount)))
    }

    private fun board(game: SortGame) = List(game.tubeCount, game::contents)

    private fun boardKey(game: SortGame) =
        board(game).sortedBy { tube -> tube.joinToString("") { it.ordinal.toString() } }

    private fun play(game: SortGame, from: Int, to: Int) {
        game.tap(from)
        assertTrue(game.tap(to) is SortGame.Tap.Moved)
    }

    private fun findSolution(game: SortGame): List<SortGame.Move> {
        val frontier = ArrayDeque<IntArray>()
        val visited = mutableSetOf<List<List<Ball>>>()
        frontier.addLast(game.save())
        visited.add(boardKey(game))
        while (frontier.isNotEmpty()) {
            val candidate = SortGame.restore(originalStage, frontier.removeFirst())
            for (from in 0 until game.tubeCount) {
                for (to in 0 until game.tubeCount) {
                    if (!candidate.canMove(from, to)) continue
                    play(candidate, from, to)
                    if (candidate.cleared) {
                        return candidate.save().drop(1).map {
                            SortGame.Move(it / game.tubeCount, it % game.tubeCount)
                        }
                    }
                    // Tube order does not affect reachability, so equivalent permutations share a key.
                    if (visited.add(boardKey(candidate))) frontier.addLast(candidate.save())
                    candidate.undo()
                }
            }
        }
        error("The fixed stage has no solution")
    }
}
