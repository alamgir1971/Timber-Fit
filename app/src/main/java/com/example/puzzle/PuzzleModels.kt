package com.example.puzzle

import androidx.compose.ui.graphics.Color

enum class Quadrant {
    TOP, RIGHT, BOTTOM, LEFT;

    fun rotateCW(): Quadrant = entries[(ordinal + 1) % 4]

    fun flipHorizontal(): Quadrant = when (this) {
        LEFT -> RIGHT
        RIGHT -> LEFT
        TOP -> TOP
        BOTTOM -> BOTTOM
    }
}

data class SubCell(
    val col: Int,
    val row: Int,
    val quadrant: Quadrant
)

enum class WoodSpecies(
    val label: String,
    val fill: Color,
    val highlight: Color,
    val shadow: Color,
    val grain: Color,
) {
    HONEY_OAK(
        label = "Honey Oak",
        fill = Color(0xFFD5924C),
        highlight = Color(0xFFEBB371),
        shadow = Color(0xFF9F6327),
        grain = Color(0xFFBA7836),
    ),
    GOLDEN_MAPLE(
        label = "Golden Maple",
        fill = Color(0xFFE7BA6B),
        highlight = Color(0xFFF6D693),
        shadow = Color(0xFFB8883C),
        grain = Color(0xFFD0A050),
    ),
    WARM_CHERRY(
        label = "Warm Cherry",
        fill = Color(0xFFB96045),
        highlight = Color(0xFFD88164),
        shadow = Color(0xFF833B25),
        grain = Color(0xFF9F4A32),
    ),
    RICH_WALNUT(
        label = "Rich Walnut",
        fill = Color(0xFF7C5138),
        highlight = Color(0xFF9F7054),
        shadow = Color(0xFF533320),
        grain = Color(0xFF66402A),
    ),
    OLIVE_ASH(
        label = "Olive Ash",
        fill = Color(0xFF8B9A63),
        highlight = Color(0xFFABB982),
        shadow = Color(0xFF5D6B3C),
        grain = Color(0xFF74834F),
    ),
    PALE_BIRCH(
        label = "Pale Birch",
        fill = Color(0xFFD9C39E),
        highlight = Color(0xFFEDE0C5),
        shadow = Color(0xFFA89069),
        grain = Color(0xFFC2AB83),
    ),
    SMOKED_CEDAR(
        label = "Smoked Cedar",
        fill = Color(0xFFA86C52),
        highlight = Color(0xFFC88B70),
        shadow = Color(0xFF764530),
        grain = Color(0xFF8F573F),
    ),
    TEAK_AMBER(
        label = "Teak Amber",
        fill = Color(0xFFC77F37),
        highlight = Color(0xFFE29F58),
        shadow = Color(0xFF8F551C),
        grain = Color(0xFFAC6927),
    )
}

data class PieceShape(
    val id: String,
    val cells: Set<SubCell>,
    val species: WoodSpecies,
    val rotatable: Boolean = true,
    val flippable: Boolean = rotatable
)

data class PieceTransform(
    val colOffset: Int,
    val rowOffset: Int,
    val rotationSteps: Int = 0, // 0, 1, 2, 3 (each = 90 deg CW)
    val flipped: Boolean = false
)

data class LockedBlock(
    val cells: Set<SubCell>
)

data class SolutionPlacement(
    val pieceId: String,
    val transform: PieceTransform
)

data class PuzzleCollection(
    val id: String,
    val title: String,
    val description: String,
    val mechanicTag: String,
    val accentSpecies: WoodSpecies
)

data class PuzzleLevel(
    val id: String,
    val collectionId: String,
    val numberInCollection: Int,
    val title: String,
    val subtitle: String,
    val cols: Int,
    val rows: Int,
    val targetCells: Set<SubCell>,
    val holeCells: Set<SubCell>,
    val lockedBlocks: List<LockedBlock>,
    val pieces: List<PieceShape>,
    val solutions: List<SolutionPlacement>,
    val parMoves: Int
)
