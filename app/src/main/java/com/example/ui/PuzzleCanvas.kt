package com.example.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import com.example.puzzle.PieceShape
import com.example.puzzle.PuzzleGeometry
import com.example.puzzle.PuzzleLevel
import com.example.puzzle.Quadrant
import com.example.puzzle.SubCell
import com.example.puzzle.WoodSpecies
import com.example.ui.theme.BrassAccent
import com.example.ui.theme.CutoutVoid
import com.example.ui.theme.LockedCharred
import com.example.ui.theme.SageLeaf
import com.example.ui.theme.TerracottaCoral
import com.example.ui.theme.TrayBorder
import com.example.ui.theme.TrayCavity
import kotlin.math.min

fun DrawScope.drawSubCellTriangles(
    cells: Set<SubCell>,
    originX: Float,
    originY: Float,
    cellSize: Float,
    color: Color
) {
    val path = buildCellsPath(cells, originX, originY, cellSize)
    drawPath(path = path, color = color)
}

fun buildCellsPath(
    cells: Set<SubCell>,
    originX: Float,
    originY: Float,
    cellSize: Float
): Path {
    val path = Path()
    // Group by (col, row): full squares add as crisp rects; partial cells add triangle fans
    val byCoord = cells.groupBy { it.col to it.row }
    for ((coord, list) in byCoord) {
        val x = originX + coord.first * cellSize
        val y = originY + coord.second * cellSize
        if (list.size == 4) {
            path.addRect(Rect(x, y, x + cellSize + 0.4f, y + cellSize + 0.4f))
        } else {
            val cx = x + cellSize * 0.5f
            val cy = y + cellSize * 0.5f
            for (sc in list) {
                when (sc.quadrant) {
                    Quadrant.TOP -> {
                        path.moveTo(x, y)
                        path.lineTo(x + cellSize, y)
                        path.lineTo(cx, cy)
                        path.close()
                    }
                    Quadrant.RIGHT -> {
                        path.moveTo(x + cellSize, y)
                        path.lineTo(x + cellSize, y + cellSize)
                        path.lineTo(cx, cy)
                        path.close()
                    }
                    Quadrant.BOTTOM -> {
                        path.moveTo(x + cellSize, y + cellSize)
                        path.lineTo(x, y + cellSize)
                        path.lineTo(cx, cy)
                        path.close()
                    }
                    Quadrant.LEFT -> {
                        path.moveTo(x, y + cellSize)
                        path.lineTo(x, y)
                        path.lineTo(cx, cy)
                        path.close()
                    }
                }
            }
        }
    }
    return path
}

fun DrawScope.drawWoodenPiece(
    cells: Set<SubCell>,
    species: WoodSpecies,
    originX: Float,
    originY: Float,
    cellSize: Float,
    selected: Boolean = false,
    alpha: Float = 1f,
    elevatedShadow: Boolean = false,
    rotatable: Boolean = true,
    flippable: Boolean = false
) {
    if (cells.isEmpty()) return
    val path = buildCellsPath(cells, originX, originY, cellSize)
    val edges = PuzzleGeometry.exteriorEdges(cells)
    val bounds = PuzzleGeometry.boundsOf(cells)

    if (elevatedShadow) {
        val shadowPath = buildCellsPath(
            cells,
            originX + cellSize * 0.08f,
            originY + cellSize * 0.14f,
            cellSize
        )
        drawPath(shadowPath, color = Color(0x441B100A))
    } else {
        val softShadow = buildCellsPath(
            cells,
            originX + cellSize * 0.03f,
            originY + cellSize * 0.05f,
            cellSize
        )
        drawPath(softShadow, color = Color(0x281B100A))
    }

    // Base wood fill
    drawPath(path = path, color = species.fill.copy(alpha = alpha))

    // Diagonal woodgrain striations clipped inside piece path
    clipPath(path) {
        val left = originX + bounds.minCol * cellSize
        val top = originY + bounds.minRow * cellSize
        val right = originX + (bounds.maxCol + 1) * cellSize
        val bottom = originY + (bounds.maxRow + 1) * cellSize
        val step = (cellSize * 0.22f).coerceAtLeast(4f)
        val totalSpan = (right - left) + (bottom - top)
        var offset = -totalSpan * 0.25f
        while (offset < totalSpan * 1.25f) {
            drawLine(
                color = species.grain.copy(alpha = 0.28f * alpha),
                start = Offset(left + offset, top),
                end = Offset(left + offset - (bottom - top) * 0.35f, bottom),
                strokeWidth = (step * 0.28f).coerceAtLeast(1.2f)
            )
            offset += step
        }
    }

    // Crisp outer bevel and contour
    val outlineStroke = (cellSize * 0.06f).coerceIn(1.5f, 4f)
    for (seg in edges) {
        val p1 = Offset(originX + seg.x1 * cellSize, originY + seg.y1 * cellSize)
        val p2 = Offset(originX + seg.x2 * cellSize, originY + seg.y2 * cellSize)
        val isTopOrLeft = (seg.y1 == seg.y2 && seg.x2 > seg.x1) || (seg.x1 == seg.x2 && seg.y2 < seg.y1)
        val edgeColor = if (isTopOrLeft) species.highlight else species.shadow
        drawLine(
            color = edgeColor.copy(alpha = 0.9f * alpha),
            start = p1,
            end = p2,
            strokeWidth = outlineStroke,
            cap = StrokeCap.Round
        )
    }

    if (selected) {
        val highlightWidth = (cellSize * 0.085f).coerceIn(2.5f, 5.5f)
        for (seg in edges) {
            drawLine(
                color = Color(0xFFFFF4D6),
                start = Offset(originX + seg.x1 * cellSize, originY + seg.y1 * cellSize),
                end = Offset(originX + seg.x2 * cellSize, originY + seg.y2 * cellSize),
                strokeWidth = highlightWidth,
                cap = StrokeCap.Round
            )
        }
    }

    // Subtle brass pin indicator on center of non-rotatable pieces
    if (!rotatable) {
        val anchor = cells.first()
        val px = originX + (anchor.col + 0.5f) * cellSize
        val py = originY + (anchor.row + 0.5f) * cellSize
        drawCircle(
            color = BrassAccent.copy(alpha = alpha),
            radius = cellSize * 0.13f,
            center = Offset(px, py)
        )
        drawCircle(
            color = Color(0xFF422C16).copy(alpha = alpha),
            radius = cellSize * 0.06f,
            center = Offset(px, py)
        )
    }

    // Subtle inlaid notch dot on flippable chiral pieces
    if (flippable && rotatable) {
        val anchor = cells.first()
        val px = originX + (anchor.col + 0.5f) * cellSize
        val py = originY + (anchor.row + 0.5f) * cellSize
        drawCircle(
            color = Color(0x66FFFFFF).copy(alpha = 0.45f * alpha),
            radius = cellSize * 0.10f,
            center = Offset(px, py),
            style = Stroke(width = (cellSize * 0.035f).coerceAtLeast(1.2f))
        )
    }
}

fun DrawScope.drawLockedBlock(
    cells: Set<SubCell>,
    originX: Float,
    originY: Float,
    cellSize: Float
) {
    if (cells.isEmpty()) return
    val path = buildCellsPath(cells, originX, originY, cellSize)
    drawPath(path, color = LockedCharred)
    val edges = PuzzleGeometry.exteriorEdges(cells)
    val strokeW = (cellSize * 0.06f).coerceIn(1.5f, 3.5f)
    for (seg in edges) {
        drawLine(
            color = Color(0xFF281C15),
            start = Offset(originX + seg.x1 * cellSize, originY + seg.y1 * cellSize),
            end = Offset(originX + seg.x2 * cellSize, originY + seg.y2 * cellSize),
            strokeWidth = strokeW,
            cap = StrokeCap.Round
        )
    }
    // Brass bolts at each unit square center in the locked block
    val fullCoords = cells.map { it.col to it.row }.toSet()
    for ((c, r) in fullCoords) {
        val cx = originX + (c + 0.5f) * cellSize
        val cy = originY + (r + 0.5f) * cellSize
        drawCircle(
            color = BrassAccent,
            radius = cellSize * 0.14f,
            center = Offset(cx, cy)
        )
        drawLine(
            color = LockedCharred,
            start = Offset(cx - cellSize * 0.08f, cy),
            end = Offset(cx + cellSize * 0.08f, cy),
            strokeWidth = (cellSize * 0.04f).coerceAtLeast(1.2f),
            cap = StrokeCap.Round
        )
    }
}

@Composable
fun MiniLevelSilhouette(
    level: PuzzleLevel,
    solved: Boolean,
    modifier: Modifier = Modifier
) {
    val targetPathCells = remember(level.id) { level.targetCells }
    Canvas(modifier = modifier.fillMaxSize()) {
        val padding = size.minDimension * 0.12f
        val availW = size.width - padding * 2f
        val availH = size.height - padding * 2f
        val cellSize = min(availW / level.cols, availH / level.rows)
        val totalW = cellSize * level.cols
        val totalH = cellSize * level.rows
        val ox = (size.width - totalW) * 0.5f
        val oy = (size.height - totalH) * 0.5f

        val fillColor = if (solved) SageLeaf.copy(alpha = 0.85f) else TrayBorder.copy(alpha = 0.72f)
        drawSubCellTriangles(targetPathCells, ox, oy, cellSize, fillColor)

        if (level.holeCells.isNotEmpty()) {
            drawSubCellTriangles(level.holeCells, ox, oy, cellSize, CutoutVoid.copy(alpha = 0.45f))
        }
        for (locked in level.lockedBlocks) {
            drawSubCellTriangles(locked.cells, ox, oy, cellSize, LockedCharred)
        }

        val edges = PuzzleGeometry.exteriorEdges(targetPathCells)
        for (seg in edges) {
            drawLine(
                color = if (solved) Color(0xFF2D4C30) else Color(0xFF755D45),
                start = Offset(ox + seg.x1 * cellSize, oy + seg.y1 * cellSize),
                end = Offset(ox + seg.x2 * cellSize, oy + seg.y2 * cellSize),
                strokeWidth = 1.6f,
                cap = StrokeCap.Round
            )
        }
    }
}

@Composable
fun PieceThumbnail(
    piece: PieceShape,
    rotationSteps: Int,
    flipped: Boolean,
    selected: Boolean,
    modifier: Modifier = Modifier
) {
    val localCells = remember(piece.id, rotationSteps, flipped) {
        PuzzleGeometry.transformLocal(piece.cells, rotationSteps, flipped)
    }
    val bounds = remember(localCells) { PuzzleGeometry.boundsOf(localCells) }

    BoxWithConstraints(modifier = modifier) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val pad = size.minDimension * 0.14f
            val availW = (size.width - pad * 2f).coerceAtLeast(10f)
            val availH = (size.height - pad * 2f).coerceAtLeast(10f)
            val cellSize = min(availW / bounds.width, availH / bounds.height)
            val totalW = cellSize * bounds.width
            val totalH = cellSize * bounds.height
            val ox = (size.width - totalW) * 0.5f
            val oy = (size.height - totalH) * 0.5f
            drawWoodenPiece(
                cells = localCells,
                species = piece.species,
                originX = ox,
                originY = oy,
                cellSize = cellSize,
                selected = selected,
                rotatable = piece.rotatable,
                flippable = piece.flippable
            )
        }
    }
}

fun DrawScope.drawBoardGridAndCavities(
    level: PuzzleLevel,
    originX: Float,
    originY: Float,
    cellSize: Float,
    cavityColor: Color = TrayCavity,
    gridLineColor: Color = TrayBorder
) {
    // Subtle outer wooden frame behind the grid
    val boardW = level.cols * cellSize
    val boardH = level.rows * cellSize
    val framePad = cellSize * 0.22f
    drawRoundRect(
        color = Color(0xFF9C7B56).copy(alpha = 0.25f),
        topLeft = Offset(originX - framePad, originY - framePad),
        size = Size(boardW + framePad * 2f, boardH + framePad * 2f),
        cornerRadius = CornerRadius(cellSize * 0.28f, cellSize * 0.28f),
        style = Stroke(width = 2.5f)
    )

    // Target cavity fill
    drawSubCellTriangles(level.targetCells, originX, originY, cellSize, cavityColor)

    // Faint internal joinery grid lines inside target cells
    for (cell in level.targetCells) {
        val x = originX + cell.col * cellSize
        val y = originY + cell.row * cellSize
        val cx = x + cellSize * 0.5f
        val cy = y + cellSize * 0.5f
        when (cell.quadrant) {
            Quadrant.TOP -> {
                drawLine(gridLineColor.copy(alpha = 0.35f), Offset(x, y), Offset(x + cellSize, y), 1f)
            }
            Quadrant.RIGHT -> {
                drawLine(gridLineColor.copy(alpha = 0.35f), Offset(x + cellSize, y), Offset(x + cellSize, y + cellSize), 1f)
            }
            Quadrant.BOTTOM -> {
                drawLine(gridLineColor.copy(alpha = 0.35f), Offset(x, y + cellSize), Offset(x + cellSize, y + cellSize), 1f)
            }
            Quadrant.LEFT -> {
                drawLine(gridLineColor.copy(alpha = 0.35f), Offset(x, y), Offset(x, y + cellSize), 1f)
            }
        }
        // Subtle diagonal guide only when cell is partially filled in target
        val countInSquare = Quadrant.entries.count { SubCell(cell.col, cell.row, it) in level.targetCells }
        if (countInSquare < 4) {
            drawLine(
                color = gridLineColor.copy(alpha = 0.25f),
                start = Offset(x, y),
                end = Offset(cx, cy),
                strokeWidth = 1f
            )
        }
    }

    // Carved cutouts (void holes)
    if (level.holeCells.isNotEmpty()) {
        drawSubCellTriangles(level.holeCells, originX, originY, cellSize, CutoutVoid.copy(alpha = 0.85f))
        val holeEdges = PuzzleGeometry.exteriorEdges(level.holeCells)
        for (seg in holeEdges) {
            drawLine(
                color = Color(0xFF211610),
                start = Offset(originX + seg.x1 * cellSize, originY + seg.y1 * cellSize),
                end = Offset(originX + seg.x2 * cellSize, originY + seg.y2 * cellSize),
                strokeWidth = (cellSize * 0.06f).coerceIn(1.5f, 3.5f),
                cap = StrokeCap.Round
            )
        }
    }

    // Locked blocks
    for (locked in level.lockedBlocks) {
        drawLockedBlock(locked.cells, originX, originY, cellSize)
    }

    // Target outline
    val targetEdges = PuzzleGeometry.exteriorEdges(level.targetCells)
    for (seg in targetEdges) {
        drawLine(
            color = Color(0xFF7B6044),
            start = Offset(originX + seg.x1 * cellSize, originY + seg.y1 * cellSize),
            end = Offset(originX + seg.x2 * cellSize, originY + seg.y2 * cellSize),
            strokeWidth = (cellSize * 0.055f).coerceIn(1.5f, 3.5f),
            cap = StrokeCap.Round
        )
    }
}

fun DrawScope.drawSnapPreview(
    cells: Set<SubCell>,
    originX: Float,
    originY: Float,
    cellSize: Float,
    isValid: Boolean
) {
    if (cells.isEmpty()) return
    val tint = if (isValid) SageLeaf else TerracottaCoral
    drawSubCellTriangles(cells, originX, originY, cellSize, tint.copy(alpha = 0.42f))
    val edges = PuzzleGeometry.exteriorEdges(cells)
    for (seg in edges) {
        drawLine(
            color = tint,
            start = Offset(originX + seg.x1 * cellSize, originY + seg.y1 * cellSize),
            end = Offset(originX + seg.x2 * cellSize, originY + seg.y2 * cellSize),
            strokeWidth = (cellSize * 0.07f).coerceIn(2f, 4.5f),
            cap = StrokeCap.Round
        )
    }
}
