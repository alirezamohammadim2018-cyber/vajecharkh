package ir.farsibazi.app.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Upsert

/** Single row: the whole current stage, written atomically. */
@Entity(tableName = "game")
data class GameEntity(@PrimaryKey val id: Int = 0, val state: String)

@Entity(tableName = "word_history")
data class HistoryEntity(@PrimaryKey val word: String, val single: Int, val total: Int, val lastLevel: Int)

@Dao
interface GameDao {
    @Query("SELECT * FROM game WHERE id = 0")
    suspend fun game(): GameEntity?

    @Upsert
    suspend fun saveGame(game: GameEntity)

    @Query("SELECT * FROM word_history")
    suspend fun history(): List<HistoryEntity>

    @Upsert
    suspend fun saveHistory(rows: List<HistoryEntity>)

    @Query("DELETE FROM game")
    suspend fun clearGame()

    @Query("DELETE FROM word_history")
    suspend fun clearHistory()
}

@Database(entities = [GameEntity::class, HistoryEntity::class], version = 1, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {
    abstract fun dao(): GameDao

    companion object {
        fun create(context: Context): AppDatabase =
            Room.databaseBuilder(context, AppDatabase::class.java, "game.db").build()
    }
}
