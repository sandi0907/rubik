package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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

private data class RenderQuad(
    val p0: Vec2,
    val p1: Vec2,
    val p2: Vec2,
    val p3: Vec2,
    val depth: Float,
    val fillColor: Color,
    val strokeColor: Color?,
    val strokeWidth: Float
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

private val ALL_CUBE_NORMALS = listOf(
    IntVec3(0, 1, 0),
    IntVec3(0, -1, 0),
    IntVec3(0, 0, 1),
    IntVec3(0, 0, -1),
    IntVec3(1, 0, 0),
    IntVec3(-1, 0, 0)
)

private fun faceBasis(normal: Vec3): Pair<Vec3, Vec3> {
    return when {
        abs(normal.x) > 0.5f -> Vec3(0f, 1f, 0f) to Vec3(0f, 0f, 1f)
        abs(normal.y) > 0.5f -> Vec3(1f, 0f, 0f) to Vec3(0f, 0f, 1f)
        else -> Vec3(1f, 0f, 0f) to Vec3(0f, 1f, 0f)
    }
}

private fun buildFaceCorners(center: Vec3, normal: Vec3, halfSize: Float): List<Vec3> {
    val (u, v) = faceBasis(normal)
    val c = center + normal * halfSize
    val du = u * halfSize
    val dv = v * halfSize
    return listOf(
        c - du - dv,
        c + du - dv,
        c + du + dv,
        c - du + dv
    )
}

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
    var lastCubeRadiusPx by remember { mutableStateOf(240f) }

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                val touchSlopPx = 16f
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val downPos = Vec2(down.position.x, down.position.y)

                    // Hit-test visible stickers sorted front-to-back
                    val hit = if (latestAllowSliceDrag && latestActiveTurn == null) {
                        lastHitStickers
                            .sortedByDescending { it.depth }
                            .firstOrNull { sticker ->
                                isPointInQuad(downPos, sticker.p0, sticker.p1, sticker.p2, sticker.p3)
                            }
                    } else null

                    if (hit == null) {
                        // Touch started OUTSIDE the Rubik's Cube -> rotate 3D camera view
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
                                val yaw = Quat.fromAxisAngle(Vec3(0f, 1f, 0f), delta.x * sensitivity)
                                val pitch = Quat.fromAxisAngle(Vec3(1f, 0f, 0f), delta.y * sensitivity)
                                val updated = (yaw * pitch * latestViewRotation).normalized()
                                onViewRotationChange(updated)
                            }
                        }
                    } else {
                        // Touch started ON a sticker -> drag to turn that slice!
                        down.consume()
                        val (u3D, v3D) = faceBasis(hit.worldNormal)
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
                                // Commit or cancel slice turn on release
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

        val quads = ArrayList<RenderQuad>(320)
        val stickersForHit = ArrayList<HitSticker>(54)
        val path = Path()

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
                } else {
                    baseNorm
                }
                val camNorm = viewRotation.rotate(worldNorm)
                if (camNorm.z <= 0.02f) continue

                val (uBase, vBase) = faceBasis(baseNorm)
                val uWorld = if (isInTurningSlice && turn != null) {
                    uBase.rotateAroundAxis(turn.axis.vector, turn.angleRad)
                } else uBase
                val vWorld = if (isInTurningSlice && turn != null) {
                    vBase.rotateAroundAxis(turn.axis.vector, turn.angleRad)
                } else vBase

                val faceCenter = cubieCenter + worldNorm * cubieHalf
                val du = uWorld * cubieHalf
                val dv = vWorld * cubieHalf
                val corners = arrayOf(
                    faceCenter - du - dv,
                    faceCenter + du - dv,
                    faceCenter + du + dv,
                    faceCenter - du + dv
                )
                val p0 = projectPoint(corners[0], viewRotation, centerX, centerY, scale)
                val p1 = projectPoint(corners[1], viewRotation, centerX, centerY, scale)
                val p2 = projectPoint(corners[2], viewRotation, centerX, centerY, scale)
                val p3 = projectPoint(corners[3], viewRotation, centerX, centerY, scale)
                val avgDepth = (p0.depth + p1.depth + p2.depth + p3.depth) * 0.25f

                // Subtle directional shading on plastic body
                val light = (0.55f + 0.45f * camNorm.z.coerceIn(0f, 1f))
                val bodyShade = lerp(Color(0xFF090D16), CubeBodyPlastic, light)

                quads.add(
                    RenderQuad(
                        p0 = p0.screen,
                        p1 = p1.screen,
                        p2 = p2.screen,
                        p3 = p3.screen,
                        depth = avgDepth,
                        fillColor = bodyShade,
                        strokeColor = Color(0xFF050811),
                        strokeWidth = 1.6f
                    )
                )
            }

            // 2. Colored Stickers
            for (sticker in cubie.stickers) {
                val baseNorm = sticker.normal.toVec3()
                val worldNorm = if (isInTurningSlice && turn != null) {
                    baseNorm.rotateAroundAxis(turn.axis.vector, turn.angleRad)
                } else baseNorm

                val camNorm = viewRotation.rotate(worldNorm)
                if (camNorm.z <= 0.04f) continue

                val (uBase, vBase) = faceBasis(baseNorm)
                val uWorld = if (isInTurningSlice && turn != null) {
                    uBase.rotateAroundAxis(turn.axis.vector, turn.angleRad)
                } else uBase
                val vWorld = if (isInTurningSlice && turn != null) {
                    vBase.rotateAroundAxis(turn.axis.vector, turn.angleRad)
                } else vBase

                val stickerCenter = cubieCenter + worldNorm * stickerOffset
                val du = uWorld * stickerHalf
                val dv = vWorld * stickerHalf
                val corners = arrayOf(
                    stickerCenter - du - dv,
                    stickerCenter + du - dv,
                    stickerCenter + du + dv,
                    stickerCenter - du + dv
                )
                val p0 = projectPoint(corners[0], viewRotation, centerX, centerY, scale)
                val p1 = projectPoint(corners[1], viewRotation, centerX, centerY, scale)
                val p2 = projectPoint(corners[2], viewRotation, centerX, centerY, scale)
                val p3 = projectPoint(corners[3], viewRotation, centerX, centerY, scale)
                val avgDepth = (p0.depth + p1.depth + p2.depth + p3.depth) * 0.25f + 0.015f

                // Directional ambient + specular brightness boost
                val baseColor = sticker.color.toComposeColor()
                val lightFactor = (0.76f + 0.24f * camNorm.z.coerceIn(0f, 1f))
                val shadedColor = lerp(Color.Black, baseColor, lightFactor)

                quads.add(
                    RenderQuad(
                        p0 = p0.screen,
                        p1 = p1.screen,
                        p2 = p2.screen,
                        p3 = p3.screen,
                        depth = avgDepth,
                        fillColor = shadedColor,
                        strokeColor = Color.White.copy(alpha = 0.20f),
                        strokeWidth = 1.2f
                    )
                )

                stickersForHit.add(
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

        lastHitStickers = stickersForHit

        quads.sortBy { it.depth }
        for (q in quads) {
            path.reset()
            path.moveTo(q.p0.x, q.p0.y)
            path.lineTo(q.p1.x, q.p1.y)
            path.lineTo(q.p2.x, q.p2.y)
            path.lineTo(q.p3.x, q.p3.y)
            path.close()
            drawPath(path = path, color = q.fillColor, style = Fill)
            if (q.strokeColor != null) {
                drawPath(
                    path = path,
                    color = q.strokeColor,
                    style = Stroke(width = q.strokeWidth, join = StrokeJoin.Round)
                )
            }
        }
    }
}
