package jp.androidindielab.colorsortfactory

import java.util.PriorityQueue

internal object HintSolver {
    sealed interface Result {
        data class Solution(val moves: List<SortGame.Move>) : Result
        data object Unsolvable : Result
        data object Limited : Result
    }

    // A solvable prefix implies every shorter prefix is solvable by replaying
    // the intervening moves. Binary search avoids a solve per move on long runs.
    fun undoDistance(stage: Stage, history: IntArray, nodeLimit: Int = 40_000): Int? {
        var blocked = 0
        var possible = history.size // exclusive sentinel until a solution is found
        while (possible - blocked > 1) {
            if (Thread.currentThread().isInterrupted) return null
            val count = blocked + (possible - blocked) / 2
            val prefix = history.copyOf(history.size - count)
            prefix[0] = -1
            val game = SortGame.replay(stage, prefix) ?: return null
            when (solve(game.position(), nodeLimit)) {
                Result.Limited -> return null
                Result.Unsolvable -> blocked = count
                is Result.Solution -> possible = count
            }
        }
        return possible.takeIf { it < history.size }
    }

    private class Node(
        val tubes: IntArray,
        val received: Int,
        val shipped: Int,
        val key: String,
        val parent: Node?,
        val move: SortGame.Move?,
        val depth: Int,
        val estimate: Int,
    )

    // Keep the visible tube order in each node. Only the visited key sorts it.
    fun solve(position: SortGame.Position, nodeLimit: Int = 40_000): Result {
        val start = position.tubes.map(MoveRules::encode).toIntArray()
        val conveyor = position.conveyor.map { it.ordinal + 1 }
        val shipping = position.shipping.map { it.ordinal + 1 }
        val ships = shipping.isNotEmpty()
        val totalBalls = position.tubes.sumOf { it.size } + conveyor.size
        val sorted = IntArray(start.size)
        val kept = IntArray(Ball.entries.size + 1)
        val startKey = key(start, sorted, 0, position.shipped)
        val queue = PriorityQueue(compareBy<Node> { it.estimate }.thenByDescending { it.depth })
        queue.add(Node(start, 0, position.shipped, startKey, null, null, 0, lowerBound(start, totalBalls, kept)))
        val best = hashMapOf(startKey to 0)
        var queued = 1
        val next = IntArray(start.size)
        while (queue.isNotEmpty()) {
            if (Thread.currentThread().isInterrupted) return Result.Limited
            val node = queue.remove()
            if (node.depth != best[node.key]) continue
            if (node.estimate == node.depth) {
                val moves = generateSequence(node) { it.parent }.mapNotNull { it.move }.toList()
                return Result.Solution(moves.asReversed())
            }
            val tubes = node.tubes
            val firstEmpty = tubes.indexOf(0)
            val expected = shipping.getOrElse(node.shipped) { 0 }
            for (from in 0..tubes.size) {
                val fromConveyor = from == tubes.size
                val source = if (fromConveyor) 0 else tubes[from]
                val ball = if (fromConveyor) {
                    conveyor.getOrNull(node.received) ?: continue
                } else {
                    if (source == 0 || tubes.indexOf(source) != from ||
                        (ships && MoveRules.complete(source))
                    ) continue
                    source and 7
                }
                for (to in tubes.indices) {
                    if (from == to) continue
                    val target = tubes[to]
                    // Moving a lone ball between tubes with an empty destination is symmetric.
                    if (target == 0 && (to != firstEmpty || (!fromConveyor && source < 8))) continue
                    if (MoveRules.check(target, ball, ships, expected) != MoveCheck.ALLOWED) continue

                    tubes.copyInto(next)
                    if (!fromConveyor) next[from] = source shr 3
                    next[to] = MoveRules.push(target, ball)
                    val received = node.received + if (fromConveyor) 1 else 0
                    val shipped = node.shipped + if (ships && MoveRules.complete(next[to])) 1 else 0
                    val nextKey = key(next, sorted, received, shipped)
                    val depth = node.depth + 1
                    if (depth >= (best[nextKey] ?: Int.MAX_VALUE)) continue
                    // Count all insertions, including replacements that still occupy queue space.
                    if (queued >= nodeLimit) return Result.Limited
                    best[nextKey] = depth
                    queue.add(Node(
                        next.copyOf(), received, shipped, nextKey, node, SortGame.Move(from, to),
                        depth, depth + lowerBound(next, totalBalls, kept),
                    ))
                    queued++
                }
            }
        }
        return Result.Unsolvable
    }

    private fun key(tubes: IntArray, scratch: IntArray, received: Int, shipped: Int): String {
        tubes.copyInto(scratch)
        scratch.sort()
        return String(CharArray(scratch.size + 1) {
            if (it == scratch.size) (received * 8 + shipped).toChar() else scratch[it].toChar()
        })
    }

    // For each color, at most one bottom run can remain in place in the final
    // board. Every ball outside the longest such run must move at least once.
    private fun lowerBound(tubes: IntArray, totalBalls: Int, kept: IntArray): Int {
        kept.fill(0)
        for (tube in tubes) {
            if (tube == 0) continue
            var shift = ((31 - Integer.numberOfLeadingZeros(tube)) / 3) * 3
            val bottom = (tube shr shift) and 7
            var run = 0
            while (shift >= 0 && ((tube shr shift) and 7) == bottom) {
                run++
                shift -= 3
            }
            kept[bottom] = maxOf(kept[bottom], run)
        }
        return totalBalls - kept.sum()
    }
}
