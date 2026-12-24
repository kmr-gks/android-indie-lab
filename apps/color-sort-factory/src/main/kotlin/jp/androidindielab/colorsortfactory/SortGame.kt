package jp.androidindielab.colorsortfactory

internal enum class Ball { RED, BLUE, YELLOW, GREEN, PURPLE, ORANGE, WHITE }

internal class SortGame(val stage: Stage) {
    private val tubes = stage.tubes.map { it.toMutableList() }
    private val history = mutableListOf<Move>()
    var selected: Int? = null
        private set

    val tubeCount: Int get() = tubes.size
    val moves: Int get() = history.size
    val cleared: Boolean
        get() = tubes.all { tube ->
            tube.isEmpty() || (tube.size == CAPACITY && tube.all { it == tube.first() })
        }

    fun contents(index: Int): List<Ball> = tubes[index].toList()

    fun snapshot(): List<List<Ball>> = tubes.map { it.toList() }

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

    fun clearSelection() {
        selected = null
    }

    fun undo() {
        val move = history.removeLastOrNull() ?: return
        tubes[move.from].add(tubes[move.to].removeAt(tubes[move.to].lastIndex))
        selected = null
    }

    fun reset() {
        tubes.forEachIndexed { index, tube ->
            tube.clear()
            tube.addAll(stage.tubes[index])
        }
        history.clear()
        selected = null
    }

    // Each fixed layout can be restored by replaying its moves in order.
    fun save(): IntArray = IntArray(moves + 1) { index ->
        if (index == 0) selected ?: -1
        else history[index - 1].let { it.from * tubeCount + it.to }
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
        const val CAPACITY = 4

        fun restore(stage: Stage, state: IntArray?): SortGame =
            replay(stage, state) ?: SortGame(stage)

        fun replay(stage: Stage, state: IntArray?): SortGame? {
            if (state == null || state.isEmpty()) return null
            val game = SortGame(stage)
            val count = game.tubeCount
            for (index in 1 until state.size) {
                val encoded = state[index]
                if (encoded !in 0 until count * count) return null
                val move = Move(encoded / count, encoded % count)
                if (game.cleared || !game.canMove(move.from, move.to)) return null
                game.apply(move)
            }
            game.selected = state[0].takeIf {
                it in 0 until count && game.tubes[it].isNotEmpty() && !game.cleared
            }
            return game
        }
    }
}
