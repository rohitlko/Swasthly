package com.rohitlko.swasthly.data.settings

import android.util.Log
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.rohitlko.swasthly.data.savedOrQueued
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import javax.inject.Inject

interface CalorieSettingsRepository {
    /** Whether burnt calories may be eaten too. False until the user chooses. Null if it couldn't be loaded. */
    fun observeAddsBurnt(userId: String): Flow<Boolean?>

    /** Returns false if the server refused. */
    suspend fun setAddsBurnt(userId: String, addsBurnt: Boolean): Boolean
}

class FirestoreCalorieSettingsRepository @Inject constructor(
    private val firestore: FirebaseFirestore,
) : CalorieSettingsRepository {

    private fun document(userId: String) =
        firestore.collection("users").document(userId).collection("settings").document("calories")

    override fun observeAddsBurnt(userId: String): Flow<Boolean?> = callbackFlow {
        val registration = document(userId).addSnapshotListener { snapshot, error ->
            if (error != null) Log.w("CalorieSettings", "Couldn't load: ${error.code}")
            trySend(snapshot?.let { it.getBoolean("addsBurnt") ?: false })
        }
        awaitClose { registration.remove() }
    }

    override suspend fun setAddsBurnt(userId: String, addsBurnt: Boolean): Boolean =
        document(userId)
            .set(mapOf("addsBurnt" to addsBurnt, "updatedAt" to FieldValue.serverTimestamp()))
            .savedOrQueued()
}
