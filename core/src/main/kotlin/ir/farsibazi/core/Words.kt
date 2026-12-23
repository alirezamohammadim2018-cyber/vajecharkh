package ir.farsibazi.core

const val ZWNJ = '\u200C'

/** One entry of the word bank. [sounds] has one item per letter; an empty item is a silent letter. */
data class Word(
    val text: String,
    val pos: String,
    val translit: String,
    val frequency: Int,
    val sounds: List<String>,
    /** 0 (very easy) .. 1 (very hard). */
    val difficulty: Double = 0.0,
) {
    /** Letters the player has to trace. The half-space is orthography only and is never on the circle. */
    val letters: List<Char> = text.filter { it != ZWNJ }.toList()
}

class WordBank(val words: List<Word>) {
    private val byText = words.associateBy { it.text }
    operator fun get(text: String): Word? = byText[text]

    companion object {
        fun parse(tsv: String): WordBank {
            val rows = tsv.lineSequence().filter { it.isNotBlank() && !it.startsWith("#") }
                .map { it.split('\t') }.toList()
            // Rows are sorted by frequency, so the row index is the frequency rank.
            val words = rows.mapIndexed { rank, c ->
                val length = c[0].count { it != ZWNJ }
                val rankScore = rank.toDouble() / rows.size
                val lengthScore = ((length - 2) / 5.0).coerceIn(0.0, 1.0)
                val verbPenalty = if (c[1] == "v") 0.1 else 0.0
                Word(
                    text = c[0], pos = c[1], translit = c[2], frequency = c[3].toInt(),
                    sounds = c.getOrElse(4) { "" }.split(','),
                    difficulty = (0.55 * rankScore + 0.45 * lengthScore + verbPenalty).coerceIn(0.0, 1.0),
                )
            }
            return WordBank(words)
        }

        fun loadBundled(): WordBank = parse(
            WordBank::class.java.getResourceAsStream("/words.tsv")!!.bufferedReader(Charsets.UTF_8).readText()
        )
    }
}
