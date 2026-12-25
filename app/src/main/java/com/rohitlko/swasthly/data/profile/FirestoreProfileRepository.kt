package com.rohitlko.swasthly.data.profile

import android.util.Log
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.MetadataChanges
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull
import javax.inject.Inject

private const val TAG = "ProfileRepository"
private const val SERVER_WAIT_MILLIS = 3_000L

class FirestoreProfileRepository @Inject constructor(
    private val firestore: FirebaseFirestore,
) : ProfileRepository {

    private fun document(userId: String) = firestore.collection("users").document(userId)

    override fun observe(userId: String): Flow<ProfileStatus> = callbackFlow {
        // Metadata changes tell us when "not on this phone" becomes "not on the server either".
        val registration = document(userId).addSnapshotListener(MetadataChanges.INCLUDE) { snapshot, error ->
            val profile = snapshot?.data?.toProfile()
            trySend(
                when {
                    error != null || snapshot == null -> {
                        Log.w(TAG, "Couldn't load the profile: ${error?.code}")
                        ProfileStatus.Failed
                    }
                    profile != null -> ProfileStatus.Found(profile)
                    snapshot.metadata.isFromCache -> ProfileStatus.Offline
                    else -> ProfileStatus.Missing
                },
            )
        }
        awaitClose { registration.remove() }
    }.distinctUntilChanged()

    override suspend fun save(userId: String, profile: Profile): Boolean {
        val fields = profile.toFields() + ("updatedAt" to FieldValue.serverTimestamp())
        val write = document(userId).set(fields)
        return try {
            // Offline, this would wait forever. Firestore keeps the change and sends it later.
            withTimeoutOrNull(SERVER_WAIT_MILLIS) { write.await() }
            true
        } catch (e: FirebaseFirestoreException) {
            Log.w(TAG, "Couldn't save the profile: ${e.code}")
            false
        }
    }
}
