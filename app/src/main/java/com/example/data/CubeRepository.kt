package com.example.data

import com.example.cube.SolvingMethod
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class CubeRepository(
    private val solveDao: SolveDao,
    private val lessonProgressDao: LessonProgressDao
) {
    fun observeSolves(): Flow<List<SolveRecord>> = solveDao.observeAll()

    fun observeLessonProgress(): Flow<Map<String, LessonProgress>> =
        lessonProgressDao.observeAll().map { list ->
            list.associateBy { it.lessonId }
        }

    suspend fun addSolve(
        timeMillis: Long,
        penalty: SolvePenalty,
        mode: TimerSourceMode,
        scramble: String,
        moveCount: Long
    ) {
        solveDao.insert(
            SolveRecord(
                timeMillis = timeMillis.coerceAtLeast(10L),
                penalty = penalty.name,
                mode = mode.name,
                scramble = scramble.take(200),
                moveCount = moveCount.coerceAtLeast(0L),
                createdAtMillis = System.currentTimeMillis()
            )
        )
    }

    suspend fun updateSolvePenalty(solveId: Long, penalty: SolvePenalty) {
        solveDao.updatePenalty(solveId, penalty.name)
    }

    suspend fun deleteSolve(solveId: Long) {
        solveDao.deleteById(solveId)
    }

    suspend fun setLessonCompleted(
        lessonId: String,
        method: SolvingMethod,
        completed: Boolean
    ) {
        lessonProgressDao.upsert(
            LessonProgress(
                lessonId = lessonId,
                methodId = method.id,
                completed = completed,
                updatedAtMillis = System.currentTimeMillis()
            )
        )
    }
}
