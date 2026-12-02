package com.example.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Dao
interface SolveDao {
    @Query("SELECT * FROM solves ORDER BY createdAtMillis DESC, id DESC")
    fun observeAll(): Flow<List<SolveRecord>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(solve: SolveRecord)

    @Query("UPDATE solves SET penalty = :penalty WHERE id = :id")
    suspend fun updatePenalty(id: Long, penalty: String)

    @Query("DELETE FROM solves WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface LessonProgressDao {
    @Query("SELECT * FROM lesson_progress")
    fun observeAll(): Flow<List<LessonProgress>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(progress: LessonProgress)
}

@Database(
    entities = [SolveRecord::class, LessonProgress::class],
    version = 1,
    exportSchema = false
)
abstract class KubikDatabase : RoomDatabase() {
    abstract fun solveDao(): SolveDao
    abstract fun lessonProgressDao(): LessonProgressDao

    companion object {
        @Volatile
        private var INSTANCE: KubikDatabase? = null

        fun getInstance(context: Context): KubikDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    KubikDatabase::class.java,
                    "kubik_3x3.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
