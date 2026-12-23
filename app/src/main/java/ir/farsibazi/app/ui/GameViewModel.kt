package ir.farsibazi.app.ui

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import ir.farsibazi.app.FarsiApp
import ir.farsibazi.app.audio.AudioPlayer
import ir.farsibazi.core.GameEngine
import ir.farsibazi.core.GameState
import ir.farsibazi.core.SubmitResult
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** [NORMAL] while dragging (grey), [WRONG] after release (red), [FADING] while disappearing. */
enum class TrailState { NORMAL, WRONG, FADING }

class GameViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as FarsiApp
    private val audio = AudioPlayer(application, app.audioStore)

    var state by mutableStateOf<GameState?>(null); private set
    var path by mutableStateOf(listOf<Int>()); private set
    var trail by mutableStateOf(TrailState.NORMAL); private set
    private var maxTiles = 8
    private var loading = false
    private var busy = false
    private var trailJob: Job? = null

    fun load(capacity: Int) {
        maxTiles = capacity
        if (state != null || loading) return
        loading = true
        viewModelScope.launch {
            state = app.repository.loadOrCreate(maxTiles)
            loading = false
        }
    }

    fun startPath(tile: Int) {
        trailJob?.cancel()
        trail = TrailState.NORMAL
        path = emptyList()
        enter(tile)
    }

    fun enter(tile: Int) {
        val current = state ?: return
        val next = GameEngine.extendPath(path, tile)
        if (next === path) return
        path = next
        GameEngine.soundForPath(current, next, app.wordBank)?.let(audio::letter)
    }

    /** The only place where the path is judged: after the finger is lifted. */
    fun release() {
        val current = state ?: return
        when (val result = GameEngine.submit(current, path, app.wordBank)) {
            is SubmitResult.Solved -> {
                path = emptyList()
                state = result.state
                persist(result.state)
                if (result.state.isComplete) audio.words(result.state.words) else audio.words(listOf(result.word))
            }
            SubmitResult.Wrong -> {
                audio.wrong()
                trail = TrailState.WRONG
                trailJob = viewModelScope.launch {
                    delay(450); trail = TrailState.FADING
                    delay(350); path = emptyList(); trail = TrailState.NORMAL
                }
            }
            SubmitResult.Ignored -> path = emptyList()
        }
    }

    fun cancelPath() { if (trail == TrailState.NORMAL) path = emptyList() }

    fun speak(word: String): Boolean {
        audio.words(listOf(word))
        return audio.hasWord(word)
    }

    fun nextStage() {
        val current = state ?: return
        if (!current.isComplete || busy) return
        busy = true
        viewModelScope.launch {
            state = app.repository.next(current, maxTiles)
            busy = false
        }
    }

    fun reset(deleteAudio: Boolean) {
        viewModelScope.launch {
            app.repository.reset()
            if (deleteAudio) {
                androidx.work.WorkManager.getInstance(app).cancelUniqueWork(ir.farsibazi.app.audio.DownloadWorker.WORK)
                app.audioStore.deleteAll()
            }
            path = emptyList()
            state = null
        }
    }

    /** NonCancellable: leaving the screen must not drop a save. */
    private fun persist(s: GameState) {
        viewModelScope.launch(NonCancellable) { app.repository.save(s) }
    }

    override fun onCleared() = audio.release()
}
