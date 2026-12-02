package com.example.data

import com.example.cube.SolvingMethod
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map

class CubeRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth
) {
    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Pengguna harus masuk dengan Google sebelum mengakses Firestore.")

    fun observeSolves(userId: String): Flow<List<SolveRecord>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "UID pengguna berubah." }
        val path = "users/$uid/solves"
        emitAll(
            db.collection("users").document(uid).collection("solves")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        SolveRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeLessonProgress(userId: String): Flow<Map<String, LessonProgress>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "UID pengguna berubah." }
        val path = "users/$uid/lessonProgress"
        emitAll(
            db.collection("users").document(uid).collection("lessonProgress")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        LessonProgress::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).associateBy { it.lessonId }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun addSolve(
        userId: String,
        timeMillis: Long,
        penalty: SolvePenalty,
        mode: TimerSourceMode,
        scramble: String,
        moveCount: Long
    ): Result<Unit> {
        var docPath = "users/$userId/solves"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Akses lintas pengguna ditolak." }
            require(timeMillis in 1..86400000L) { "Durasi waktu tidak valid." }
            val trimmedScramble = scramble.take(200)
            val safeMoves = moveCount.coerceIn(0L, 10000L)

            val docRef = db.collection("users").document(uid).collection("solves").document()
            docPath = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "timeMillis" to timeMillis,
                "penalty" to penalty.name,
                "mode" to mode.name,
                "scramble" to trimmedScramble,
                "moveCount" to safeMoves,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).awaitResult()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateSolvePenalty(
        userId: String,
        solveId: String,
        penalty: SolvePenalty
    ): Result<Unit> {
        var docPath = "users/$userId/solves/$solveId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Akses lintas pengguna ditolak." }
            require(solveId.isNotBlank()) { "ID catatan tidak valid." }
            val docRef = db.collection("users").document(uid).collection("solves").document(solveId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "penalty" to penalty.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).awaitResult()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteSolve(
        userId: String,
        solveId: String
    ): Result<Unit> {
        var docPath = "users/$userId/solves/$solveId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Akses lintas pengguna ditolak." }
            require(solveId.isNotBlank()) { "ID catatan tidak valid." }
            val docRef = db.collection("users").document(uid).collection("solves").document(solveId)
            docPath = docRef.path
            docRef.delete().awaitResult()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun setLessonCompleted(
        userId: String,
        lessonId: String,
        method: SolvingMethod,
        completed: Boolean,
        alreadyExists: Boolean
    ): Result<Unit> {
        var docPath = "users/$userId/lessonProgress/$lessonId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Akses lintas pengguna ditolak." }
            require(lessonId.matches(Regex("^[a-zA-Z0-9_\\-]{1,100}$"))) { "ID pelajaran tidak valid." }

            val docRef = db.collection("users").document(uid).collection("lessonProgress").document(lessonId)
            docPath = docRef.path
            if (alreadyExists) {
                docRef.update(
                    mapOf(
                        "completed" to completed,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).awaitResult()
            } else {
                val payload = mapOf(
                    "userId" to uid,
                    "lessonId" to lessonId,
                    "methodId" to method.id,
                    "completed" to completed,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).awaitResult()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }
}
