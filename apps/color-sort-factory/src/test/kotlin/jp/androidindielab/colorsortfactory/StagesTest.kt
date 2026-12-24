package jp.androidindielab.colorsortfactory

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StagesTest {
    @Test
    fun layoutsHaveFourOfEachColorTwoEmptyTubesAndNoSymmetricDuplicates() {
        assertEquals((1..30).toList(), Stages.all.map { it.number })
        val keys = mutableSetOf<String>()
        for (stage in Stages.all) {
            val tubes = stage.tubes.filter { it.isNotEmpty() }
            val colors = tubes.size
            assertTrue(colors in 3..7)
            assertEquals(colors + 2, stage.tubes.size)
            assertTrue(tubes.all { it.size == 4 && it.distinct().size > 1 })
            assertEquals(
                Ball.entries.take(colors).associateWith { 4 },
                tubes.flatten().groupingBy { it }.eachCount(),
            )
            assertTrue("Duplicate stage ${stage.number}", keys.add(layoutKey(tubes)))
        }
    }

    @Test(timeout = 8_000)
    fun exactHintsSolveEveryStageAndReduceRemainingMovesAtEveryStep() {
        for (stage in Stages.all) {
            val game = SortGame(stage)
            for (remaining in stage.minimumMoves downTo 1) {
                val result = HintSolver.solve(game.snapshot())
                assertTrue("Stage ${stage.number}, ${game.moves} moves: $result", result is HintSolver.Result.Solution)
                val route = (result as HintSolver.Result.Solution).moves
                assertEquals("Stage ${stage.number}", remaining, route.size)
                game.play(route.first())
            }
            assertTrue("Stage ${stage.number}", game.cleared)
        }
    }

    @Test(timeout = 5_000)
    fun solvesAlternativeMidgamePositionsAcrossAllStages() {
        for (stage in Stages.all) {
            val game = SortGame(stage)
            val route = (HintSolver.solve(game.snapshot()) as HintSolver.Result.Solution).moves
            route.take(route.size / 2).forEach(game::play)
            // Move a ball that could immediately be moved back, so this alternate
            // position is solvable even if it is outside the shortest route.
            val alternate = (0 until game.tubeCount).firstNotNullOfOrNull { from ->
                val source = game.contents(from)
                if (source.size >= 2 && source[source.lastIndex - 1] != source.last()) {
                    return@firstNotNullOfOrNull null
                }
                (0 until game.tubeCount).firstOrNull { to ->
                    game.canMove(from, to) && game.contents(to).isNotEmpty() &&
                        SortGame.Move(from, to) != route[game.moves]
                }?.let { to -> SortGame.Move(from, to) }
            }
            if (alternate != null) game.play(alternate)
            val result = HintSolver.solve(game.snapshot())
            assertTrue("Stage ${stage.number}, alternate $alternate: $result", result is HintSolver.Result.Solution)
            (result as HintSolver.Result.Solution).moves.forEach(game::play)
            assertTrue(game.cleared)
        }
    }

    @Test
    fun deadEndAndSearchLimitHaveDifferentResults() {
        val game = SortGame(Stages[8])
        assertEquals(HintSolver.Result.Limited, HintSolver.solve(game.snapshot(), nodeLimit = 1))
        listOf(SortGame.Move(1, 5), SortGame.Move(5, 4), SortGame.Move(1, 5)).forEach(game::play)
        assertFalse(game.cleared)
        assertEquals(HintSolver.Result.Unsolvable, HintSolver.solve(game.snapshot()))
        game.undo()
        // Undo two more moves to return to the original solvable position.
        game.undo()
        game.undo()
        assertTrue(HintSolver.solve(game.snapshot()) is HintSolver.Result.Solution)
    }

    private fun layoutKey(tubes: List<List<Ball>>): String {
        val colors = tubes.size
        val assigned = IntArray(colors)
        val choices = BooleanArray(colors)
        fun permute(index: Int): String {
            if (index == colors) return tubes.map { tube ->
                tube.joinToString("") { assigned[it.ordinal].toString() }
            }.sorted().joinToString(" ")
            var minimum: String? = null
            for (choice in choices.indices) {
                if (choices[choice]) continue
                choices[choice] = true
                assigned[index] = choice
                val candidate = permute(index + 1)
                choices[choice] = false
                if (minimum == null || candidate < minimum) minimum = candidate
            }
            return requireNotNull(minimum)
        }
        return permute(0)
    }
}

internal fun SortGame.play(move: SortGame.Move) {
    tap(move.from)
    assertTrue("Illegal move $move on ${snapshot()}", tap(move.to) is SortGame.Tap.Moved)
}
