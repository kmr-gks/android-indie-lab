package jp.androidindielab.colorsortfactory

import java.util.PriorityQueue

internal object HintSolver {
    sealed interface Result {
        data class Solution(val moves: List<SortGame.Move>) : Result
        data object Unsolvable : Result
        data object Limited : Result
    }

    private class Node(
        val tubes: IntArray,
        val key: String,
        val parent: Node?,
        val move: SortGame.Move?,
        val depth: Int,
        val estimate: Int,
    )

    // Each tube uses four 3-bit digits (0 is empty, 1–7 are colors). The queue keeps
    // the actual tube order so moves can refer to the visible indices.
    fun solve(board: List<List<Ball>>, nodeLimit: Int = 40_000): Result {
        val start = board.map { tube ->
            tube.fold(0) { code, ball -> (code shl 3) or (ball.ordinal + 1) }
        }.toIntArray()
        val totalBalls = board.sumOf { it.size }
        val sorted = IntArray(start.size)
        val kept = IntArray(Ball.entries.size + 1)
        val startKey = key(start, sorted)
        val queue = PriorityQueue(compareBy<Node> { it.estimate }.thenByDescending { it.depth })
        queue.add(Node(start, startKey, null, null, 0, lowerBound(start, totalBalls, kept)))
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
            for (from in tubes.indices) {
                val source = tubes[from]
                if (source == 0 || tubes.indexOf(source) != from) continue
                val ball = source and 7
                for (to in tubes.indices) {
                    if (from == to) continue
                    val target = tubes[to]
                    // Relocating a lone ball to an empty tube leaves the same search state.
                    if (target == 0) {
                        if (to != firstEmpty || source < 8) continue
                    } else if (target >= 512 || (target and 7) != ball) {
                        continue
                    }

                    tubes.copyInto(next)
                    next[from] = source shr 3
                    next[to] = (target shl 3) or ball
                    val nextKey = key(next, sorted)
                    val depth = node.depth + 1
                    if (depth >= (best[nextKey] ?: Int.MAX_VALUE)) continue
                    // Count all insertions, including replacements that still occupy queue space.
                    if (queued >= nodeLimit) return Result.Limited
                    best[nextKey] = depth
                    queue.add(Node(
                        next.copyOf(), nextKey, node, SortGame.Move(from, to),
                        depth, depth + lowerBound(next, totalBalls, kept),
                    ))
                    queued++
                }
            }
        }
        return Result.Unsolvable
    }

    private fun key(tubes: IntArray, scratch: IntArray): String {
        tubes.copyInto(scratch)
        scratch.sort()
        return String(CharArray(scratch.size) { scratch[it].toChar() })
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
