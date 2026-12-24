package jp.androidindielab.colorsortfactory

internal enum class Ball { RED, BLUE, YELLOW, GREEN, PURPLE, ORANGE, WHITE }

internal class SortGame(val stage: Stage) {
    private val tubes = stage.tubes.map { it.toMutableList() }
    private val history = mutableListOf<Move>()
    private var received = 0
    var shipped = 0
        private set
    var selected: Int? = null
        private set

    val tubeCount: Int get() = tubes.size
    val conveyorSource: Int get() = tubeCount
    val moves: Int get() = history.size
    val conveyor: List<Ball> get() = stage.conveyor.drop(received)
    val cleared: Boolean
        get() = received == stage.conveyor.size && tubes.all { it.isEmpty() || it.isComplete() }

    fun contents(index: Int): List<Ball> = tubes[index].toList()

    fun snapshot(): List<List<Ball>> = tubes.map { it.toList() }

    fun position() = Position(snapshot(), conveyor, stage.shipping, shipped)

    fun isShipped(index: Int): Boolean = stage.shipping.isNotEmpty() && tubes[index].isComplete()

    private fun List<Ball>.isComplete() = size == CAPACITY && all { it == first() }

    private fun canSelect(index: Int): Boolean = when (index) {
        conveyorSource -> received < stage.conveyor.size
        in tubes.indices -> tubes[index].isNotEmpty() && !isShipped(index)
        else -> false
    }

    private fun checkMove(from: Int, to: Int): MoveCheck {
        if (from == to || to !in tubes.indices || !canSelect(from)) return MoveCheck.BLOCKED
        val ball = if (from == conveyorSource) stage.conveyor[received] else tubes[from].last()
        val next = stage.shipping.getOrNull(shipped)
        return MoveRules.check(
            MoveRules.encode(tubes[to]), ball.ordinal + 1, stage.shipping.isNotEmpty(),
            next?.let { it.ordinal + 1 } ?: 0,
        )
    }

    fun canMove(from: Int, to: Int): Boolean = checkMove(from, to) == MoveCheck.ALLOWED

    fun tap(index: Int): Tap {
        if (cleared || index !in 0..conveyorSource) return Tap.SelectionChanged
        val from = selected
        if (from == index || from == null || index == conveyorSource) {
            selected = index.takeIf { it != from && canSelect(it) }
            return Tap.SelectionChanged
        }
        val check = checkMove(from, index)
        if (check != MoveCheck.ALLOWED) {
            if (check == MoveCheck.WRONG_SHIPPING_ORDER) {
                return Tap.Rejected(index, stage.shipping[shipped])
            }
            selected = index.takeIf(::canSelect)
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
        if (isShipped(move.to)) shipped--
        val target = tubes[move.to]
        val ball = target.removeAt(target.lastIndex)
        if (move.from == conveyorSource) received-- else tubes[move.from].add(ball)
        selected = null
    }

    fun reset() {
        tubes.forEachIndexed { index, tube ->
            tube.clear()
            tube.addAll(stage.tubes[index])
        }
        history.clear()
        shipped = 0
        received = 0
        selected = null
    }

    // Replaying accepted moves also restores the shipping and conveyor progress.
    fun save(): IntArray = IntArray(moves + 1) { index ->
        if (index == 0) selected ?: -1
        else history[index - 1].let { it.from * tubeCount + it.to }
    }

    private fun apply(move: Move): Ball {
        val ball = if (move.from == conveyorSource) {
            stage.conveyor[received++]
        } else {
            val source = tubes[move.from]
            source.removeAt(source.lastIndex)
        }
        tubes[move.to].add(ball)
        if (isShipped(move.to)) shipped++
        history.add(move)
        return ball
    }

    data class Position(
        val tubes: List<List<Ball>>,
        val conveyor: List<Ball>,
        val shipping: List<Ball>,
        val shipped: Int,
    )

    data class Move(val from: Int, val to: Int)
    sealed interface Tap {
        data object SelectionChanged : Tap
        data class Rejected(val tube: Int, val nextShipment: Ball? = null) : Tap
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
                if (encoded !in 0 until (count + 1) * count) return null
                val move = Move(encoded / count, encoded % count)
                if (game.cleared || !game.canMove(move.from, move.to)) return null
                game.apply(move)
            }
            val selection = state[0]
            if (selection != -1 && (game.cleared || !game.canSelect(selection))) return null
            game.selected = selection.takeUnless { it == -1 }
            return game
        }
    }
}

internal enum class MoveCheck { ALLOWED, BLOCKED, WRONG_SHIPPING_ORDER }

// Each tube uses four 3-bit digits (0 is empty, 1–7 are colors).
internal object MoveRules {
    const val FULL = 1 shl 9

    fun encode(tube: List<Ball>): Int = tube.fold(0) { code, ball -> push(code, ball.ordinal + 1) }

    fun push(tube: Int, ball: Int): Int = (tube shl 3) or ball

    private val repeatedColorMask = push(push(push(1, 1), 1), 1)

    fun complete(tube: Int): Boolean = tube >= FULL && tube == (tube and 7) * repeatedColorMask

    fun check(target: Int, ball: Int, ships: Boolean, nextShipment: Int): MoveCheck = when {
        target >= FULL || (target != 0 && (target and 7) != ball) -> MoveCheck.BLOCKED
        ships && ball != nextShipment && complete(push(target, ball)) -> MoveCheck.WRONG_SHIPPING_ORDER
        else -> MoveCheck.ALLOWED
    }
}
