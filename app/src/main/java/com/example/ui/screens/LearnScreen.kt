package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.cube.CubeMove
import com.example.cube.LearningCurriculum
import com.example.cube.LessonItem
import com.example.cube.Quat
import com.example.cube.RubiksCubeState
import com.example.cube.SolvingMethod
import com.example.data.LessonProgress
import com.example.data.UiState
import com.example.ui.CubeViewModel
import com.example.ui.components.ActiveSliceTurn
import com.example.ui.components.RubiksCube3DView
import com.example.ui.theme.AmberAccent
import com.example.ui.theme.EmeraldSolved
import kotlinx.coroutines.delay
import kotlin.math.PI

@Composable
fun LearnScreen(
    viewModel: CubeViewModel,
    modifier: Modifier = Modifier
) {
    val progressState by viewModel.lessonProgressState.collectAsStateWithLifecycle()
    val progressMap: Map<String, LessonProgress> =
        (progressState as? UiState.Success)?.data ?: emptyMap()

    var selectedMethod by remember { mutableStateOf<SolvingMethod?>(null) }
    var activeLesson by remember { mutableStateOf<LessonItem?>(null) }

    val lesson = activeLesson
    if (lesson != null) {
        BackHandler { activeLesson = null }
        val isCompleted = progressMap[lesson.id]?.completed == true
        LessonDetailView(
            lesson = lesson,
            isCompleted = isCompleted,
            onBack = { activeLesson = null },
            onToggleCompleted = {
                viewModel.toggleLessonCompleted(lesson.id, lesson.method, isCompleted)
            },
            modifier = modifier
        )
        return
    }

    val filteredLessons = remember(selectedMethod) {
        LearningCurriculum.lessonsFor(selectedMethod)
    }
    val totalCount = LearningCurriculum.lessons.size
    val completedCount = LearningCurriculum.lessons.count { progressMap[it.id]?.completed == true }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Mastery Progress Header
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(
                    1.dp,
                    MaterialTheme.colorScheme.outline.copy(alpha = 0.4f),
                    RoundedCornerShape(18.dp)
                )
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Kurikulum Penyelesaian 3x3",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = "$completedCount / $totalCount dikuasai",
                        style = MaterialTheme.typography.labelMedium,
                        color = EmeraldSolved
                    )
                }
                LinearProgressIndicator(
                    progress = { if (totalCount > 0) completedCount.toFloat() / totalCount else 0f },
                    color = EmeraldSolved,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(50))
                )
            }
        }

        // Method Filter Chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = selectedMethod == null,
                onClick = { selectedMethod = null },
                label = { Text("Semua") },
                modifier = Modifier.testTag("filter_all_methods")
            )
            SolvingMethod.entries.forEach { method ->
                FilterChip(
                    selected = selectedMethod == method,
                    onClick = { selectedMethod = method },
                    label = { Text(method.shortTitle) },
                    modifier = Modifier.testTag("filter_method_${method.id.lowercase()}")
                )
            }
        }

        // Method overview card when filtered
        selectedMethod?.let { method ->
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = method.title,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(50)
                        ) {
                            Text(
                                text = method.level,
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = method.summary,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Lessons List
        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(bottom = 12.dp),
            modifier = Modifier.weight(1f)
        ) {
            items(filteredLessons, key = { it.id }) { item ->
                val isDone = progressMap[item.id]?.completed == true
                LessonCard(
                    lesson = item,
                    isCompleted = isDone,
                    onClick = { activeLesson = item }
                )
            }
        }
    }
}

@Composable
private fun LessonCard(
    lesson: LessonItem,
    isCompleted: Boolean,
    onClick: () -> Unit
) {
    Card(
        onClick = onClick,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(
                1.dp,
                if (isCompleted) EmeraldSolved.copy(alpha = 0.45f)
                else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
                RoundedCornerShape(18.dp)
            )
            .testTag("lesson_card_${lesson.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(
                        if (isCompleted) MaterialTheme.colorScheme.tertiaryContainer
                        else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (isCompleted) {
                    Icon(
                        imageVector = Icons.Filled.CheckCircle,
                        contentDescription = "Dikuasai",
                        tint = EmeraldSolved,
                        modifier = Modifier.size(22.dp)
                    )
                } else {
                    Text(
                        text = "${lesson.stepNumber}",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = lesson.method.shortTitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                    Text(
                        text = lesson.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                Text(
                    text = lesson.subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.8f),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = lesson.algorithm,
                        style = MaterialTheme.typography.labelMedium,
                        color = AmberAccent,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LessonDetailView(
    lesson: LessonItem,
    isCompleted: Boolean,
    onBack: () -> Unit,
    onToggleCompleted: () -> Unit,
    modifier: Modifier = Modifier
) {
    val moves = remember(lesson.algorithm) { CubeMove.parseAlgorithm(lesson.algorithm) }
    val initialCube = remember(lesson.id) {
        if (lesson.demoFromSolved) {
            RubiksCubeState.solved()
        } else {
            RubiksCubeState.solved().applyMoves(CubeMove.invertAlgorithm(moves))
        }
    }

    var currentStep by remember(lesson.id) { mutableIntStateOf(0) }
    var isPlaying by remember(lesson.id) { mutableStateOf(false) }
    var cubeState by remember(lesson.id) { mutableStateOf(initialCube) }
    var viewRotation by remember(lesson.id) { mutableStateOf(Quat.DEFAULT_VIEW) }
    var activeTurn by remember(lesson.id) { mutableStateOf<ActiveSliceTurn?>(null) }

    LaunchedEffect(isPlaying, currentStep, lesson.id) {
        if (isPlaying) {
            if (currentStep >= moves.size) {
                isPlaying = false
            } else {
                val move = moves[currentStep]
                val targetAngle = (move.quarterTurns * PI / 2.0).toFloat()
                val steps = 14
                for (i in 1 until steps) {
                    val t = i.toFloat() / steps.toFloat()
                    val eased = 1f - (1f - t) * (1f - t) * (1f - t)
                    activeTurn = ActiveSliceTurn(move.axis, move.layer, targetAngle * eased)
                    delay(16L)
                }
                activeTurn = null
                cubeState = cubeState.applyMove(move)
                currentStep += 1
                delay(280L)
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header Bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("lesson_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Kembali ke daftar materi"
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${lesson.method.title} • Langkah ${lesson.stepNumber}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = lesson.title,
                    style = MaterialTheme.typography.titleLarge
                )
            }
        }

        // Interactive 3D Algorithm Player
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(250.dp)
                .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(22.dp))
                .border(
                    1.dp,
                    MaterialTheme.colorScheme.outline.copy(alpha = 0.4f),
                    RoundedCornerShape(22.dp)
                )
        ) {
            RubiksCube3DView(
                cubeState = cubeState,
                viewRotation = viewRotation,
                onViewRotationChange = { viewRotation = it },
                activeTurn = activeTurn,
                onDragTurnProgress = {},
                onCommitMove = {},
                allowSliceDrag = false,
                allowViewOrbit = true,
                cubeScaleFactor = 0.145f,
                modifier = Modifier.fillMaxSize()
            )
            IconButton(
                onClick = { viewRotation = Quat.DEFAULT_VIEW },
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(6.dp)
                    .size(48.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.CenterFocusStrong,
                    contentDescription = "Reset sudut pandang"
                )
            }
            Surface(
                color = MaterialTheme.colorScheme.background.copy(alpha = 0.72f),
                shape = RoundedCornerShape(50),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 8.dp)
            ) {
                Text(
                    text = "Geser untuk memutar sudut pandang • Langkah $currentStep/${moves.size}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }

        // Algorithm Step Chips
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            moves.forEachIndexed { index, move ->
                val isCurrent = index == currentStep && currentStep < moves.size
                val isDone = index < currentStep
                Surface(
                    color = when {
                        isCurrent -> MaterialTheme.colorScheme.primary
                        isDone -> MaterialTheme.colorScheme.tertiaryContainer
                        else -> MaterialTheme.colorScheme.surfaceVariant
                    },
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(
                        text = move.notation,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = when {
                            isCurrent -> MaterialTheme.colorScheme.onPrimary
                            isDone -> EmeraldSolved
                            else -> MaterialTheme.colorScheme.onSurface
                        },
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                    )
                }
            }
        }

        // Playback Controls
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FilledTonalIconButton(
                onClick = {
                    isPlaying = false
                    activeTurn = null
                    currentStep = 0
                    cubeState = initialCube
                },
                modifier = Modifier.size(48.dp)
            ) {
                Icon(Icons.Filled.Refresh, contentDescription = "Ulangi dari awal")
            }

            FilledTonalIconButton(
                onClick = {
                    if (currentStep > 0) {
                        isPlaying = false
                        activeTurn = null
                        val prevIdx = currentStep - 1
                        cubeState = cubeState.applyMove(moves[prevIdx].inverse())
                        currentStep = prevIdx
                    }
                },
                enabled = currentStep > 0,
                modifier = Modifier.size(48.dp)
            ) {
                Icon(Icons.Filled.SkipPrevious, contentDescription = "Langkah sebelumnya")
            }

            Button(
                onClick = {
                    if (currentStep >= moves.size) {
                        currentStep = 0
                        cubeState = initialCube
                    }
                    isPlaying = !isPlaying
                },
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("lesson_play_pause_button")
            ) {
                Icon(
                    imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                    contentDescription = null
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(if (isPlaying) "Jeda" else "Putar Rumus")
            }

            FilledTonalIconButton(
                onClick = {
                    if (currentStep < moves.size) {
                        isPlaying = false
                        activeTurn = null
                        cubeState = cubeState.applyMove(moves[currentStep])
                        currentStep += 1
                    }
                },
                enabled = currentStep < moves.size,
                modifier = Modifier.size(48.dp)
            ) {
                Icon(Icons.Filled.SkipNext, contentDescription = "Langkah berikutnya")
            }
        }

        // Explanation Card
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Penjelasan",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = lesson.explanation,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }

        // Tip Card
        Surface(
            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(14.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.Top
            ) {
                Icon(
                    imageVector = Icons.Filled.Lightbulb,
                    contentDescription = null,
                    tint = AmberAccent,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = lesson.tip,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSecondaryContainer
                )
            }
        }

        // Mastery Toggle Button
        Button(
            onClick = onToggleCompleted,
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = if (isCompleted) EmeraldSolved else MaterialTheme.colorScheme.primary,
                contentColor = if (isCompleted) Color(0xFF052E16) else MaterialTheme.colorScheme.onPrimary
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .testTag("toggle_lesson_completed_button")
        ) {
            Icon(
                imageVector = if (isCompleted) Icons.Filled.CheckCircle else Icons.Outlined.CheckCircle,
                contentDescription = null
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = if (isCompleted) "Materi Dikuasai (Ketuk untuk Batal)" else "Tandai Sudah Dikuasai",
                style = MaterialTheme.typography.labelLarge
            )
        }
    }
}
