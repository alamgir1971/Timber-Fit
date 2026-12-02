package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.LevelProgress
import com.example.data.PuzzleProgressRepository
import com.example.data.UserProfile
import com.example.puzzle.PuzzleCatalog
import com.example.puzzle.PuzzleCollection
import com.example.puzzle.PuzzleLevel
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface CatalogUiState {
    data object Loading : CatalogUiState
    data class Ready(
        val profile: UserProfile?,
        val progressByLevel: Map<String, LevelProgress>,
        val collections: List<PuzzleCollection>,
        val selectedCollectionId: String,
        val nextRecommendedLevel: PuzzleLevel,
        val errorBanner: String? = null
    ) : CatalogUiState
    data class Error(val message: String) : CatalogUiState
}

class CatalogViewModel(
    private val repository: PuzzleProgressRepository,
    private val currentUserId: String,
    private val displayName: String
) : ViewModel() {

    private val selectedCollectionId = MutableStateFlow(PuzzleCatalog.collections.first().id)
    private val actionError = MutableStateFlow<String?>(null)

    init {
        viewModelScope.launch {
            repository.ensureUserProfile(currentUserId, displayName).onFailure { err ->
                actionError.value = err.localizedMessage ?: "Failed to sync profile"
            }
        }
    }

    val uiState: StateFlow<CatalogUiState> = combine(
        repository.observeUserProfile(currentUserId),
        repository.observeAllLevelProgress(currentUserId),
        selectedCollectionId,
        actionError
    ) { profile, progressMap, activeCollection, banner ->
        val nextLevel = PuzzleCatalog.levels.firstOrNull { level ->
            progressMap[level.id]?.completed != true
        } ?: PuzzleCatalog.levels.first()

        CatalogUiState.Ready(
            profile = profile,
            progressByLevel = progressMap,
            collections = PuzzleCatalog.collections,
            selectedCollectionId = activeCollection,
            nextRecommendedLevel = nextLevel,
            errorBanner = banner
        ) as CatalogUiState
    }.catch { error ->
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val rootError = firestoreError ?: error
        Log.w(TAG, "Error observing catalog progress", rootError)
        emit(CatalogUiState.Error(rootError.localizedMessage ?: "Unable to load workshop progress"))
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = CatalogUiState.Loading
    )

    fun selectCollection(collectionId: String) {
        selectedCollectionId.value = collectionId
    }

    fun toggleHaptics(currentlyEnabled: Boolean) {
        viewModelScope.launch {
            repository.setHapticsEnabled(currentUserId, !currentlyEnabled).onFailure { err ->
                actionError.value = err.localizedMessage ?: "Failed to save preference"
            }
        }
    }

    fun dismissBanner() {
        actionError.value = null
    }

    private companion object {
        const val TAG = "CatalogVM"
    }
}
