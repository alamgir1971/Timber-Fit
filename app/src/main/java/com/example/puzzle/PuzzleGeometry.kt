package com.example.puzzle

import kotlin.math.max
import kotlin.math.min

/**
 * Geometric helpers for 4-quadrant-per-unit-square wooden shapes.
 * Supports exact integer 90-degree rotations, horizontal mirror flips,
 * normalized bounding boxes, and boundary edge extraction for seamless rendering.
 */
object PuzzleGeometry {

    fun fullSquare(col: Int, row: Int): Set<SubCell> = setOf(
        SubCell(col, row, Quadrant.TOP),
        SubCell(col, row, Quadrant.RIGHT),
        SubCell(col, row, Quadrant.BOTTOM),
        SubCell(col, row, Quadrant.LEFT),
    )

    /** 45-degree right triangle occupying the North-East half of (col, row). */
    fun triNE(col: Int, row: Int): Set<SubCell> = setOf(
        SubCell(col, row, Quadrant.TOP),
        SubCell(col, row, Quadrant.RIGHT),
    )

    /** 45-degree right triangle occupying the South-East half of (col, row). */
    fun triSE(col: Int, row: Int): Set<SubCell> = setOf(
        SubCell(col, row, Quadrant.RIGHT),
        SubCell(col, row, Quadrant.BOTTOM),
    )

    /** 45-degree right triangle occupying the South-West half of (col, row). */
    fun triSW(col: Int, row: Int): Set<SubCell> = setOf(
        SubCell(col, row, Quadrant.BOTTOM),
        SubCell(col, row, Quadrant.LEFT),
    )

    /** 45-degree right triangle occupying the North-West half of (col, row). */
    fun triNW(col: Int, row: Int): Set<SubCell> = setOf(
        SubCell(col, row, Quadrant.LEFT),
        SubCell(col, row, Quadrant.TOP),
    )

    fun transformLocal(
        rawCells: Set<SubCell>,
        rotationSteps: Int,
        flipped: Boolean
    ): Set<SubCell> {
        if (rawCells.isEmpty()) return emptySet()
        val steps = ((rotationSteps % 4) + 4) % 4
        val transformed = rawCells.map { cell ->
            var c = cell.col
            var r = cell.row
            var q = cell.quadrant
            if (flipped) {
                c = -c
                q = q.flipHorizontal()
            }
            repeat(steps) {
                val nextC = -r
                val nextR = c
                c = nextC
                r = nextR
                q = q.rotateCW()
            }
            SubCell(c, r, q)
        }
        val minC = transformed.minOf { it.col }
        val minR = transformed.minOf { it.row }
        return transformed.mapTo(LinkedHashSet(transformed.size)) {
            SubCell(it.col - minC, it.row - minR, it.quadrant)
        }
    }

    fun placeAt(
        rawCells: Set<SubCell>,
        transform: PieceTransform
    ): Set<SubCell> {
        val local = transformLocal(rawCells, transform.rotationSteps, transform.flipped)
        return local.mapTo(LinkedHashSet(local.size)) {
            SubCell(it.col + transform.colOffset, it.row + transform.rowOffset, it.quadrant)
        }
    }

    data class Bounds(val minCol: Int, val minRow: Int, val maxCol: Int, val maxRow: Int) {
        val width: Int get() = maxCol - minCol + 1
        val height: Int get() = maxRow - minRow + 1
    }

    fun boundsOf(cells: Set<SubCell>): Bounds {
        if (cells.isEmpty()) return Bounds(0, 0, 0, 0)
        var minC = Int.MAX_VALUE
        var minR = Int.MAX_VALUE
        var maxC = Int.MIN_VALUE
        var maxR = Int.MIN_VALUE
        for (cell in cells) {
            minC = min(minC, cell.col)
            minR = min(minR, cell.row)
            maxC = max(maxC, cell.col)
            maxR = max(maxR, cell.row)
        }
        return Bounds(minC, minR, maxC, maxR)
    }

    data class EdgeSegment(val x1: Float, val y1: Float, val x2: Float, val y2: Float)

    /**
     * Returns only exterior edges of [cells] so pieces draw as seamless solid wood blocks
     * with crisp outer outlines and no internal seam lines.
     */
    fun exteriorEdges(cells: Set<SubCell>): List<EdgeSegment> {
        val result = ArrayList<EdgeSegment>(cells.size * 2)
        for (cell in cells) {
            val c = cell.col
            val r = cell.row
            val cf = c.toFloat()
            val rf = r.toFloat()
            val cx = cf + 0.5f
            val cy = rf + 0.5f

            when (cell.quadrant) {
                Quadrant.TOP -> {
                    if (SubCell(c, r - 1, Quadrant.BOTTOM) !in cells) {
                        result.add(EdgeSegment(cf, rf, cf + 1f, rf))
                    }
                    if (SubCell(c, r, Quadrant.RIGHT) !in cells) {
                        result.add(EdgeSegment(cf + 1f, rf, cx, cy))
                    }
                    if (SubCell(c, r, Quadrant.LEFT) !in cells) {
                        result.add(EdgeSegment(cx, cy, cf, rf))
                    }
                }
                Quadrant.RIGHT -> {
                    if (SubCell(c + 1, r, Quadrant.LEFT) !in cells) {
                        result.add(EdgeSegment(cf + 1f, rf, cf + 1f, rf + 1f))
                    }
                    if (SubCell(c, r, Quadrant.BOTTOM) !in cells) {
                        result.add(EdgeSegment(cf + 1f, rf + 1f, cx, cy))
                    }
                    if (SubCell(c, r, Quadrant.TOP) !in cells) {
                        result.add(EdgeSegment(cx, cy, cf + 1f, rf))
                    }
                }
                Quadrant.BOTTOM -> {
                    if (SubCell(c, r + 1, Quadrant.TOP) !in cells) {
                        result.add(EdgeSegment(cf + 1f, rf + 1f, cf, rf + 1f))
                    }
                    if (SubCell(c, r, Quadrant.LEFT) !in cells) {
                        result.add(EdgeSegment(cf, rf + 1f, cx, cy))
                    }
                    if (SubCell(c, r, Quadrant.RIGHT) !in cells) {
                        result.add(EdgeSegment(cx, cy, cf + 1f, rf + 1f))
                    }
                }
                Quadrant.LEFT -> {
                    if (SubCell(c - 1, r, Quadrant.RIGHT) !in cells) {
                        result.add(EdgeSegment(cf, rf + 1f, cf, rf))
                    }
                    if (SubCell(c, r, Quadrant.TOP) !in cells) {
                        result.add(EdgeSegment(cf, rf, cx, cy))
                    }
                    if (SubCell(c, r, Quadrant.BOTTOM) !in cells) {
                        result.add(EdgeSegment(cx, cy, cf, rf + 1f))
                    }
                }
            }
        }
        return result
    }

    /**
     * Checks whether placing [pieceCells] violates board bounds, target silhouette,
     * locked blocks, or overlaps with [otherPlacedCells].
     */
    fun isPlacementValid(
        pieceCells: Set<SubCell>,
        targetCells: Set<SubCell>,
        otherPlacedCells: Set<SubCell>
    ): Boolean {
        if (pieceCells.isEmpty()) return false
        for (cell in pieceCells) {
            if (cell !in targetCells) return false
            if (cell in otherPlacedCells) return false
        }
        return true
    }

    fun isBoardSolved(
        targetCells: Set<SubCell>,
        placedByPiece: Map<String, Set<SubCell>>
    ): Boolean {
        if (targetCells.isEmpty()) return false
        val covered = HashSet<SubCell>(targetCells.size)
        for (cells in placedByPiece.values) {
            for (cell in cells) {
                if (cell !in targetCells) return false
                if (!covered.add(cell)) return false
            }
        }
        return covered.size == targetCells.size
    }
}
