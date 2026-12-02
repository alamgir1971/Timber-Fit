package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateRotation
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Flip
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RotateRight
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.puzzle.PieceShape
import com.example.puzzle.PieceTransform
import com.example.puzzle.PuzzleCatalog
import com.example.puzzle.PuzzleGeometry
import com.example.puzzle.Quadrant
import com.example.puzzle.SubCell
import com.example.ui.theme.StarGold
import com.example.ui.theme.StarMuted
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.min
import kotlin.math.roundToInt

private data class ActiveDrag(
    val pieceId: String,
    val rotationSteps: Int,
    val flipped: Boolean,
    val pointerRoot: Offset,
    val fromBoard: Boolean
)

private data class BoardMetrics(
    val originInRoot: Offset,
    val cellSizePx: Float,
    val boundsInRoot: Rect
)

@Composable
fun GameScreen(
    state: GameUiState,
    hapticsEnabled: Boolean,
    onBack: () -> Unit,
    onSelectPiece: (String?) -> Unit,
    onRotatePiece: (String, Boolean) -> Boolean,
    onFlipPiece: (String) -> Boolean,
    onReturnToTray: (String, Int?, Boolean?) -> Unit,
    onUpdateTrayTransform: (String, Int, Boolean) -> Unit,
    onCanPlaceAt: (String, Int, Int, Int, Boolean) -> Boolean,
    onPlacePieceAt: (String, Int, Int, Int, Boolean, Boolean) -> Boolean,
    onUndo: () -> Unit,
    onReset: () -> Unit,
    onUseHint: () -> Unit,
    onOpenNextLevel: (String) -> Unit
) {
    BackHandler(onBack = onBack)

    val haptics = LocalHapticFeedback.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val dragLiftPx = with(density) { 54.dp.toPx() }
    val trayListState = rememberLazyListState()

    var activeDrag by remember(state.level.id) { mutableStateOf<ActiveDrag?>(null) }
    var boardMetrics by remember(state.level.id) { mutableStateOf<BoardMetrics?>(null) }
    var gestureBadgeText by remember(state.level.id) { mutableStateOf<String?>(null) }
    var badgeJob by remember(state.level.id) { mutableStateOf<Job?>(null) }

    // Double-tap disambiguation state shared seamlessly across board and tray
    var pendingTapJob by remember(state.level.id) { mutableStateOf<Job?>(null) }
    var pendingTapPieceId by remember(state.level.id) { mutableStateOf<String?>(null) }

    // Subtle tactile pop animation when rotating or flipping a piece
    val dragPulseScale = remember(state.level.id) { Animatable(1f) }
    val selectedPulseScale = remember(state.level.id) { Animatable(1f) }

    val currentState by rememberUpdatedState(state)
    val currentHapticsEnabled by rememberUpdatedState(hapticsEnabled)
    val currentOnSelectPiece by rememberUpdatedState(onSelectPiece)
    val currentOnRotatePiece by rememberUpdatedState(onRotatePiece)
    val currentOnFlipPiece by rememberUpdatedState(onFlipPiece)
    val currentOnReturnToTray by rememberUpdatedState(onReturnToTray)
    val currentOnUpdateTrayTransform by rememberUpdatedState(onUpdateTrayTransform)
    val currentOnPlacePieceAt by rememberUpdatedState(onPlacePieceAt)

    val selectedPiece: PieceShape? = remember(state.level.id, state.selectedPieceId) {
        state.level.pieces.firstOrNull { it.id == state.selectedPieceId }
    }
    val isSelectedPlaced = state.selectedPieceId != null && state.placedPieces.containsKey(state.selectedPieceId)
    val nextLevel = remember(state.level.id) { PuzzleCatalog.nextLevelAfter(state.level.id) }
    val anyFlippable = remember(state.level.id) { state.level.pieces.any { it.flippable } }

    fun triggerHaptic(type: HapticFeedbackType) {
        if (currentHapticsEnabled) {
            haptics.performHapticFeedback(type)
        }
    }

    fun showGestureBadge(label: String, isDragging: Boolean = false) {
        badgeJob?.cancel()
        gestureBadgeText = label
        badgeJob = scope.launch {
            val anim = if (isDragging) dragPulseScale else selectedPulseScale
            anim.snapTo(1.09f)
            anim.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium))
            delay(650L)
            gestureBadgeText = null
        }
    }

    fun rotatePieceWithFeedback(pieceId: String, clockwise: Boolean) {
        if (currentOnRotatePiece(pieceId, clockwise)) {
            triggerHaptic(HapticFeedbackType.TextHandleMove)
            showGestureBadge(if (clockwise) "↻ 90°" else "↺ 90°")
        } else {
            triggerHaptic(HapticFeedbackType.LongPress)
        }
    }

    fun flipPieceWithFeedback(pieceId: String) {
        if (currentOnFlipPiece(pieceId)) {
            triggerHaptic(HapticFeedbackType.TextHandleMove)
            showGestureBadge("⇄ Mirrored")
        } else {
            triggerHaptic(HapticFeedbackType.LongPress)
        }
    }

    fun handlePieceTap(pieceId: String) {
        val piece = currentState.level.pieces.firstOrNull { it.id == pieceId } ?: return
        if (!piece.flippable) {
            pendingTapJob?.cancel()
            pendingTapPieceId = null
            if (currentState.selectedPieceId == pieceId) {
                rotatePieceWithFeedback(pieceId, clockwise = true)
            } else {
                currentOnSelectPiece(pieceId)
                triggerHaptic(HapticFeedbackType.TextHandleMove)
            }
            return
        }

        if (pendingTapPieceId == pieceId && pendingTapJob?.isActive == true) {
            pendingTapJob?.cancel()
            pendingTapPieceId = null
            flipPieceWithFeedback(pieceId)
            return
        }

        pendingTapJob?.cancel()
        pendingTapPieceId = pieceId
        if (currentState.selectedPieceId != pieceId) {
            currentOnSelectPiece(pieceId)
            triggerHaptic(HapticFeedbackType.TextHandleMove)
            pendingTapJob = scope.launch {
                delay(240L)
                pendingTapPieceId = null
            }
        } else {
            pendingTapJob = scope.launch {
                delay(220L)
                pendingTapPieceId = null
                rotatePieceWithFeedback(pieceId, clockwise = true)
            }
        }
    }

    fun rotateActiveDrag(clockwise: Boolean) {
        val drag = activeDrag ?: return
        val piece = currentState.level.pieces.firstOrNull { it.id == drag.pieceId } ?: return
        if (!piece.rotatable) {
            triggerHaptic(HapticFeedbackType.LongPress)
            showGestureBadge("Pinned", isDragging = true)
            return
        }
        val delta = if (clockwise) 1 else 3
        activeDrag = drag.copy(rotationSteps = (drag.rotationSteps + delta) % 4)
        triggerHaptic(HapticFeedbackType.TextHandleMove)
        showGestureBadge(if (clockwise) "↻ 90°" else "↺ 90°", isDragging = true)
    }

    fun flipActiveDrag() {
        val drag = activeDrag ?: return
        val piece = currentState.level.pieces.firstOrNull { it.id == drag.pieceId } ?: return
        if (!piece.flippable) {
            triggerHaptic(HapticFeedbackType.LongPress)
            showGestureBadge("Pinned", isDragging = true)
            return
        }
        activeDrag = drag.copy(flipped = !drag.flipped)
        triggerHaptic(HapticFeedbackType.TextHandleMove)
        showGestureBadge("⇄ Mirrored", isDragging = true)
    }

    fun computeSnapCandidate(drag: ActiveDrag, metrics: BoardMetrics): Pair<Int, Int>? {
        val shape = state.level.pieces.firstOrNull { it.id == drag.pieceId } ?: return null
        val local = PuzzleGeometry.transformLocal(shape.cells, drag.rotationSteps, drag.flipped)
        val bounds = PuzzleGeometry.boundsOf(local)
        val liftedCenter = drag.pointerRoot - Offset(0f, dragLiftPx)

        val expanded = metrics.boundsInRoot.inflate(metrics.cellSizePx * 1.1f)
        if (!expanded.contains(liftedCenter)) return null

        val pieceCenterGridX = (liftedCenter.x - metrics.originInRoot.x) / metrics.cellSizePx
        val pieceCenterGridY = (liftedCenter.y - metrics.originInRoot.y) / metrics.cellSizePx
        val colOffset = (pieceCenterGridX - bounds.width / 2f).roundToInt()
        val rowOffset = (pieceCenterGridY - bounds.height / 2f).roundToInt()
        return colOffset to rowOffset
    }

    val snapCandidate = remember(activeDrag, boardMetrics, state.placedPieces) {
        val drag = activeDrag
        val metrics = boardMetrics
        if (drag != null && metrics != null) {
            computeSnapCandidate(drag, metrics)?.let { (col, row) ->
                val shape = state.level.pieces.first { it.id == drag.pieceId }
                val cells = PuzzleGeometry.placeAt(shape.cells, PieceTransform(col, row, drag.rotationSteps, drag.flipped))
                val valid = onCanPlaceAt(drag.pieceId, col, row, drag.rotationSteps, drag.flipped)
                Triple(col to row, cells, valid)
            }
        } else null
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            containerColor = MaterialTheme.colorScheme.background
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Top Bar
                Row(
                    modifier = Modifier
                        .widthIn(max = 760.dp)
                        .fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = stringResource(R.string.back_to_workshop),
                                tint = MaterialTheme.colorScheme.onBackground
                            )
                        }
                        Column(modifier = Modifier.padding(start = 4.dp)) {
                            Text(
                                text = state.level.title,
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onBackground,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Moves ${state.movesCount} · Par ${state.level.parMoves}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = {
                                onUndo()
                                triggerHaptic(HapticFeedbackType.TextHandleMove)
                            },
                            enabled = state.canUndo && !state.isSolved,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("undo_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Undo,
                                contentDescription = stringResource(R.string.undo_action)
                            )
                        }
                        IconButton(
                            onClick = {
                                onReset()
                                triggerHaptic(HapticFeedbackType.TextHandleMove)
                            },
                            enabled = !state.isSolved && (state.placedPieces.isNotEmpty() || state.movesCount > 0),
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("reset_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = stringResource(R.string.reset_action)
                            )
                        }
                    }
                }

                // Subtitle / Feedback Pill
                Surface(
                    color = if (state.feedbackMessage != null) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(50),
                    modifier = Modifier
                        .padding(vertical = 4.dp)
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(50))
                ) {
                    Text(
                        text = state.feedbackMessage ?: state.level.subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (state.feedbackMessage != null) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                    )
                }

                // Wooden Puzzle Board Area
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(28.dp),
                    tonalElevation = 2.dp,
                    modifier = Modifier
                        .widthIn(max = 640.dp)
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(vertical = 6.dp)
                        .border(1.5.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(28.dp))
                ) {
                    BoxWithConstraints(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(18.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        val densityScope = LocalDensity.current
                        val maxW = with(densityScope) { maxWidth.toPx() }
                        val maxH = with(densityScope) { maxHeight.toPx() }
                        val cellSizePx = remember(maxW, maxH, state.level.cols, state.level.rows) {
                            min(maxW / state.level.cols, maxH / state.level.rows)
                        }
                        val boardW = cellSizePx * state.level.cols
                        val boardH = cellSizePx * state.level.rows
                        val localOx = (maxW - boardW) * 0.5f
                        val localOy = (maxH - boardH) * 0.5f

                        var canvasRootTopLeft by remember(state.level.id) { mutableStateOf(Offset.Zero) }

                        Canvas(
                            modifier = Modifier
                                .fillMaxSize()
                                .onGloballyPositioned { coords ->
                                    val bounds = coords.boundsInRoot()
                                    canvasRootTopLeft = bounds.topLeft
                                    boardMetrics = BoardMetrics(
                                        originInRoot = bounds.topLeft + Offset(localOx, localOy),
                                        cellSizePx = cellSizePx,
                                        boundsInRoot = Rect(
                                            left = bounds.left + localOx,
                                            top = bounds.top + localOy,
                                            right = bounds.left + localOx + boardW,
                                            bottom = bounds.top + localOy + boardH
                                        )
                                    )
                                }
                                .pointerInput(state.level.id, state.isSolved, localOx, localOy, cellSizePx) {
                                    if (state.isSolved) return@pointerInput
                                    val touchSlop = viewConfiguration.touchSlop
                                    awaitEachGesture {
                                        val down = awaitFirstDown(requireUnconsumed = false)
                                        val startPos = down.position
                                        var draggingStarted = false
                                        var multiTouchHandled = false
                                        var accumulatedAngle = 0f
                                        var accumulatedZoom = 1f
                                        var pinchCooldown = false

                                        var secondFingerId: PointerId? = null
                                        var secondFingerDownTime = 0L
                                        var secondFingerStart = Offset.Zero
                                        var secondFingerMoved = false

                                        val liveStateAtDown = currentState
                                        val gridX = (startPos.x - localOx) / cellSizePx
                                        val gridY = (startPos.y - localOy) / cellSizePx
                                        val hitCol = floor(gridX).toInt()
                                        val hitRow = floor(gridY).toInt()
                                        val hitPieceEntry = if (hitCol in 0 until liveStateAtDown.level.cols && hitRow in 0 until liveStateAtDown.level.rows) {
                                            val fx = gridX - hitCol
                                            val fy = gridY - hitRow
                                            val q = hitQuadrant(fx, fy)
                                            val hitCell = SubCell(hitCol, hitRow, q)
                                            liveStateAtDown.placedPieces.entries.firstOrNull { (id, placed) ->
                                                val shape = liveStateAtDown.level.pieces.first { it.id == id }
                                                hitCell in PuzzleGeometry.placeAt(shape.cells, placed.transform)
                                            }
                                        } else null

                                        while (true) {
                                            val event = awaitPointerEvent()
                                            val pressedChanges = event.changes.filter { it.pressed }

                                            if (draggingStarted) {
                                                val primary = event.changes.firstOrNull { it.id == down.id }
                                                if (primary == null || !primary.pressed) {
                                                    val drag = activeDrag
                                                    val metrics = boardMetrics
                                                    if (drag != null && metrics != null) {
                                                        val snap = computeSnapCandidate(drag, metrics)
                                                        if (snap != null && currentOnPlacePieceAt(
                                                                drag.pieceId,
                                                                snap.first,
                                                                snap.second,
                                                                drag.rotationSteps,
                                                                drag.flipped,
                                                                true
                                                            )
                                                        ) {
                                                            triggerHaptic(HapticFeedbackType.LongPress)
                                                        } else {
                                                            currentOnReturnToTray(
                                                                drag.pieceId,
                                                                drag.rotationSteps,
                                                                drag.flipped
                                                            )
                                                            triggerHaptic(HapticFeedbackType.TextHandleMove)
                                                        }
                                                    }
                                                    activeDrag = null
                                                    break
                                                }

                                                activeDrag = activeDrag?.copy(pointerRoot = canvasRootTopLeft + primary.position)
                                                primary.consume()

                                                if (pressedChanges.size >= 2) {
                                                    val second = pressedChanges.firstOrNull { it.id != down.id }
                                                    if (second != null) {
                                                        if (secondFingerId != second.id) {
                                                            secondFingerId = second.id
                                                            secondFingerDownTime = second.uptimeMillis
                                                            secondFingerStart = second.position
                                                            secondFingerMoved = false
                                                            accumulatedAngle = 0f
                                                            accumulatedZoom = 1f
                                                            pinchCooldown = false
                                                        } else if ((second.position - secondFingerStart).getDistance() > touchSlop * 2f) {
                                                            secondFingerMoved = true
                                                        }
                                                    }

                                                    accumulatedAngle += event.calculateRotation()
                                                    accumulatedZoom *= event.calculateZoom()

                                                    if (abs(accumulatedAngle) >= 32f) {
                                                        rotateActiveDrag(clockwise = accumulatedAngle > 0f)
                                                        accumulatedAngle = 0f
                                                        secondFingerMoved = true
                                                    }
                                                    if (!pinchCooldown && (accumulatedZoom <= 0.78f || accumulatedZoom >= 1.28f)) {
                                                        flipActiveDrag()
                                                        pinchCooldown = true
                                                        accumulatedZoom = 1f
                                                        secondFingerMoved = true
                                                    }
                                                    pressedChanges.forEach { it.consume() }
                                                } else if (secondFingerId != null) {
                                                    val liftedSecond = event.changes.firstOrNull { it.id == secondFingerId }
                                                    val elapsed = (liftedSecond?.uptimeMillis ?: 0L) - secondFingerDownTime
                                                    if (!secondFingerMoved && elapsed in 0..280L) {
                                                        rotateActiveDrag(clockwise = true)
                                                    }
                                                    secondFingerId = null
                                                    accumulatedAngle = 0f
                                                    accumulatedZoom = 1f
                                                    pinchCooldown = false
                                                }
                                            } else {
                                                if (pressedChanges.size >= 2) {
                                                    val targetId = hitPieceEntry?.key ?: currentState.selectedPieceId
                                                    if (targetId != null) {
                                                        if (!multiTouchHandled) {
                                                            pendingTapJob?.cancel()
                                                            pendingTapPieceId = null
                                                            multiTouchHandled = true
                                                            accumulatedAngle = 0f
                                                            accumulatedZoom = 1f
                                                            pinchCooldown = false
                                                        }
                                                        accumulatedAngle += event.calculateRotation()
                                                        accumulatedZoom *= event.calculateZoom()

                                                        if (abs(accumulatedAngle) >= 32f) {
                                                            rotatePieceWithFeedback(targetId, clockwise = accumulatedAngle > 0f)
                                                            accumulatedAngle = 0f
                                                        }
                                                        if (!pinchCooldown && (accumulatedZoom <= 0.78f || accumulatedZoom >= 1.28f)) {
                                                            flipPieceWithFeedback(targetId)
                                                            pinchCooldown = true
                                                            accumulatedZoom = 1f
                                                        }
                                                        pressedChanges.forEach { it.consume() }
                                                    }
                                                    continue
                                                } else if (multiTouchHandled) {
                                                    if (pressedChanges.isEmpty()) break
                                                    continue
                                                }

                                                val primary = event.changes.firstOrNull { it.id == down.id } ?: break
                                                if (!primary.pressed) {
                                                    if (hitPieceEntry != null) {
                                                        handlePieceTap(hitPieceEntry.key)
                                                    } else if (currentState.selectedPieceId != null) {
                                                        val trayItem = currentState.trayPieces.firstOrNull {
                                                            it.pieceId == currentState.selectedPieceId
                                                        }
                                                        if (trayItem != null &&
                                                            hitCol in 0 until currentState.level.cols &&
                                                            hitRow in 0 until currentState.level.rows
                                                        ) {
                                                            val shape = currentState.level.pieces.first { it.id == trayItem.pieceId }
                                                            val local = PuzzleGeometry.transformLocal(
                                                                shape.cells,
                                                                trayItem.rotationSteps,
                                                                trayItem.flipped
                                                            )
                                                            val b = PuzzleGeometry.boundsOf(local)
                                                            val targetCol = (gridX - b.width / 2f).roundToInt()
                                                            val targetRow = (gridY - b.height / 2f).roundToInt()
                                                            if (currentOnPlacePieceAt(
                                                                    trayItem.pieceId,
                                                                    targetCol,
                                                                    targetRow,
                                                                    trayItem.rotationSteps,
                                                                    trayItem.flipped,
                                                                    false
                                                                )
                                                            ) {
                                                                triggerHaptic(HapticFeedbackType.LongPress)
                                                            }
                                                        }
                                                    }
                                                    break
                                                } else if (hitPieceEntry != null && (primary.position - startPos).getDistance() > touchSlop) {
                                                    pendingTapJob?.cancel()
                                                    pendingTapPieceId = null
                                                    draggingStarted = true
                                                    val placed = hitPieceEntry.value
                                                    currentOnSelectPiece(placed.pieceId)
                                                    activeDrag = ActiveDrag(
                                                        pieceId = placed.pieceId,
                                                        rotationSteps = placed.transform.rotationSteps,
                                                        flipped = placed.transform.flipped,
                                                        pointerRoot = canvasRootTopLeft + primary.position,
                                                        fromBoard = true
                                                    )
                                                    primary.consume()
                                                    triggerHaptic(HapticFeedbackType.TextHandleMove)
                                                }
                                            }
                                        }
                                    }
                                }
                                .testTag("puzzle_board_canvas")
                        ) {
                            drawBoardGridAndCavities(
                                level = state.level,
                                originX = localOx,
                                originY = localOy,
                                cellSize = cellSizePx
                            )

                            for ((id, placed) in state.placedPieces) {
                                if (activeDrag?.pieceId == id) continue
                                val shape = state.level.pieces.first { it.id == id }
                                val cells = PuzzleGeometry.placeAt(shape.cells, placed.transform)
                                drawWoodenPiece(
                                    cells = cells,
                                    species = shape.species,
                                    originX = localOx,
                                    originY = localOy,
                                    cellSize = cellSizePx,
                                    selected = (state.selectedPieceId == id),
                                    rotatable = shape.rotatable,
                                    flippable = shape.flippable
                                )
                            }

                            if (snapCandidate != null) {
                                val (_, previewCells, isValid) = snapCandidate
                                drawSnapPreview(
                                    cells = previewCells,
                                    originX = localOx,
                                    originY = localOy,
                                    cellSize = cellSizePx,
                                    isValid = isValid
                                )
                            }
                        }

                        // Floating Gesture Feedback Pill inside top of board card
                        androidx.compose.animation.AnimatedVisibility(
                            visible = gestureBadgeText != null,
                            enter = fadeIn() + scaleIn(initialScale = 0.85f),
                            exit = fadeOut() + scaleOut(targetScale = 0.9f),
                            modifier = Modifier.align(Alignment.TopCenter)
                        ) {
                            Surface(
                                color = MaterialTheme.colorScheme.inverseSurface,
                                contentColor = MaterialTheme.colorScheme.inverseOnSurface,
                                shape = RoundedCornerShape(50),
                                tonalElevation = 4.dp,
                                modifier = Modifier.graphicsLayer {
                                    val s = if (activeDrag != null) dragPulseScale.value else selectedPulseScale.value
                                    scaleX = s
                                    scaleY = s
                                }
                            ) {
                                Text(
                                    text = gestureBadgeText.orEmpty(),
                                    style = MaterialTheme.typography.labelLarge,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }

                // Subtle Gesture Hint Line
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .widthIn(max = 640.dp)
                        .fillMaxWidth()
                        .padding(bottom = 4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.TouchApp,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = when {
                            activeDrag != null -> stringResource(R.string.gesture_drag_tip)
                            anyFlippable -> stringResource(R.string.gesture_guide_full)
                            else -> stringResource(R.string.gesture_guide_no_flip)
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Action Controls Row (Rotate, Flip, Hint, To Tray)
                Row(
                    modifier = Modifier
                        .widthIn(max = 640.dp)
                        .fillMaxWidth()
                        .padding(vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilledTonalButton(
                        onClick = {
                            state.selectedPieceId?.let { rotatePieceWithFeedback(it, clockwise = true) }
                        },
                        enabled = !state.isSolved && selectedPiece != null && selectedPiece.rotatable,
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("rotate_button")
                    ) {
                        Icon(
                            imageVector = if (selectedPiece?.rotatable == false) Icons.Rounded.Lock else Icons.Rounded.RotateRight,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.rotate_action),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    if (anyFlippable) {
                        FilledTonalButton(
                            onClick = {
                                state.selectedPieceId?.let { flipPieceWithFeedback(it) }
                            },
                            enabled = !state.isSolved && selectedPiece != null && selectedPiece.flippable,
                            shape = RoundedCornerShape(14.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("flip_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Flip,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.flip_action),
                                maxLines = 1
                            )
                        }
                    }

                    OutlinedButton(
                        onClick = {
                            onUseHint()
                            triggerHaptic(HapticFeedbackType.LongPress)
                        },
                        enabled = !state.isSolved,
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("hint_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Lightbulb,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.hint_action),
                            maxLines = 1
                        )
                    }

                    if (isSelectedPlaced) {
                        OutlinedButton(
                            onClick = {
                                state.selectedPieceId?.let { onReturnToTray(it, null, null) }
                                triggerHaptic(HapticFeedbackType.TextHandleMove)
                            },
                            enabled = !state.isSolved,
                            shape = RoundedCornerShape(14.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("to_tray_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = stringResource(R.string.remove_action),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                // Bottom Wooden Piece Tray
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(24.dp),
                    modifier = Modifier
                        .widthIn(max = 640.dp)
                        .fillMaxWidth()
                        .height(124.dp)
                        .padding(top = 6.dp)
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(24.dp))
                ) {
                    if (state.trayPieces.isEmpty()) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (state.isSolved) {
                                    "Every timber fits cleanly!"
                                } else {
                                    "Drag, tap, double-tap, or pinch any piece on the board"
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(horizontal = 16.dp)
                            )
                        }
                    } else {
                        LazyRow(
                            state = trayListState,
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 11.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(state.trayPieces, key = { it.pieceId }) { trayItem ->
                                val piece = state.level.pieces.first { it.id == trayItem.pieceId }
                                val isSelected = state.selectedPieceId == trayItem.pieceId
                                val isBeingDragged = activeDrag?.pieceId == trayItem.pieceId
                                var itemTopLeft by remember(trayItem.pieceId) { mutableStateOf(Offset.Zero) }

                                Surface(
                                    color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                                    shape = RoundedCornerShape(18.dp),
                                    modifier = Modifier
                                        .size(width = 102.dp, height = 98.dp)
                                        .clip(RoundedCornerShape(18.dp))
                                        .border(
                                            width = if (isSelected) 2.dp else 1.dp,
                                            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                                            shape = RoundedCornerShape(18.dp)
                                        )
                                        .onGloballyPositioned { coords ->
                                            itemTopLeft = coords.boundsInRoot().topLeft
                                        }
                                        .pointerInput(trayItem.pieceId, state.level.id, state.isSolved) {
                                            if (state.isSolved) return@pointerInput
                                            val touchSlop = viewConfiguration.touchSlop
                                            awaitEachGesture {
                                                val down = awaitFirstDown(requireUnconsumed = false)
                                                val startPos = down.position
                                                var draggingStarted = false
                                                var abortedForScroll = false
                                                var multiTouchHandled = false
                                                var accumulatedAngle = 0f
                                                var accumulatedZoom = 1f
                                                var pinchCooldown = false

                                                var secondFingerId: PointerId? = null
                                                var secondFingerDownTime = 0L
                                                var secondFingerStart = Offset.Zero
                                                var secondFingerMoved = false

                                                while (true) {
                                                    val event = awaitPointerEvent()
                                                    val pressedChanges = event.changes.filter { it.pressed }

                                                    if (draggingStarted) {
                                                        val primary = event.changes.firstOrNull { it.id == down.id }
                                                        if (primary == null || !primary.pressed) {
                                                            val drag = activeDrag
                                                            val metrics = boardMetrics
                                                            if (drag != null && metrics != null) {
                                                                val snap = computeSnapCandidate(drag, metrics)
                                                                if (snap != null && currentOnPlacePieceAt(
                                                                        drag.pieceId,
                                                                        snap.first,
                                                                        snap.second,
                                                                        drag.rotationSteps,
                                                                        drag.flipped,
                                                                        false
                                                                    )
                                                                ) {
                                                                    triggerHaptic(HapticFeedbackType.LongPress)
                                                                } else {
                                                                    currentOnUpdateTrayTransform(
                                                                        drag.pieceId,
                                                                        drag.rotationSteps,
                                                                        drag.flipped
                                                                    )
                                                                }
                                                            }
                                                            activeDrag = null
                                                            break
                                                        }

                                                        activeDrag = activeDrag?.copy(pointerRoot = itemTopLeft + primary.position)
                                                        primary.consume()

                                                        if (pressedChanges.size >= 2) {
                                                            val second = pressedChanges.firstOrNull { it.id != down.id }
                                                            if (second != null) {
                                                                if (secondFingerId != second.id) {
                                                                    secondFingerId = second.id
                                                                    secondFingerDownTime = second.uptimeMillis
                                                                    secondFingerStart = second.position
                                                                    secondFingerMoved = false
                                                                    accumulatedAngle = 0f
                                                                    accumulatedZoom = 1f
                                                                    pinchCooldown = false
                                                                } else if ((second.position - secondFingerStart).getDistance() > touchSlop * 2f) {
                                                                    secondFingerMoved = true
                                                                }
                                                            }

                                                            accumulatedAngle += event.calculateRotation()
                                                            accumulatedZoom *= event.calculateZoom()

                                                            if (abs(accumulatedAngle) >= 32f) {
                                                                rotateActiveDrag(clockwise = accumulatedAngle > 0f)
                                                                accumulatedAngle = 0f
                                                                secondFingerMoved = true
                                                            }
                                                            if (!pinchCooldown && (accumulatedZoom <= 0.78f || accumulatedZoom >= 1.28f)) {
                                                                flipActiveDrag()
                                                                pinchCooldown = true
                                                                accumulatedZoom = 1f
                                                                secondFingerMoved = true
                                                            }
                                                            pressedChanges.forEach { it.consume() }
                                                        } else if (secondFingerId != null) {
                                                            val liftedSecond = event.changes.firstOrNull { it.id == secondFingerId }
                                                            val elapsed = (liftedSecond?.uptimeMillis ?: 0L) - secondFingerDownTime
                                                            if (!secondFingerMoved && elapsed in 0..280L) {
                                                                rotateActiveDrag(clockwise = true)
                                                            }
                                                            secondFingerId = null
                                                            accumulatedAngle = 0f
                                                            accumulatedZoom = 1f
                                                            pinchCooldown = false
                                                        }
                                                    } else {
                                                        if (pressedChanges.size >= 2) {
                                                            if (!multiTouchHandled) {
                                                                pendingTapJob?.cancel()
                                                                pendingTapPieceId = null
                                                                multiTouchHandled = true
                                                                accumulatedAngle = 0f
                                                                accumulatedZoom = 1f
                                                                pinchCooldown = false
                                                            }
                                                            accumulatedAngle += event.calculateRotation()
                                                            accumulatedZoom *= event.calculateZoom()

                                                            if (abs(accumulatedAngle) >= 32f) {
                                                                rotatePieceWithFeedback(trayItem.pieceId, clockwise = accumulatedAngle > 0f)
                                                                accumulatedAngle = 0f
                                                            }
                                                            if (!pinchCooldown && (accumulatedZoom <= 0.78f || accumulatedZoom >= 1.28f)) {
                                                                flipPieceWithFeedback(trayItem.pieceId)
                                                                pinchCooldown = true
                                                                accumulatedZoom = 1f
                                                            }
                                                            pressedChanges.forEach { it.consume() }
                                                            continue
                                                        } else if (multiTouchHandled) {
                                                            if (pressedChanges.isEmpty()) break
                                                            continue
                                                        }

                                                        val primary = event.changes.firstOrNull { it.id == down.id } ?: break
                                                        if (!primary.pressed) {
                                                            if (!abortedForScroll) {
                                                                handlePieceTap(trayItem.pieceId)
                                                            }
                                                            break
                                                        } else {
                                                            val delta = primary.position - startPos
                                                            if (!abortedForScroll && delta.getDistance() > touchSlop) {
                                                                val canTrayScroll = trayListState.canScrollForward || trayListState.canScrollBackward
                                                                val isHorizontalScroll = canTrayScroll &&
                                                                    abs(delta.x) > abs(delta.y) * 1.6f &&
                                                                    delta.y > -touchSlop * 0.5f

                                                                if (isHorizontalScroll) {
                                                                    abortedForScroll = true
                                                                } else {
                                                                    val liveTrayItem = currentState.trayPieces.firstOrNull {
                                                                        it.pieceId == trayItem.pieceId
                                                                    } ?: trayItem
                                                                    pendingTapJob?.cancel()
                                                                    pendingTapPieceId = null
                                                                    draggingStarted = true
                                                                    currentOnSelectPiece(trayItem.pieceId)
                                                                    activeDrag = ActiveDrag(
                                                                        pieceId = trayItem.pieceId,
                                                                        rotationSteps = liveTrayItem.rotationSteps,
                                                                        flipped = liveTrayItem.flipped,
                                                                        pointerRoot = itemTopLeft + primary.position,
                                                                        fromBoard = false
                                                                    )
                                                                    primary.consume()
                                                                    triggerHaptic(HapticFeedbackType.TextHandleMove)
                                                                }
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                        .testTag("tray_piece_${trayItem.pieceId}")
                                ) {
                                    Box(modifier = Modifier.fillMaxSize()) {
                                        if (!isBeingDragged) {
                                            PieceThumbnail(
                                                piece = piece,
                                                rotationSteps = trayItem.rotationSteps,
                                                flipped = trayItem.flipped,
                                                selected = isSelected,
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .padding(8.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Full-Screen Floating Drag Overlay (lifted above finger with mid-drag transform pulse)
        val drag = activeDrag
        val metrics = boardMetrics
        if (drag != null && metrics != null) {
            val shape = state.level.pieces.firstOrNull { it.id == drag.pieceId }
            if (shape != null) {
                val localCells = PuzzleGeometry.transformLocal(shape.cells, drag.rotationSteps, drag.flipped)
                val bounds = PuzzleGeometry.boundsOf(localCells)
                val liftedCenter = drag.pointerRoot - Offset(0f, dragLiftPx)
                val pulse = dragPulseScale.value
                val scaledCellSize = metrics.cellSizePx * pulse
                val originX = liftedCenter.x - (bounds.width * scaledCellSize) * 0.5f
                val originY = liftedCenter.y - (bounds.height * scaledCellSize) * 0.5f

                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawWoodenPiece(
                        cells = localCells,
                        species = shape.species,
                        originX = originX,
                        originY = originY,
                        cellSize = scaledCellSize,
                        selected = true,
                        alpha = 0.94f,
                        elevatedShadow = true,
                        rotatable = shape.rotatable,
                        flippable = shape.flippable
                    )
                }
            }
        }

        // Victory Celebration Overlay
        AnimatedVisibility(
            visible = state.isSolved,
            enter = fadeIn() + scaleIn(initialScale = 0.92f),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0x991C120B))
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(28.dp),
                    tonalElevation = 6.dp,
                    modifier = Modifier
                        .widthIn(max = 420.dp)
                        .fillMaxWidth()
                        .border(1.5.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(28.dp))
                ) {
                    Column(
                        modifier = Modifier.padding(26.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            for (i in 1..3) {
                                Icon(
                                    imageVector = Icons.Rounded.Star,
                                    contentDescription = null,
                                    tint = if (i <= state.earnedStars) StarGold else StarMuted.copy(alpha = 0.45f),
                                    modifier = Modifier.size(if (i == 2) 48.dp else 38.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        Text(
                            text = stringResource(R.string.level_complete),
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )

                        Spacer(modifier = Modifier.height(6.dp))

                        Text(
                            text = "${state.level.title} solved in ${state.movesCount} moves (Par ${state.level.parMoves})",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )

                        if (state.syncError != null) {
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = "Sync note: ${state.syncError}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.error,
                                textAlign = TextAlign.Center
                            )
                        } else {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = if (state.isSavingProgress) "Saving stars to cloud..." else stringResource(R.string.cloud_synced),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }

                        Spacer(modifier = Modifier.height(22.dp))

                        if (nextLevel != null) {
                            Button(
                                onClick = { onOpenNextLevel(nextLevel.id) },
                                shape = RoundedCornerShape(16.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp)
                                    .testTag("next_level_button")
                            ) {
                                Text(
                                    text = "${stringResource(R.string.next_level)}: ${nextLevel.title}",
                                    style = MaterialTheme.typography.titleMedium
                                )
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = onReset,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("replay_button")
                            ) {
                                Text(stringResource(R.string.replay_level))
                            }
                            FilledTonalButton(
                                onClick = onBack,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("victory_workshops_button")
                            ) {
                                Text(stringResource(R.string.back_to_workshop))
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun hitQuadrant(fx: Float, fy: Float): Quadrant {
    val dx = fx - 0.5f
    val dy = fy - 0.5f
    return if (abs(dx) > abs(dy)) {
        if (dx < 0f) Quadrant.LEFT else Quadrant.RIGHT
    } else {
        if (dy < 0f) Quadrant.TOP else Quadrant.BOTTOM
    }
}
