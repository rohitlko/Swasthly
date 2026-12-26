package com.rohitlko.swasthly.data.account

import android.util.Log
import com.google.firebase.firestore.CollectionReference
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.FieldPath
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.Source
import com.google.firebase.firestore.WriteBatch
import com.rohitlko.swasthly.data.savedOrQueued
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import javax.inject.Inject

/**
 * Every place under `users/{userId}` that holds data. A test compares these with the security
 * rules and with the web page, so a new one can't be forgotten.
 */
internal val COLLECTIONS = listOf(
    "water", "habits", "foodLog", "dishes", "savedMeals", "products", "workouts", "gymDays", "weights", "exercises",
)
internal val SETTINGS = listOf("calories", "gym", "water", "consent")

/** Raise this when the privacy policy changes so much that everyone has to agree again. */
private const val CONSENT_VERSION = 1L

/** Firestore changes at most 500 documents at once. */
private const val BATCH_SIZE = 300L
private const val BATCH_MILLIS = 30_000L

enum class Consent {
    Given,
    Missing,

    /** Couldn't be loaded, for example without internet. */
    Unknown,
}

interface AccountData {
    /** Whether the user agreed that their health data is saved. */
    fun observeConsent(userId: String): Flow<Consent>

    /** Returns false if the server refused. */
    suspend fun giveConsent(userId: String): Boolean

    /** Everything that is saved, or null if the server couldn't be reached. */
    suspend fun readAll(userId: String): Map<String, Any?>?

    /** Returns false if something may be left. Trying again carries on from there. */
    suspend fun deleteAll(userId: String): Boolean
}

class FirestoreAccountData @Inject constructor(private val firestore: FirebaseFirestore) : AccountData {

    private fun user(userId: String) = firestore.collection("users").document(userId)
    private fun settings(userId: String) = user(userId).collection("settings")

    override fun observeConsent(userId: String): Flow<Consent> = callbackFlow {
        val registration = settings(userId).document("consent")
            .addSnapshotListener(MetadataChanges.INCLUDE) { snapshot, error ->
                if (error != null) Log.w("AccountData", "Couldn't load the consent: ${error.code}")
                trySend(
                    when {
                        snapshot == null -> Consent.Unknown
                        (snapshot.getLong("version") ?: 0) >= CONSENT_VERSION -> Consent.Given
                        snapshot.metadata.isFromCache -> Consent.Unknown
                        else -> Consent.Missing
                    },
                )
            }
        awaitClose { registration.remove() }
    }.distinctUntilChanged()

    override suspend fun giveConsent(userId: String): Boolean =
        settings(userId).document("consent")
            .set(mapOf("version" to CONSENT_VERSION, "updatedAt" to FieldValue.serverTimestamp()))
            .savedOrQueued()

    override suspend fun readAll(userId: String): Map<String, Any?>? =
        try {
            buildMap {
                put("profile", read(user(userId)))
                put("settings", SETTINGS.associateWith { read(settings(userId).document(it)) }.filterValues { it != null })
                COLLECTIONS.forEach { put(it, readCollection(user(userId).collection(it))) }
            }
        } catch (e: FirebaseFirestoreException) {
            Log.w("AccountData", "Couldn't read: ${e.code}")
            null
        } catch (_: TimeoutCancellationException) {
            null
        }

    private suspend fun read(document: DocumentReference): Map<String, Any>? =
        withTimeout(BATCH_MILLIS) { document.get(Source.SERVER).await().data }

    private suspend fun readCollection(collection: CollectionReference): Map<String, Any?> = buildMap {
        val sorted = collection.orderBy(FieldPath.documentId()).limit(BATCH_SIZE)
        var page: Query? = sorted
        while (page != null) {
            val query = page
            val documents = withTimeout(BATCH_MILLIS) { query.get(Source.SERVER).await().documents }
            documents.forEach { put(it.id, it.data) }
            page = documents.lastOrNull()?.takeIf { documents.size >= BATCH_SIZE }?.let { sorted.startAfter(it) }
        }
    }

    override suspend fun deleteAll(userId: String): Boolean =
        try {
            COLLECTIONS.all { deleteCollection(user(userId).collection(it)) } && deleteRest(userId)
        } catch (e: FirebaseFirestoreException) {
            Log.w("AccountData", "Couldn't delete: ${e.code}")
            false
        }

    /** Asks the server, not the phone, because the phone may not know every document. */
    private suspend fun deleteCollection(collection: Query): Boolean {
        while (true) {
            val documents = withTimeoutOrNull(BATCH_MILLIS) {
                collection.limit(BATCH_SIZE).get(Source.SERVER).await().documents
            } ?: return false
            if (documents.isEmpty()) return true
            val batch = firestore.batch()
            documents.forEach { batch.delete(it.reference) }
            if (!batch.finish()) return false
        }
    }

    /** The profile goes last: without it, the app would think the account is new. */
    private suspend fun deleteRest(userId: String): Boolean {
        val batch = firestore.batch()
        SETTINGS.forEach { batch.delete(settings(userId).document(it)) }
        batch.delete(user(userId))
        return batch.finish()
    }

    /** False if the server didn't answer in time, for example without internet. */
    private suspend fun WriteBatch.finish(): Boolean = withTimeoutOrNull(BATCH_MILLIS) {
        commit().await()
        true
    } ?: false
}
