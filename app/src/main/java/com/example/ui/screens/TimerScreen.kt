package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.SolvePenalty
import com.example.data.SolveRecord
import com.example.data.TimerSourceMode
import com.example.data.UiState
import com.example.data.computePersonalBest
import com.example.data.computeWcaAverage
import com.example.data.formatDurationMillis
import com.example.ui.CubeViewModel
import com.example.ui.PhysicalTimerPhase
import com.example.ui.VirtualTimerPhase
import com.example.ui.components.RubiksCube3DView
import com.example.ui.theme.AmberAccent
import com.example.ui.theme.EmeraldSolved
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.RoseError

@Composable
fun TimerScreen(
    viewModel: CubeViewModel,
    modifier: Modifier = Modifier
) {
    val sourceMode by viewModel.timerSourceMode.collectAsStateWithLifecycle()
    val scramble by viewModel.timerScramble.collectAsStateWithLifecycle()
    val cubeState by viewModel.timerCubeState.collectAsStateWithLifecycle()
    val viewRotation by viewModel.timerViewRotation.collectAsStateWithLifecycle()
    val activeTurn by viewModel.timerActiveTurn.collectAsStateWithLifecycle()
    val virtualPhase by viewModel.virtualTimerPhase.collectAsStateWithLifecycle()
    val physicalPhase by viewModel.physicalTimerPhase.collectAsStateWithLifecycle()
    val elapsedMillis by viewModel.timerElapsedMillis.collectAsStateWithLifecycle()
    val moveCount by viewModel.timerMoveCount.collectAsStateWithLifecycle()
    val solvesState by viewModel.solvesState.collectAsStateWithLifecycle()

    val scrambleText = remember(scramble) { scramble.joinToString(" ") { it.notation } }
    val solvesList = (solvesState as? UiState.Success)?.data ?: emptyList()

    val pbMillis = remember(solvesList) { computePersonalBest(solvesList) }
    val ao5Millis = remember(solvesList) { computeWcaAverage(solvesList, 5) }
    val ao12Millis = remember(solvesList) { computeWcaAverage(solvesList, 12) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Mode Switcher: Kubus 3D vs Timer Fisik
        SingleChoiceSegmentedButtonRow(
            modifier = Modifier.fillMaxWidth()
        ) {
            TimerSourceMode.entries.forEachIndexed { index, mode ->
                SegmentedButton(
                    selected = sourceMode == mode,
                    onClick = { viewModel.switchTimerSourceMode(mode) },
                    shape = SegmentedButtonDefaults.itemShape(
                        index = index,
                        count = TimerSourceMode.entries.size
                    ),
                    modifier = Modifier.testTag("timer_mode_${mode.name.lowercase()}")
                ) {
                    Text(mode.label, style = MaterialTheme.typography.labelLarge)
                }
            }
        }

        // Scramble Header
        Surface(
            color = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(
                    1.dp,
                    MaterialTheme.colorScheme.outline.copy(alpha = 0.4f),
                    RoundedCornerShape(16.dp)
                )
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "ACAKAN WCA 3x3",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = scrambleText,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                FilledTonalIconButton(
                    onClick = { viewModel.generateNewTimerScramble() },
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("timer_new_scramble_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Shuffle,
                        contentDescription = "Buat acakan baru"
                    )
                }
            }
        }

        // Active Timer Area
        if (sourceMode == TimerSourceMode.VIRTUAL_3D) {
            VirtualCubeTimerArena(
                elapsedMillis = elapsedMillis,
                phase = virtualPhase,
                moveCount = moveCount,
                cubeState = cubeState,
                viewRotation = viewRotation,
                activeTurn = activeTurn,
                onViewRotationChange = viewModel::updateTimerViewRotation,
                onResetView = viewModel::resetTimerView,
                onDragProgress = viewModel::setTimerDragProgress,
                onCommitMove = viewModel::executeTimerCubeMove,
                onNewRound = viewModel::prepareNewVirtualTimerRound,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            )
        } else {
            PhysicalTimerPad(
                elapsedMillis = elapsedMillis,
                phase = physicalPhase,
                onTouchDown = viewModel::onPhysicalTouchDown,
                onTouchRelease = viewModel::onPhysicalTouchRelease,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            )
        }

        // Session Analytics Strip (PB / Ao5 / Ao12 / Total)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            StatPill(
                label = "Terbaik",
                value = pbMillis?.let { formatDurationMillis(it) } ?: "--",
                accentColor = EmeraldSolved,
                modifier = Modifier.weight(1f)
            )
            StatPill(
                label = "Ao5",
                value = ao5Millis?.let { formatDurationMillis(it) } ?: "--",
                accentColor = MaterialTheme.colorScheme.primary,
                modifier = Modifier.weight(1f)
            )
            StatPill(
                label = "Ao12",
                value = ao12Millis?.let { formatDurationMillis(it) } ?: "--",
                accentColor = AmberAccent,
                modifier = Modifier.weight(1f)
            )
            StatPill(
                label = "Total",
                value = "${solvesList.size}",
                accentColor = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(0.8f)
            )
        }

        // Solve History List (Compact scrollable section)
        Box(
            modifier = Modifier
                .weight(0.72f)
                .fillMaxWidth()
        ) {
            when (val state = solvesState) {
                is UiState.Loading -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(modifier = Modifier.size(28.dp))
                    }
                }
                is UiState.Error -> {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = state.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                }
                is UiState.Success -> {
                    if (state.data.isEmpty()) {
                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(16.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Timer,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(28.dp)
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "Belum ada catatan waktu. Selesaikan kubus 3D atau gunakan Timer Fisik untuk mencatat rekor pertama Anda.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    } else {
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            contentPadding = PaddingValues(bottom = 8.dp)
                        ) {
                            items(state.data, key = { it.id }) { solve ->
                                SolveHistoryCard(
                                    solve = solve,
                                    onTogglePlusTwo = {
                                        viewModel.toggleSolvePenalty(solve, SolvePenalty.PLUS_TWO)
                                    },
                                    onToggleDnf = {
                                        viewModel.toggleSolvePenalty(solve, SolvePenalty.DNF)
                                    },
                                    onDelete = { viewModel.deleteSolve(solve) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VirtualCubeTimerArena(
    elapsedMillis: Long,
    phase: VirtualTimerPhase,
    moveCount: Long,
    cubeState: com.example.cube.RubiksCubeState,
    viewRotation: com.example.cube.Quat,
    activeTurn: com.example.ui.components.ActiveSliceTurn?,
    onViewRotationChange: (com.example.cube.Quat) -> Unit,
    onResetView: () -> Unit,
    onDragProgress: (com.example.ui.components.ActiveSliceTurn?) -> Unit,
    onCommitMove: (com.example.cube.CubeMove) -> Unit,
    onNewRound: () -> Unit,
    modifier: Modifier = Modifier
) {
    val timerColor = when (phase) {
        VirtualTimerPhase.RUNNING -> MaterialTheme.colorScheme.primary
        VirtualTimerPhase.SOLVED -> EmeraldSolved
        else -> MaterialTheme.colorScheme.onBackground
    }

    Box(
        modifier = modifier
            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.65f), RoundedCornerShape(24.dp))
            .border(
                1.dp,
                if (phase == VirtualTimerPhase.SOLVED) EmeraldSolved.copy(alpha = 0.6f)
                else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
                RoundedCornerShape(24.dp)
            )
    ) {
        RubiksCube3DView(
            cubeState = cubeState,
            viewRotation = viewRotation,
            onViewRotationChange = onViewRotationChange,
            activeTurn = activeTurn,
            onDragTurnProgress = onDragProgress,
            onCommitMove = onCommitMove,
            allowSliceDrag = phase != VirtualTimerPhase.SOLVED,
            allowViewOrbit = true,
            cubeScaleFactor = 0.135f,
            modifier = Modifier
                .fillMaxSize()
                .padding(top = 56.dp)
                .testTag("timer_cube_canvas")
        )

        // Top Live Digital Clock + Status
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = formatDurationMillis(elapsedMillis),
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 32.sp,
                    color = timerColor
                )
                Text(
                    text = when (phase) {
                        VirtualTimerPhase.SCRAMBLED_WAITING -> "Geser petak kubus untuk memulai timer"
                        VirtualTimerPhase.RUNNING -> "Berjalan • $moveCount gerakan"
                        VirtualTimerPhase.SOLVED -> "Selesai dalam $moveCount gerakan!"
                        VirtualTimerPhase.IDLE -> "Siap"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (phase == VirtualTimerPhase.SOLVED) {
                    TextButton(onClick = onNewRound) {
                        Text("Main Lagi")
                    }
                }
                IconButton(onClick = onResetView, modifier = Modifier.size(48.dp)) {
                    Icon(
                        imageVector = Icons.Filled.CenterFocusStrong,
                        contentDescription = "Reset sudut pandang"
                    )
                }
            }
        }
    }
}

@Composable
private fun PhysicalTimerPad(
    elapsedMillis: Long,
    phase: PhysicalTimerPhase,
    onTouchDown: () -> Unit,
    onTouchRelease: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bgColor = when (phase) {
        PhysicalTimerPhase.HOLDING_READY -> EmeraldSolved.copy(alpha = 0.18f)
        PhysicalTimerPhase.RUNNING -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
        PhysicalTimerPhase.FINISHED -> MaterialTheme.colorScheme.surfaceVariant
        PhysicalTimerPhase.IDLE -> MaterialTheme.colorScheme.surface
    }

    val digitColor = when (phase) {
        PhysicalTimerPhase.HOLDING_READY -> EmeraldSolved
        PhysicalTimerPhase.RUNNING -> MaterialTheme.colorScheme.primary
        PhysicalTimerPhase.FINISHED -> MaterialTheme.colorScheme.onBackground
        PhysicalTimerPhase.IDLE -> MaterialTheme.colorScheme.onBackground
    }

    Box(
        modifier = modifier
            .background(bgColor, RoundedCornerShape(24.dp))
            .border(
                width = 1.5.dp,
                color = when (phase) {
                    PhysicalTimerPhase.HOLDING_READY -> EmeraldSolved
                    PhysicalTimerPhase.RUNNING -> MaterialTheme.colorScheme.primary
                    else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
                },
                shape = RoundedCornerShape(24.dp)
            )
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    onTouchDown()
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) {
                            onTouchRelease()
                            break
                        }
                    }
                }
            }
            .testTag("physical_timer_pad"),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(24.dp)
        ) {
            Text(
                text = formatDurationMillis(elapsedMillis),
                style = MaterialTheme.typography.displayLarge,
                color = digitColor
            )
            Text(
                text = when (phase) {
                    PhysicalTimerPhase.IDLE -> "Tahan layar untuk bersiap, lepas untuk memulai"
                    PhysicalTimerPhase.HOLDING_READY -> "SIAP! Lepas jari untuk mulai"
                    PhysicalTimerPhase.RUNNING -> "Ketuk di mana saja untuk berhenti"
                    PhysicalTimerPhase.FINISHED -> "Tercatat! Tahan layar untuk percobaan baru"
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun StatPill(
    label: String,
    value: String,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(14.dp),
        modifier = modifier.border(
            1.dp,
            MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
            RoundedCornerShape(14.dp)
        )
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = accentColor,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun SolveHistoryCard(
    solve: SolveRecord,
    onTogglePlusTwo: () -> Unit,
    onToggleDnf: () -> Unit,
    onDelete: () -> Unit
) {
    val penalty = solve.penaltyEnum()
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(
                1.dp,
                MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
                RoundedCornerShape(16.dp)
            )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = solve.formattedDisplay(),
                        style = MaterialTheme.typography.titleLarge.copy(fontFamily = JetBrainsMonoFontFamily),
                        color = when (penalty) {
                            SolvePenalty.DNF -> RoseError
                            SolvePenalty.PLUS_TWO -> AmberAccent
                            SolvePenalty.NONE -> MaterialTheme.colorScheme.onSurface
                        }
                    )
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = solve.modeEnum().label,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                    if (solve.moveCount > 0) {
                        Text(
                            text = "${solve.moveCount} grk",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (solve.scramble.isNotBlank()) {
                    Text(
                        text = solve.scramble,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            TextButton(
                onClick = onTogglePlusTwo,
                contentPadding = PaddingValues(horizontal = 8.dp),
                modifier = Modifier.height(48.dp)
            ) {
                Text(
                    text = "+2",
                    color = if (penalty == SolvePenalty.PLUS_TWO) AmberAccent else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            TextButton(
                onClick = onToggleDnf,
                contentPadding = PaddingValues(horizontal = 8.dp),
                modifier = Modifier.height(48.dp)
            ) {
                Text(
                    text = "DNF",
                    color = if (penalty == SolvePenalty.DNF) RoseError else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(
                onClick = onDelete,
                modifier = Modifier.size(48.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.DeleteOutline,
                    contentDescription = "Hapus catatan waktu",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
