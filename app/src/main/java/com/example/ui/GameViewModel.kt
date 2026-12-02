package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.PuzzleProgressRepository
import com.example.puzzle.PieceTransform
import com.example.puzzle.PuzzleCatalog
import com.example.puzzle.PuzzleGeometry
import com.example.puzzle.PuzzleLevel
import com.example.puzzle.SubCell
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class TrayPieceState(
    val pieceId: String,
    val rotationSteps: Int,
    val flipped: Boolean
)

data class PlacedPieceState(
    val pieceId: String,
    val transform: PieceTransform
)

data class MoveSnapshot(
    val trayPieces: List<TrayPieceState>,
    val placedPieces: Map<String, PlacedPieceState>,
    val selectedPieceId: String?
)

data class GameUiState(
    val level: PuzzleLevel,
    val trayPieces: List<TrayPieceState>,
    val placedPieces: Map<String, PlacedPieceState>,
    val selectedPieceId: String?,
    val movesCount: Int,
    val hintsUsedInRun: Int,
    val hintedPieceId: String?,
    val isSolved: Boolean,
    val earnedStars: Int,
    val canUndo: Boolean,
    val feedbackMessage: String?,
    val isSavingProgress: Boolean,
    val syncError: String?
)

class GameViewModel(
    private val repository: PuzzleProgressRepository,
    private val currentUserId: String,
    private val displayName: String,
    initialLevelId: String
) : ViewModel() {

    private val undoStack = ArrayDeque<MoveSnapshot>()
    private val _uiState = MutableStateFlow(createInitialState(PuzzleCatalog.findLevel(initialLevelId) ?: PuzzleCatalog.levels.first()))
    val uiState: StateFlow<GameUiState> = _uiState.asStateFlow()

    private fun createInitialState(level: PuzzleLevel): GameUiState {
        undoStack.clear()
        val tray = level.pieces.mapIndexed { idx, piece ->
            val initialRot = if (piece.rotatable) ((idx % 3) + 1) else 0
            TrayPieceState(
                pieceId = piece.id,
                rotationSteps = initialRot,
                flipped = false
            )
        }
        return GameUiState(
            level = level,
            trayPieces = tray,
            placedPieces = emptyMap(),
            selectedPieceId = tray.firstOrNull()?.pieceId,
            movesCount = 0,
            hintsUsedInRun = 0,
            hintedPieceId = null,
            isSolved = false,
            earnedStars = 0,
            canUndo = false,
            feedbackMessage = null,
            isSavingProgress = false,
            syncError = null
        )
    }

    fun loadLevel(levelId: String) {
        val level = PuzzleCatalog.findLevel(levelId) ?: return
        _uiState.value = createInitialState(level)
    }

    fun selectPiece(pieceId: String?) {
        _uiState.update { it.copy(selectedPieceId = pieceId, feedbackMessage = null) }
    }

    fun rotateSelected() {
        val pieceId = _uiState.value.selectedPieceId ?: return
        rotatePiece(pieceId, clockwise = true)
    }

    fun rotatePiece(pieceId: String, clockwise: Boolean = true): Boolean {
        val state = _uiState.value
        if (state.isSolved) return false
        val piece = state.level.pieces.firstOrNull { it.id == pieceId } ?: return false
        if (!piece.rotatable) {
            _uiState.update { it.copy(selectedPieceId = pieceId, feedbackMessage = "This pinned timber cannot rotate") }
            return false
        }

        val stepDelta = if (clockwise) 1 else 3
        val inTray = state.trayPieces.firstOrNull { it.pieceId == pieceId }
        if (inTray != null) {
            pushUndoSnapshot(state)
            val newRot = (inTray.rotationSteps + stepDelta) % 4
            val updatedTray = state.trayPieces.map {
                if (it.pieceId == pieceId) it.copy(rotationSteps = newRot) else it
            }
            _uiState.update {
                it.copy(
                    trayPieces = updatedTray,
                    selectedPieceId = pieceId,
                    canUndo = undoStack.isNotEmpty(),
                    feedbackMessage = null
                )
            }
            return true
        }

        val placed = state.placedPieces[pieceId] ?: return false
        val newRot = (placed.transform.rotationSteps + stepDelta) % 4
        val otherCells = placedCellsExcluding(state, pieceId)
        val nudged = findNearestValidTransform(
            pieceCells = piece.cells,
            oldTransform = placed.transform,
            newRotationSteps = newRot,
            newFlipped = placed.transform.flipped,
            targetCells = state.level.targetCells,
            otherCells = otherCells
        )
        if (nudged != null) {
            pushUndoSnapshot(state)
            val updatedPlaced = state.placedPieces.toMutableMap().apply {
                put(pieceId, PlacedPieceState(pieceId, nudged))
            }
            val nextMoves = state.movesCount + 1
            applyBoardUpdate(state.copy(selectedPieceId = pieceId), state.trayPieces, updatedPlaced, nextMoves)
            return true
        } else {
            _uiState.update {
                it.copy(
                    selectedPieceId = pieceId,
                    feedbackMessage = "Not enough room to rotate here — move or drag to tray"
                )
            }
            return false
        }
    }

    fun flipSelected() {
        val pieceId = _uiState.value.selectedPieceId ?: return
        flipPiece(pieceId)
    }

    fun flipPiece(pieceId: String): Boolean {
        val state = _uiState.value
        if (state.isSolved) return false
        val piece = state.level.pieces.firstOrNull { it.id == pieceId } ?: return false
        if (!piece.flippable) {
            _uiState.update { it.copy(selectedPieceId = pieceId, feedbackMessage = "This pinned timber cannot flip") }
            return false
        }

        val inTray = state.trayPieces.firstOrNull { it.pieceId == pieceId }
        if (inTray != null) {
            pushUndoSnapshot(state)
            val updatedTray = state.trayPieces.map {
                if (it.pieceId == pieceId) it.copy(flipped = !it.flipped) else it
            }
            _uiState.update {
                it.copy(
                    trayPieces = updatedTray,
                    selectedPieceId = pieceId,
                    canUndo = undoStack.isNotEmpty(),
                    feedbackMessage = null
                )
            }
            return true
        }

        val placed = state.placedPieces[pieceId] ?: return false
        val otherCells = placedCellsExcluding(state, pieceId)
        val nudged = findNearestValidTransform(
            pieceCells = piece.cells,
            oldTransform = placed.transform,
            newRotationSteps = placed.transform.rotationSteps,
            newFlipped = !placed.transform.flipped,
            targetCells = state.level.targetCells,
            otherCells = otherCells
        )
        if (nudged != null) {
            pushUndoSnapshot(state)
            val updatedPlaced = state.placedPieces.toMutableMap().apply {
                put(pieceId, PlacedPieceState(pieceId, nudged))
            }
            val nextMoves = state.movesCount + 1
            applyBoardUpdate(state.copy(selectedPieceId = pieceId), state.trayPieces, updatedPlaced, nextMoves)
            return true
        } else {
            _uiState.update {
                it.copy(
                    selectedPieceId = pieceId,
                    feedbackMessage = "Not enough room to flip here — move or drag to tray"
                )
            }
            return false
        }
    }

    private fun findNearestValidTransform(
        pieceCells: Set<SubCell>,
        oldTransform: PieceTransform,
        newRotationSteps: Int,
        newFlipped: Boolean,
        targetCells: Set<SubCell>,
        otherCells: Set<SubCell>
    ): PieceTransform? {
        val oldPlaced = PuzzleGeometry.placeAt(pieceCells, oldTransform)
        val oldBounds = PuzzleGeometry.boundsOf(oldPlaced)
        val oldCenterX = oldBounds.minCol + oldBounds.width * 0.5f
        val oldCenterY = oldBounds.minRow + oldBounds.height * 0.5f

        val newLocal = PuzzleGeometry.transformLocal(pieceCells, newRotationSteps, newFlipped)
        val newBounds = PuzzleGeometry.boundsOf(newLocal)

        val candidates = ArrayList<Pair<PieceTransform, Float>>(9)
        for (dc in -1..1) {
            for (dr in -1..1) {
                val col = oldTransform.colOffset + dc
                val row = oldTransform.rowOffset + dr
                val t = PieceTransform(col, row, newRotationSteps, newFlipped)
                val newCenterX = col + newBounds.width * 0.5f
                val newCenterY = row + newBounds.height * 0.5f
                val distSq = (newCenterX - oldCenterX) * (newCenterX - oldCenterX) +
                    (newCenterY - oldCenterY) * (newCenterY - oldCenterY)
                // Strongly prefer exact zero offset (dc == 0 && dr == 0) if valid
                val penalty = if (dc == 0 && dr == 0) -100f else distSq
                candidates.add(t to penalty)
            }
        }
        candidates.sortBy { it.second }
        for ((candidate, _) in candidates) {
            val cells = PuzzleGeometry.placeAt(pieceCells, candidate)
            if (PuzzleGeometry.isPlacementValid(cells, targetCells, otherCells)) {
                return candidate
            }
        }
        return null
    }

    fun canPlacePieceAt(pieceId: String, colOffset: Int, rowOffset: Int, rotationSteps: Int, flipped: Boolean): Boolean {
        val state = _uiState.value
        val piece = state.level.pieces.firstOrNull { it.id == pieceId } ?: return false
        val cells = PuzzleGeometry.placeAt(piece.cells, PieceTransform(colOffset, rowOffset, rotationSteps, flipped))
        val otherCells = placedCellsExcluding(state, pieceId)
        return PuzzleGeometry.isPlacementValid(cells, state.level.targetCells, otherCells)
    }

    fun placePieceAt(
        pieceId: String,
        colOffset: Int,
        rowOffset: Int,
        rotationSteps: Int,
        flipped: Boolean,
        keepSelected: Boolean = false
    ): Boolean {
        val state = _uiState.value
        if (state.isSolved) return false
        val piece = state.level.pieces.firstOrNull { it.id == pieceId } ?: return false
        val transform = PieceTransform(colOffset, rowOffset, rotationSteps, flipped)
        val cells = PuzzleGeometry.placeAt(piece.cells, transform)
        val otherCells = placedCellsExcluding(state, pieceId)
        if (!PuzzleGeometry.isPlacementValid(cells, state.level.targetCells, otherCells)) {
            _uiState.update { it.copy(feedbackMessage = "Pieces must stay inside the board without overlapping") }
            return false
        }

        pushUndoSnapshot(state)
        val updatedTray = state.trayPieces.filterNot { it.pieceId == pieceId }
        val updatedPlaced = state.placedPieces.toMutableMap().apply {
            put(pieceId, PlacedPieceState(pieceId, transform))
        }
        val nextMoves = state.movesCount + 1
        val nextSelected = if (keepSelected) pieceId else (updatedTray.firstOrNull()?.pieceId ?: pieceId)
        applyBoardUpdate(state.copy(selectedPieceId = nextSelected), updatedTray, updatedPlaced, nextMoves)
        return true
    }

    fun updateTrayPieceTransform(pieceId: String, rotationSteps: Int, flipped: Boolean) {
        val state = _uiState.value
        if (state.isSolved) return
        val existing = state.trayPieces.firstOrNull { it.pieceId == pieceId } ?: return
        if (existing.rotationSteps == rotationSteps && existing.flipped == flipped) return
        val updatedTray = state.trayPieces.map {
            if (it.pieceId == pieceId) it.copy(rotationSteps = rotationSteps, flipped = flipped) else it
        }
        _uiState.update {
            it.copy(
                trayPieces = updatedTray,
                selectedPieceId = pieceId,
                feedbackMessage = null
            )
        }
    }

    fun returnPieceToTray(
        pieceId: String,
        overrideRotationSteps: Int? = null,
        overrideFlipped: Boolean? = null
    ) {
        val state = _uiState.value
        if (state.isSolved) return
        val placed = state.placedPieces[pieceId] ?: return
        pushUndoSnapshot(state)
        val updatedPlaced = state.placedPieces.toMutableMap().apply { remove(pieceId) }
        val updatedTray = state.trayPieces + TrayPieceState(
            pieceId = pieceId,
            rotationSteps = overrideRotationSteps ?: placed.transform.rotationSteps,
            flipped = overrideFlipped ?: placed.transform.flipped
        )
        _uiState.update {
            it.copy(
                trayPieces = updatedTray,
                placedPieces = updatedPlaced,
                selectedPieceId = pieceId,
                canUndo = undoStack.isNotEmpty(),
                feedbackMessage = null
            )
        }
    }

    fun undo() {
        val state = _uiState.value
        if (state.isSolved || undoStack.isEmpty()) return
        val prev = undoStack.removeLast()
        _uiState.update {
            it.copy(
                trayPieces = prev.trayPieces,
                placedPieces = prev.placedPieces,
                selectedPieceId = prev.selectedPieceId,
                canUndo = undoStack.isNotEmpty(),
                feedbackMessage = null
            )
        }
    }

    fun resetBoard() {
        val level = _uiState.value.level
        _uiState.value = createInitialState(level)
    }

    fun useHint() {
        val state = _uiState.value
        if (state.isSolved) return
        val level = state.level

        // Find a piece not currently in its canonical solution placement
        val targetPlacement = level.solutions.firstOrNull { sol ->
            val current = state.placedPieces[sol.pieceId]
            current == null || !arePlacementsEquivalent(level, sol.pieceId, current.transform, sol.transform)
        } ?: return

        val piece = level.pieces.firstOrNull { it.id == targetPlacement.pieceId } ?: return
        val solCells = PuzzleGeometry.placeAt(piece.cells, targetPlacement.transform)

        pushUndoSnapshot(state)
        // Return any conflicting placed pieces back to tray so the hinted piece fits cleanly
        val updatedPlaced = state.placedPieces.toMutableMap()
        val returnedToTray = ArrayList<TrayPieceState>()
        val iterator = updatedPlaced.entries.iterator()
        while (iterator.hasNext()) {
            val entry = iterator.next()
            if (entry.key == piece.id) {
                iterator.remove()
                continue
            }
            val pShape = level.pieces.first { it.id == entry.key }
            val pCells = PuzzleGeometry.placeAt(pShape.cells, entry.value.transform)
            if (pCells.any { it in solCells }) {
                returnedToTray.add(
                    TrayPieceState(
                        pieceId = entry.key,
                        rotationSteps = entry.value.transform.rotationSteps,
                        flipped = entry.value.transform.flipped
                    )
                )
                iterator.remove()
            }
        }
        updatedPlaced[piece.id] = PlacedPieceState(piece.id, targetPlacement.transform)
        val updatedTray = state.trayPieces.filterNot { it.pieceId == piece.id } + returnedToTray

        val nextHints = state.hintsUsedInRun + 1
        val nextMoves = state.movesCount + 1

        viewModelScope.launch {
            repository.incrementHintsUsed(currentUserId)
        }

        applyBoardUpdate(
            state.copy(
                hintsUsedInRun = nextHints,
                hintedPieceId = piece.id,
                selectedPieceId = updatedTray.firstOrNull()?.pieceId
            ),
            updatedTray,
            updatedPlaced,
            nextMoves
        )
    }

    private fun arePlacementsEquivalent(
        level: PuzzleLevel,
        pieceId: String,
        a: PieceTransform,
        b: PieceTransform
    ): Boolean {
        val shape = level.pieces.firstOrNull { it.id == pieceId } ?: return false
        return PuzzleGeometry.placeAt(shape.cells, a) == PuzzleGeometry.placeAt(shape.cells, b)
    }

    private fun applyBoardUpdate(
        baseState: GameUiState,
        trayPieces: List<TrayPieceState>,
        placedPieces: Map<String, PlacedPieceState>,
        nextMoves: Int
    ) {
        val level = baseState.level
        val placedCellsMap = placedPieces.mapValues { (id, placed) ->
            val shape = level.pieces.first { it.id == id }
            PuzzleGeometry.placeAt(shape.cells, placed.transform)
        }
        val solved = PuzzleGeometry.isBoardSolved(level.targetCells, placedCellsMap)
        val stars = if (solved) computeStars(nextMoves, level.parMoves, baseState.hintsUsedInRun) else 0

        _uiState.value = baseState.copy(
            trayPieces = trayPieces,
            placedPieces = placedPieces,
            movesCount = nextMoves,
            isSolved = solved,
            earnedStars = stars,
            canUndo = undoStack.isNotEmpty(),
            feedbackMessage = null,
            isSavingProgress = solved,
            syncError = null
        )

        if (solved) {
            viewModelScope.launch {
                val res = repository.recordLevelCompletion(
                    userId = currentUserId,
                    levelId = level.id,
                    stars = stars,
                    moves = nextMoves,
                    hintsUsed = baseState.hintsUsedInRun,
                    displayNameFallback = displayName
                )
                _uiState.update { current ->
                    current.copy(
                        isSavingProgress = false,
                        syncError = res.exceptionOrNull()?.localizedMessage
                    )
                }
            }
        }
    }

    private fun computeStars(moves: Int, parMoves: Int, hintsUsed: Int): Int {
        if (hintsUsed >= 2) return 1
        if (hintsUsed == 1) return if (moves <= parMoves + 2) 2 else 1
        return when {
            moves <= parMoves + 1 -> 3
            moves <= parMoves + 4 -> 2
            else -> 1
        }
    }

    private fun pushUndoSnapshot(state: GameUiState) {
        undoStack.addLast(
            MoveSnapshot(
                trayPieces = state.trayPieces,
                placedPieces = state.placedPieces,
                selectedPieceId = state.selectedPieceId
            )
        )
        if (undoStack.size > 40) {
            undoStack.removeFirst()
        }
    }

    private fun placedCellsExcluding(state: GameUiState, excludedPieceId: String): Set<SubCell> {
        val out = HashSet<SubCell>()
        for ((id, placed) in state.placedPieces) {
            if (id == excludedPieceId) continue
            val shape = state.level.pieces.firstOrNull { it.id == id } ?: continue
            out.addAll(PuzzleGeometry.placeAt(shape.cells, placed.transform))
        }
        return out
    }
}
