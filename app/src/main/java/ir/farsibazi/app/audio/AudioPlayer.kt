package ir.farsibazi.app.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.SoundPool
import ir.farsibazi.app.R
import ir.farsibazi.core.AudioStore
import ir.farsibazi.core.Sounds

/** Missing files are silently skipped: the game never depends on audio. Use from the main thread. */
class AudioPlayer(context: Context, private val store: AudioStore) {
    private val attributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_GAME)
        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
        .build()
    private val pool = SoundPool.Builder().setMaxStreams(3).setAudioAttributes(attributes).build()
    private val loaded = mutableSetOf<Int>()
    private val letters = mutableMapOf<String, Int>()
    private var pending = 0
    private val wrongSound: Int
    private var player: MediaPlayer? = null

    init {
        pool.setOnLoadCompleteListener { p, id, status ->
            if (status == 0) {
                loaded += id
                if (id == pending) p.play(id, 1f, 1f, 1, 0, 1f)
            }
        }
        wrongSound = pool.load(context, R.raw.wrong, 1)
    }

    fun letter(code: String) {
        val key = Sounds.letterId(code)
        val id = letters[key] ?: run {
            val file = store.find(key) ?: return
            pool.load(file.path, 1).also { letters[key] = it }
        }
        if (id in loaded) pool.play(id, 1f, 1f, 1, 0, 1f) else pending = id
    }

    fun wrong() { pool.play(wrongSound, 0.6f, 0.6f, 2, 0, 1f) }

    /** Plays the words one after another. */
    fun words(words: List<String>) {
        stop()
        playFrom(words, 0)
    }

    private fun playFrom(words: List<String>, index: Int) {
        val word = words.getOrNull(index) ?: return
        val id = Sounds.wordId(word)
        val file = store.find(id) ?: return playFrom(words, index + 1)
        try {
            player = MediaPlayer().apply {
                setAudioAttributes(attributes)
                setDataSource(file.path)
                setOnCompletionListener { it.release(); if (player === it) player = null; playFrom(words, index + 1) }
                setOnPreparedListener { it.start() }
                setOnErrorListener { mp, _, _ -> mp.release(); if (player === mp) player = null; store.invalidate(id); true }
                prepareAsync()
            }
        } catch (e: Exception) {
            store.invalidate(id)
        }
    }

    fun hasWord(word: String): Boolean = store.find(Sounds.wordId(word)) != null

    private fun stop() {
        player?.let { runCatching { it.release() } }
        player = null
    }

    fun release() { stop(); pool.release() }
}
