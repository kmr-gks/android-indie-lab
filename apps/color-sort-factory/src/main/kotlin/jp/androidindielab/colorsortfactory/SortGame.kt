package jp.androidindielab.colorsortfactory

internal enum class Ball { RED, BLUE, YELLOW, GREEN }

internal class SortGame {
    private val tubes = INITIAL.map { it.toMutableList() }
    private val history = mutableListOf<Move>()
    var selected: Int? = null
        private set

    val moves: Int get() = history.size
    val cleared: Boolean
        get() = tubes.all { tube ->
            tube.isEmpty() || (tube.size == CAPACITY && tube.all { it == tube.first() })
        }

    fun contents(index: Int): List<Ball> = tubes[index].toList()

    fun canMove(from: Int, to: Int): Boolean {
        if (from == to) return false
        val ball = tubes[from].lastOrNull() ?: return false
        val target = tubes[to]
        return target.size < CAPACITY && (target.isEmpty() || target.last() == ball)
    }

    fun tap(index: Int): Tap {
        if (cleared) return Tap.SelectionChanged
        val from = selected
        if (from == index || from == null) {
            selected = index.takeIf { from == null && tubes[it].isNotEmpty() }
            return Tap.SelectionChanged
        }
        if (!canMove(from, index)) {
            selected = index
            return Tap.Rejected(index)
        }

        val move = Move(from, index)
        val ball = apply(move)
        selected = null
        return Tap.Moved(move, ball)
    }

    fun undo() {
        val move = history.removeLastOrNull() ?: return
        tubes[move.from].add(tubes[move.to].removeAt(tubes[move.to].lastIndex))
        selected = null
    }

    fun reset() {
        tubes.forEachIndexed { index, tube ->
            tube.clear()
            tube.addAll(INITIAL[index])
        }
        history.clear()
        selected = null
    }

    // This stage is fixed, so one integer per move is enough to restore the board and its undo history.
    fun save(): IntArray = IntArray(moves + 1) { index ->
        if (index == 0) selected ?: -1
        else history[index - 1].let { it.from * TUBE_COUNT + it.to }
    }

    private fun apply(move: Move): Ball {
        val source = tubes[move.from]
        val ball = source.removeAt(source.lastIndex)
        tubes[move.to].add(ball)
        history.add(move)
        return ball
    }

    data class Move(val from: Int, val to: Int)
    sealed interface Tap {
        data object SelectionChanged : Tap
        data class Rejected(val tube: Int) : Tap
        data class Moved(val move: Move, val ball: Ball) : Tap
    }

    companion object {
        const val TUBE_COUNT = 6
        const val CAPACITY = 4

        private val INITIAL = listOf(
            listOf(Ball.RED, Ball.BLUE, Ball.YELLOW, Ball.GREEN),
            listOf(Ball.BLUE, Ball.GREEN, Ball.RED, Ball.YELLOW),
            listOf(Ball.YELLOW, Ball.RED, Ball.GREEN, Ball.BLUE),
            listOf(Ball.GREEN, Ball.YELLOW, Ball.BLUE, Ball.RED),
            emptyList(),
            emptyList(),
        )

        fun restore(state: IntArray?): SortGame {
            val game = SortGame()
            if (state == null || state.isEmpty()) return game
            for (index in 1 until state.size) {
                val encoded = state[index]
                if (encoded !in 0 until TUBE_COUNT * TUBE_COUNT) return SortGame()
                val move = Move(encoded / TUBE_COUNT, encoded % TUBE_COUNT)
                if (game.cleared || !game.canMove(move.from, move.to)) return SortGame()
                game.apply(move)
            }
            game.selected = state[0].takeIf {
                it in 0 until TUBE_COUNT && game.tubes[it].isNotEmpty() && !game.cleared
            }
            return game
        }
    }
}
