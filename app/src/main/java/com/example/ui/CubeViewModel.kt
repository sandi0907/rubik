package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.cube.CubeMove
import com.example.cube.Quat
import com.example.cube.RubiksCubeState
import com.example.cube.SolvingMethod
import com.example.data.CubeRepository
import com.example.data.LessonProgress
import com.example.data.SolvePenalty
import com.example.data.SolveRecord
import com.example.data.TimerSourceMode
import com.example.data.UiState
import com.example.ui.components.ActiveSliceTurn
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlin.math.PI

enum class PhysicalTimerPhase {
    IDLE,
    HOLDING_READY,
    RUNNING,
    FINISHED
}

enum class VirtualTimerPhase {
    IDLE,
    SCRAMBLED_WAITING,
    RUNNING,
    SOLVED
}

class CubeViewModel(
    private val repository: CubeRepository,
    private val currentUserId: String
) : ViewModel() {

    // --- Play Cube State ---
    private val _playCubeState = MutableStateFlow(RubiksCubeState.solved())
    val playCubeState: StateFlow<RubiksCubeState> = _playCubeState.asStateFlow()

    private val _playViewRotation = MutableStateFlow(Quat.DEFAULT_VIEW)
    val playViewRotation: StateFlow<Quat> = _playViewRotation.asStateFlow()

    private val _playActiveTurn = MutableStateFlow<ActiveSliceTurn?>(null)
    val playActiveTurn: StateFlow<ActiveSliceTurn?> = _playActiveTurn.asStateFlow()

    private val _playScrambleText = MutableStateFlow("")
    val playScrambleText: StateFlow<String> = _playScrambleText.asStateFlow()

    private val _playMoveHistory = MutableStateFlow<List<CubeMove>>(emptyList())
    val playMoveHistory: StateFlow<List<CubeMove>> = _playMoveHistory.asStateFlow()

    private val _playRedoStack = MutableStateFlow<List<CubeMove>>(emptyList())
    val playRedoStack: StateFlow<List<CubeMove>> = _playRedoStack.asStateFlow()

    private val _isScramblingPlay = MutableStateFlow(false)
    val isScramblingPlay: StateFlow<Boolean> = _isScramblingPlay.asStateFlow()

    private var playAnimJob: Job? = null

    // --- Timer Mode State ---
    private val _timerSourceMode = MutableStateFlow(TimerSourceMode.VIRTUAL_3D)
    val timerSourceMode: StateFlow<TimerSourceMode> = _timerSourceMode.asStateFlow()

    private val _timerScramble = MutableStateFlow(RubiksCubeState.generateScramble(20))
    val timerScramble: StateFlow<List<CubeMove>> = _timerScramble.asStateFlow()

    private val _timerCubeState = MutableStateFlow(RubiksCubeState.solved().applyMoves(_timerScramble.value))
    val timerCubeState: StateFlow<RubiksCubeState> = _timerCubeState.asStateFlow()

    private val _timerViewRotation = MutableStateFlow(Quat.DEFAULT_VIEW)
    val timerViewRotation: StateFlow<Quat> = _timerViewRotation.asStateFlow()

    private val _timerActiveTurn = MutableStateFlow<ActiveSliceTurn?>(null)
    val timerActiveTurn: StateFlow<ActiveSliceTurn?> = _timerActiveTurn.asStateFlow()

    private val _virtualTimerPhase = MutableStateFlow(VirtualTimerPhase.SCRAMBLED_WAITING)
    val virtualTimerPhase: StateFlow<VirtualTimerPhase> = _virtualTimerPhase.asStateFlow()

    private val _physicalTimerPhase = MutableStateFlow(PhysicalTimerPhase.IDLE)
    val physicalTimerPhase: StateFlow<PhysicalTimerPhase> = _physicalTimerPhase.asStateFlow()

    private val _timerElapsedMillis = MutableStateFlow(0L)
    val timerElapsedMillis: StateFlow<Long> = _timerElapsedMillis.asStateFlow()

    private val _timerMoveCount = MutableStateFlow(0L)
    val timerMoveCount: StateFlow<Long> = _timerMoveCount.asStateFlow()

    private var timerStartNano = 0L
    private var timerTickerJob: Job? = null
    private var timerCubeAnimJob: Job? = null

    // --- Cloud Data Streams ---
    val solvesState: StateFlow<UiState<List<SolveRecord>>> = repository.observeSolves(currentUserId)
        .map<List<SolveRecord>, UiState<List<SolveRecord>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing solves", rootError)
            emit(UiState.Error(rootError.localizedMessage ?: "Gagal memuat catatan waktu"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Loading
        )

    val lessonProgressState: StateFlow<UiState<Map<String, LessonProgress>>> =
        repository.observeLessonProgress(currentUserId)
            .map<Map<String, LessonProgress>, UiState<Map<String, LessonProgress>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing lesson progress", rootError)
                emit(UiState.Error(rootError.localizedMessage ?: "Gagal memuat progres belajar"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UiState.Loading
            )

    private val _toastEvents = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val toastEvents = _toastEvents.asSharedFlow()

    // --- Play Cube Actions ---

    fun updatePlayViewRotation(rotation: Quat) {
        _playViewRotation.value = rotation
    }

    fun resetPlayView() {
        _playViewRotation.value = Quat.DEFAULT_VIEW
    }

    fun setPlayDragProgress(turn: ActiveSliceTurn?) {
        if (!_isScramblingPlay.value) {
            _playActiveTurn.value = turn
        }
    }

    fun executePlayMove(move: CubeMove, animated: Boolean = true) {
        if (_isScramblingPlay.value) return
        if (!animated) {
            _playCubeState.value = _playCubeState.value.applyMove(move)
            _playMoveHistory.value = _playMoveHistory.value + move
            _playRedoStack.value = emptyList()
            return
        }
        playAnimJob?.cancel()
        playAnimJob = viewModelScope.launch {
            animateSliceTurn(
                move = move,
                durationMs = 115L,
                setTurn = { _playActiveTurn.value = it }
            )
            _playCubeState.value = _playCubeState.value.applyMove(move)
            _playMoveHistory.value = _playMoveHistory.value + move
            _playRedoStack.value = emptyList()
        }
    }

    fun undoPlayMove() {
        val history = _playMoveHistory.value
        if (history.isEmpty() || _isScramblingPlay.value) return
        val last = history.last()
        val inv = last.inverse()
        playAnimJob?.cancel()
        playAnimJob = viewModelScope.launch {
            animateSliceTurn(inv, 110L) { _playActiveTurn.value = it }
            _playCubeState.value = _playCubeState.value.applyMove(inv)
            _playMoveHistory.value = history.dropLast(1)
            _playRedoStack.value = _playRedoStack.value + last
        }
    }

    fun redoPlayMove() {
        val redo = _playRedoStack.value
        if (redo.isEmpty() || _isScramblingPlay.value) return
        val next = redo.last()
        playAnimJob?.cancel()
        playAnimJob = viewModelScope.launch {
            animateSliceTurn(next, 110L) { _playActiveTurn.value = it }
            _playCubeState.value = _playCubeState.value.applyMove(next)
            _playMoveHistory.value = _playMoveHistory.value + next
            _playRedoStack.value = redo.dropLast(1)
        }
    }

    fun scramblePlayCube(instant: Boolean = false) {
        playAnimJob?.cancel()
        val scrambleMoves = RubiksCubeState.generateScramble(20)
        _playScrambleText.value = scrambleMoves.joinToString(" ") { it.notation }
        _playMoveHistory.value = emptyList()
        _playRedoStack.value = emptyList()

        if (instant) {
            _isScramblingPlay.value = false
            _playActiveTurn.value = null
            _playCubeState.value = RubiksCubeState.solved().applyMoves(scrambleMoves)
            return
        }

        playAnimJob = viewModelScope.launch {
            _isScramblingPlay.value = true
            _playCubeState.value = RubiksCubeState.solved()
            try {
                for (move in scrambleMoves) {
                    animateSliceTurn(move, 42L) { _playActiveTurn.value = it }
                    _playCubeState.value = _playCubeState.value.applyMove(move)
                }
            } finally {
                _playActiveTurn.value = null
                _isScramblingPlay.value = false
            }
        }
    }

    fun resetPlayCube() {
        playAnimJob?.cancel()
        _isScramblingPlay.value = false
        _playActiveTurn.value = null
        _playCubeState.value = RubiksCubeState.solved()
        _playScrambleText.value = ""
        _playMoveHistory.value = emptyList()
        _playRedoStack.value = emptyList()
    }

    // --- Timer Mode Actions ---

    fun switchTimerSourceMode(mode: TimerSourceMode) {
        stopTicker()
        _timerSourceMode.value = mode
        _timerElapsedMillis.value = 0L
        if (mode == TimerSourceMode.VIRTUAL_3D) {
            prepareNewVirtualTimerRound()
        } else {
            _physicalTimerPhase.value = PhysicalTimerPhase.IDLE
        }
    }

    fun generateNewTimerScramble() {
        stopTicker()
        val scramble = RubiksCubeState.generateScramble(20)
        _timerScramble.value = scramble
        _timerElapsedMillis.value = 0L
        _timerMoveCount.value = 0L
        if (_timerSourceMode.value == TimerSourceMode.VIRTUAL_3D) {
            _timerCubeState.value = RubiksCubeState.solved().applyMoves(scramble)
            _virtualTimerPhase.value = VirtualTimerPhase.SCRAMBLED_WAITING
        } else {
            _physicalTimerPhase.value = PhysicalTimerPhase.IDLE
        }
    }

    fun prepareNewVirtualTimerRound() {
        generateNewTimerScramble()
    }

    fun updateTimerViewRotation(rotation: Quat) {
        _timerViewRotation.value = rotation
    }

    fun resetTimerView() {
        _timerViewRotation.value = Quat.DEFAULT_VIEW
    }

    fun setTimerDragProgress(turn: ActiveSliceTurn?) {
        _timerActiveTurn.value = turn
    }

    fun executeTimerCubeMove(move: CubeMove) {
        if (_virtualTimerPhase.value == VirtualTimerPhase.SOLVED) return

        // Start timer automatically on first move of a scrambled cube!
        if (_virtualTimerPhase.value == VirtualTimerPhase.SCRAMBLED_WAITING) {
            _virtualTimerPhase.value = VirtualTimerPhase.RUNNING
            startTicker()
        }

        timerCubeAnimJob?.cancel()
        timerCubeAnimJob = viewModelScope.launch {
            animateSliceTurn(move, 75L) { _timerActiveTurn.value = it }
            val updated = _timerCubeState.value.applyMove(move)
            _timerCubeState.value = updated
            _timerMoveCount.value = _timerMoveCount.value + 1L

            if (_virtualTimerPhase.value == VirtualTimerPhase.RUNNING && updated.isSolved()) {
                val finalMillis = stopTicker().coerceAtLeast(10L)
                _timerElapsedMillis.value = finalMillis
                _virtualTimerPhase.value = VirtualTimerPhase.SOLVED
                saveSolveRecord(
                    timeMillis = finalMillis,
                    mode = TimerSourceMode.VIRTUAL_3D,
                    moveCount = _timerMoveCount.value
                )
            }
        }
    }

    // Physical Stackmat-style timer controls
    fun onPhysicalTouchDown() {
        when (_physicalTimerPhase.value) {
            PhysicalTimerPhase.IDLE, PhysicalTimerPhase.FINISHED -> {
                _timerElapsedMillis.value = 0L
                _physicalTimerPhase.value = PhysicalTimerPhase.HOLDING_READY
            }
            PhysicalTimerPhase.RUNNING -> {
                val finalMillis = stopTicker().coerceAtLeast(10L)
                _timerElapsedMillis.value = finalMillis
                _physicalTimerPhase.value = PhysicalTimerPhase.FINISHED
                saveSolveRecord(
                    timeMillis = finalMillis,
                    mode = TimerSourceMode.PHYSICAL_TIMER,
                    moveCount = 0L
                )
            }
            PhysicalTimerPhase.HOLDING_READY -> Unit
        }
    }

    fun onPhysicalTouchRelease() {
        if (_physicalTimerPhase.value == PhysicalTimerPhase.HOLDING_READY) {
            _physicalTimerPhase.value = PhysicalTimerPhase.RUNNING
            startTicker()
        }
    }

    private fun startTicker() {
        timerTickerJob?.cancel()
        timerStartNano = System.nanoTime()
        timerTickerJob = viewModelScope.launch {
            while (true) {
                _timerElapsedMillis.value = (System.nanoTime() - timerStartNano) / 1_000_000L
                delay(16L)
            }
        }
    }

    private fun stopTicker(): Long {
        timerTickerJob?.cancel()
        timerTickerJob = null
        return if (timerStartNano > 0L) {
            ((System.nanoTime() - timerStartNano) / 1_000_000L).also { timerStartNano = 0L }
        } else {
            _timerElapsedMillis.value
        }
    }

    private fun saveSolveRecord(timeMillis: Long, mode: TimerSourceMode, moveCount: Long) {
        val scrambleStr = _timerScramble.value.joinToString(" ") { it.notation }
        viewModelScope.launch {
            val res = repository.addSolve(
                userId = currentUserId,
                timeMillis = timeMillis,
                penalty = SolvePenalty.NONE,
                mode = mode,
                scramble = scrambleStr,
                moveCount = moveCount
            )
            if (res.isFailure) {
                _toastEvents.tryEmit("Gagal menyimpan catatan waktu ke cloud.")
            } else {
                _toastEvents.tryEmit("Waktu tersimpan!")
            }
        }
    }

    fun toggleSolvePenalty(solve: SolveRecord, target: SolvePenalty) {
        val next = if (solve.penaltyEnum() == target) SolvePenalty.NONE else target
        viewModelScope.launch {
            val res = repository.updateSolvePenalty(currentUserId, solve.id, next)
            if (res.isFailure) {
                _toastEvents.tryEmit("Gagal memperbarui penalti.")
            }
        }
    }

    fun deleteSolve(solve: SolveRecord) {
        viewModelScope.launch {
            val res = repository.deleteSolve(currentUserId, solve.id)
            if (res.isFailure) {
                _toastEvents.tryEmit("Gagal menghapus catatan waktu.")
            }
        }
    }

    fun toggleLessonCompleted(lessonId: String, method: SolvingMethod, currentlyCompleted: Boolean) {
        val existingMap = (lessonProgressState.value as? UiState.Success)?.data ?: emptyMap()
        val alreadyExists = existingMap.containsKey(lessonId)
        viewModelScope.launch {
            val res = repository.setLessonCompleted(
                userId = currentUserId,
                lessonId = lessonId,
                method = method,
                completed = !currentlyCompleted,
                alreadyExists = alreadyExists
            )
            if (res.isFailure) {
                _toastEvents.tryEmit("Gagal menyimpan progres belajar.")
            }
        }
    }

    private suspend fun animateSliceTurn(
        move: CubeMove,
        durationMs: Long,
        setTurn: (ActiveSliceTurn?) -> Unit
    ) {
        val targetAngle = (move.quarterTurns * PI / 2.0).toFloat()
        val steps = (durationMs / 16L).toInt().coerceAtLeast(3)
        try {
            for (i in 1 until steps) {
                val t = i.toFloat() / steps.toFloat()
                // Smooth ease-out cubic
                val eased = 1f - (1f - t) * (1f - t) * (1f - t)
                setTurn(ActiveSliceTurn(move.axis, move.layer, targetAngle * eased))
                delay(16L)
            }
        } finally {
            setTurn(null)
        }
    }

    override fun onCleared() {
        super.onCleared()
        timerTickerJob?.cancel()
        playAnimJob?.cancel()
        timerCubeAnimJob?.cancel()
    }

    private companion object {
        const val TAG = "CubeViewModel"
    }
}
