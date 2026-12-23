package ir.farsibazi.core

import kotlin.math.exp
import kotlin.random.Random

/** How often a word has been used before. */
data class WordUse(val single: Int = 0, val total: Int = 0, val lastLevel: Int = 0)

class StageGenerator(private val bank: WordBank, private val random: Random = Random.Default) {

    fun wordCountFor(level: Int): Int {
        val weights = when {
            level <= 200 -> doubleArrayOf(1.0)
            level <= 400 -> doubleArrayOf(0.15, 0.85)
            else -> doubleArrayOf(0.15, 0.30, 0.30, 0.18, 0.07)
        }
        return pick(weights) + 1
    }

    /**
     * @param maxTiles physical capacity of the circle. The stage never needs more letters than this.
     */
    fun generate(level: Int, maxTiles: Int, history: Map<String, WordUse>): GameState {
        require(maxTiles >= MIN_TILES) { "Circle too small: $maxTiles" }
        var count = wordCountFor(level)
        var chosen: List<Word>? = null
        while (chosen == null) {
            var attempt = 0
            while (chosen == null && attempt++ < 20) chosen = tryChoose(level, count, maxTiles, history)
            // Never shrink the touch targets: use fewer words instead.
            if (chosen == null) count--
            check(count >= 1) { "No word fits in $maxTiles tiles" }
        }
        val letters = chosen.flatMap { it.letters }
        val slots = letters.indices.shuffled(random)
        return GameState(
            level = level,
            words = chosen.map { it.text },
            solved = emptySet(),
            tiles = letters.mapIndexed { i, c -> Tile(i, c, slots[i]) },
            slotCount = letters.size,
        )
    }

    private fun tryChoose(level: Int, count: Int, maxTiles: Int, history: Map<String, WordUse>): List<Word>? {
        val result = mutableListOf<Word>()
        var room = maxTiles
        repeat(count) { i ->
            // Keep at least two tiles for each word still to be chosen.
            val limit = room - 2 * (count - i - 1)
            val candidates = bank.words.filter { w -> w.letters.size <= limit && w !in result }
            if (candidates.isEmpty()) return null
            val weights = DoubleArray(candidates.size) { weight(candidates[it], level, count, history) }
            val w = candidates[pick(weights)]
            result += w
            room -= w.letters.size
        }
        return result
    }

    fun weight(word: Word, level: Int, count: Int, history: Map<String, WordUse>): Double {
        val target = (level / 700.0).coerceAtMost(0.8)
        val d = (word.difficulty - target) / if (level <= 400) 0.10 else 0.22
        var w = exp(-d * d) + 1e-9
        if (level <= 60 && (word.letters.size > 4 || word.pos == "v")) w *= 1e-6
        val use = history[word.text] ?: return w
        // Repeats are discouraged, never forbidden. Single-word repeats are discouraged the most.
        w /= if (count == 1) 1.0 + 12.0 * use.single + use.total else 1.0 + 0.3 * use.total
        if (level - use.lastLevel < 30) w *= 0.05
        return w
    }

    private fun pick(weights: DoubleArray): Int {
        var r = random.nextDouble() * weights.sum()
        for (i in weights.indices) {
            r -= weights[i]
            if (r < 0) return i
        }
        return weights.lastIndex
    }

    companion object { const val MIN_TILES = 8 }
}
