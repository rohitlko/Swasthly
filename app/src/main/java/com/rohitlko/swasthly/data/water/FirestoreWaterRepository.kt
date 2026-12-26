package com.rohitlko.swasthly.data.water

import android.util.Log
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldPath
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import com.rohitlko.swasthly.data.savedOrQueued
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import java.time.LocalDate
import javax.inject.Inject

class FirestoreWaterRepository @Inject constructor(
    private val firestore: FirebaseFirestore,
) : WaterRepository {

    private fun user(userId: String) = firestore.collection("users").document(userId)

    // LocalDate prints as "2026-12-25".
    private fun day(userId: String, day: LocalDate) =
        user(userId).collection("water").document(day.toString())

    private fun settings(userId: String) = user(userId).collection("settings").document("water")

    override fun observeTotal(userId: String, day: LocalDate): Flow<Int?> =
        day(userId, day).observe { it?.let { saved -> saved.getLong("totalMl")?.toInt() ?: 0 } }

    override fun observeTotals(userId: String, from: LocalDate, to: LocalDate): Flow<Map<LocalDate, Int>?> =
        callbackFlow {
            // The date is only in the document's name.
            val registration = user(userId).collection("water")
                .whereGreaterThanOrEqualTo(FieldPath.documentId(), from.toString())
                .whereLessThanOrEqualTo(FieldPath.documentId(), to.toString())
                .addSnapshotListener { snapshot, error ->
                    if (error != null) Log.w("WaterRepository", "Couldn't load days: ${error.code}")
                    trySend(
                        snapshot?.documents?.associate {
                            LocalDate.parse(it.id) to (it.getLong("totalMl")?.toInt() ?: 0)
                        },
                    )
                }
            awaitClose { registration.remove() }
        }

    override fun observeGoal(userId: String): Flow<Int?> =
        settings(userId).observe { it?.getLong("goalMl")?.toInt() }

    override suspend fun add(userId: String, day: LocalDate, ml: Int): Boolean =
        day(userId, day).set(
            mapOf(
                // The server does the adding, so drinks from two phones never overwrite each other.
                "totalMl" to FieldValue.increment(ml.toLong()),
                "updatedAt" to FieldValue.serverTimestamp(),
            ),
            SetOptions.merge(),
        ).savedOrQueued()

    override suspend fun setGoal(userId: String, ml: Int?): Boolean =
        settings(userId).set(
            buildMap {
                ml?.let { put("goalMl", it) }
                put("updatedAt", FieldValue.serverTimestamp())
            },
        ).savedOrQueued()

    /** [read] gets null when loading failed. */
    private fun <T> DocumentReference.observe(read: (DocumentSnapshot?) -> T): Flow<T> = callbackFlow {
        val registration = addSnapshotListener { snapshot, error ->
            if (error != null) Log.w("WaterRepository", "Couldn't load: ${error.code}")
            trySend(read(snapshot))
        }
        awaitClose { registration.remove() }
    }
}
