package jp.androidindielab.colorsortfactory

internal data class Stage(
    val number: Int,
    val minimumMoves: Int,
    val tubes: List<List<Ball>>,
    val shipping: List<Ball> = emptyList(),
    val conveyor: List<Ball> = emptyList(),
)

internal object Stages {
    const val firstShipping = 7
    const val firstConveyor = 16
    const val firstCombined = 26

    // Frozen campaign, verified by tools/generate_stages.py.
    val all = listOf(
        stage(4, "1113 2221 3332"),
        stage(6, "3331 2221 1321"),
        stage(7, "2332 3312 1112"),
        stage(8, "1233 3312 1122"),
        stage(9, "2213 1131 3322"),
        stage(10, "1121 1223 3323"),
        stage(6, "2111 2221", shipping = "21"),
        stage(9, "2211 3213 3321", shipping = "231"),
        stage(10, "2211 1231 3323", shipping = "312"),
        stage(12, "2321 3123 3112", shipping = "312"),
        stage(11, "3123 1122 1323", shipping = "132"),
        stage(10, "3322 2213 1311", shipping = "321"),
        stage(14, "4311 1122 2233 4434", shipping = "3412"),
        stage(15, "2311 1242 4323 4431", shipping = "4231"),
        stage(17, "1342 4223 3431 1241", shipping = "2341"),
        stage(6, "221 21", conveyor = "112"),
        stage(10, "221 12 3133", conveyor = "321"),
        stage(10, "2 3231 321", conveyor = "1312"),
        stage(11, "131 233 2", conveyor = "22113"),
        stage(11, "213 132 131", conveyor = "232"),
        stage(11, "3122 3 232", conveyor = "1311"),
        stage(14, "2334 21 1 2343", conveyor = "21441"),
        stage(14, "2331 14 134 3124", conveyor = "242"),
        stage(14, "313 423 121 142", conveyor = "3244"),
        stage(15, "34 131 423 242", conveyor = "43112"),
        stage(10, "1233 331 2", shipping = "132", conveyor = "2112"),
        stage(13, "2134 2412 3341 2143"),
        stage(14, "2123 3324 1243 4114", shipping = "4321"),
        stage(13, "433 233 1421 14", conveyor = "2241"),
        stage(11, "11 1233 1", shipping = "312", conveyor = "23223"),
        stage(13, "4423 1313 2241 2413"),
        stage(13, "1422 2431 4432 1133", shipping = "1234"),
        stage(15, "13 232 212 144", conveyor = "14343"),
        stage(11, "23 212 132", shipping = "123", conveyor = "3131"),
        stage(17, "2122 1154 5243 4351 5433"),
        stage(20, "4421 3132 1435 2542 5135", shipping = "31542"),
        stage(15, "313 214 2 241", conveyor = "433421"),
        stage(14, "1334 422 2 134", shipping = "2341", conveyor = "14123"),
        stage(15, "2233 3425 4411 4535 5211"),
        stage(20, "2423 4155 1123 5145 3234", shipping = "43152"),
        stage(16, "543 3151 225 431 542", conveyor = "4132"),
        stage(13, "124 413 2231 31", shipping = "1243", conveyor = "2434"),
        stage(17, "3636 4441 2531 3515 4225 6612"),
        stage(20, "4626 4243 3326 2515 3411 6515", shipping = "516342"),
        stage(17, "325 4342 35 253 415", conveyor = "11421"),
        stage(15, "121 31 2343 24", shipping = "2413", conveyor = "14234"),
        stage(22, "3266 6125 4241 3245 6431 1355"),
        stage(20, "4662 3343 5556 1412 2536 1241", shipping = "341625"),
        stage(18, "433 512 54 52 3123", conveyor = "154421"),
        stage(15, "314 341 213 344", shipping = "3124", conveyor = "2212"),
        stage(24, "6224 4735 6614 3372 1545 1735 6721"),
        stage(23, "4412 2547 1373 6525 4371 6661 2735", shipping = "6175324"),
        stage(19, "551 1436 2342 623 23 6545", conveyor = "6114"),
        stage(15, "12 214 34 1243", shipping = "1243", conveyor = "31342"),
        stage(25, "2145 6251 5371 7646 5236 7234 3714"),
        stage(25, "3665 5616 7741 1243 2254 3757 3142", shipping = "7653421"),
        stage(20, "6541 3 223 4642 1625 354", conveyor = "13561"),
        stage(16, "3241 42 231 121", shipping = "3142", conveyor = "4433"),
        stage(23, "6455 2113 1274 1263 3377 5646 2574"),
        stage(26, "6377 5324 1344 6116 1673 4252 5275", shipping = "7423516"),
    ).mapIndexed { index, stage -> stage.copy(number = index + 1) }

    operator fun get(number: Int): Stage = all[number - 1]

    private fun stage(moves: Int, layout: String, shipping: String = "", conveyor: String = ""): Stage {
        val tubes = layout.split(' ').map(::balls) + listOf(emptyList(), emptyList())
        return Stage(0, moves, tubes, balls(shipping), balls(conveyor))
    }

    private fun balls(digits: String): List<Ball> = digits.map { Ball.entries[it.digitToInt() - 1] }
}
