package com.example

import com.example.cube.CubeMove
import com.example.cube.LearningCurriculum
import com.example.cube.RubiksCubeState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CubeEngineTest {
    @Test
    fun sexyMoveSixTimesReturnsToSolved() {
        val sexy = CubeMove.parseAlgorithm("R U R' U'")
        assertEquals(4, sexy.size)
        var cube = RubiksCubeState.solved()
        repeat(6) {
            cube = cube.applyMoves(sexy)
        }
        assertTrue(cube.isSolved())
    }

    @Test
    fun tPermTwiceReturnsToSolved() {
        val tPerm = CubeMove.parseAlgorithm("R U R' U' R' F R2 U' R' U' R U R' F'")
        var cube = RubiksCubeState.solved()
        cube = cube.applyMoves(tPerm)
        assertFalse(cube.isSolved())
        cube = cube.applyMoves(tPerm)
        assertTrue(cube.isSolved())
    }

    @Test
    fun invertAlgorithmRestoresSolvedCube() {
        val scramble = RubiksCubeState.generateScramble(20)
        assertEquals(20, scramble.size)
        val scrambled = RubiksCubeState.solved().applyMoves(scramble)
        assertFalse(scrambled.isSolved())
        val restored = scrambled.applyMoves(CubeMove.invertAlgorithm(scramble))
        assertTrue(restored.isSolved())
    }

    @Test
    fun allLearningAlgorithmsParseCleanly() {
        for (lesson in LearningCurriculum.lessons) {
            val moves = CubeMove.parseAlgorithm(lesson.algorithm)
            assertTrue("Lesson ${lesson.id} has empty moves", moves.isNotEmpty())
        }
    }
}
