package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.PuzzleProgressRepository
import com.example.ui.AuthScreen
import com.example.ui.CatalogScreen
import com.example.ui.CatalogUiState
import com.example.ui.CatalogViewModel
import com.example.ui.GameScreen
import com.example.ui.GameViewModel
import com.example.ui.signOutUser
import com.example.ui.theme.TimberFitTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            TimberFitTheme {
                AppContent()
            }
        }
    }
}

@Composable
fun AppContent() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose {
            Firebase.auth.removeAuthStateListener(listener)
        }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(
            onAuthSuccess = {
                currentUser = Firebase.auth.currentUser
            }
        )
    } else {
        val uid = user.uid
        val displayName = user.displayName ?: user.email?.substringBefore("@") ?: "Woodworker"
        key(uid) {
            AuthenticatedWorkshopFlow(
                currentUserId = uid,
                displayName = displayName
            )
        }
    }
}

@Composable
private fun AuthenticatedWorkshopFlow(
    currentUserId: String,
    displayName: String
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var activeLevelId by rememberSaveable(currentUserId) { mutableStateOf<String?>(null) }

    val catalogViewModel: CatalogViewModel = viewModel(
        key = "catalog_$currentUserId",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val dbId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(dbId)
                CatalogViewModel(
                    repository = PuzzleProgressRepository(db),
                    currentUserId = currentUserId,
                    displayName = displayName
                )
            }
        }
    )

    val catalogState by catalogViewModel.uiState.collectAsStateWithLifecycle()
    val hapticsEnabled = (catalogState as? CatalogUiState.Ready)?.profile?.hapticsEnabled ?: true

    val openLevelId = activeLevelId
    if (openLevelId == null) {
        CatalogScreen(
            state = catalogState,
            userDisplayName = displayName,
            onOpenLevel = { levelId -> activeLevelId = levelId },
            onSelectCollection = catalogViewModel::selectCollection,
            onToggleHaptics = catalogViewModel::toggleHaptics,
            onDismissBanner = catalogViewModel::dismissBanner,
            onSignOut = {
                signOutUser(credentialManager, scope)
            }
        )
    } else {
        val gameViewModel: GameViewModel = viewModel(
            key = "game_${currentUserId}_$openLevelId",
            factory = viewModelFactory {
                initializer {
                    val app = checkNotNull(this[APPLICATION_KEY])
                    val dbId = app.getString(R.string.firestore_database_id)
                    val db = FirebaseFirestore.getInstance(dbId)
                    GameViewModel(
                        repository = PuzzleProgressRepository(db),
                        currentUserId = currentUserId,
                        displayName = displayName,
                        initialLevelId = openLevelId
                    )
                }
            }
        )
        val gameState by gameViewModel.uiState.collectAsStateWithLifecycle()

        GameScreen(
            state = gameState,
            hapticsEnabled = hapticsEnabled,
            onBack = { activeLevelId = null },
            onSelectPiece = gameViewModel::selectPiece,
            onRotatePiece = gameViewModel::rotatePiece,
            onFlipPiece = gameViewModel::flipPiece,
            onReturnToTray = gameViewModel::returnPieceToTray,
            onUpdateTrayTransform = gameViewModel::updateTrayPieceTransform,
            onCanPlaceAt = gameViewModel::canPlacePieceAt,
            onPlacePieceAt = gameViewModel::placePieceAt,
            onUndo = gameViewModel::undo,
            onReset = gameViewModel::resetBoard,
            onUseHint = gameViewModel::useHint,
            onOpenNextLevel = { nextId ->
                activeLevelId = nextId
            }
        )
    }
}
