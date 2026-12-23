package ir.farsibazi.core

/** A letter on the circle. [id] is unique in the stage; [slot] is its fixed position on the circle. */
data class Tile(val id: Int, val letter: Char, val slot: Int)

/** Complete, restorable state of the current stage. */
data class GameState(
    val level: Int,
    val words: List<String>,
    val solved: Set<String>,
    /** Remaining tiles only; used tiles are removed, the others keep their slot. */
    val tiles: List<Tile>,
    val slotCount: Int,
) {
    val isComplete: Boolean get() = solved.size == words.size

    fun encode(): String = listOf(
        "1", level.toString(), slotCount.toString(), words.joinToString(","),
        solved.joinToString(","), tiles.joinToString(",") { "${it.id}:${it.letter}:${it.slot}" },
    ).joinToString("|")

    companion object {
        /** Returns null for anything unreadable, so a damaged save never crashes the game. */
        fun decode(text: String): GameState? = runCatching {
            val p = text.split('|')
            require(p.size == 6 && p[0] == "1")
            fun list(s: String) = if (s.isEmpty()) emptyList() else s.split(',')
            GameState(
                level = p[1].toInt(), slotCount = p[2].toInt(), words = list(p[3]),
                solved = list(p[4]).toSet(),
                tiles = list(p[5]).map { t ->
                    val f = t.split(':'); Tile(f[0].toInt(), f[1].single(), f[2].toInt())
                },
            ).also { require(it.words.isNotEmpty()) }
        }.getOrNull()
    }
}

sealed interface SubmitResult {
    data class Solved(val word: String, val state: GameState) : SubmitResult
    data object Wrong : SubmitResult
    /** A single tap or an empty path: not an attempt. */
    data object Ignored : SubmitResult
}

object GameEngine {
    /** A tile can appear only once in a path. */
    fun extendPath(path: List<Int>, tileId: Int): List<Int> =
        if (tileId in path) path else path + tileId

    /** Called only when the finger is lifted. */
    fun submit(state: GameState, path: List<Int>, bank: WordBank): SubmitResult {
        if (path.size < 2) return SubmitResult.Ignored
        val byId = state.tiles.associateBy { it.id }
        if (path.toSet().size != path.size || path.any { it !in byId }) return SubmitResult.Wrong
        val letters = path.map { byId.getValue(it).letter }
        val word = state.words.firstOrNull { it !in state.solved && bank[it]?.letters == letters }
            ?: return SubmitResult.Wrong
        val used = path.toSet()
        return SubmitResult.Solved(
            word, state.copy(solved = state.solved + word, tiles = state.tiles.filter { it.id !in used })
        )
    }

    /**
     * Sound code for the last letter of the path. The same letter can sound different in different
     * words, so the path is matched as a prefix of the unsolved words; if nothing matches,
     * the letter's most common sound is used.
     */
    fun soundForPath(state: GameState, path: List<Int>, bank: WordBank): String? {
        if (path.isEmpty()) return null
        val byId = state.tiles.associateBy { it.id }
        val letters = path.map { byId[it]?.letter ?: return null }
        val match = state.words.filter { it !in state.solved }.mapNotNull { bank[it] }
            .firstOrNull { it.letters.size >= letters.size && it.letters.subList(0, letters.size) == letters }
        if (match != null) return match.sounds.getOrNull(letters.size - 1)?.ifEmpty { null }
        return Sounds.default(letters.last())
    }
}
