package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.util.Locale

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class SolvePenalty {
    NONE,
    PLUS_TWO,
    DNF;

    companion object {
        fun fromString(raw: String): SolvePenalty =
            entries.firstOrNull { it.name == raw } ?: NONE
    }
}

enum class TimerSourceMode(val label: String) {
    VIRTUAL_3D("Kubus 3D"),
    PHYSICAL_TIMER("Timer Fisik");

    companion object {
        fun fromString(raw: String): TimerSourceMode =
            entries.firstOrNull { it.name == raw } ?: VIRTUAL_3D
    }
}

@Keep
@IgnoreExtraProperties
data class SolveRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val timeMillis: Long = 0L,
    val penalty: String = SolvePenalty.NONE.name,
    val mode: String = TimerSourceMode.VIRTUAL_3D.name,
    val scramble: String = "",
    val moveCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun penaltyEnum(): SolvePenalty = SolvePenalty.fromString(penalty)
    fun modeEnum(): TimerSourceMode = TimerSourceMode.fromString(mode)

    fun effectiveMillis(): Long = when (penaltyEnum()) {
        SolvePenalty.NONE -> timeMillis
        SolvePenalty.PLUS_TWO -> timeMillis + 2000L
        SolvePenalty.DNF -> Long.MAX_VALUE
    }

    fun formattedDisplay(): String = when (penaltyEnum()) {
        SolvePenalty.NONE -> formatDurationMillis(timeMillis)
        SolvePenalty.PLUS_TWO -> "${formatDurationMillis(timeMillis + 2000L)}+"
        SolvePenalty.DNF -> "DNF"
    }
}

@Keep
@IgnoreExtraProperties
data class LessonProgress(
    @DocumentId val id: String = "",
    val userId: String = "",
    val lessonId: String = "",
    val methodId: String = "LBL",
    val completed: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

fun formatDurationMillis(millis: Long): String {
    if (millis <= 0L) return "0.00"
    if (millis == Long.MAX_VALUE) return "DNF"
    val totalCentis = millis / 10L
    val centis = (totalCentis % 100L).toInt()
    val totalSeconds = totalCentis / 100L
    val seconds = (totalSeconds % 60L).toInt()
    val minutes = (totalSeconds / 60L).toInt()
    return if (minutes > 0) {
        String.format(Locale.US, "%d:%02d.%02d", minutes, seconds, centis)
    } else {
        String.format(Locale.US, "%d.%02d", seconds, centis)
    }
}

/**
 * Computes WCA trimmed average of N solves (drops best 1 and worst 1).
 * Returns null if fewer than N solves or >= 2 DNFs in the window.
 */
fun computeWcaAverage(solves: List<SolveRecord>, count: Int): Long? {
    if (solves.size < count) return null
    val window = solves.take(count).map { it.effectiveMillis() }
    val dnfCount = window.count { it == Long.MAX_VALUE }
    if (dnfCount >= 2) return Long.MAX_VALUE
    val sorted = window.sorted()
    val middle = sorted.subList(1, sorted.size - 1)
    return middle.sum() / middle.size
}

fun computePersonalBest(solves: List<SolveRecord>): Long? {
    val valid = solves.map { it.effectiveMillis() }.filter { it != Long.MAX_VALUE }
    return valid.minOrNull()
}
