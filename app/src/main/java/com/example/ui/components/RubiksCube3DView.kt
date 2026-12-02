package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import com.example.cube.CubeColor
import com.example.cube.CubeMove
import com.example.cube.IntVec3
import com.example.cube.MoveAxis
import com.example.cube.Quat
import com.example.cube.RubiksCubeState
import com.example.cube.Vec2
import com.example.cube.Vec3
import com.example.cube.isPointInQuad
import com.example.cube.projectPoint
import com.example.ui.theme.CubeBodyPlastic
import com.example.ui.theme.StickerBlue
import com.example.ui.theme.StickerGreen
import com.example.ui.theme.StickerOrange
import com.example.ui.theme.StickerRed
import com.example.ui.theme.StickerWhite
import com.example.ui.theme.StickerYellow
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.min

data class ActiveSliceTurn(
    val axis: MoveAxis,
    val layer: Int,
    val angleRad: Float
)

private class RenderQuad(
    var x0: Float = 0f,
    var y0: Float = 0f,
    var x1: Float = 0f,
    var y1: Float = 0f,
    var x2: Float = 0f,
    var y2: Float = 0f,
    var x3: Float = 0f,
    var y3: Float = 0f,
    var depth: Float = 0f,
    var fillColor: Color = Color.Black,
    var strokeColor: Color = Color.Black,
    var strokeWidth: Float = 1f
)

private data class HitSticker(
    val cubiePos: IntVec3,
    val worldNormal: Vec3,
    val p0: Vec2,
    val p1: Vec2,
    val p2: Vec2,
    val p3: Vec2,
    val depth: Float
)

private fun CubeColor.toComposeColor(): Color = when (this) {
    CubeColor.WHITE -> StickerWhite
    CubeColor.YELLOW -> StickerYellow
    CubeColor.GREEN -> StickerGreen
    CubeColor.BLUE -> StickerBlue
    CubeColor.RED -> StickerRed
    CubeColor.ORANGE -> StickerOrange
}

private val UNIT_X = Vec3(1f, 0f, 0f)
private val UNIT_Y = Vec3(0f, 1f, 0f)
private val UNIT_Z = Vec3(0f, 0f, 1f)

private val ALL_CUBE_NORMALS = arrayOf(
    IntVec3(0, 1, 0),
    IntVec3(0, -1, 0),
    IntVec3(0, 0, 1),
    IntVec3(0, 0, -1),
    IntVec3(1, 0, 0),
    IntVec3(-1, 0, 0)
)

private val PLASTIC_DARK_BASE = Color(0xFF090D16)
private val PLASTIC_STROKE = Color(0xFF050811)
private val STICKER_HIGHLIGHT_STROKE = Color.White.copy(alpha = 0.20f)

private fun faceTangentU(normal: Vec3): Vec3 =
    if (abs(normal.x) > 0.5f) UNIT_Y else UNIT_X

private fun faceTangentV(normal: Vec3): Vec3 =
    if (abs(normal.z) > 0.5f) UNIT_Y else UNIT_Z

@Composable
fun RubiksCube3DView(
    cubeState: RubiksCubeState,
    viewRotation: Quat,
    onViewRotationChange: (Quat) -> Unit,
    activeTurn: ActiveSliceTurn?,
    onDragTurnProgress: (ActiveSliceTurn?) -> Unit,
    onCommitMove: (CubeMove) -> Unit,
    modifier: Modifier = Modifier,
    allowSliceDrag: Boolean = true,
    allowViewOrbit: Boolean = true,
    cubeScaleFactor: Float = 0.145f
) {
    val latestCubeState by rememberUpdatedState(cubeState)
    val latestViewRotation by rememberUpdatedState(viewRotation)
    val latestActiveTurn by rememberUpdatedState(activeTurn)
    val latestAllowSliceDrag by rememberUpdatedState(allowSliceDrag)
    val latestAllowViewOrbit by rememberUpdatedState(allowViewOrbit)

    var lastHitStickers by remember { mutableStateOf<List<HitSticker>>(emptyList()) }
    var lastCubeRadiusPx by remember { mutableFloatStateOf(240f) }

    // Pre-allocated buffers to keep frame rendering GC-free on Android 7-10 devices
    val drawPath = remember { Path() }
    val quadPool = remember { ArrayList<RenderQuad>(220) }
    val activeQuads = remember { ArrayList<RenderQuad>(220) }
    val stickersBuffer = remember { ArrayList<HitSticker>(54) }

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                val touchSlopPx = 16f
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val downPos = Vec2(down.position.x, down.position.y)

                    val hit = if (latestAllowSliceDrag && latestActiveTurn == null) {
                        var bestHit: HitSticker? = null
                        var bestDepth = Float.NEGATIVE_INFINITY
                        for (sticker in lastHitStickers) {
                            if (sticker.depth > bestDepth &&
                                isPointInQuad(downPos, sticker.p0, sticker.p1, sticker.p2, sticker.p3)
                            ) {
                                bestDepth = sticker.depth
                                bestHit = sticker
                            }
                        }
                        bestHit
                    } else null

                    if (hit == null) {
                        if (!latestAllowViewOrbit) return@awaitEachGesture
                        down.consume()
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) break
                            val delta = change.positionChange()
                            if (delta != Offset.Zero) {
                                change.consume()
                                val sensitivity = 0.0075f
                                val yaw = Quat.fromAxisAngle(UNIT_Y, delta.x * sensitivity)
                                val pitch = Quat.fromAxisAngle(UNIT_X, delta.y * sensitivity)
                                val updated = (yaw * pitch * latestViewRotation).normalized()
                                onViewRotationChange(updated)
                            }
                        }
                    } else {
                        down.consume()
                        val u3D = faceTangentU(hit.worldNormal)
                        val v3D = faceTangentV(hit.worldNormal)
                        val rotSnap = latestViewRotation
                        val camU = rotSnap.rotate(u3D)
                        val camV = rotSnap.rotate(v3D)
                        val uScreen = Vec2(camU.x, -camU.y).normalized()
                        val vScreen = Vec2(camV.x, -camV.y).normalized()

                        var lockedMoveAxis: MoveAxis? = null
                        var lockedLayer = 0
                        var lockedAxisSign = 1f
                        var lockedScreenDir = Vec2(1f, 0f)
                        var currentAngleRad = 0f

                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) {
                                val moveAxis = lockedMoveAxis
                                if (moveAxis != null) {
                                    val quarterThresholdRad = (22f * PI / 180f).toFloat()
                                    if (abs(currentAngleRad) >= quarterThresholdRad) {
                                        val quarterTurns = if (currentAngleRad > 0f) 1 else -1
                                        val move = CubeMove.fromAxisLayerTurn(moveAxis, lockedLayer, quarterTurns)
                                        onDragTurnProgress(null)
                                        onCommitMove(move)
                                    } else {
                                        onDragTurnProgress(null)
                                    }
                                } else {
                                    onDragTurnProgress(null)
                                }
                                break
                            }

                            change.consume()
                            val totalDrag = Vec2(change.position.x, change.position.y) - downPos

                            if (lockedMoveAxis == null && totalDrag.length() >= touchSlopPx) {
                                val dotU = totalDrag.dot(uScreen)
                                val dotV = totalDrag.dot(vScreen)
                                val chosenTangent = if (abs(dotU) >= abs(dotV)) u3D else v3D
                                lockedScreenDir = if (abs(dotU) >= abs(dotV)) uScreen else vScreen

                                val turnVec = hit.worldNormal.cross(chosenTangent)
                                when {
                                    abs(turnVec.x) > 0.5f -> {
                                        lockedMoveAxis = MoveAxis.X
                                        lockedLayer = hit.cubiePos.x
                                        lockedAxisSign = if (turnVec.x > 0f) 1f else -1f
                                    }
                                    abs(turnVec.y) > 0.5f -> {
                                        lockedMoveAxis = MoveAxis.Y
                                        lockedLayer = hit.cubiePos.y
                                        lockedAxisSign = if (turnVec.y > 0f) 1f else -1f
                                    }
                                    else -> {
                                        lockedMoveAxis = MoveAxis.Z
                                        lockedLayer = hit.cubiePos.z
                                        lockedAxisSign = if (turnVec.z > 0f) 1f else -1f
                                    }
                                }
                            }

                            val moveAxis = lockedMoveAxis
                            if (moveAxis != null) {
                                val proj = totalDrag.dot(lockedScreenDir)
                                val dragPer90Deg = (lastCubeRadiusPx * 0.72f).coerceAtLeast(70f)
                                val rawAngle = (proj / dragPer90Deg) * (PI.toFloat() / 2f) * lockedAxisSign
                                val maxAngle = (PI.toFloat() * 0.62f)
                                currentAngleRad = rawAngle.coerceIn(-maxAngle, maxAngle)
                                onDragTurnProgress(
                                    ActiveSliceTurn(
                                        axis = moveAxis,
                                        layer = lockedLayer,
                                        angleRad = currentAngleRad
                                    )
                                )
                            }
                        }
                    }
                }
            }
    ) {
        val centerX = size.width * 0.5f
        val centerY = size.height * 0.5f
        val scale = min(size.width, size.height) * cubeScaleFactor
        lastCubeRadiusPx = scale * 1.9f

        activeQuads.clear()
        stickersBuffer.clear()
        var poolIdx = 0

        fun acquireQuad(): RenderQuad {
            if (poolIdx >= quadPool.size) {
                quadPool.add(RenderQuad())
            }
            return quadPool[poolIdx++]
        }

        val cubieHalf = 0.472f
        val stickerHalf = 0.395f
        val stickerOffset = 0.478f
        val turn = activeTurn

        for (cubie in latestCubeState.cubies) {
            val isInTurningSlice = turn != null && cubie.pos.coordFor(turn.axis) == turn.layer
            val baseCenter = cubie.pos.toVec3()
            val cubieCenter = if (isInTurningSlice && turn != null) {
                baseCenter.rotateAroundAxis(turn.axis.vector, turn.angleRad)
            } else {
                baseCenter
            }

            // 1. Cubie plastic faces (backface culled)
            for (faceNormInt in ALL_CUBE_NORMALS) {
                val baseNorm = faceNormInt.toVec3()
                val worldNorm = if (isInTurningSlice && turn != null) {
                    baseNorm.rotateAroundAxis(turn.axis.vector, turn.angleRad)
                } else baseNorm

                val camNorm = viewRotation.rotate(worldNorm)
                if (camNorm.z <= 0.02f) continue

                val uBase = faceTangentU(baseNorm)
                val vBase = faceTangentV(baseNorm)
                val uWorld = if (isInTurningSlice && turn != null) {
                    uBase.rotateAroundAxis(turn.axis.vector, turn.angleRad)
                } else uBase
                val vWorld = if (isInTurningSlice && turn != null) {
                    vBase.rotateAroundAxis(turn.axis.vector, turn.angleRad)
                } else vBase

                val faceCenter = cubieCenter + worldNorm * cubieHalf
                val du = uWorld * cubieHalf
                val dv = vWorld * cubieHalf
                val p0 = projectPoint(faceCenter - du - dv, viewRotation, centerX, centerY, scale)
                val p1 = projectPoint(faceCenter + du - dv, viewRotation, centerX, centerY, scale)
                val p2 = projectPoint(faceCenter + du + dv, viewRotation, centerX, centerY, scale)
                val p3 = projectPoint(faceCenter - du + dv, viewRotation, centerX, centerY, scale)

                val light = 0.55f + 0.45f * camNorm.z.coerceIn(0f, 1f)
                val q = acquireQuad()
                q.x0 = p0.screen.x; q.y0 = p0.screen.y
                q.x1 = p1.screen.x; q.y1 = p1.screen.y
                q.x2 = p2.screen.x; q.y2 = p2.screen.y
                q.x3 = p3.screen.x; q.y3 = p3.screen.y
                q.depth = (p0.depth + p1.depth + p2.depth + p3.depth) * 0.25f
                q.fillColor = lerp(PLASTIC_DARK_BASE, CubeBodyPlastic, light)
                q.strokeColor = PLASTIC_STROKE
                q.strokeWidth = 1.6f
                activeQuads.add(q)
            }

            // 2. Colored Stickers
            for (sticker in cubie.stickers) {
                val baseNorm = sticker.normal.toVec3()
                val worldNorm = if (isInTurningSlice && turn != null) {
                    baseNorm.rotateAroundAxis(turn.axis.vector, turn.angleRad)
                } else baseNorm

                val camNorm = viewRotation.rotate(worldNorm)
                if (camNorm.z <= 0.04f) continue

                val uBase = faceTangentU(baseNorm)
                val vBase = faceTangentV(baseNorm)
                val uWorld = if (isInTurningSlice && turn != null) {
                    uBase.rotateAroundAxis(turn.axis.vector, turn.angleRad)
                } else uBase
                val vWorld = if (isInTurningSlice && turn != null) {
                    vBase.rotateAroundAxis(turn.axis.vector, turn.angleRad)
                } else vBase

                val stickerCenter = cubieCenter + worldNorm * stickerOffset
                val du = uWorld * stickerHalf
                val dv = vWorld * stickerHalf
                val p0 = projectPoint(stickerCenter - du - dv, viewRotation, centerX, centerY, scale)
                val p1 = projectPoint(stickerCenter + du - dv, viewRotation, centerX, centerY, scale)
                val p2 = projectPoint(stickerCenter + du + dv, viewRotation, centerX, centerY, scale)
                val p3 = projectPoint(stickerCenter - du + dv, viewRotation, centerX, centerY, scale)
                val avgDepth = (p0.depth + p1.depth + p2.depth + p3.depth) * 0.25f + 0.015f

                val lightFactor = 0.76f + 0.24f * camNorm.z.coerceIn(0f, 1f)
                val q = acquireQuad()
                q.x0 = p0.screen.x; q.y0 = p0.screen.y
                q.x1 = p1.screen.x; q.y1 = p1.screen.y
                q.x2 = p2.screen.x; q.y2 = p2.screen.y
                q.x3 = p3.screen.x; q.y3 = p3.screen.y
                q.depth = avgDepth
                q.fillColor = lerp(Color.Black, sticker.color.toComposeColor(), lightFactor)
                q.strokeColor = STICKER_HIGHLIGHT_STROKE
                q.strokeWidth = 1.2f
                activeQuads.add(q)

                stickersBuffer.add(
                    HitSticker(
                        cubiePos = cubie.pos,
                        worldNormal = worldNorm,
                        p0 = p0.screen,
                        p1 = p1.screen,
                        p2 = p2.screen,
                        p3 = p3.screen,
                        depth = avgDepth
                    )
                )
            }
        }

        lastHitStickers = stickersBuffer.toList()

        activeQuads.sortBy { it.depth }
        for (q in activeQuads) {
            drawPath.reset()
            drawPath.moveTo(q.x0, q.y0)
            drawPath.lineTo(q.x1, q.y1)
            drawPath.lineTo(q.x2, q.y2)
            drawPath.lineTo(q.x3, q.y3)
            drawPath.close()
            drawPath(path = drawPath, color = q.fillColor, style = Fill)
            drawPath(
                path = drawPath,
                color = q.strokeColor,
                style = Stroke(width = q.strokeWidth, join = StrokeJoin.Round)
            )
        }
    }
}
