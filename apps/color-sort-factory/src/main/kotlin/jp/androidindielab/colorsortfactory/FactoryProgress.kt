package jp.androidindielab.colorsortfactory

internal class FactoryProgress(private val records: Map<String, *>) {
    private val best = mutableMapOf<Int, Int>()
    private val invalidBestKeys: List<String>
    val nextUncleared: Int? get() = (best.size + 1).takeIf { it <= Stages.all.size }

    init {
        // A record beyond a missing or invalid clear cannot unlock further stages.
        for (stage in Stages.all) {
            val record = string(bestKey(stage.number))?.toIntOrNull()
            if (record == null || record < stage.minimumMoves) break
            best[stage.number] = record
        }
        invalidBestKeys = Stages.all.drop(best.size).map { bestKey(it.number) }
            .filter(records::containsKey)
    }

    fun bestMoves(number: Int): Int? = best[number]

    fun isUnlocked(number: Int): Boolean =
        number in 1..minOf(best.size + 1, Stages.all.size)

    fun resumeStage(): Int? {
        val active = string(ACTIVE)?.toIntOrNull()
        if (active != null && isUnlocked(active)) {
            val game = savedGame(active)
            if (game != null && game.moves > 0 && !game.cleared) return active
        }
        return nextUncleared
    }

    fun open(number: Int, keepClearedBoard: Boolean = false): SortGame {
        require(isUnlocked(number))
        return savedGame(number)?.takeIf { keepClearedBoard || !it.cleared }
            ?: SortGame(Stages[number])
    }

    fun record(game: SortGame): Map<String, String?> {
        val number = game.stage.number
        require(isUnlocked(number))
        if (game.cleared) {
            best[number] = minOf(best[number] ?: game.moves, game.moves)
        }
        return buildMap {
            invalidBestKeys.forEach { put(it, null) }
            best.forEach { (stage, moves) -> put(bestKey(stage), moves.toString()) }
            put(ACTIVE, number.toString())
            put(boardKey(number), game.save().joinToString(","))
        }
    }

    private fun savedGame(number: Int): SortGame? {
        val stage = Stages[number]
        val tokens = string(boardKey(number))?.split(',') ?: return null
        val state = IntArray(tokens.size) { tokens[it].toIntOrNull() ?: return null }
        val game = SortGame.replay(stage, state) ?: return null
        if (game.cleared && (best[number] ?: Int.MAX_VALUE) > game.moves) return null
        return game
    }

    private fun string(key: String): String? = records[key] as? String

    private companion object {
        // The rebuilt campaign has different layouts and unlock requirements.
        const val ACTIVE = "campaign2.active"
        fun boardKey(number: Int) = "campaign2.board.$number"
        fun bestKey(number: Int) = "campaign2.best.$number"
    }
}
