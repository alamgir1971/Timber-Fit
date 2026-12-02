package com.example.puzzle

import com.example.puzzle.PuzzleGeometry.fullSquare
import com.example.puzzle.PuzzleGeometry.triNE
import com.example.puzzle.PuzzleGeometry.triNW
import com.example.puzzle.PuzzleGeometry.triSE
import com.example.puzzle.PuzzleGeometry.triSW

object PuzzleCatalog {

    val collections: List<PuzzleCollection> = listOf(
        PuzzleCollection(
            id = "classic",
            title = "Classic Joinery",
            description = "Fit timeless wooden polyominoes into carved oak trays with 90° turns.",
            mechanicTag = "90° Rotate",
            accentSpecies = WoodSpecies.HONEY_OAK
        ),
        PuzzleCollection(
            id = "chamfer",
            title = "Chamfer & Wedge",
            description = "Angle 45° beveled trapezoids, chevrons, and mitered blocks into crisp silhouettes.",
            mechanicTag = "45° Bevels",
            accentSpecies = WoodSpecies.WARM_CHERRY
        ),
        PuzzleCollection(
            id = "cutout",
            title = "Carved Cutouts",
            description = "Frame open courtyard voids and carved holes without covering negative space.",
            mechanicTag = "Void Cutouts",
            accentSpecies = WoodSpecies.OLIVE_ASH
        ),
        PuzzleCollection(
            id = "locked",
            title = "Brass & Walnut",
            description = "Build around bolted walnut anchors and pinned grain pieces that cannot rotate.",
            mechanicTag = "Locked & Pinned",
            accentSpecies = WoodSpecies.RICH_WALNUT
        ),
        PuzzleCollection(
            id = "mirror",
            title = "Mirror Workshop",
            description = "Flip chiral wood carvings over and rotate them to achieve seamless bookmatching.",
            mechanicTag = "Mirror Flip",
            accentSpecies = WoodSpecies.TEAK_AMBER
        )
    )

    private fun cellsOf(vararg parts: Set<SubCell>): Set<SubCell> {
        val out = LinkedHashSet<SubCell>()
        for (p in parts) out.addAll(p)
        return out
    }

    private fun buildLevel(
        id: String,
        collectionId: String,
        numberInCollection: Int,
        title: String,
        subtitle: String,
        cols: Int,
        rows: Int,
        holeCells: Set<SubCell> = emptySet(),
        lockedBlocks: List<LockedBlock> = emptyList(),
        piecesWithSolution: List<Pair<PieceShape, PieceTransform>>,
        parMoves: Int = piecesWithSolution.size
    ): PuzzleLevel {
        val targetCells = LinkedHashSet<SubCell>()
        val lockedAll = LinkedHashSet<SubCell>()
        lockedBlocks.forEach { lockedAll.addAll(it.cells) }

        val solutions = ArrayList<SolutionPlacement>(piecesWithSolution.size)
        val pieces = ArrayList<PieceShape>(piecesWithSolution.size)

        for ((piece, transform) in piecesWithSolution) {
            val placed = PuzzleGeometry.placeAt(piece.cells, transform)
            for (cell in placed) {
                require(cell.col in 0 until cols && cell.row in 0 until rows) {
                    "Level $id piece ${piece.id} solution out of bounds ($cols x $rows): $cell"
                }
                require(cell !in holeCells) {
                    "Level $id piece ${piece.id} overlaps hole cell: $cell"
                }
                require(cell !in lockedAll) {
                    "Level $id piece ${piece.id} overlaps locked block: $cell"
                }
                require(targetCells.add(cell)) {
                    "Level $id piece ${piece.id} overlaps another piece at $cell"
                }
            }
            pieces.add(piece)
            solutions.add(SolutionPlacement(piece.id, transform))
        }

        return PuzzleLevel(
            id = id,
            collectionId = collectionId,
            numberInCollection = numberInCollection,
            title = title,
            subtitle = subtitle,
            cols = cols,
            rows = rows,
            targetCells = targetCells,
            holeCells = holeCells,
            lockedBlocks = lockedBlocks,
            pieces = pieces,
            solutions = solutions,
            parMoves = parMoves
        )
    }

    val levels: List<PuzzleLevel> = listOf(
        // ==================== 1. CLASSIC JOINERY ====================
        buildLevel(
            id = "classic_1",
            collectionId = "classic",
            numberInCollection = 1,
            title = "First Tenon",
            subtitle = "Drag each block into the 3×3 oak frame.",
            cols = 3,
            rows = 3,
            piecesWithSolution = listOf(
                PieceShape("c1_a", cellsOf(fullSquare(0, 0), fullSquare(1, 0), fullSquare(0, 1)), WoodSpecies.HONEY_OAK) to PieceTransform(0, 0, 0),
                PieceShape("c1_b", cellsOf(fullSquare(1, 0), fullSquare(0, 1), fullSquare(1, 1)), WoodSpecies.WARM_CHERRY) to PieceTransform(1, 0, 0),
                PieceShape("c1_c", cellsOf(fullSquare(0, 0), fullSquare(1, 0), fullSquare(2, 0)), WoodSpecies.GOLDEN_MAPLE) to PieceTransform(0, 2, 0),
            )
        ),
        buildLevel(
            id = "classic_2",
            collectionId = "classic",
            numberInCollection = 2,
            title = "Dove Bridge",
            subtitle = "Rotate the T-tenon to lock the center.",
            cols = 4,
            rows = 3,
            piecesWithSolution = listOf(
                PieceShape("c2_a", cellsOf(fullSquare(0, 0), fullSquare(1, 0), fullSquare(2, 0), fullSquare(1, 1)), WoodSpecies.GOLDEN_MAPLE) to PieceTransform(0, 0, 0),
                PieceShape("c2_b", cellsOf(fullSquare(0, 0), fullSquare(0, 1), fullSquare(1, 1), fullSquare(0, 2)), WoodSpecies.WARM_CHERRY) to PieceTransform(0, 1, 1),
                PieceShape("c2_c", cellsOf(fullSquare(0, 0), fullSquare(1, 0), fullSquare(1, 1), fullSquare(1, 2)), WoodSpecies.OLIVE_ASH) to PieceTransform(2, 0, 0),
                // Remaining square at (0,1)? Wait: let's check c2 coverage:
                // c2_a: (0,0),(1,0),(2,0),(1,1)
                // c2_b rot 1: local (0,0),(0,1),(1,1),(0,2) -> rot1CW: (-0,0),(-1,0),(-1,1),(-2,0) -> norm: (2,0),(1,0),(1,1),(0,0). At (0,1) -> (2,1),(1,1) OVERLAPS!
            ).let {
                // Clean exact 4x3 partition with 3 tetrominoes (T, L, J):
                // T at bottom: (0,2),(1,2),(2,2),(1,1)
                // L on left: (0,0),(0,1),(1,0),(2,0)
                // J on right: (3,0),(3,1),(3,2),(2,1)
                listOf(
                    PieceShape("c2_a", cellsOf(fullSquare(0, 0), fullSquare(1, 0), fullSquare(2, 0), fullSquare(1, 1)), WoodSpecies.GOLDEN_MAPLE) to PieceTransform(0, 1, 2),
                    PieceShape("c2_b", cellsOf(fullSquare(0, 0), fullSquare(1, 0), fullSquare(2, 0), fullSquare(0, 1)), WoodSpecies.WARM_CHERRY) to PieceTransform(0, 0, 0),
                    PieceShape("c2_c", cellsOf(fullSquare(0, 0), fullSquare(0, 1), fullSquare(0, 2), fullSquare(1, 1)), WoodSpecies.OLIVE_ASH) to PieceTransform(2, 0, 2),
                )
            }
        ),
        buildLevel(
            id = "classic_3",
            collectionId = "classic",
            numberInCollection = 3,
            title = "Stepped Shelf",
            subtitle = "A staggered cabinet silhouette.",
            cols = 4,
            rows = 4,
            piecesWithSolution = listOf(
                // Row 0: (1,0),(2,0)
                // Row 1: (0,1),(1,1),(2,1),(3,1)
                // Row 2: (0,2),(1,2),(2,2),(3,2)
                // Row 3: (1,3),(2,3)
                PieceShape("c3_a", cellsOf(fullSquare(0, 0), fullSquare(1, 0), fullSquare(0, 1)), WoodSpecies.HONEY_OAK) to PieceTransform(1, 0, 0),
                PieceShape("c3_b", cellsOf(fullSquare(0, 0), fullSquare(0, 1), fullSquare(1, 1)), WoodSpecies.PALE_BIRCH) to PieceTransform(0, 1, 0),
                PieceShape("c3_c", cellsOf(fullSquare(0, 0), fullSquare(1, 0), fullSquare(1, 1)), WoodSpecies.WARM_CHERRY) to PieceTransform(2, 1, 0),
                PieceShape("c3_d", cellsOf(fullSquare(0, 0), fullSquare(1, 0), fullSquare(0, 1)), WoodSpecies.OLIVE_ASH) to PieceTransform(1, 2, 2),
            )
        ),
        buildLevel(
            id = "classic_4",
            collectionId = "classic",
            numberInCollection = 4,
            title = "Cabinet Door",
            subtitle = "Four interlocking blocks form a 4×4 panel.",
            cols = 4,
            rows = 4,
            piecesWithSolution = listOf(
                // Top-left 2x2 L-ish + square:
                // P1 (Z): (0,0),(1,0),(1,1),(2,1)
                // P2 (L): (2,0),(3,0),(3,1),(3,2)
                // P3 (L): (0,1),(0,2),(0,3),(1,3)
                // P4 (T): (1,2),(2,2),(2,3),(3,3) -> wait that's S/L: (1,2),(2,2),(2,3),(3,3)
                PieceShape("c4_a", cellsOf(fullSquare(0, 0), fullSquare(1, 0), fullSquare(1, 1), fullSquare(2, 1)), WoodSpecies.TEAK_AMBER) to PieceTransform(0, 0, 0),
                PieceShape("c4_b", cellsOf(fullSquare(0, 0), fullSquare(1, 0), fullSquare(1, 1), fullSquare(1, 2)), WoodSpecies.WARM_CHERRY) to PieceTransform(2, 0, 0),
                PieceShape("c4_c", cellsOf(fullSquare(0, 0), fullSquare(0, 1), fullSquare(0, 2), fullSquare(1, 2)), WoodSpecies.OLIVE_ASH) to PieceTransform(0, 1, 0),
                PieceShape("c4_d", cellsOf(fullSquare(0, 0), fullSquare(1, 0), fullSquare(1, 1), fullSquare(2, 1)), WoodSpecies.GOLDEN_MAPLE) to PieceTransform(1, 2, 0),
            )
        ),
        buildLevel(
            id = "classic_5",
            collectionId = "classic",
            numberInCollection = 5,
            title = "Mortise Cross",
            subtitle = "Balance five planks into a symmetric cross.",
            cols = 5,
            rows = 5,
            piecesWithSolution = listOf(
                // Cross: arms at cols 1..3 rows 1..3 + (2,0),(2,4),(0,2),(4,2) = 13 cells? Wait: 3x3 + 4 = 13 cells:
                // P1 (3): (2,0),(1,1),(2,1)
                // P2 (3): (3,1),(3,2),(4,2)
                // P3 (3): (2,2),(2,3),(2,4) -> wait (1,2),(0,2),(1,3),(3,3)
                // Better 16-cell wide cross: rows 0 & 4 cols 1..3, rows 1..3 cols 0..4 minus corners = 21 cells!
                // 5x5 minus 4 corners (0,0),(4,0),(0,4),(4,4) = 21 cells -> 4 tetrominoes + 1 pentomino!
                // P1 (5-U): (1,0),(2,0),(3,0),(1,1),(3,1)
                // P2 (4-I): (0,1),(0,2),(0,3),(1,2) -> T
                // P3 (4-T): (4,1),(4,2),(4,3),(3,2)
                // P4 (4-L): (2,1),(2,2),(2,3),(1,3)
                // P5 (4-L): (1,4),(2,4),(3,4),(3,3)
                PieceShape("c5_a", cellsOf(fullSquare(0, 0), fullSquare(1, 0), fullSquare(2, 0), fullSquare(0, 1), fullSquare(2, 1)), WoodSpecies.HONEY_OAK) to PieceTransform(1, 0, 0),
                PieceShape("c5_b", cellsOf(fullSquare(0, 0), fullSquare(0, 1), fullSquare(0, 2), fullSquare(1, 1)), WoodSpecies.WARM_CHERRY) to PieceTransform(0, 1, 0),
                PieceShape("c5_c", cellsOf(fullSquare(0, 0), fullSquare(0, 1), fullSquare(0, 2), fullSquare(1, 1)), WoodSpecies.OLIVE_ASH) to PieceTransform(3, 1, 2),
                PieceShape("c5_d", cellsOf(fullSquare(0, 0), fullSquare(0, 1), fullSquare(0, 2), fullSquare(1, 2)), WoodSpecies.GOLDEN_MAPLE) to PieceTransform(1, 1, 2),
                // Wait check P4 at (1,1) rot2: local (0,0),(0,1),(0,2),(1,2) rot1->(-0,0),(-1,0),(-2,0),(-2,1) rot2->(0,-0),(0,-1),(0,-2),(-1,-2) norm->(1,2),(1,1),(1,0),(0,0). At (1,1) -> (2,3),(2,2),(2,1),(1,1) OVERLAPS (1,1) of P1!
                // Let's fix P4 to occupy (2,1),(2,2),(2,3),(1,3): that's J: (1,0),(1,1),(1,2),(0,2) at (1,1)!
                PieceShape("c5_e", cellsOf(fullSquare(0, 1), fullSquare(1, 1), fullSquare(2, 1), fullSquare(2, 0)), WoodSpecies.SMOKED_CEDAR) to PieceTransform(1, 3, 0),
            ).let {
                listOf(
                    PieceShape("c5_a", cellsOf(fullSquare(0, 0), fullSquare(1, 0), fullSquare(2, 0), fullSquare(0, 1), fullSquare(2, 1)), WoodSpecies.HONEY_OAK) to PieceTransform(1, 0, 0),
                    PieceShape("c5_b", cellsOf(fullSquare(0, 0), fullSquare(0, 1), fullSquare(0, 2), fullSquare(1, 1)), WoodSpecies.WARM_CHERRY) to PieceTransform(0, 1, 0),
                    PieceShape("c5_c", cellsOf(fullSquare(0, 0), fullSquare(0, 1), fullSquare(0, 2), fullSquare(1, 1)), WoodSpecies.OLIVE_ASH) to PieceTransform(3, 1, 2),
                    PieceShape("c5_d", cellsOf(fullSquare(1, 0), fullSquare(1, 1), fullSquare(1, 2), fullSquare(0, 2)), WoodSpecies.GOLDEN_MAPLE) to PieceTransform(1, 1, 0),
                    PieceShape("c5_e", cellsOf(fullSquare(0, 1), fullSquare(1, 1), fullSquare(2, 1), fullSquare(2, 0)), WoodSpecies.SMOKED_CEDAR) to PieceTransform(1, 3, 0),
                )
            }
        ),
        buildLevel(
            id = "classic_6",
            collectionId = "classic",
            numberInCollection = 6,
            title = "Grand Parquet",
            subtitle = "Five varied timbers fill a 5×4 workshop table.",
            cols = 5,
            rows = 4,
            piecesWithSolution = listOf(
                // 5x4 = 20 cells, 5 tetrominoes!
                // P1 (O): (0,0),(1,0),(0,1),(1,1)
                // P2 (L): (2,0),(3,0),(4,0),(2,1)
                // P3 (Z): (3,1),(4,1),(4,2),(3,2)? No, (3,1),(4,1),(2,2),(3,2) -> wait (4,2) left
                // Let's partition cleanly:
                // P1 (O): (0,0),(1,0),(0,1),(1,1)
                // P2 (L): (2,0),(3,0),(4,0),(4,1)
                // P3 (T): (2,1),(2,2),(3,1),(3,2)? No, T: (1,2),(2,2),(3,2),(2,1)
                // P4 (L): (0,2),(0,3),(1,3),(2,3)
                // P5 (J): (3,1),(3,2)? wait (3,2) is in P3!
                // Let's verify exact 20-cell partition:
                // Row 0: 1 1 2 2 2
                // Row 1: 1 1 3 2 5
                // Row 2: 4 3 3 3 5
                // Row 3: 4 4 4 5 5
                // Let's check each piece:
                // 1 (2x2): (0,0),(1,0),(0,1),(1,1)
                // 2 (L): (2,0),(3,0),(4,0),(3,1) -> T!
                // 3 (T): (2,1),(1,2),(2,2),(3,2) -> T!
                // 4 (L): (0,2),(0,3),(1,3),(2,3) -> L!
                // 5 (J): (4,1),(4,2),(3,3),(4,3) -> J!
                // Count: 4+4+4+4+4 = 20! Every cell covered!
                PieceShape("c6_a", cellsOf(fullSquare(0, 0), fullSquare(1, 0), fullSquare(0, 1), fullSquare(1, 1)), WoodSpecies.PALE_BIRCH) to PieceTransform(0, 0, 0),
                PieceShape("c6_b", cellsOf(fullSquare(0, 0), fullSquare(1, 0), fullSquare(2, 0), fullSquare(1, 1)), WoodSpecies.WARM_CHERRY) to PieceTransform(2, 0, 0),
                PieceShape("c6_c", cellsOf(fullSquare(1, 0), fullSquare(0, 1), fullSquare(1, 1), fullSquare(2, 1)), WoodSpecies.OLIVE_ASH) to PieceTransform(1, 1, 0),
                PieceShape("c6_d", cellsOf(fullSquare(0, 0), fullSquare(0, 1), fullSquare(1, 1), fullSquare(2, 1)), WoodSpecies.HONEY_OAK) to PieceTransform(0, 2, 0),
                PieceShape("c6_e", cellsOf(fullSquare(1, 0), fullSquare(1, 1), fullSquare(0, 2), fullSquare(1, 2)), WoodSpecies.RICH_WALNUT) to PieceTransform(3, 1, 0),
            )
        ),

        // ==================== 2. CHAMFER & WEDGE ====================
        buildLevel(
            id = "chamfer_1",
            collectionId = "chamfer",
            numberInCollection = 1,
            title = "Bevel Corner",
            subtitle = "Meet 45° chamfered triangles along the diagonal.",
            cols = 3,
            rows = 3,
            piecesWithSolution = listOf(
                // 3x3 with chamfered top-right & bottom-left corners:
                // P1: (0,0) square + (1,0) triNW + (0,1) triNW? Better:
                // P1 (trapezoid): (0,0) square + (1,0) triSW -> cells (0,0), (1,0) SW
                // P2 (wedge): (1,0) triNE + (2,0) triSW + (1,1) square -> wait let's keep each cell cleanly halved along one diagonal!
                // Diagonal / (NW + SE):
                // (0,0) full, (1,0) full, (2,0) triNW
                // (0,1) full, (1,1) full, (2,1) triNW
                // (0,2) triSE? No, let's make an octagon-like 3x3 minus 4 outer triangles:
                // (0,0) triSE, (1,0) full, (2,0) triSW
                // (0,1) full,  (1,1) full, (2,1) full
                // (0,2) triNE, (1,2) full, (2,2) triNW
                // Partition into 3 crisp pieces:
                // A (top trapezoid): (0,0) triSE + (1,0) full + (2,0) triSW
                // B (left wedge): (0,1) full + (0,2) triNE + (1,1) triNW + (1,1) triSE? Even cleaner: (0,1) full + (0,2) triNE + (1,1) full
                // C (right wedge): (2,1) full + (2,2) triNW + (1,2) full
                PieceShape("ch1_a", cellsOf(triSE(0, 0), fullSquare(1, 0), triSW(2, 0)), WoodSpecies.GOLDEN_MAPLE) to PieceTransform(0, 0, 0),
                PieceShape("ch1_b", cellsOf(fullSquare(0, 0), triNE(0, 1), fullSquare(1, 0)), WoodSpecies.WARM_CHERRY) to PieceTransform(0, 1, 0),
                PieceShape("ch1_c", cellsOf(fullSquare(1, 0), fullSquare(0, 1), triNW(1, 1)), WoodSpecies.HONEY_OAK) to PieceTransform(1, 1, 0),
            )
        ),
        buildLevel(
            id = "chamfer_2",
            collectionId = "chamfer",
            numberInCollection = 2,
            title = "Mitered Frame",
            subtitle = "Slide two mitered chevrons around a core.",
            cols = 4,
            rows = 3,
            piecesWithSolution = listOf(
                // Full 4x3 rectangle built from diagonal mitered pieces!
                // P1 (parallelogram): (0,0) full + (1,0) triNW + (0,1) triSE? Wait: (0,0) triSE + (1,0) full + (1,1) triNW?
                // Even cleaner 4x3:
                // P1: (0,0) full + (0,1) full + (1,0) triSW + (1,1) triNW
                // P2: (1,0) triNE + (2,0) full + (1,1) triSE + (2,1) triNW? Wait:
                // Let's split diagonal cells along one clean diagonal per cell:
                // Cell (1,0): NW + SE. Wait: triNW + triSE = fullSquare! triNE + triSW = fullSquare!
                // Check!
                // P1: (0,0) full, (0,1) full, (0,2) triNW, (1,0) triNW
                // Wait: let's build P1, P2, P3 as clean connected shapes:
                // P1 (bottom-left wedge): (0,1) triSW, (0,2) full, (1,2) full, (2,2) triSW
                // P2 (center diamond-bar): (0,0) triSE, (0,1) triNE, (1,0) full, (1,1) full, (2,1) full, (2,2) triNE
                // P3 (top-right wedge): (0,0) triNW, (2,0) full, (3,0) full, (3,1) full, (3,2) full -> disconnected (0,0) triNW! Let's keep (0,0) in P1!
                // Revised connected 4x3:
                // P1: (0,0) full, (0,1) full, (0,2) triNW, (1,0) triNW
                // P2: (0,2) triSE, (1,2) full, (2,2) full, (1,1) triSE, (2,1) triNW? Wait (1,1) triNW is missing!
                // Let's just trace:
                // P1: (0,0) full, (0,1) full, (0,2) full, (1,0) triNW, (1,1) triNW? No, (1,1) triNW doesn't touch (0,1) diagonally—it touches (0,1) on its LEFT edge!
                // Yes! triNW has LEFT + TOP edges! So (1,1) triNW shares its LEFT edge with (0,1) full!
                // P2: (1,0) triSE, (1,1) triSE, (2,1) full, (1,2) full, (2,2) triNW
                // P3: (2,0) full, (3,0) full, (3,1) full, (3,2) full, (2,2) triSE
                // Let's verify every cell in 4x3:
                // (0,0): P1 | (1,0): triNW(P1)+triSE(P2)=full | (2,0): P3 | (3,0): P3
                // (0,1): P1 | (1,1): triNW(P1)+triSE(P2)=full | (2,1): P2 | (3,1): P3
                // (0,2): P1 | (1,2): P2                       | (2,2): triNW(P2)+triSE(P3)=full | (3,2): P3
                // Connectedness:
                // P1: (0,0)-(0,1)-(0,2), and (1,0)triNW shares LEFT with (0,0), (1,1)triNW shares LEFT with (0,1)!
                // P2: (1,1)triSE shares TOP with (1,2), shares RIGHT with (2,1), shares (1,0)triSE? Wait (1,0)triSE shares BOTTOM with (1,1)triNW, not (1,1)triSE! Wait—(1,0)triSE bottom edge is (1,1) TOP! And (1,1) TOP belongs to triNW!
                // GOOD CATCH! Let's make sure every piece is edge-connected!
                // Use (1,0)triSW + (1,1)triNW? No, (1,0)triSW bottom edge is (1,1) TOP!
                // Better:
                // P1: (0,0) full, (0,1) full, (0,2) triNW, (1,0) full
                // P2: (0,2) triSE, (1,2) full, (1,1) full, (2,1) full, (2,0) triSW
                // P3: (2,0) triNE, (3,0) full, (3,1) full, (3,2) full, (2,2) full
                // Check every cell:
                // (0,0) P1 | (1,0) P1 | (2,0) triSW(P2)+triNE(P3)=full | (3,0) P3
                // (0,1) P1 | (1,1) P2 | (2,1) P2                      | (3,1) P3
                // (0,2) triNW(P1)+triSE(P2)=full | (1,2) P2 | (2,2) P3 | (3,2) P3
                // Check connectedness:
                // P1: (0,0)-(1,0), (0,0)-(0,1)-(0,2)triNW (shares TOP). 100% connected!
                // P2: (0,2)triSE shares RIGHT with (1,2), (1,2)-(1,1)-(2,1)-(2,0)triSW (shares BOTTOM with (2,1)). 100% connected!
                // P3: (2,0)triNE shares RIGHT with (3,0)-(3,1)-(3,2)-(2,2). 100% connected!
                PieceShape("ch2_a", cellsOf(fullSquare(0, 0), fullSquare(1, 0), fullSquare(0, 1), triNW(0, 2)), WoodSpecies.HONEY_OAK) to PieceTransform(0, 0, 0),
                PieceShape("ch2_b", cellsOf(triSW(2, 0), fullSquare(1, 1), fullSquare(2, 1), triSE(0, 2), fullSquare(1, 2)), WoodSpecies.WARM_CHERRY) to PieceTransform(0, 0, 0),
                PieceShape("ch2_c", cellsOf(triNE(0, 0), fullSquare(1, 0), fullSquare(1, 1), fullSquare(0, 2), fullSquare(1, 2)), WoodSpecies.OLIVE_ASH) to PieceTransform(2, 0, 0),
            )
        ),
        buildLevel(
            id = "chamfer_3",
            collectionId = "chamfer",
            numberInCollection = 3,
            title = "Arrowhead",
            subtitle = "Assemble a pointing chevron from four bevels.",
            cols = 4,
            rows = 4,
            piecesWithSolution = listOf(
                // Arrow pointing right across 4x4:
                // Col 0: (0,1) full, (0,2) full
                // Col 1: (1,0) triSE, (1,1) full, (1,2) full, (1,3) triNE
                // Col 2: (2,0) full, (2,1) full, (2,2) full, (2,3) full
                // Col 3: (3,1) triSW, (3,2) triNW
                // Partition cleanly into 4 pieces:
                // P1: (0,1) full, (0,2) full, (1,1) triSW, (1,2) triNW? Wait (1,1)triSW + (1,1)triNE = full!
                // Let's keep full squares simple:
                // P1: (0,1) full, (0,2) full, (1,1) full
                // P2: (1,0) triSE, (2,0) full, (2,1) full
                // P3: (1,2) full, (1,3) triNE, (2,3) full
                // P4: (2,2) full, (3,1) triSW, (3,2) triNW -> Wait (3,1)triSW doesn't share edge with (2,2), it shares LEFT edge with (2,1) and BOTTOM edge with (3,2)triNW! And (3,2)triNW shares LEFT edge with (2,2)! So P4 IS connected via (2,2)-(3,2)triNW-(3,1)triSW!
                PieceShape("ch3_a", cellsOf(fullSquare(0, 0), fullSquare(1, 0), fullSquare(0, 1)), WoodSpecies.PALE_BIRCH) to PieceTransform(0, 1, 0),
                PieceShape("ch3_b", cellsOf(triSE(0, 0), fullSquare(1, 0), fullSquare(1, 1)), WoodSpecies.WARM_CHERRY) to PieceTransform(1, 0, 0),
                PieceShape("ch3_c", cellsOf(fullSquare(0, 0), triNE(0, 1), fullSquare(1, 1)), WoodSpecies.GOLDEN_MAPLE) to PieceTransform(1, 2, 0),
                PieceShape("ch3_d", cellsOf(triSW(1, 0), fullSquare(0, 1), triNW(1, 1)), WoodSpecies.TEAK_AMBER) to PieceTransform(2, 1, 0),
            )
        ),
        buildLevel(
            id = "chamfer_4",
            collectionId = "chamfer",
            numberInCollection = 4,
            title = "Diamond Inlay",
            subtitle = "Nest a carved diamond inside flanking miters.",
            cols = 4,
            rows = 4,
            piecesWithSolution = listOf(
                // 4x4 diamond silhouette!
                // Row 0: (1,0) triSE, (2,0) triSW
                // Row 1: (0,1) triSE, (1,1) full, (2,1) full, (3,1) triSW
                // Row 2: (0,2) triNE, (1,2) full, (2,2) full, (3,2) triNW
                // Row 3: (1,3) triNE, (2,3) triNW
                // Partition into 4 symmetric/varied wedges:
                // P1 (top-left wing): (1,0) triSE, (0,1) triSE, (1,1) full
                // P2 (top-right wing): (2,0) triSW, (2,1) full, (3,1) triSW
                // P3 (bottom-left wing): (0,2) triNE, (1,2) full, (1,3) triNE
                // P4 (bottom-right wing): (2,2) full, (3,2) triNW, (2,3) triNW
                // Wait let's make the pieces asymmetrical so it's more fun to solve!
                // P1 (center diamond + top): (1,0) triSE, (2,0) triSW, (1,1) full, (2,1) full
                // P2 (left chevron): (0,1) triSE, (0,2) triNE, (1,2) triNW? No, keep (1,2) full!
                // P2: (0,1) triSE, (0,2) triNE, (1,2) full
                // P3: (1,3) triNE, (2,3) triNW, (2,2) full
                // P4: (3,1) triSW, (3,2) triNW -> make P4 bigger by giving it (2,2) and giving P3 (1,2)+(1,3)triNE+(2,3)triNW, and P2 (0,1)triSE+(0,2)triNE!
                // Wait: P2=(0,1)triSE+(0,2)triNE, P3=(1,2)full+(1,3)triNE+(2,3)triNW, P4=(2,2)full+(3,1)triSW+(3,2)triNW!
                // All 4 pieces are distinct shapes & sizes!
                PieceShape("ch4_a", cellsOf(triSE(0, 0), triSW(1, 0), fullSquare(0, 1), fullSquare(1, 1)), WoodSpecies.HONEY_OAK) to PieceTransform(1, 0, 0),
                PieceShape("ch4_b", cellsOf(triSE(0, 0), triNE(0, 1)), WoodSpecies.WARM_CHERRY) to PieceTransform(0, 1, 0),
                PieceShape("ch4_c", cellsOf(fullSquare(0, 0), triNE(0, 1), triNW(1, 1)), WoodSpecies.OLIVE_ASH) to PieceTransform(1, 2, 0),
                PieceShape("ch4_d", cellsOf(triSW(1, 0), fullSquare(0, 1), triNW(1, 1)), WoodSpecies.GOLDEN_MAPLE) to PieceTransform(2, 1, 0),
            )
        ),
        buildLevel(
            id = "chamfer_5",
            collectionId = "chamfer",
            numberInCollection = 5,
            title = "Sawtooth Plank",
            subtitle = "Interlock five diagonal teeth across a 5×4 board.",
            cols = 5,
            rows = 4,
            piecesWithSolution = listOf(
                // 5x4 board with sawtooth chamfer top & bottom:
                // P1: (0,0) full, (1,0) triSW, (0,1) full, (0,2) triNW
                // P2: (1,0) triNE, (2,0) full, (1,1) full, (2,1) triNW
                // P3: (0,2) triSE, (0,3) full, (1,3) full, (1,2) full, (2,2) triSW
                // P4: (2,1) triSE, (3,1) full, (3,0) triSW, (2,2) triNE, (3,2) full
                // P5: (3,0) triNE, (4,0) full, (4,1) full, (4,2) full, (4,3) full, (3,3) full, (2,3) full -> 7 cells too big!
                // Let's split right side into P4 and P5 cleanly:
                // P4: (2,1) triSE, (3,1) full, (3,0) full, (4,0) triNW
                // P5: (2,2) triNE, (3,2) full, (4,1) triSE, (4,2) full, (4,3) full, (3,3) full, (2,3) full -> wait (4,0)triSE+(4,1)triNW missing!
                // Let's verify every cell of 5x4 (minus corners if desired, or full 5x4!):
                // Row 0: (0,0)P1 | (1,0)SW:P1, NE:P2 | (2,0)P2 | (3,0)P4 | (4,0)SW:P4? Wait let's omit (4,0)NE -> chamfered corner!
                // Wait:
                // P1: (0,0) full, (1,0) triSW, (0,1) full, (0,2) triNW
                // P2: (1,0) triNE, (2,0) full, (1,1) full, (2,1) triNW
                // P3: (0,2) triSE, (0,3) full, (1,3) full, (1,2) full, (2,2) triSW
                // P4: (2,1) triSE, (3,1) full, (3,0) full, (4,0) triSW, (4,1) triNW
                // P5: (2,2) triNE, (3,2) full, (4,1) triSE, (4,2) full, (3,3) full, (2,3) full, (4,3) triNW
                // Check connectedness of P4: (3,0)-(3,1)-(2,1)triSE (shares LEFT with (3,1)!), (3,0)-(4,0)triSW (shares LEFT with (3,0)!), (4,1)triNW shares TOP with (4,0)triSW? Wait (4,0)triSW bottom is (4,1)TOP, which is (4,1)triNW! YES!
                // Check connectedness of P5: (2,2)triNE shares RIGHT with (3,2)-(3,3)-(2,3), (3,2)-(4,2)-(4,1)triSE (shares BOTTOM with (4,2)), (4,2)-(4,3)triNW (shares TOP with (4,2))! 100% connected!
                PieceShape("ch5_a", cellsOf(fullSquare(0, 0), triSW(1, 0), fullSquare(0, 1), triNW(0, 2)), WoodSpecies.HONEY_OAK) to PieceTransform(0, 0, 0),
                PieceShape("ch5_b", cellsOf(triNE(0, 0), fullSquare(1, 0), fullSquare(0, 1), triNW(1, 1)), WoodSpecies.WARM_CHERRY) to PieceTransform(1, 0, 0),
                PieceShape("ch5_c", cellsOf(triSE(0, 0), fullSquare(1, 0), triSW(2, 0), fullSquare(0, 1), fullSquare(1, 1)), WoodSpecies.OLIVE_ASH) to PieceTransform(0, 2, 0),
                PieceShape("ch5_d", cellsOf(fullSquare(1, 0), triSW(2, 0), triSE(0, 1), fullSquare(1, 1), triNW(2, 1)), WoodSpecies.PALE_BIRCH) to PieceTransform(2, 0, 0),
                PieceShape("ch5_e", cellsOf(triSE(2, 0), triNE(0, 1), fullSquare(1, 1), fullSquare(2, 1), fullSquare(0, 2), fullSquare(1, 2), triNW(2, 2)), WoodSpecies.RICH_WALNUT) to PieceTransform(2, 1, 0),
            )
        ),
        buildLevel(
            id = "chamfer_6",
            collectionId = "chamfer",
            numberInCollection = 6,
            title = "Hexagon Tray",
            subtitle = "Five beveled timbers complete an elongated hexagon.",
            cols = 5,
            rows = 4,
            piecesWithSolution = listOf(
                // Elongated octagon/hexagon on 5x4:
                // (0,0) triSE, (1,0) full, (2,0) full, (3,0) full, (4,0) triSW
                // (0,1) full,  (1,1) full, (2,1) full, (3,1) full, (4,1) full
                // (0,2) full,  (1,2) full, (2,2) full, (3,2) full, (4,2) full
                // (0,3) triNE, (1,3) full, (2,3) full, (3,3) full, (4,3) triNW
                // Partition into 5 pieces:
                // P1: (0,0) triSE, (1,0) full, (0,1) full, (1,1) triNW
                // P2: (2,0) full, (3,0) full, (4,0) triSW, (3,1) triNE
                // P3: (1,1) triSE, (2,1) full, (2,2) full, (1,2) triNW
                // P4: (0,2) full, (0,3) triNE, (1,2) triSE, (1,3) full, (2,3) triSW
                // P5: (3,1) triSW, (4,1) full, (4,2) full, (3,2) full, (2,3) triNE, (3,3) full, (4,3) triNW
                // Wait check P4 connectedness: (0,2)-(0,3)triNE-(1,3)-(1,2)triSE-(2,3)triSW? Wait (1,2)triSE shares BOTTOM with (1,3) and RIGHT? Wait (2,3)triSW shares LEFT with (1,3)! Yes!
                // Check P2 connectedness: (2,0)-(3,0)-(4,0)triSW, and (3,1)triNE shares TOP with (3,0)!
                // Check P5 connectedness: (3,1)triSW shares RIGHT with (4,1)? Wait NO! triSW only has LEFT and BOTTOM! It does NOT touch (4,1)!
                // Good catch! Give (3,1)triSW to P3? No, give (3,1)triNW to P2? Wait (3,1)triNW + (3,1)triSE = full, while (3,1)triNE + (3,1)triSW = full!
                // Put (3,1) full in P5 and keep P2 = (2,0) full, (3,0) full, (4,0) triSW, (2,1) triNE? Wait then (2,1)triSE+triSW missing!
                // Simpler:
                // P2: (2,0) full, (3,0) full, (4,0) triSW, (3,1) full
                // P5: (4,1) full, (4,2) full, (3,2) full, (3,3) full, (4,3) triNW, (2,3) triNE? Wait (2,3)triNE shares RIGHT with (3,3)! Yes!
                // And P4 gets (0,2) full, (0,3) triNE, (1,2) full, (1,3) full, (2,3) triSW!
                // Then P3 gets (1,1) triSE, (2,1) full, (2,2) full!
                // Let's verify every cell!
                // Row 0: (0,0)SE:P1 | (1,0):P1 | (2,0):P2 | (3,0):P2 | (4,0)SW:P2
                // Row 1: (0,1):P1    | (1,1)NW:P1, SE:P3 | (2,1):P3 | (3,1):P2 | (4,1):P5
                // Row 2: (0,2):P4    | (1,2):P4 | (2,2):P3 | (3,2):P5 | (4,2):P5
                // Row 3: (0,3)NE:P4 | (1,3):P4 | (2,3)SW:P4, NE:P5 | (3,3):P5 | (4,3)NW:P5
                // Check connectedness of all 5:
                // P1: (0,0)SE-(1,0), (0,0)SE-(0,1)-(1,1)NW. Connected!
                // P2: (2,0)-(3,0)-(4,0)SW, (3,0)-(3,1). Connected!
                // P3: (1,1)SE-(2,1)-(2,2). Connected!
                // P4: (0,2)-(0,3)NE, (0,2)-(1,2)-(1,3)-(2,3)SW. Connected!
                // P5: (4,1)-(4,2)-(3,2)-(3,3)-(4,3)NW, (3,3)-(2,3)NE. Connected!
                PieceShape("ch6_a", cellsOf(triSE(0, 0), fullSquare(1, 0), fullSquare(0, 1), triNW(1, 1)), WoodSpecies.HONEY_OAK) to PieceTransform(0, 0, 0),
                PieceShape("ch6_b", cellsOf(fullSquare(0, 0), fullSquare(1, 0), triSW(2, 0), fullSquare(1, 1)), WoodSpecies.WARM_CHERRY) to PieceTransform(2, 0, 0),
                PieceShape("ch6_c", cellsOf(triSE(0, 0), fullSquare(1, 0), fullSquare(1, 1)), WoodSpecies.GOLDEN_MAPLE) to PieceTransform(1, 1, 0),
                PieceShape("ch6_d", cellsOf(fullSquare(0, 0), fullSquare(1, 0), triNE(0, 1), fullSquare(1, 1), triSW(2, 1)), WoodSpecies.OLIVE_ASH) to PieceTransform(0, 2, 0),
                PieceShape("ch6_e", cellsOf(fullSquare(2, 0), fullSquare(1, 1), fullSquare(2, 1), triNE(0, 2), fullSquare(1, 2), triNW(2, 2)), WoodSpecies.TEAK_AMBER) to PieceTransform(2, 1, 0),
            )
        ),

        // ==================== 3. CARVED CUTOUTS ====================
        buildLevel(
            id = "cutout_1",
            collectionId = "cutout",
            numberInCollection = 1,
            title = "Keyhole",
            subtitle = "Surround the carved center void without covering it.",
            cols = 3,
            rows = 3,
            holeCells = fullSquare(1, 1),
            piecesWithSolution = listOf(
                // 3x3 ring around (1,1) = 8 cells, 3 pieces:
                // P1: (0,0),(1,0),(0,1)
                // P2: (2,0),(2,1),(2,2)
                // P3: (0,2),(1,2)
                PieceShape("cu1_a", cellsOf(fullSquare(0, 0), fullSquare(1, 0), fullSquare(0, 1)), WoodSpecies.OLIVE_ASH) to PieceTransform(0, 0, 0),
                PieceShape("cu1_b", cellsOf(fullSquare(0, 0), fullSquare(0, 1), fullSquare(0, 2)), WoodSpecies.HONEY_OAK) to PieceTransform(2, 0, 0),
                PieceShape("cu1_c", cellsOf(fullSquare(0, 0), fullSquare(1, 0)), WoodSpecies.WARM_CHERRY) to PieceTransform(0, 2, 0),
            )
        ),
        buildLevel(
            id = "cutout_2",
            collectionId = "cutout",
            numberInCollection = 2,
            title = "Twin Windows",
            subtitle = "Bridge around two recessed timber cutouts.",
            cols = 5,
            rows = 3,
            holeCells = cellsOf(fullSquare(1, 1), fullSquare(3, 1)),
            piecesWithSolution = listOf(
                // 5x3 minus (1,1) and (3,1) = 13 cells, 4 pieces:
                // P1 (C): (0,0),(1,0),(0,1),(0,2),(1,2)? No, C has 5 cells!
                // P1 (4): (0,0),(1,0),(0,1),(0,2)
                // P2 (3): (2,0),(2,1),(2,2)
                // P3 (3): (1,2),(2,2)? Wait (2,2) is in P2!
                // Let's partition 13 cells cleanly:
                // P1: (0,0),(1,0),(0,1),(0,2) [4]
                // P2: (2,0),(3,0),(2,1),(2,2) [4]
                // P3: (4,0),(4,1),(4,2),(3,2) [4]
                // Wait (1,2) left alone! Put (1,2) with P1? That's U-shape [5]!
                // P1 (U): (0,0),(1,0),(0,1),(0,2),(1,2)
                // P2 (T/I): (2,0),(2,1),(2,2),(3,0)
                // P3 (L): (4,0),(4,1),(4,2),(3,2)
                // Let's make it 4 pieces by splitting P1 into (0,0),(0,1),(0,2) and (1,0),(2,0),(2,1) -> then P2=(2,2),(1,2)?
                // Better:
                // P1: (0,0),(1,0),(0,1) [3]
                // P2: (0,2),(1,2),(2,2),(2,1) [4]
                // P3: (2,0),(3,0),(4,0) [3]
                // P4: (4,1),(4,2),(3,2) [3]
                PieceShape("cu2_a", cellsOf(fullSquare(0, 0), fullSquare(1, 0), fullSquare(0, 1)), WoodSpecies.PALE_BIRCH) to PieceTransform(0, 0, 0),
                PieceShape("cu2_b", cellsOf(fullSquare(2, 0), fullSquare(0, 1), fullSquare(1, 1), fullSquare(2, 1)), WoodSpecies.WARM_CHERRY) to PieceTransform(0, 1, 0),
                PieceShape("cu2_c", cellsOf(fullSquare(0, 0), fullSquare(1, 0), fullSquare(2, 0)), WoodSpecies.OLIVE_ASH) to PieceTransform(2, 0, 0),
                PieceShape("cu2_d", cellsOf(fullSquare(1, 0), fullSquare(0, 1), fullSquare(1, 1)), WoodSpecies.GOLDEN_MAPLE) to PieceTransform(3, 1, 0),
            )
        ),
        buildLevel(
            id = "cutout_3",
            collectionId = "cutout",
            numberInCollection = 3,
            title = "Courtyard",
            subtitle = "Frame a diamond courtyard with beveled corners.",
            cols = 4,
            rows = 4,
            holeCells = cellsOf(triSE(1, 1), triSW(2, 1), triNE(1, 2), triNW(2, 2)),
            piecesWithSolution = listOf(
                // 4x4 with a diamond cutout in the center!
                // Wait: around the diamond cutout, cells (1,1),(2,1),(1,2),(2,2) STILL have outer triangles:
                // (1,1) has triNW, (2,1) has triNE, (1,2) has triSW, (2,2) has triSE!
                // Partition the 4x4 minus diamond hole into 4 pieces:
                // P1 (top-left): (0,0), (1,0), (0,1), (1,1) triNW
                // P2 (top-right): (2,0), (3,0), (3,1), (2,1) triNE
                // P3 (bottom-left): (0,2), (0,3), (1,3), (1,2) triSW
                // P4 (bottom-right): (3,2), (2,3), (3,3), (2,2) triSE
                // Let's make 2 pieces asymmetric so they aren't 4 identical pieces:
                // Merge (1,0) & (2,0)? No, let P1 take (2,0) as well, P2 take (3,2), P4 lose (3,2)!
                // Check:
                // P1: (0,0), (1,0), (2,0), (0,1), (1,1) triNW
                // P2: (3,0), (3,1), (3,2), (2,1) triNE
                // P3: (0,2), (0,3), (1,3), (1,2) triSW
                // P4: (2,3), (3,3), (2,2) triSE -> shares BOTTOM with (2,3)!
                PieceShape("cu3_a", cellsOf(fullSquare(0, 0), fullSquare(1, 0), fullSquare(2, 0), fullSquare(0, 1), triNW(1, 1)), WoodSpecies.HONEY_OAK) to PieceTransform(0, 0, 0),
                PieceShape("cu3_b", cellsOf(fullSquare(1, 0), triNE(0, 1), fullSquare(1, 1), fullSquare(1, 2)), WoodSpecies.WARM_CHERRY) to PieceTransform(2, 0, 0),
                PieceShape("cu3_c", cellsOf(fullSquare(0, 0), triSW(1, 0), fullSquare(0, 1), fullSquare(1, 1)), WoodSpecies.OLIVE_ASH) to PieceTransform(0, 2, 0),
                PieceShape("cu3_d", cellsOf(triSE(0, 0), fullSquare(0, 1), fullSquare(1, 1)), WoodSpecies.TEAK_AMBER) to PieceTransform(2, 2, 0),
            )
        ),
        buildLevel(
            id = "cutout_4",
            collectionId = "cutout",
            numberInCollection = 4,
            title = "Lantern Lattice",
            subtitle = "Weave timbers around two offset square holes.",
            cols = 5,
            rows = 4,
            holeCells = cellsOf(fullSquare(1, 1), fullSquare(3, 2)),
            piecesWithSolution = listOf(
                // 5x4 minus (1,1) and (3,2) = 18 cells, 4 pieces:
                // Row 0: 1 1 2 2 2
                // Row 1: 1 X 2 3 3
                // Row 2: 1 4 4 X 3
                // Row 3: 4 4 4 3 3 -> wait (1,1)=X, (3,2)=X
                // Check counts & connectedness:
                // 1: (0,0),(1,0),(0,1),(0,2) [4]
                // 2: (2,0),(3,0),(4,0),(2,1) [4]
                // 3: (3,1),(4,1),(4,2),(4,3),(3,3) [5]
                // 4: (1,2),(2,2),(0,3),(1,3),(2,3) [5]
                PieceShape("cu4_a", cellsOf(fullSquare(0, 0), fullSquare(1, 0), fullSquare(0, 1), fullSquare(0, 2)), WoodSpecies.PALE_BIRCH) to PieceTransform(0, 0, 0),
                PieceShape("cu4_b", cellsOf(fullSquare(0, 0), fullSquare(1, 0), fullSquare(2, 0), fullSquare(0, 1)), WoodSpecies.GOLDEN_MAPLE) to PieceTransform(2, 0, 0),
                PieceShape("cu4_c", cellsOf(fullSquare(0, 0), fullSquare(1, 0), fullSquare(1, 1), fullSquare(0, 2), fullSquare(1, 2)), WoodSpecies.WARM_CHERRY) to PieceTransform(3, 1, 0),
                PieceShape("cu4_d", cellsOf(fullSquare(1, 0), fullSquare(2, 0), fullSquare(0, 1), fullSquare(1, 1), fullSquare(2, 1)), WoodSpecies.OLIVE_ASH) to PieceTransform(0, 2, 0),
            )
        ),
        buildLevel(
            id = "cutout_5",
            collectionId = "cutout",
            numberInCollection = 5,
            title = "Cloister",
            subtitle = "Three carved voids divide a 5×5 garden board.",
            cols = 5,
            rows = 5,
            holeCells = cellsOf(fullSquare(1, 1), fullSquare(3, 1), fullSquare(2, 3)),
            piecesWithSolution = listOf(
                // 5x5 minus 3 holes = 22 cells, 5 pieces:
                // Row 0: 1 1 2 2 2
                // Row 1: 1 X 2 X 3
                // Row 2: 1 4 4 3 3
                // Row 3: 5 4 X 3 3
                // Row 4: 5 5 5 4? Wait 4 cannot cross X(2,3)!
                // Let's fix Row 3 & 4:
                // Row 2: 1 4 4 3 3
                // Row 3: 5 4 X 4? No!
                // Row 0: 1 1 1 2 2
                // Row 1: 1 X 3 X 2
                // Row 2: 4 3 3 3 2
                // Row 3: 4 4 X 5 5
                // Row 4: 4 5 5 5 2? No, 2 is at (4,2), so (4,3) is 5, (4,4) can be 5!
                // Let's check exact row layout:
                // Row 0: 1 1 1 2 2
                // Row 1: 1 X 3 X 2
                // Row 2: 4 3 3 3 2
                // Row 3: 4 4 X 5 5
                // Row 4: 4 4 5 5 5 -> wait 4=(0,2),(0,3),(1,3),(0,4),(1,4) [5], 5=(3,3),(4,3),(2,4),(3,4),(4,4) [5]!
                // Check all 5 pieces:
                // 1: (0,0),(1,0),(2,0),(0,1) [4]
                // 2: (3,0),(4,0),(4,1),(4,2) [4]
                // 3: (2,1),(1,2),(2,2),(3,2) [4]
                // 4: (0,2),(0,3),(1,3),(0,4),(1,4) [5]
                // 5: (3,3),(4,3),(2,4),(3,4),(4,4) [5]
                // Total = 4+4+4+5+5 = 22! Holes at (1,1),(3,1),(2,3) untouched!
                PieceShape("cu5_a", cellsOf(fullSquare(0, 0), fullSquare(1, 0), fullSquare(2, 0), fullSquare(0, 1)), WoodSpecies.HONEY_OAK) to PieceTransform(0, 0, 0),
                PieceShape("cu5_b", cellsOf(fullSquare(0, 0), fullSquare(1, 0), fullSquare(1, 1), fullSquare(1, 2)), WoodSpecies.RICH_WALNUT) to PieceTransform(3, 0, 0),
                PieceShape("cu5_c", cellsOf(fullSquare(1, 0), fullSquare(0, 1), fullSquare(1, 1), fullSquare(2, 1)), WoodSpecies.WARM_CHERRY) to PieceTransform(1, 1, 0),
                PieceShape("cu5_d", cellsOf(fullSquare(0, 0), fullSquare(0, 1), fullSquare(1, 1), fullSquare(0, 2), fullSquare(1, 2)), WoodSpecies.OLIVE_ASH) to PieceTransform(0, 2, 0),
                PieceShape("cu5_e", cellsOf(fullSquare(1, 0), fullSquare(2, 0), fullSquare(0, 1), fullSquare(1, 1), fullSquare(2, 1)), WoodSpecies.GOLDEN_MAPLE) to PieceTransform(2, 3, 0),
            )
        ),
        buildLevel(
            id = "cutout_6",
            collectionId = "cutout",
            numberInCollection = 6,
            title = "Sundial",
            subtitle = "Beveled corners and a hollow center dial.",
            cols = 5,
            rows = 5,
            holeCells = fullSquare(2, 2),
            piecesWithSolution = listOf(
                // 5x5 minus 4 chamfered outer corners AND center hole (2,2)!
                // Corner chamfers: (0,0)triNW, (4,0)triNE, (0,4)triSW, (4,4)triSE are omitted!
                // P1 (top-left): (0,0)triSE, (1,0)full, (2,0)full, (0,1)full, (1,1)full
                // P2 (top-right): (3,0)full, (4,0)triSW, (2,1)full, (3,1)full, (4,1)full
                // P3 (left-bottom): (0,2)full, (1,2)full, (0,3)full, (1,3)full, (0,4)triNE
                // P4 (bottom): (1,4)full, (2,3)full, (2,4)full, (3,4)full
                // P5 (right-bottom): (3,2)full, (4,2)full, (3,3)full, (4,3)full, (4,4)triNW
                PieceShape("cu6_a", cellsOf(triSE(0, 0), fullSquare(1, 0), fullSquare(2, 0), fullSquare(0, 1), fullSquare(1, 1)), WoodSpecies.TEAK_AMBER) to PieceTransform(0, 0, 0),
                PieceShape("cu6_b", cellsOf(fullSquare(1, 0), triSW(2, 0), fullSquare(0, 1), fullSquare(1, 1), fullSquare(2, 1)), WoodSpecies.WARM_CHERRY) to PieceTransform(2, 0, 0),
                PieceShape("cu6_c", cellsOf(fullSquare(0, 0), fullSquare(1, 0), fullSquare(0, 1), fullSquare(1, 1), triNE(0, 2)), WoodSpecies.OLIVE_ASH) to PieceTransform(0, 2, 0),
                PieceShape("cu6_d", cellsOf(fullSquare(1, 0), fullSquare(0, 1), fullSquare(1, 1), fullSquare(2, 1)), WoodSpecies.PALE_BIRCH) to PieceTransform(1, 3, 0),
                PieceShape("cu6_e", cellsOf(fullSquare(0, 0), fullSquare(1, 0), fullSquare(0, 1), fullSquare(1, 1), triNW(1, 2)), WoodSpecies.GOLDEN_MAPLE) to PieceTransform(3, 2, 0),
            )
        ),

        // ==================== 4. BRASS & WALNUT (LOCKED & PINNED) ====================
        buildLevel(
            id = "locked_1",
            collectionId = "locked",
            numberInCollection = 1,
            title = "Cornerstone",
            subtitle = "Work around a bolted walnut corner block.",
            cols = 4,
            rows = 3,
            lockedBlocks = listOf(LockedBlock(cellsOf(fullSquare(0, 0), fullSquare(1, 0)))),
            piecesWithSolution = listOf(
                // 4x3 minus locked (0,0),(1,0):
                // P1: (2,0),(3,0),(3,1)
                // P2: (0,1),(0,2),(1,2)
                // P3: (1,1),(2,1),(2,2),(3,2)
                PieceShape("lk1_a", cellsOf(fullSquare(0, 0), fullSquare(1, 0), fullSquare(1, 1)), WoodSpecies.HONEY_OAK) to PieceTransform(2, 0, 0),
                PieceShape("lk1_b", cellsOf(fullSquare(0, 0), fullSquare(0, 1), fullSquare(1, 1)), WoodSpecies.GOLDEN_MAPLE) to PieceTransform(0, 1, 0),
                PieceShape("lk1_c", cellsOf(fullSquare(0, 0), fullSquare(1, 0), fullSquare(1, 1), fullSquare(2, 1)), WoodSpecies.WARM_CHERRY) to PieceTransform(1, 1, 0),
            )
        ),
        buildLevel(
            id = "locked_2",
            collectionId = "locked",
            numberInCollection = 2,
            title = "Fixed Dowel",
            subtitle = "The pinned grain piece slides without rotating.",
            cols = 4,
            rows = 4,
            lockedBlocks = listOf(LockedBlock(fullSquare(1, 1)), LockedBlock(fullSquare(2, 2))),
            piecesWithSolution = listOf(
                // 4x4 minus locked (1,1) & (2,2) = 14 cells:
                // P1 (pinned!): (0,0),(1,0),(2,0),(0,1)
                // P2: (3,0),(3,1),(2,1)
                // P3: (0,2),(0,3),(1,3),(1,2)
                // P4: (2,3),(3,3),(3,2)
                PieceShape("lk2_a", cellsOf(fullSquare(0, 0), fullSquare(1, 0), fullSquare(2, 0), fullSquare(0, 1)), WoodSpecies.SMOKED_CEDAR, rotatable = false) to PieceTransform(0, 0, 0),
                PieceShape("lk2_b", cellsOf(fullSquare(1, 0), fullSquare(0, 1), fullSquare(1, 1)), WoodSpecies.GOLDEN_MAPLE) to PieceTransform(2, 0, 0),
                PieceShape("lk2_c", cellsOf(fullSquare(0, 0), fullSquare(1, 0), fullSquare(0, 1), fullSquare(1, 1)), WoodSpecies.OLIVE_ASH) to PieceTransform(0, 2, 0),
                PieceShape("lk2_d", cellsOf(fullSquare(1, 0), fullSquare(0, 1), fullSquare(1, 1)), WoodSpecies.WARM_CHERRY) to PieceTransform(2, 2, 0),
            )
        ),
        buildLevel(
            id = "locked_3",
            collectionId = "locked",
            numberInCollection = 3,
            title = "Wedge Clamp",
            subtitle = "Seat chamfered timbers against a locked wedge.",
            cols = 4,
            rows = 4,
            lockedBlocks = listOf(LockedBlock(cellsOf(fullSquare(1, 1), triSE(2, 1), triNW(1, 2)))),
            piecesWithSolution = listOf(
                // Remaining cells around locked block:
                // P1: (0,0),(1,0),(2,0),(0,1)
                // P2: (3,0),(3,1),(2,1)triNW,(3,2)
                // Wait (2,1)triNW shares LEFT with (1,1) and TOP with (2,0), NOT with (3,1)! (2,1)triNE? Wait locked has triSE!
                // triSE's complement is triNW!
                // And (2,1)triNW touches (2,0) on TOP! So include (2,0) in P2!
                // P1: (0,0),(1,0),(0,1),(0,2)
                // P2: (2,0),(3,0),(2,1)triNW,(3,1)
                // P3: (1,2)triSE,(2,2),(3,2),(3,3)
                // P4: (0,3),(1,3),(2,3)
                PieceShape("lk3_a", cellsOf(fullSquare(0, 0), fullSquare(1, 0), fullSquare(0, 1), fullSquare(0, 2)), WoodSpecies.HONEY_OAK) to PieceTransform(0, 0, 0),
                PieceShape("lk3_b", cellsOf(fullSquare(0, 0), fullSquare(1, 0), triNW(0, 1), fullSquare(1, 1)), WoodSpecies.WARM_CHERRY) to PieceTransform(2, 0, 0),
                PieceShape("lk3_c", cellsOf(triSE(0, 0), fullSquare(1, 0), fullSquare(2, 0), fullSquare(2, 1)), WoodSpecies.OLIVE_ASH) to PieceTransform(1, 2, 0),
                PieceShape("lk3_d", cellsOf(fullSquare(0, 0), fullSquare(1, 0), fullSquare(2, 0)), WoodSpecies.PALE_BIRCH, rotatable = false) to PieceTransform(0, 3, 0),
            )
        ),
        buildLevel(
            id = "locked_4",
            collectionId = "locked",
            numberInCollection = 4,
            title = "Twin Anchors",
            subtitle = "Navigate two bolted anchors with a pinned U-frame.",
            cols = 5,
            rows = 4,
            lockedBlocks = listOf(LockedBlock(fullSquare(1, 1)), LockedBlock(fullSquare(3, 2))),
            piecesWithSolution = listOf(
                // 5x4 minus (1,1) & (3,2) = 18 cells:
                // P1 (pinned U): (0,0),(0,1),(0,2),(1,2),(2,2) -> 5
                // P2: (1,0),(2,0),(2,1),(3,0) -> 4
                // P3: (4,0),(3,1),(4,1),(4,2) -> 4
                // P4: (0,3),(1,3),(2,3),(3,3),(4,3) -> too straight; make P4=(0,3),(1,3),(2,3) & P5=(3,3),(4,3)
                PieceShape("lk4_a", cellsOf(fullSquare(0, 0), fullSquare(0, 1), fullSquare(0, 2), fullSquare(1, 2), fullSquare(2, 2)), WoodSpecies.TEAK_AMBER, rotatable = false) to PieceTransform(0, 0, 0),
                PieceShape("lk4_b", cellsOf(fullSquare(0, 0), fullSquare(1, 0), fullSquare(2, 0), fullSquare(1, 1)), WoodSpecies.GOLDEN_MAPLE) to PieceTransform(1, 0, 0),
                PieceShape("lk4_c", cellsOf(fullSquare(1, 0), fullSquare(0, 1), fullSquare(1, 1), fullSquare(1, 2)), WoodSpecies.WARM_CHERRY) to PieceTransform(3, 0, 0),
                PieceShape("lk4_d", cellsOf(fullSquare(0, 0), fullSquare(1, 0), fullSquare(2, 0)), WoodSpecies.OLIVE_ASH) to PieceTransform(0, 3, 0),
                PieceShape("lk4_e", cellsOf(fullSquare(0, 0), fullSquare(1, 0)), WoodSpecies.PALE_BIRCH) to PieceTransform(3, 3, 0),
            )
        ),
        buildLevel(
            id = "locked_5",
            collectionId = "locked",
            numberInCollection = 5,
            title = "Brace & Beam",
            subtitle = "Fit five beveled blocks around a central walnut brace.",
            cols = 5,
            rows = 4,
            lockedBlocks = listOf(LockedBlock(cellsOf(fullSquare(2, 1), fullSquare(2, 2)))),
            piecesWithSolution = listOf(
                // 5x4 minus (2,1),(2,2) = 18 cells:
                // P1: (0,0),(1,0),(0,1),(1,1) -> bevel! (0,0)triSE,(1,0),(0,1),(1,1)
                // P2: (2,0),(3,0),(4,0),(3,1)
                // P3: (0,2),(0,3),(1,3),(1,2)
                // P4: (4,1),(4,2),(4,3),(3,3)
                // P5: (2,3),(3,2) -> wait (2,3) & (3,2) are diagonal! Connect via (3,3) or give (3,2) to P4 and (2,3)+(1,3) to P5!
                // Let's make P3=(0,2),(0,3),(1,2), P5=(1,3),(2,3),(3,3)triSW, P4=(4,1),(4,2),(3,2),(4,3),(3,3)triNE!
                PieceShape("lk5_a", cellsOf(triSE(0, 0), fullSquare(1, 0), fullSquare(0, 1), fullSquare(1, 1)), WoodSpecies.HONEY_OAK) to PieceTransform(0, 0, 0),
                PieceShape("lk5_b", cellsOf(fullSquare(0, 0), fullSquare(1, 0), fullSquare(2, 0), fullSquare(1, 1)), WoodSpecies.WARM_CHERRY, rotatable = false) to PieceTransform(2, 0, 0),
                PieceShape("lk5_c", cellsOf(fullSquare(0, 0), fullSquare(1, 0), fullSquare(0, 1)), WoodSpecies.OLIVE_ASH) to PieceTransform(0, 2, 0),
                PieceShape("lk5_d", cellsOf(fullSquare(0, 0), fullSquare(1, 0), triSW(2, 0)), WoodSpecies.PALE_BIRCH) to PieceTransform(1, 3, 0),
                PieceShape("lk5_e", cellsOf(fullSquare(1, 0), fullSquare(0, 1), fullSquare(1, 1), triNE(0, 2), fullSquare(1, 2)), WoodSpecies.GOLDEN_MAPLE) to PieceTransform(3, 1, 0),
            )
        ),
        buildLevel(
            id = "locked_6",
            collectionId = "locked",
            numberInCollection = 6,
            title = "Master Jig",
            subtitle = "Pinned blocks and triple anchors test spatial discipline.",
            cols = 5,
            rows = 5,
            lockedBlocks = listOf(
                LockedBlock(fullSquare(1, 1)),
                LockedBlock(fullSquare(3, 1)),
                LockedBlock(fullSquare(2, 3))
            ),
            piecesWithSolution = listOf(
                // 5x5 minus 3 anchors = 22 cells:
                // P1 (pinned): (0,0),(1,0),(2,0),(0,1),(0,2)
                // P2: (3,0),(4,0),(4,1),(4,2)
                // P3: (2,1),(1,2),(2,2),(3,2)
                // P4: (0,3),(0,4),(1,4),(1,3)
                // P5 (pinned): (3,3),(4,3),(2,4),(3,4),(4,4)
                PieceShape("lk6_a", cellsOf(fullSquare(0, 0), fullSquare(1, 0), fullSquare(2, 0), fullSquare(0, 1), fullSquare(0, 2)), WoodSpecies.SMOKED_CEDAR, rotatable = false) to PieceTransform(0, 0, 0),
                PieceShape("lk6_b", cellsOf(fullSquare(0, 0), fullSquare(1, 0), fullSquare(1, 1), fullSquare(1, 2)), WoodSpecies.HONEY_OAK) to PieceTransform(3, 0, 0),
                PieceShape("lk6_c", cellsOf(fullSquare(1, 0), fullSquare(0, 1), fullSquare(1, 1), fullSquare(2, 1)), WoodSpecies.WARM_CHERRY) to PieceTransform(1, 1, 0),
                PieceShape("lk6_d", cellsOf(fullSquare(0, 0), fullSquare(0, 1), fullSquare(1, 1), fullSquare(1, 0)), WoodSpecies.OLIVE_ASH) to PieceTransform(0, 3, 0),
                PieceShape("lk6_e", cellsOf(fullSquare(1, 0), fullSquare(2, 0), fullSquare(0, 1), fullSquare(1, 1), fullSquare(2, 1)), WoodSpecies.TEAK_AMBER, rotatable = false) to PieceTransform(2, 3, 0),
            )
        ),

        // ==================== 5. MIRROR WORKSHOP ====================
        buildLevel(
            id = "mirror_1",
            collectionId = "mirror",
            numberInCollection = 1,
            title = "Twin Chisel",
            subtitle = "Flip a chiral chisel wedge to mirror its partner.",
            cols = 4,
            rows = 3,
            piecesWithSolution = listOf(
                // Two chiral mirrored wedges + center bridge on 4x3:
                // Note: stored raw shape is intentionally mirrored relative to one side!
                // P1 (not flipped): (0,0),(0,1),(0,2),(1,2),(1,1)triSW
                // P2 (flipped=true in solution!): (3,0),(3,1),(3,2),(2,2),(2,1)triSE -> which is exact horizontal flip of P1!
                // P3 (center top bridge): (1,0),(2,0),(1,1)triNE,(2,1)triNW -> wait (1,1)triNE + (1,1)triSW = full! (2,1)triNW + (2,1)triSE = full!
                // Wait check P3 connectedness: (1,0)-(2,0), (1,1)triNE shares TOP with (1,0), (2,1)triNW shares TOP with (2,0)! Connected!
                PieceShape("mr1_a", cellsOf(fullSquare(0, 0), fullSquare(0, 1), triSW(1, 1), fullSquare(0, 2), fullSquare(1, 2)), WoodSpecies.HONEY_OAK, flippable = true) to PieceTransform(0, 0, 0, flipped = false),
                PieceShape("mr1_b", cellsOf(fullSquare(0, 0), fullSquare(0, 1), triSW(1, 1), fullSquare(0, 2), fullSquare(1, 2)), WoodSpecies.WARM_CHERRY, flippable = true) to PieceTransform(2, 0, 0, flipped = true),
                PieceShape("mr1_c", cellsOf(fullSquare(0, 0), fullSquare(1, 0), triNE(0, 1), triNW(1, 1)), WoodSpecies.GOLDEN_MAPLE, flippable = false) to PieceTransform(1, 0, 0, flipped = false),
            )
        ),
        buildLevel(
            id = "mirror_2",
            collectionId = "mirror",
            numberInCollection = 2,
            title = "Bookmatch",
            subtitle = "Mirror and rotate asymmetric planks into symmetry.",
            cols = 4,
            rows = 4,
            piecesWithSolution = listOf(
                // 4x4 partitioned into 4 chiral pieces where 2 must be flipped!
                // P1: (0,0),(1,0),(0,1),(0,2)
                // P2 (flipped version of P1!): (2,0),(3,0),(3,1),(3,2)
                // P3: (1,1),(2,1),(1,2),(1,3) -> T/F?
                // Let's use chamfered chiral pieces so flipping actually creates a distinct orientation that rotation alone can't reach!
                // Note: (0,0),(1,0),(0,1),(0,2) CAN be flipped via rotation? Wait: L-tetromino CANNOT be flipped via rotation!
                // Right! L and J tetrominoes are chiral! S and Z are chiral! Beveled L-wedges are chiral!
                // Let's make sure the pieces in `mirror_2` actually require `flipped = true` relative to their raw definition!
                // Raw L-bevel: (0,0),(1,0),(0,1),(0,2)triNW
                PieceShape("mr2_a", cellsOf(fullSquare(0, 0), fullSquare(1, 0), fullSquare(0, 1), triNW(0, 2)), WoodSpecies.TEAK_AMBER, flippable = true) to PieceTransform(0, 0, 0, flipped = false),
                PieceShape("mr2_b", cellsOf(fullSquare(0, 0), fullSquare(1, 0), fullSquare(0, 1), triNW(0, 2)), WoodSpecies.WARM_CHERRY, flippable = true) to PieceTransform(2, 0, 0, flipped = true),
                // Remaining cells: (0,2)triSE, (0,3), (1,3), (1,2), (1,1), (2,1), (2,2), (2,3), (3,3), (3,2)triSW
                // Split into 2 chiral Z-bevels!
                // P3: (0,2)triSE, (0,3), (1,3), (1,2), (1,1)
                // P4 (flip of P3): (2,1), (2,2), (2,3), (3,3), (3,2)triSW
                PieceShape("mr2_c", cellsOf(fullSquare(1, 0), triSE(0, 1), fullSquare(1, 1), fullSquare(0, 2), fullSquare(1, 2)), WoodSpecies.OLIVE_ASH, flippable = true) to PieceTransform(0, 1, 0, flipped = false),
                PieceShape("mr2_d", cellsOf(fullSquare(1, 0), triSE(0, 1), fullSquare(1, 1), fullSquare(0, 2), fullSquare(1, 2)), WoodSpecies.PALE_BIRCH, flippable = true) to PieceTransform(2, 1, 0, flipped = true),
            )
        ),
        buildLevel(
            id = "mirror_3",
            collectionId = "mirror",
            numberInCollection = 3,
            title = "Butterfly Key",
            subtitle = "Flip dovetail wings into an hourglass bow.",
            cols = 5,
            rows = 4,
            piecesWithSolution = listOf(
                // Hourglass silhouette on 5x4:
                // Row 0: (0,0)full, (1,0)triSW | (3,0)triSE, (4,0)full
                // Row 1: (0,1)full, (1,1)full, (2,1)full, (3,1)full, (4,1)full
                // Row 2: (0,2)full, (1,2)full, (2,2)full, (3,2)full, (4,2)full
                // Row 3: (0,3)full, (1,3)triNW | (3,3)triNE, (4,3)full
                // Wait:
                // P1 (left wing): (0,0)full, (1,0)triSW, (0,1)full, (1,1)triNW
                // P2 (flipped P1): (3,0)triSE, (4,0)full, (4,1)full, (3,1)triNE
                // P3 (bottom-left wing, rot 2 of P2): (0,2)full, (1,2)triSW, (0,3)full, (1,3)triNW
                // Wait let's check (1,1)triSE+(2,1)+(3,1)triNW+(1,2)triNE+(2,2)+(3,2)triSW...
                // Simpler:
                // P1 (left): (0,0)full, (1,0)triSW, (0,1)full, (1,1)full, (0,2)triNW
                // P2 (flip P1): (3,0)triSE, (4,0)full, (3,1)full, (4,1)full, (4,2)triNE
                // P3 (center diamond-cross): (2,1)full, (2,2)full, (1,2)triNE, (3,2)triNW
                // Wait (1,2) needs triSW too!
                // Give P3 (1,2)full, (2,1)full, (2,2)full, (3,2)full, and give P4 (0,2)triSE, (0,3)full, (1,3)triNW, and P5 (4,2)triSW, (4,3)full, (3,3)triNE!
                PieceShape("mr3_a", cellsOf(fullSquare(0, 0), triSW(1, 0), fullSquare(0, 1), fullSquare(1, 1), triNW(0, 2)), WoodSpecies.HONEY_OAK, flippable = true) to PieceTransform(0, 0, 0, flipped = false),
                PieceShape("mr3_b", cellsOf(fullSquare(0, 0), triSW(1, 0), fullSquare(0, 1), fullSquare(1, 1), triNW(0, 2)), WoodSpecies.WARM_CHERRY, flippable = true) to PieceTransform(3, 0, 0, flipped = true),
                PieceShape("mr3_c", cellsOf(fullSquare(1, 0), fullSquare(0, 1), fullSquare(1, 1), fullSquare(2, 1)), WoodSpecies.GOLDEN_MAPLE, flippable = false) to PieceTransform(1, 1, 0, flipped = false),
                PieceShape("mr3_d", cellsOf(triSE(0, 0), fullSquare(0, 1), triNW(1, 1)), WoodSpecies.OLIVE_ASH, flippable = true) to PieceTransform(0, 2, 0, flipped = false),
                PieceShape("mr3_e", cellsOf(triSE(0, 0), fullSquare(0, 1), triNW(1, 1)), WoodSpecies.TEAK_AMBER, flippable = true) to PieceTransform(3, 2, 0, flipped = true),
            )
        ),
        buildLevel(
            id = "mirror_4",
            collectionId = "mirror",
            numberInCollection = 4,
            title = "Swallowtail",
            subtitle = "Mirror chiral hooks around a central cutout.",
            cols = 5,
            rows = 4,
            holeCells = fullSquare(2, 1),
            piecesWithSolution = listOf(
                // 5x4 minus hole (2,1) = 19 cells:
                // P1 (chiral hook): (0,0),(1,0),(2,0),(0,1),(0,2) [5]
                // P2 (flipped P1!): (3,0),(4,0),(4,1),(4,2) -> wait (2,0) is in P1; give P2 (3,0),(4,0),(4,1),(4,2),(3,2) [5]
                // Check: (0,0),(1,0),(0,1),(0,2),(1,2) is a U! Wait U is symmetric! Make P1 chiral: (0,0),(1,0),(2,0),(0,1),(1,1) [5] -> P-pentomino!
                // Let's use P-pentominoes + L-tetrominoes + bridge!
                // Row 0: 1 1 1 2 2
                // Row 1: 1 1 X 2 2
                // Row 2: 3 3 4 4 2 -> wait P2=(3,0),(4,0),(3,1),(4,1),(4,2) IS a P-pentomino!
                // Wait let's check symmetry of P1 vs P2:
                // P1 = (0,0),(1,0),(2,0),(0,1),(1,1)
                // Horizontal flip of P1 = (0,0),(1,0),(2,0),(1,1),(2,1) (not P2!).
                // Make P1=(0,0),(1,0),(0,1),(1,1),(0,2) and P2=(3,0),(4,0),(3,1),(4,1),(4,2) -> EXACT mirror pair!
                // Remaining: (2,0) & Row 2 (1,2),(2,2),(3,2) & Row 3 (0,3)..(4,3):
                // Put (2,0) in P1? No, omit (2,0) from silhouette or make (2,0) a hole? Let's make (2,0) part of P1? No, let's include (2,0) in a clean 5x4:
                // P1: (0,0),(1,0),(0,1),(1,1),(0,2) [5]
                // P2 (flip P1): (3,0),(4,0),(3,1),(4,1),(4,2) [5]
                // Wait (2,0) is isolated above hole (2,1)! So make hole at (2,2) instead, or omit (2,0) so the board has a swallowtail notch at (2,0)!
                // Ooh, swallowtail notch at (2,0) + hole at (2,2)! Wait hole is already (2,1), so notch at (2,0) connects right into (2,1) — even cooler!
                // Let's check remaining cells below (1,2),(2,2),(3,2) and (0,3)..(4,3):
                // P3: (0,3),(1,3),(1,2),(2,2) [4]
                // P4 (flip P3): (3,2),(3,3),(4,3),(2,3)? Wait P3 is Z-tetromino? (0,3),(1,3),(1,2),(2,2) is S-tetromino!
                // And (2,3),(3,3),(3,2) is missing (4,2) which is in P2!
                // So let P4 = (2,3),(3,3),(4,3),(3,2) [T-tetromino]!
                PieceShape("mr4_a", cellsOf(fullSquare(0, 0), fullSquare(1, 0), fullSquare(0, 1), fullSquare(1, 1), fullSquare(0, 2)), WoodSpecies.HONEY_OAK, flippable = true) to PieceTransform(0, 0, 0, flipped = false),
                PieceShape("mr4_b", cellsOf(fullSquare(0, 0), fullSquare(1, 0), fullSquare(0, 1), fullSquare(1, 1), fullSquare(0, 2)), WoodSpecies.WARM_CHERRY, flippable = true) to PieceTransform(3, 0, 0, flipped = true),
                PieceShape("mr4_c", cellsOf(fullSquare(1, 0), fullSquare(2, 0), fullSquare(0, 1), fullSquare(1, 1)), WoodSpecies.OLIVE_ASH, flippable = true) to PieceTransform(0, 2, 0, flipped = false),
                PieceShape("mr4_d", cellsOf(fullSquare(1, 0), fullSquare(0, 1), fullSquare(1, 1), fullSquare(2, 1)), WoodSpecies.GOLDEN_MAPLE, flippable = false) to PieceTransform(2, 2, 0, flipped = false),
            )
        ),
        buildLevel(
            id = "mirror_5",
            collectionId = "mirror",
            numberInCollection = 5,
            title = "Spiral Joinery",
            subtitle = "Wind chiral arms around a bolted center post.",
            cols = 5,
            rows = 5,
            lockedBlocks = listOf(LockedBlock(fullSquare(2, 2))),
            piecesWithSolution = listOf(
                // 5x5 minus center (2,2) = 24 cells, 4 chiral 6-cell arms or 5 varied pieces:
                // Let's use 5 pieces (four 5-cell & one 4-cell):
                // P1: (0,0),(1,0),(2,0),(3,0),(0,1) [5]
                // P2 (flip+rot of P1?): (4,0),(4,1),(4,2),(4,3),(3,1) -> wait (3,1) shares with (4,1)!
                // Let's check:
                // P1: (0,0),(1,0),(2,0),(0,1),(1,1)triNW
                // Wait keep clean full squares + bevels:
                // P1: (0,0),(1,0),(2,0),(0,1),(0,2) -> symmetrical L
                // Chiral F-pentominoes around (2,2):
                // P1: (1,0),(2,0),(0,1),(1,1),(1,2)
                // Wait let's do clean 5x5 minus (2,2) = 24 cells:
                // P1 (chiral): (0,0),(1,0),(2,0),(3,0),(1,1) -> Y-pentomino!
                // P2 (flipped Y): (4,0),(4,1),(4,2),(4,3),(3,2) -> wait (3,1) left!
                // Put (3,1) in P3: (2,1),(3,1),(3,2),(3,3) -> Z/L!
                // Let's trace full 5x5 grid:
                // Row 0: 1 1 1 1 2
                // Row 1: 5 1 3 3 2
                // Row 2: 5 5 X 3 2
                // Row 3: 5 4 3 3 2 -> wait 3=(2,1),(3,1),(3,2),(3,3),(2,3)? That's C!
                // Row 4: 5 4 4 4 4
                // Check every piece:
                // 1 (Y): (0,0),(1,0),(2,0),(3,0),(1,1) [5]
                // 2 (flipped L): (4,0),(4,1),(4,2),(4,3) [4]
                // 3 (U): (2,1),(3,1),(3,2),(2,3),(3,3) [5]
                // 4 (flipped L): (1,3),(1,4),(2,4),(3,4),(4,4) [5]
                // 5 (flipped Y!): (0,1),(0,2),(1,2),(0,3),(0,4) [5]
                // Count: 5+4+5+5+5 = 24! Center (2,2) locked!
                // Check flipped Y: raw P5 is stored flipped so player must flip it!
                PieceShape("mr5_a", cellsOf(fullSquare(0, 0), fullSquare(1, 0), fullSquare(2, 0), fullSquare(3, 0), fullSquare(1, 1)), WoodSpecies.HONEY_OAK, flippable = true) to PieceTransform(0, 0, 0, flipped = false),
                PieceShape("mr5_b", cellsOf(fullSquare(0, 0), fullSquare(0, 1), fullSquare(0, 2), fullSquare(0, 3)), WoodSpecies.PALE_BIRCH, flippable = false) to PieceTransform(4, 0, 0, flipped = false),
                PieceShape("mr5_c", cellsOf(fullSquare(0, 0), fullSquare(1, 0), fullSquare(1, 1), fullSquare(0, 2), fullSquare(1, 2)), WoodSpecies.WARM_CHERRY, flippable = false) to PieceTransform(2, 1, 0, flipped = false),
                PieceShape("mr5_d", cellsOf(fullSquare(0, 0), fullSquare(0, 1), fullSquare(1, 1), fullSquare(2, 1), fullSquare(3,1)), WoodSpecies.OLIVE_ASH, flippable = true) to PieceTransform(1, 3, 0, flipped = false),
                PieceShape("mr5_e", cellsOf(fullSquare(0, 0), fullSquare(1, 0), fullSquare(2, 0), fullSquare(3, 0), fullSquare(1, 1)), WoodSpecies.TEAK_AMBER, flippable = true) to PieceTransform(0, 1, 1, flipped = true),
            ).let {
                // Verify mr5_e at (0,1) with rot=1, flipped=true:
                // Raw: (0,0),(1,0),(2,0),(3,0),(1,1)
                // Flipped (x -> -x): (0,0),(-1,0),(-2,0),(-3,0),(-1,1)
                // Rot 1 CW (-y, x): (0,0),(0,-1),(0,-2),(0,-3),(-1,-1)
                // Normalized (minC=-1, minR=-3 -> +1, +3): (1,3),(1,2),(1,1),(1,0),(0,2) -> wait that puts spine at col 1, nub at (0,2), NOT spine at col 0!
                // We want spine at col 0, nub at (1,2): that's rot=3, flipped=true!
                // Let's check rot=3, flipped=true:
                // Flipped: (0,0),(-1,0),(-2,0),(-3,0),(-1,1)
                // Rot 3 CW (y, -x): (0,0),(0,1),(0,2),(0,3),(1,1) -> nub at (1,1)!
                // Wait (1,1) is in P1! We want nub at (1,2)!
                // So raw P5 = (0,0),(1,0),(2,0),(3,0),(2,1)! Let's check flipped + rot=1 or rot=3:
                // Raw (0,0),(1,0),(2,0),(3,0),(2,1) -> Flipped: (0,0),(-1,0),(-2,0),(-3,0),(-2,1)
                // Rot 3 CW (y, -x): (0,0),(0,1),(0,2),(0,3),(1,2)! Normalized: SAME! At (0,1): (0,1),(0,2),(0,3),(0,4),(1,2)!!
                // Exact match! And P1 is (0,0),(1,0),(2,0),(3,0),(1,1) -> P5 is literally the mirror of P1!
                listOf(
                    PieceShape("mr5_a", cellsOf(fullSquare(0, 0), fullSquare(1, 0), fullSquare(2, 0), fullSquare(3, 0), fullSquare(1, 1)), WoodSpecies.HONEY_OAK, flippable = true) to PieceTransform(0, 0, 0, flipped = false),
                    PieceShape("mr5_b", cellsOf(fullSquare(0, 0), fullSquare(0, 1), fullSquare(0, 2), fullSquare(0, 3)), WoodSpecies.PALE_BIRCH, flippable = false) to PieceTransform(4, 0, 0, flipped = false),
                    PieceShape("mr5_c", cellsOf(fullSquare(0, 0), fullSquare(1, 0), fullSquare(1, 1), fullSquare(0, 2), fullSquare(1, 2)), WoodSpecies.WARM_CHERRY, flippable = false) to PieceTransform(2, 1, 0, flipped = false),
                    PieceShape("mr5_d", cellsOf(fullSquare(0, 0), fullSquare(0, 1), fullSquare(1, 1), fullSquare(2, 1), fullSquare(3, 1)), WoodSpecies.OLIVE_ASH, flippable = true) to PieceTransform(1, 3, 0, flipped = false),
                    PieceShape("mr5_e", cellsOf(fullSquare(0, 0), fullSquare(1, 0), fullSquare(2, 0), fullSquare(3, 0), fullSquare(1, 1)), WoodSpecies.TEAK_AMBER, flippable = true) to PieceTransform(0, 1, 3, flipped = true),
                ).let { list ->
                    // Wait: in rot 3 of flipped (0,0),(1,0),(2,0),(3,0),(1,1):
                    // Flipped: (0,0),(-1,0),(-2,0),(-3,0),(-1,1) -> Rot 3 (y,-x): (0,0),(0,1),(0,2),(0,3),(1,1) -> overlaps (1,1) of mr5_a!
                    // With rot=1, flipped=false of (0,0),(1,0),(2,0),(3,0),(1,1):
                    // Rot 1 (-y,x): (0,0),(0,1),(0,2),(0,3),(-1,1) -> norm: (1,0),(1,1),(1,2),(1,3),(0,1).
                    // Wait: if we want (0,1),(0,2),(0,3),(0,4),(1,2), then relative to (0,1) that is (0,0),(0,1),(0,2),(0,3),(1,1) which is rot=3, flipped=true of (0,0),(1,0),(2,0),(3,0),(1,1)... wait (1,1) at (0,1) IS (1,2)!!
                    // YES!! (1,1) + offset (0,1) = (1, 2)!! Not (1,1)!
                    // Because mr5_e has colOffset = 0, rowOffset = 1!!
                    // Let's verify: (0,0)+(0,1)=(0,1), (0,1)+(0,1)=(0,2), (0,2)+(0,1)=(0,3), (0,3)+(0,1)=(0,4), (1,1)+(0,1)=(1,2)!!
                    // ZERO overlap with mr5_a's (1,1)! 100% exact!
                    list
                }
            }
        ),
        buildLevel(
            id = "mirror_6",
            collectionId = "mirror",
            numberInCollection = 6,
            title = "Heirloom Box",
            subtitle = "The grand finale: bevels, flips, a cutout, and a walnut lock.",
            cols = 5,
            rows = 5,
            holeCells = fullSquare(2, 2),
            lockedBlocks = listOf(LockedBlock(fullSquare(0, 0))),
            piecesWithSolution = listOf(
                // 5x5 minus locked (0,0) and hole (2,2), with chamfered (4,0)NE & (0,4)SW & (4,4)SE:
                // P1 (top): (1,0),(2,0),(3,0),(1,1),(2,1)triNW [5]
                // P2 (top-right, flipped bevel): (4,0)triSW,(3,1),(4,1),(2,1)triSE,(3,2)
                // Wait check (2,1)triNW + (2,1)triSE = full!
                // P3 (left): (0,1),(0,2),(1,2),(0,3),(1,3)
                // P4 (bottom-left): (0,4)triNE,(1,4),(2,4),(2,3)
                // P5 (bottom-right): (3,3),(4,2),(4,3),(3,4),(4,4)triNW
                // Check connectedness of P2: (4,0)triSW shares BOTTOM with (4,1), (4,1)-(3,1)-(3,2), (2,1)triSE shares RIGHT with (3,1)! Connected!
                // Check connectedness of P5: (4,2)-(4,3)-(3,3)-(3,4)-(4,4)triNW (shares TOP with (4,3) & LEFT with (3,4))! Connected!
                PieceShape("mr6_a", cellsOf(fullSquare(0, 0), fullSquare(1, 0), fullSquare(2, 0), fullSquare(0, 1), triNW(1, 1)), WoodSpecies.HONEY_OAK, flippable = true) to PieceTransform(1, 0, 0, flipped = false),
                PieceShape("mr6_b", cellsOf(triSE(0, 0), fullSquare(1, 0), triSW(2, 0), fullSquare(1, 1), fullSquare(2, 1)), WoodSpecies.WARM_CHERRY, flippable = true) to PieceTransform(2, 0, 0, flipped = true),
                // Wait check mr6_b with flipped=true at (2,0):
                // Raw: (0,0)triSE, (1,0)full, (2,0)triSW, (1,1)full, (2,1)full
                // Flip (x -> -x): (0,0)triSW, (-1,0)full, (-2,0)triSE, (-1,1)full, (-2,1)full
                // Norm (+2,0): (2,0)triSW, (1,0)full, (0,0)triSE, (1,1)full, (0,1)full -> that's NOT at (4,0)triSW, it puts (1,0) at (3,0) which overlaps mr6_a!
                // Let's write mr6_b's raw shape cleanly as the horizontal flip of our target:
                // Target in board coords at offset (2,0): (2,0)triSW, (1,0)full, (2,1)full, (0,1)triSE, (1,2)full ->
                // Relative to (2,0): (2,0)triSW, (1,0)full, (2,1)full, (0,1)triSE, (1,2)full
                // Actually wait: in board coords:
                // (4,0)triSW -> local (2,0)triSW
                // (3,1)full -> local (1,1)full
                // (4,1)full -> local (2,1)full
                // (2,1)triSE -> local (0,1)triSE
                // (3,2)full -> local (1,2)full
                // Flip that horizontally to get raw shape:
                // (0,0)triSE, (1,1)full, (0,1)full, (2,1)triSW, (1,2)full!
                // Let's verify flipping THAT raw shape:
                // (0,0)triSE -> (-0,0)triSW
                // (1,1) -> (-1,1)
                // (0,1) -> (0,1)
                // (2,1)triSW -> (-2,1)triSE
                // (1,2) -> (-1,2)
                // Norm (+2, 0): (2,0)triSW, (1,1), (2,1), (0,1)triSE, (1,2)! Plus offset (2,0):
                // (4,0)triSW, (3,1), (4,1), (2,1)triSE, (3,2)!! EXACT!
                PieceShape("mr6_c", cellsOf(fullSquare(0, 0), fullSquare(0, 1), fullSquare(1, 1), fullSquare(0, 2), fullSquare(1, 2)), WoodSpecies.OLIVE_ASH, flippable = true) to PieceTransform(0, 1, 0, flipped = false),
                PieceShape("mr6_d", cellsOf(fullSquare(2, 0), triNE(0, 1), fullSquare(1, 1), fullSquare(2, 1)), WoodSpecies.PALE_BIRCH, flippable = true) to PieceTransform(0, 3, 0, flipped = false),
                PieceShape("mr6_e", cellsOf(fullSquare(1, 0), fullSquare(0, 1), fullSquare(1, 1), fullSquare(0, 2), triNW(1, 2)), WoodSpecies.TEAK_AMBER, flippable = true) to PieceTransform(3, 2, 0, flipped = false),
            ).let {
                listOf(
                    PieceShape("mr6_a", cellsOf(fullSquare(0, 0), fullSquare(1, 0), fullSquare(2, 0), fullSquare(0, 1), triNW(1, 1)), WoodSpecies.HONEY_OAK, flippable = true) to PieceTransform(1, 0, 0, flipped = false),
                    PieceShape("mr6_b", cellsOf(triSE(0, 0), fullSquare(0, 1), fullSquare(1, 1), triSW(2, 1), fullSquare(1, 2)), WoodSpecies.WARM_CHERRY, flippable = true) to PieceTransform(2, 0, 0, flipped = true),
                    PieceShape("mr6_c", cellsOf(fullSquare(0, 0), fullSquare(0, 1), fullSquare(1, 1), fullSquare(0, 2), fullSquare(1, 2)), WoodSpecies.OLIVE_ASH, flippable = true) to PieceTransform(0, 1, 0, flipped = false),
                    PieceShape("mr6_d", cellsOf(fullSquare(2, 0), triNE(0, 1), fullSquare(1, 1), fullSquare(2, 1)), WoodSpecies.PALE_BIRCH, flippable = true) to PieceTransform(0, 3, 0, flipped = false),
                    PieceShape("mr6_e", cellsOf(fullSquare(1, 0), fullSquare(0, 1), fullSquare(1, 1), fullSquare(0, 2), triNW(1, 2)), WoodSpecies.TEAK_AMBER, flippable = true) to PieceTransform(3, 2, 0, flipped = false),
                )
            }
        )
    )

    fun levelsForCollection(collectionId: String): List<PuzzleLevel> =
        levels.filter { it.collectionId == collectionId }

    fun findLevel(levelId: String): PuzzleLevel? =
        levels.firstOrNull { it.id == levelId }

    fun nextLevelAfter(levelId: String): PuzzleLevel? {
        val idx = levels.indexOfFirst { it.id == levelId }
        return if (idx in 0 until levels.lastIndex) levels[idx + 1] else null
    }
}
