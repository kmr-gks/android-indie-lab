package jp.androidindielab.colorsortfactory

internal data class Stage(val number: Int, val minimumMoves: Int, val tubes: List<List<Ball>>)

internal object Stages {
    // Frozen layouts. Keep existing stage numbers and tube order when adding content.
    val all = listOf(
        stage(4, "1113 2221 3332"),
        stage(6, "3331 2221 1321"),
        stage(7, "2332 3312 1112"),
        stage(8, "1233 3312 1122"),
        stage(9, "2213 1131 3322"),
        stage(10, "1121 1223 3323"),
        stage(9, "1122 3124 4421 3334"),
        stage(10, "4443 1142 3123 2213"),
        stage(11, "1112 3431 3442 2234"),
        stage(12, "4233 2221 1341 4134"),
        stage(13, "4212 4433 1421 1332"),
        stage(14, "1142 3134 4242 2313"),
        stage(13, "3335 4115 2221 4152 4534"),
        stage(14, "4422 3133 4255 1114 3552"),
        stage(15, "3114 4435 3215 5324 2251"),
        stage(16, "1225 3341 2113 4552 5344"),
        stage(17, "5443 2124 3321 5142 5351"),
        stage(18, "4325 3521 1452 2435 1314"),
        stage(19, "5332 4243 1513 4221 4551"),
        stage(20, "2423 3514 5353 4152 1214"),
        stage(18, "4354 6633 4225 2656 1215 1134"),
        stage(19, "2163 6543 2224 4631 4515 1653"),
        stage(20, "6626 4455 5216 3413 2133 1452"),
        stage(21, "5562 3215 6561 4312 1463 2443"),
        stage(22, "5635 3144 5426 2122 5314 6316"),
        stage(23, "6561 3135 1265 4132 2546 3424"),
        stage(22, "1274 3451 5676 4465 2332 7715 2631"),
        stage(23, "5532 4722 7311 2514 6643 5371 6764"),
        stage(24, "3227 7721 2553 7511 4631 6443 4656"),
        stage(25, "1356 7525 1146 7344 2462 5337 2176"),
    ).mapIndexed { index, (moves, tubes) -> Stage(index + 1, moves, tubes) }

    operator fun get(number: Int): Stage = all[number - 1]

    private fun stage(moves: Int, layout: String): Pair<Int, List<List<Ball>>> {
        val tubes = layout.split(' ').map { tube -> tube.map { Ball.entries[it.digitToInt() - 1] } }
        return moves to (tubes + listOf(emptyList(), emptyList()))
    }
}
