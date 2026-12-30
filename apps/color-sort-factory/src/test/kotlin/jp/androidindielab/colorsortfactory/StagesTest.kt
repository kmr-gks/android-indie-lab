package jp.androidindielab.colorsortfactory

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StagesTest {
    @Test
    fun campaignMatchesPublishedVersion0120() {
        // Computed independently from the color-sort-factory-v0.1.20 tag.
        fun colors(balls: List<Ball>) = balls.joinToString(",") { it.name }
        val data = Stages.all.joinToString("\n") { stage ->
            listOf(
                stage.number, stage.minimumMoves, stage.tubes.joinToString("/", transform = ::colors),
                colors(stage.conveyor), colors(stage.shipping),
            ).joinToString("|")
        }
        val digest = java.security.MessageDigest.getInstance("SHA-256").digest(data.toByteArray())
        assertEquals(
            "fbbafa2a82dbcaa1fdb4e4de0f1aeb2b7ab83bd2fcf8b952be93494633a6be8c",
            digest.joinToString("") { "%02x".format(it) },
        )
    }

    @Test
    fun layoutsHaveFourOfEachColorTwoEmptyTubesAndNoSymmetricDuplicates() {
        assertEquals((1..60).toList(), Stages.all.map { it.number })
        val keys = mutableSetOf<String>()
        for (stage in Stages.all) {
            val tubes = stage.tubes.filter { it.isNotEmpty() }
            val colors = tubes.size
            assertTrue(colors in 2..7)
            assertEquals(colors + 2, stage.tubes.size)
            assertTrue(tubes.all { it.size in 1..4 && !(it.size == 4 && it.distinct().size == 1) })
            val palette = Ball.entries.take(colors)
            assertEquals(palette.associateWith { 4 }, (tubes.flatten() + stage.conveyor).groupingBy { it }.eachCount())
            if (stage.shipping.isNotEmpty()) {
                assertEquals(colors, stage.shipping.size)
                assertEquals(palette.toSet(), stage.shipping.toSet())
            }
            assertTrue(stage.conveyor.size <= 6)
            if (stage.conveyor.isEmpty()) assertTrue(tubes.all { it.size == 4 })
            assertTrue("Duplicate stage ${stage.number}", keys.add(layoutKey(tubes)))
        }
        assertEquals(Stages.firstShipping, Stages.all.first { it.shipping.isNotEmpty() }.number)
        assertEquals(Stages.firstConveyor, Stages.all.first { it.conveyor.isNotEmpty() }.number)
        assertEquals(Stages.firstCombined, Stages.all.first { it.shipping.isNotEmpty() && it.conveyor.isNotEmpty() }.number)
    }

    @Test(timeout = 8_000)
    fun exactHintsSolveEveryStageAndReduceRemainingMovesAtEveryStep() {
        for (stage in Stages.all) {
            val game = SortGame(stage)
            for (remaining in stage.minimumMoves downTo 1) {
                val route = solution(game)
                assertEquals("Stage ${stage.number}", remaining, route.size)
                game.play(route.first())
            }
            assertTrue("Stage ${stage.number}", game.cleared)
        }
    }

    @Test(timeout = 5_000)
    fun solvesAlternativeMidgamePositions() {
        var alternatives = 0
        for (stage in Stages.all) {
            val game = SortGame(stage)
            val route = solution(game)
            route.take(route.size / 2).forEach(game::play)
            // A reversible move gives a solvable alternate position without assuming a specific route.
            val alternate = (0 until game.tubeCount).firstNotNullOfOrNull { from ->
                val source = game.contents(from)
                if (source.size >= 2 && source[source.lastIndex - 1] != source.last()) {
                    return@firstNotNullOfOrNull null
                }
                (0 until game.tubeCount).firstOrNull { to ->
                    game.canMove(from, to) && game.contents(to).size in 1..2 &&
                        SortGame.Move(from, to) != route[game.moves]
                }?.let { to -> SortGame.Move(from, to) }
            }
            if (alternate != null) {
                game.play(alternate)
                alternatives++
            }
            solution(game).forEach(game::play)
            assertTrue("Stage ${stage.number}", game.cleared)
        }
        assertTrue(alternatives >= 10)
    }

    @Test
    fun deadEndAndSearchLimitHaveDifferentResults() {
        val stage = Stage(
            0, 3, listOf(List(3) { Ball.RED }, List(3) { Ball.BLUE }, emptyList()),
            shipping = listOf(Ball.BLUE, Ball.RED),
            conveyor = listOf(Ball.RED, Ball.BLUE),
        )
        val game = SortGame(stage)
        assertEquals(HintSolver.Result.Limited, HintSolver.solve(game.position(), nodeLimit = 1))
        // Filling the sole empty tube from the conveyor leaves no room to uncover the last blue.
        val blocked = SortGame(stage.copy(
            tubes = listOf(listOf(Ball.BLUE, Ball.RED, Ball.RED), List(3) { Ball.BLUE }, emptyList()),
            conveyor = listOf(Ball.RED, Ball.RED),
        ))
        blocked.play(SortGame.Move(blocked.conveyorSource, 0))
        blocked.play(SortGame.Move(blocked.conveyorSource, 2))
        assertFalse(blocked.cleared)
        assertEquals(HintSolver.Result.Unsolvable, HintSolver.solve(blocked.position()))
        val start = System.nanoTime()
        assertEquals(1, HintSolver.undoDistance(blocked.stage, blocked.save()))
        assertEquals(null, HintSolver.undoDistance(blocked.stage, blocked.save(), nodeLimit = 1))
        repeat(50) {
            blocked.play(SortGame.Move(0, 2))
            blocked.play(SortGame.Move(2, 0))
        }
        assertEquals(101, HintSolver.undoDistance(blocked.stage, blocked.save()))
        repeat(100) { blocked.undo() }
        assertTrue(System.nanoTime() - start < 1_000_000_000L)
        blocked.undo()
        blocked.undo()
        assertTrue(HintSolver.solve(blocked.position()) is HintSolver.Result.Solution)
    }

    private fun solution(game: SortGame): List<SortGame.Move> {
        val result = HintSolver.solve(game.position())
        assertTrue("Stage ${game.stage.number}, ${game.moves} moves: $result", result is HintSolver.Result.Solution)
        return (result as HintSolver.Result.Solution).moves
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
    if (selected != move.from) tap(move.from)
    assertTrue("Illegal move $move on ${position()}", tap(move.to) is SortGame.Tap.Moved)
}
