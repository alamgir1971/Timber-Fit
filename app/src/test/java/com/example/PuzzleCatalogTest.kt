package com.example

import com.example.puzzle.PuzzleCatalog
import com.example.puzzle.PuzzleGeometry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PuzzleCatalogTest {

    @Test
    fun allCollectionsAndLevelsAreValidAndSolvable() {
        assertEquals(5, PuzzleCatalog.collections.size)
        assertEquals(30, PuzzleCatalog.levels.size)

        val seenIds = HashSet<String>()
        for (level in PuzzleCatalog.levels) {
            assertTrue("Duplicate level id ${level.id}", seenIds.add(level.id))
            assertTrue("Level ${level.id} should have pieces", level.pieces.size >= 3)
            assertEquals(level.pieces.size, level.solutions.size)

            val placedByPiece = level.solutions.associate { sol ->
                val shape = level.pieces.first { it.id == sol.pieceId }
                if (!shape.rotatable) {
                    assertEquals("Non-rotatable piece ${shape.id} has non-zero rotation", 0, sol.transform.rotationSteps)
                }
                if (!shape.flippable) {
                    assertTrue("Non-flippable piece ${shape.id} is flipped", !sol.transform.flipped)
                }
                sol.pieceId to PuzzleGeometry.placeAt(shape.cells, sol.transform)
            }

            assertTrue(
                "Canonical solution did not solve ${level.id}",
                PuzzleGeometry.isBoardSolved(level.targetCells, placedByPiece)
            )
        }
    }

    @Test
    fun fourRotationsReturnPieceToOriginalShape() {
        val sample = PuzzleCatalog.levels.first { it.id == "chamfer_2" }.pieces.first()
        val rot4 = PuzzleGeometry.transformLocal(sample.cells, 4, flipped = false)
        assertEquals(sample.cells, rot4)

        val flip2 = PuzzleGeometry.transformLocal(
            PuzzleGeometry.transformLocal(sample.cells, 0, flipped = true),
            0,
            flipped = true
        )
        assertEquals(sample.cells, flip2)
    }

    @Test
    fun ccwRotationMatchesThreeCwRotations() {
        val sample = PuzzleCatalog.levels.first { it.id == "classic_2" }.pieces.first()
        val cw3 = PuzzleGeometry.transformLocal(sample.cells, 3, flipped = false)
        val ccw1 = PuzzleGeometry.transformLocal(sample.cells, -1, flipped = false)
        assertEquals(cw3, ccw1)
    }
}
