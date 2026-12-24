#!/usr/bin/env python3
"""Generate the campaign and verify the shortest routes with and without each rule."""

import argparse
from heapq import heappop, heappush
from itertools import count, permutations
from random import Random


def remaining_moves(tubes, colors):
    kept = [0] * (colors + 1)
    for tube in tubes:
        if tube:
            run = next((i for i, ball in enumerate(tube) if ball != tube[0]), len(tube))
            kept[tube[0]] = max(kept[tube[0]], run)
    return 4 * colors - sum(kept)


def shortest(board, colors, shipping=b"", belt=b"", *, ordered_belt=True, excluded_first=None, limit=16_000):
    """A* with tube symmetry. The control can take any ball from the same supply."""
    serial = count()
    start = (tuple(sorted(board)), belt, 0)
    work = [(remaining_moves(board, colors), 0, next(serial), start)]
    best = {start: 0}
    while work:
        estimate, depth, _, state = heappop(work)
        moves = -depth
        if best[state] != moves:
            continue
        if estimate == moves:
            return moves
        tubes, supply, shipped = state
        expected = shipping[shipped] if shipped < len(shipping) else 0
        sources = []
        for source, tube in enumerate(tubes):
            if not tube or (source and tube == tubes[source - 1]):
                continue
            if shipping and len(tube) == 4 and tube == tube[:1] * 4:
                continue
            sources.append((source, tube[-1:], supply))
        if supply:
            for index in range(1 if ordered_belt else len(supply)):
                if not ordered_belt and index and supply[index] == supply[index - 1]:
                    continue
                if len(supply) == len(belt) and supply[index] == excluded_first:
                    continue
                sources.append((None, supply[index:index + 1], supply[:index] + supply[index + 1:]))
        for source, ball, rest in sources:
            for target, dest in enumerate(tubes):
                if source == target or len(dest) == 4 or (dest and dest[-1:] != ball):
                    continue
                if target and target - 1 != source and dest == tubes[target - 1]:
                    continue
                if not dest and source is not None and len(tubes[source]) == 1:
                    continue
                placed = dest + ball
                complete = len(placed) == 4 and placed == ball * 4
                if shipping and complete and ball[0] != expected:
                    continue
                moved = list(tubes)
                if source is not None:
                    moved[source] = tubes[source][:-1]
                moved[target] = placed
                following = (tuple(sorted(moved)), rest, shipped + bool(shipping and complete))
                next_moves = moves + 1
                if best.get(following, float("inf")) <= next_moves:
                    continue
                if len(best) >= limit and following not in best:
                    return None
                best[following] = next_moves
                heappush(work, (next_moves + remaining_moves(moved, colors),
                                -next_moves, next(serial), following))
    return None


def layout_key(board, colors):
    # A different paint scheme or tube permutation alone does not make a new puzzle.
    return min(
        tuple(sorted(bytes(paint[ball - 1] for ball in tube) for tube in board))
        for paint in permutations(range(1, colors + 1))
    )


def unpack(layout):
    return tuple(bytes(map(int, tube)) for tube in layout.split())


def campaign():
    rng = Random(20261224)
    used = set()
    basic = [
        "1113 2221 3332", "3331 2221 1321", "2332 3312 1112",
        "1233 3312 1122", "2213 1131 3322", "1121 1223 3323",
    ]
    for layout in basic:
        board = unpack(layout)
        used.add((3, layout_key(board, 3)))
        yield board, b"", b"", shortest((*board, b"", b""), 3), None, None

    specifications = [
        ("order", 2, 0, 3, 6),
        *(("order", 3 if i < 5 else 4, 0, 6 + i, 10 + i) for i in range(8)),
        ("belt", 2, 3, 3, 6),
        *(("belt", 3 if i < 5 else 4, 3 + i % 3, 7 + i, 13 + i) for i in range(9)),
    ]
    for i in range(35):
        mode = ("both", "base", "order", "belt")[i % 4]
        tier = i // 4
        if mode == "both":
            specifications.append((mode, 3 if tier < 3 else 4, 4 + tier % 2, 8 + tier, 14 + tier))
        elif mode == "belt":
            specifications.append((mode, min(6, 4 + tier // 3), 4 + tier % 3, 13 + tier, 20 + tier))
        else:
            specifications.append((mode, min(7, 4 + tier // 2), 0, 12 + tier, 18 + tier))

    for mode, colors, belt_size, low, high in specifications:
        palette = list(range(1, colors + 1))
        balls = palette * 4
        for _ in range(20_000):
            rng.shuffle(balls)
            belt = bytes(balls[:belt_size])
            on_board = balls[belt_size:]
            sizes = [4] * colors
            for _ in belt:
                options = [i for i, size in enumerate(sizes) if size > 1]
                sizes[rng.choice(options)] -= 1
            board = tuple(bytes(on_board[sum(sizes[:i]):sum(sizes[:i + 1])])
                          for i in range(colors))
            if any(len(tube) == 4 and len(set(tube)) == 1 for tube in board):
                continue
            shipping = bytes(rng.sample(palette, colors)) if mode in ("order", "both") else b""
            tubes = (*board, b"", b"")
            # Compare each rule independently, keeping the other rule in effect.
            if belt and len(set(belt)) < 2:
                continue
            actual = shortest(tubes, colors, shipping, belt)
            if actual is None or not low <= actual <= high:
                continue
            without_order = shortest(tubes, colors, belt=belt) if shipping else None
            if shipping and (without_order is None or without_order >= actual):
                continue
            open_supply = (shortest(tubes, colors, shipping, bytes(sorted(belt)),
                                        ordered_belt=False, excluded_first=belt[0])
                           if belt else None)
            if belt and (open_supply is None or open_supply > actual):
                continue
            identity = (colors, layout_key(board, colors))
            if identity in used:
                continue
            used.add(identity)
            yield board, shipping, belt, actual, without_order, open_supply
            break
        else:
            raise RuntimeError(f"No stage found for {mode}, {colors} colors and {low}–{high} moves")


def digits(balls):
    return "".join(map(str, balls))


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--report", action="store_true", help="output a Markdown verification table")
    report = parser.parse_args().report
    if report:
        print("| ステージ | 仕掛け | 色数 | 最短 | 出荷順なし | コンベアの別の球から取得 |")
        print("| ---: | --- | ---: | ---: | ---: | ---: |")
    for number, (board, shipping, belt, moves, without_order, open_supply) in enumerate(campaign(), 1):
        if report:
            mode = "＋".join(label for rule, label in ((shipping, "出荷順"), (belt, "コンベア")) if rule) or "基本"
            print(f"| {number} | {mode} | {len(board)} | {moves} | {without_order or '—'} | {open_supply or '—'} |",
                  flush=True)
        else:
            rows = " ".join(map(digits, board))
            rules = (f', shipping = "{digits(shipping)}"' if shipping else "")
            rules += (f', conveyor = "{digits(belt)}"' if belt else "")
            print(f'        stage({moves}, "{rows}"{rules}),', flush=True)


if __name__ == "__main__":
    main()
