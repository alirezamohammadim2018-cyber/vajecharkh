package ir.farsibazi.app.data

import androidx.room.withTransaction
import ir.farsibazi.core.GameState
import ir.farsibazi.core.StageGenerator
import ir.farsibazi.core.WordBank
import ir.farsibazi.core.WordUse
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class GameRepository(private val db: AppDatabase, private val bank: WordBank) {
    private val dao = db.dao()
    private val generator = StageGenerator(bank)
    private val mutex = Mutex()

    /** Restores the saved stage exactly; creates one only if there is none (or it is unreadable). */
    suspend fun loadOrCreate(maxTiles: Int): GameState = mutex.withLock {
        val saved = dao.game()?.state?.let(GameState::decode)
        if (saved != null && saved.words.all { bank[it] != null }) saved
        else create(saved?.level ?: 1, maxTiles)
    }

    suspend fun save(state: GameState) = mutex.withLock { dao.saveGame(GameEntity(state = state.encode())) }

    suspend fun next(current: GameState, maxTiles: Int): GameState = mutex.withLock {
        create(current.level + 1, maxTiles)
    }

    suspend fun reset() = mutex.withLock {
        db.withTransaction { dao.clearGame(); dao.clearHistory() }
    }

    /** The new stage and the word history are committed together. */
    private suspend fun create(level: Int, maxTiles: Int): GameState {
        val history = dao.history().associate { it.word to WordUse(it.single, it.total, it.lastLevel) }
        val state = generator.generate(level, maxTiles, history)
        val rows = state.words.map { w ->
            val use = history[w] ?: WordUse()
            HistoryEntity(w, use.single + if (state.words.size == 1) 1 else 0, use.total + 1, level)
        }
        db.withTransaction {
            dao.saveHistory(rows)
            dao.saveGame(GameEntity(state = state.encode()))
        }
        return state
    }
}
