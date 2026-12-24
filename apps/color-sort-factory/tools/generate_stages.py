#!/usr/bin/env python3
"""Print the frozen Kotlin stage entries. Tubes are listed bottom to top."""

from heapq import heappop, heappush
from itertools import count, permutations
from random import Random


def key(board):
    return tuple(sorted(board))


def layout_key(board, colors):
    layouts = []
    for order in permutations(range(colors)):
        layouts.append(key(tuple(bytes(order[ball - 1] for ball in tube) for tube in board)))
    return min(layouts)


def remaining_moves(board, colors):
    kept = [0] * (colors + 1)
    for tube in board:
        if tube:
            size = next((i for i, ball in enumerate(tube) if ball != tube[0]), len(tube))
            kept[tube[0]] = max(kept[tube[0]], size)
    return 4 * colors - sum(kept)


def shortest(board, colors, limit=12_000):
    """A* with tube symmetry and the minimum number of balls that must move."""
    order = count()
    work = [(remaining_moves(board, colors), 0, next(order), key(board))]
    best = {key(board): 0}
    while work:
        estimate, depth, _, tubes = heappop(work)
        moves = -depth
        if best[tubes] != moves:
            continue
        if estimate == moves:
            return moves
        for source, tube in enumerate(tubes):
            if not tube or (source and tube == tubes[source - 1]):
                continue
            for target, dest in enumerate(tubes):
                if source == target or len(dest) == 4:
                    continue
                if dest and dest[-1] != tube[-1]:
                    continue
                if not dest and (target or len(tube) == 1):
                    continue
                moved = list(tubes)
                moved[source] = tube[:-1]
                moved[target] = dest + tube[-1:]
                moved = key(moved)
                next_moves = moves + 1
                if best.get(moved, float("inf")) <= next_moves:
                    continue
                if len(best) >= limit and moved not in best:
                    return None
                best[moved] = next_moves
                heappush(work, (next_moves + remaining_moves(moved, colors),
                                -next_moves, next(order), moved))
    return None


def main():
    rng = Random(20261224)
    used = set()
    # One target per stage. The first stage has three mixed tubes and needs four moves.
    groups = [
        (3, [4, 6, 7, 8, 9, 10]),
        (4, [9, 10, 11, 12, 13, 14]),
        (5, [13, 14, 15, 16, 17, 18, 19, 20]),
        (6, [18, 19, 20, 21, 22, 23]),
        (7, [22, 23, 24, 25]),
    ]
    for colors, targets in groups:
        balls = list(range(1, colors + 1)) * 4
        for target in targets:
            for _ in range(10_000):
                rng.shuffle(balls)
                board = tuple(bytes(balls[i:i + 4]) for i in range(0, len(balls), 4))
                if any(len(set(tube)) == 1 for tube in board):
                    continue
                result = shortest((*board, b"", b""), colors)
                if result != target:
                    continue
                layout = layout_key(board, colors)
                if layout in used:
                    continue
                used.add(layout)
                rows = " ".join("".join(map(str, tube)) for tube in board)
                print(f'        stage({target}, "{rows}"),', flush=True)
                break
            else:
                raise RuntimeError(f"No stage found for {colors} colors and {target} moves")


if __name__ == "__main__":
    main()
