package com.njxzu.tripin.core.firebase

import android.util.Log
import com.google.firebase.firestore.CollectionReference
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.njxzu.tripin.core.FirestoreErrors
import com.njxzu.tripin.core.UserFacingException
import com.njxzu.tripin.model.DiaryEntry
import com.njxzu.tripin.model.Trip
import kotlinx.coroutines.tasks.await

object FirestoreService {
    private const val TAG = "FirestoreService"
    private val db: FirebaseFirestore get() = FirebaseFirestore.getInstance()

    /** Collection path: users/{userId}/trips */
    private fun tripsRef(userId: String): CollectionReference =
        db.collection("users").document(userId).collection("trips")

    /** Collection path: users/{userId}/diary */
    private fun diaryRef(userId: String): CollectionReference =
        db.collection("users").document(userId).collection("diary")

    // region Travel diary

    /**
     * Writes are queued locally and synced in the background (same as the iOS
     * `setData(from:)` call), so saving works offline and returns immediately.
     */
    fun saveDiaryEntry(entry: DiaryEntry, userId: String) {
        try {
            diaryRef(userId).document(entry.id).set(FirestoreMappers.diaryToMap(entry))
                .addOnFailureListener { Log.w(TAG, "diary write failed", it) }
        } catch (e: Exception) {
            throw UserFacingException("Could not save your diary entry. Please try again.", e)
        }
    }

    suspend fun fetchDiaryEntries(userId: String): List<DiaryEntry> = try {
        diaryRef(userId).orderBy("createdAt", Query.Direction.DESCENDING).get().await()
            .documents.mapNotNull { doc -> doc.data?.let(FirestoreMappers::diaryFromMap) }
    } catch (e: Exception) {
        throw UserFacingException("Could not load your diary. Please try again.", e)
    }

    suspend fun deleteDiaryEntry(id: String, userId: String) {
        try {
            diaryRef(userId).document(id).delete().await()
        } catch (e: Exception) {
            throw UserFacingException("Could not delete that entry. Please try again.", e)
        }
    }

    // endregion

    // region Trips

    fun saveTrip(trip: Trip, userId: String) {
        try {
            tripsRef(userId).document(trip.id).set(FirestoreMappers.tripToMap(trip))
                .addOnFailureListener { Log.w(TAG, "trip write failed", it) }
        } catch (e: Exception) {
            throw FirestoreErrors.write
        }
    }

    suspend fun fetchTrips(userId: String): List<Trip> = try {
        tripsRef(userId).orderBy("createdAt", Query.Direction.DESCENDING).get().await()
            .documents.mapNotNull { doc -> doc.data?.let(FirestoreMappers::tripFromMap) }
    } catch (e: Exception) {
        throw FirestoreErrors.read
    }

    suspend fun deleteTrip(tripId: String, userId: String) {
        try {
            tripsRef(userId).document(tripId).delete().await()
        } catch (e: Exception) {
            throw UserFacingException("Could not delete trip. Please try again.", e)
        }
    }

    /**
     * Strategy 4: returns a cached trip matching city+startDate+numberOfDays+dailyBudget
     * created within the last 24h, or null. Uses equality filters only (no composite
     * index needed); recency is filtered client-side.
     */
    suspend fun fetchCachedTrip(
        city: String, startDate: String, numberOfDays: Int,
        dailyBudget: Double, currency: String, userId: String,
    ): Trip? = try {
        val snapshot = tripsRef(userId)
            .whereEqualTo("city", city)
            .whereEqualTo("startDate", startDate)
            .whereEqualTo("numberOfDays", numberOfDays)
            .whereEqualTo("dailyBudget", dailyBudget)
            .whereEqualTo("currency", currency)
            .get().await()
        val cutoff = System.currentTimeMillis() - 24 * 60 * 60 * 1000L
        snapshot.documents
            .mapNotNull { doc -> doc.data?.let(FirestoreMappers::tripFromMap) }
            .filter { it.createdAt > cutoff }
            .maxByOrNull { it.createdAt }
    } catch (e: Exception) {
        throw FirestoreErrors.read
    }

    // endregion
}
