package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlin.math.max
import kotlin.math.min

class PuzzleProgressRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user changed; refusing cross-user read." }
        val docRef = db.collection("users").document(uid)
        emitAll(
            docRef.snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else {
                        null
                    }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, docRef.path)
                    }
                    throw error
                }
        )
    }

    fun observeAllLevelProgress(userId: String): Flow<Map<String, LevelProgress>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user changed; refusing cross-user read." }
        val colRef = db.collection("users").document(uid).collection("levelProgress")
        emitAll(
            colRef.snapshots()
                .map { snapshot ->
                    snapshot.toObjects(LevelProgress::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .associateBy { it.levelId.ifBlank { it.id } }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, colRef.path)
                    }
                    throw error
                }
        )
    }

    suspend fun ensureUserProfile(userId: String, displayName: String): Result<Unit> {
        var docPath = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch" }
            val safeName = displayName.trim().ifBlank { "Woodworker" }.take(60)
            val docRef = db.collection("users").document(uid)
            docPath = docRef.path
            val existing = docRef.get().await()
            if (!existing.exists()) {
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to safeName,
                    "totalStars" to 0L,
                    "solvedCount" to 0L,
                    "hintsUsed" to 0L,
                    "hapticsEnabled" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun recordLevelCompletion(
        userId: String,
        levelId: String,
        stars: Int,
        moves: Int,
        hintsUsed: Int,
        displayNameFallback: String = "Woodworker"
    ): Result<Unit> {
        var docPath = "users/$userId/levelProgress/$levelId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch" }
            require(levelId.isNotBlank() && levelId.length <= 64) { "Invalid levelId" }
            val boundedStars = stars.coerceIn(1, 3).toLong()
            val boundedMoves = moves.coerceIn(1, 10000).toLong()
            val boundedHints = hintsUsed.coerceIn(0, 1000).toLong()

            // Ensure user profile exists before updating aggregates
            ensureUserProfile(uid, displayNameFallback).getOrThrow()

            val progressRef = db.collection("users").document(uid)
                .collection("levelProgress").document(levelId)
            docPath = progressRef.path

            val existingSnap = progressRef.get().await()
            if (!existingSnap.exists()) {
                val createPayload = mapOf(
                    "levelId" to levelId,
                    "stars" to boundedStars,
                    "bestMoves" to boundedMoves,
                    "completed" to true,
                    "hintsUsedOnBest" to boundedHints,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                progressRef.set(createPayload).await()
            } else {
                val prevStars = (existingSnap.getLong("stars") ?: 0L).coerceIn(0L, 3L)
                val prevMoves = (existingSnap.getLong("bestMoves") ?: boundedMoves).coerceAtLeast(1L)
                val prevHints = (existingSnap.getLong("hintsUsedOnBest") ?: boundedHints).coerceAtLeast(0L)
                val bestStars = max(prevStars, boundedStars)
                val bestMoves = min(prevMoves, boundedMoves)
                val bestHints = if (boundedStars > prevStars || (boundedStars == prevStars && boundedMoves < prevMoves)) {
                    boundedHints
                } else {
                    prevHints
                }
                progressRef.update(
                    mapOf(
                        "stars" to bestStars,
                        "bestMoves" to bestMoves,
                        "completed" to true,
                        "hintsUsedOnBest" to bestHints,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            // Recompute aggregates from user's levelProgress subcollection
            val allSnap = db.collection("users").document(uid)
                .collection("levelProgress").get().await()
            val allItems = allSnap.toObjects(LevelProgress::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            val totalStars = allItems.sumOf { it.stars.coerceIn(0L, 3L) }.coerceIn(0L, 1000L)
            val solvedCount = allItems.count { it.completed }.toLong().coerceIn(0L, 500L)

            val userRef = db.collection("users").document(uid)
            docPath = userRef.path
            userRef.update(
                mapOf(
                    "totalStars" to totalStars,
                    "solvedCount" to solvedCount,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun incrementHintsUsed(userId: String): Result<Unit> {
        var docPath = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch" }
            val userRef = db.collection("users").document(uid)
            docPath = userRef.path
            userRef.update(
                mapOf(
                    "hintsUsed" to FieldValue.increment(1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun setHapticsEnabled(userId: String, enabled: Boolean): Result<Unit> {
        var docPath = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch" }
            val userRef = db.collection("users").document(uid)
            docPath = userRef.path
            userRef.update(
                mapOf(
                    "hapticsEnabled" to enabled,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }
}
