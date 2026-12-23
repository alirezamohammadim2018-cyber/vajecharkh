package ir.farsibazi.core

import java.security.MessageDigest

/** Audio identifiers. tools/audio/generate.py must use the same scheme. */
object Sounds {
    private val defaults = mapOf(
        'ا' to "A", 'آ' to "A", 'ب' to "b", 'پ' to "p", 'ت' to "t", 'ث' to "s", 'ج' to "j", 'چ' to "c",
        'ح' to "h", 'خ' to "x", 'د' to "d", 'ذ' to "z", 'ر' to "r", 'ز' to "z", 'ژ' to "Z", 'س' to "s",
        'ش' to "S", 'ص' to "s", 'ض' to "z", 'ط' to "t", 'ظ' to "z", 'ع' to "'", 'غ' to "q", 'ف' to "f",
        'ق' to "q", 'ک' to "k", 'گ' to "g", 'ل' to "l", 'م' to "m", 'ن' to "n", 'و' to "v", 'ه' to "h",
        'ی' to "y", 'ئ' to "'", 'أ' to "'", 'ؤ' to "'", 'ء' to "'",
    )
    fun default(letter: Char): String? = defaults[letter]

    /** File-system safe and case-insensitive safe names (a and A are different sounds). */
    fun letterId(code: String): String = "l_" + when (code) {
        "A" -> "aa"; "S" -> "sh"; "Z" -> "zh"; "c" -> "ch"; "x" -> "kh"; "'" -> "hamze"
        else -> code
    }

    fun wordId(word: String): String = "w_" + sha256(word.toByteArray(Charsets.UTF_8)).take(16)

    fun sha256(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
}
