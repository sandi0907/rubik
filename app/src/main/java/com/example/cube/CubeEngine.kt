package com.example.cube

import kotlin.random.Random

enum class CubeColor {
    WHITE,
    YELLOW,
    GREEN,
    BLUE,
    RED,
    ORANGE
}

enum class MoveAxis(val vector: Vec3) {
    X(Vec3(1f, 0f, 0f)),
    Y(Vec3(0f, 1f, 0f)),
    Z(Vec3(0f, 0f, 1f))
}

/**
 * Exact discrete representation of a 3x3x3 move.
 * quarterTurns uses right-hand rule around +X/+Y/+Z:
 * +1 = +90 degrees, -1 = -90 degrees, 2 = 180 degrees.
 */
data class CubeMove(
    val axis: MoveAxis,
    val layer: Int, // -1, 0, or +1
    val quarterTurns: Int,
    val notation: String
) {
    fun inverse(): CubeMove {
        val invTurns = when (quarterTurns) {
            1 -> -1
            -1 -> 1
            else -> 2
        }
        val invNotation = when {
            notation.endsWith("2") -> notation
            notation.endsWith("'") -> notation.dropLast(1)
            else -> "$notation'"
        }
        return copy(quarterTurns = invTurns, notation = invNotation)
    }

    companion object {
        val ALL_STANDARD_OUTER: List<CubeMove> = listOf(
            CubeMove(MoveAxis.Y, +1, -1, "U"),
            CubeMove(MoveAxis.Y, +1, +1, "U'"),
            CubeMove(MoveAxis.Y, +1, 2, "U2"),
            CubeMove(MoveAxis.Y, -1, +1, "D"),
            CubeMove(MoveAxis.Y, -1, -1, "D'"),
            CubeMove(MoveAxis.Y, -1, 2, "D2"),
            CubeMove(MoveAxis.X, +1, -1, "R"),
            CubeMove(MoveAxis.X, +1, +1, "R'"),
            CubeMove(MoveAxis.X, +1, 2, "R2"),
            CubeMove(MoveAxis.X, -1, +1, "L"),
            CubeMove(MoveAxis.X, -1, -1, "L'"),
            CubeMove(MoveAxis.X, -1, 2, "L2"),
            CubeMove(MoveAxis.Z, +1, -1, "F"),
            CubeMove(MoveAxis.Z, +1, +1, "F'"),
            CubeMove(MoveAxis.Z, +1, 2, "F2"),
            CubeMove(MoveAxis.Z, -1, +1, "B"),
            CubeMove(MoveAxis.Z, -1, -1, "B'"),
            CubeMove(MoveAxis.Z, -1, 2, "B2")
        )

        val ALL_WITH_SLICES: List<CubeMove> = ALL_STANDARD_OUTER + listOf(
            CubeMove(MoveAxis.X, 0, +1, "M"),
            CubeMove(MoveAxis.X, 0, -1, "M'"),
            CubeMove(MoveAxis.X, 0, 2, "M2"),
            CubeMove(MoveAxis.Y, 0, +1, "E"),
            CubeMove(MoveAxis.Y, 0, -1, "E'"),
            CubeMove(MoveAxis.Y, 0, 2, "E2"),
            CubeMove(MoveAxis.Z, 0, -1, "S"),
            CubeMove(MoveAxis.Z, 0, +1, "S'"),
            CubeMove(MoveAxis.Z, 0, 2, "S2")
        )

        fun fromNotation(token: String): CubeMove? =
            ALL_WITH_SLICES.firstOrNull { it.notation == token.trim() }

        fun fromAxisLayerTurn(axis: MoveAxis, layer: Int, quarterTurns: Int): CubeMove {
            val normalizedTurns = when (((quarterTurns % 4) + 4) % 4) {
                1 -> 1
                2 -> 2
                3 -> -1
                else -> 0
            }
            return ALL_WITH_SLICES.firstOrNull {
                it.axis == axis && it.layer == layer && it.quarterTurns == normalizedTurns
            } ?: CubeMove(axis, layer, normalizedTurns, "${axis.name}$layer")
        }

        fun parseAlgorithm(algorithm: String): List<CubeMove> {
            return algorithm
                .trim()
                .split(Regex("\\s+"))
                .filter { it.isNotBlank() }
                .flatMap { token ->
                    // Expand wide moves like r, l, u, d, f, b if ever used, otherwise standard
                    when (token) {
                        "r" -> listOfNotNull(fromNotation("R"), fromNotation("M'"))
                        "r'" -> listOfNotNull(fromNotation("R'"), fromNotation("M"))
                        "u" -> listOfNotNull(fromNotation("U"), fromNotation("E'"))
                        "u'" -> listOfNotNull(fromNotation("U'"), fromNotation("E"))
                        else -> listOfNotNull(fromNotation(token))
                    }
                }
        }

        fun invertAlgorithm(moves: List<CubeMove>): List<CubeMove> =
            moves.reversed().map { it.inverse() }
    }
}

/**
 * Integer 3D grid normal for sticker orientation.
 */
data class IntVec3(val x: Int, val y: Int, val z: Int) {
    fun toVec3() = Vec3(x.toFloat(), y.toFloat(), z.toFloat())

    fun rotate90(axis: MoveAxis, quarterTurns: Int): IntVec3 {
        val steps = ((quarterTurns % 4) + 4) % 4
        var cx = x
        var cy = y
        var cz = z
        repeat(steps) {
            when (axis) {
                MoveAxis.X -> {
                    // +90 around +X: y' = -z, z' = y
                    val ny = -cz
                    val nz = cy
                    cy = ny
                    cz = nz
                }
                MoveAxis.Y -> {
                    // +90 around +Y: z' = -x, x' = z
                    val nz = -cx
                    val nx = cz
                    cx = nx
                    cz = nz
                }
                MoveAxis.Z -> {
                    // +90 around +Z: x' = -y, y' = x
                    val nx = -cy
                    val ny = cx
                    cx = nx
                    cy = ny
                }
            }
        }
        return IntVec3(cx, cy, cz)
    }

    fun coordFor(axis: MoveAxis): Int = when (axis) {
        MoveAxis.X -> x
        MoveAxis.Y -> y
        MoveAxis.Z -> z
    }
}

data class Sticker(
    val normal: IntVec3,
    val color: CubeColor
)

data class Cubie(
    val pos: IntVec3,
    val stickers: List<Sticker>
) {
    fun rotate(axis: MoveAxis, quarterTurns: Int): Cubie = Cubie(
        pos = pos.rotate90(axis, quarterTurns),
        stickers = stickers.map { it.copy(normal = it.normal.rotate90(axis, quarterTurns)) }
    )
}

data class RubiksCubeState(
    val cubies: List<Cubie>
) {
    fun applyMove(move: CubeMove): RubiksCubeState {
        if (move.quarterTurns == 0) return this
        val nextCubies = cubies.map { cubie ->
            if (cubie.pos.coordFor(move.axis) == move.layer) {
                cubie.rotate(move.axis, move.quarterTurns)
            } else {
                cubie
            }
        }
        return RubiksCubeState(nextCubies)
    }

    fun applyMoves(moves: List<CubeMove>): RubiksCubeState {
        var state = this
        for (move in moves) {
            state = state.applyMove(move)
        }
        return state
    }

    /**
     * Returns true when every one of the 6 outer faces has all 9 stickers sharing a single color.
     */
    fun isSolved(): Boolean {
        val faceNormals = listOf(
            IntVec3(0, 1, 0),
            IntVec3(0, -1, 0),
            IntVec3(0, 0, 1),
            IntVec3(0, 0, -1),
            IntVec3(1, 0, 0),
            IntVec3(-1, 0, 0)
        )
        for (fn in faceNormals) {
            val colors = cubies.flatMap { c ->
                c.stickers.filter { it.normal == fn }.map { it.color }
            }
            if (colors.size != 9 || colors.distinct().size != 1) {
                return false
            }
        }
        return true
    }

    companion object {
        fun solved(): RubiksCubeState {
            val list = ArrayList<Cubie>(26)
            for (x in -1..1) {
                for (y in -1..1) {
                    for (z in -1..1) {
                        if (x == 0 && y == 0 && z == 0) continue
                        val stickers = buildList {
                            if (y == 1) add(Sticker(IntVec3(0, 1, 0), CubeColor.WHITE))
                            if (y == -1) add(Sticker(IntVec3(0, -1, 0), CubeColor.YELLOW))
                            if (z == 1) add(Sticker(IntVec3(0, 0, 1), CubeColor.GREEN))
                            if (z == -1) add(Sticker(IntVec3(0, 0, -1), CubeColor.BLUE))
                            if (x == 1) add(Sticker(IntVec3(1, 0, 0), CubeColor.RED))
                            if (x == -1) add(Sticker(IntVec3(-1, 0, 0), CubeColor.ORANGE))
                        }
                        list.add(Cubie(IntVec3(x, y, z), stickers))
                    }
                }
            }
            return RubiksCubeState(list)
        }

        /**
         * Generates a standard WCA-style 20-move 3x3 scramble avoiding redundant axis moves
         * such as R R' or R L R.
         */
        fun generateScramble(length: Int = 20, random: Random = Random.Default): List<CubeMove> {
            val moves = ArrayList<CubeMove>(length)
            val groups = listOf(
                listOf("U", "U'", "U2"),
                listOf("D", "D'", "D2"),
                listOf("R", "R'", "R2"),
                listOf("L", "L'", "L2"),
                listOf("F", "F'", "F2"),
                listOf("B", "B'", "B2")
            )
            // Axis index for each group: 0->Y, 1->Y, 2->X, 3->X, 4->Z, 5->Z
            var prevGroup = -1
            var prevPrevGroup = -1

            while (moves.size < length) {
                val candidateGroup = random.nextInt(groups.size)
                if (candidateGroup == prevGroup) continue
                // Avoid opposite face sandwich like R L R (same axis)
                if (prevPrevGroup != -1 &&
                    (candidateGroup / 2) == (prevGroup / 2) &&
                    candidateGroup == prevPrevGroup
                ) {
                    continue
                }
                val variants = groups[candidateGroup]
                val notation = variants[random.nextInt(variants.size)]
                val move = CubeMove.fromNotation(notation) ?: continue
                moves.add(move)
                prevPrevGroup = prevGroup
                prevGroup = candidateGroup
            }
            return moves
        }
    }
}
