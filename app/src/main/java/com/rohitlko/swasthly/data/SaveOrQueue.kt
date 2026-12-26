package com.rohitlko.swasthly.data

import android.util.Log
import com.google.android.gms.tasks.Task
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull

private const val SERVER_WAIT_MILLIS = 3_000L

/**
 * Returns false if the server refused the change. Offline, waiting would take forever, so after a
 * few seconds it counts as saved: Firestore keeps the change on the phone and sends it later.
 */
internal suspend fun Task<Void>.savedOrQueued(): Boolean =
    try {
        withTimeoutOrNull(SERVER_WAIT_MILLIS) { await() }
        true
    } catch (e: FirebaseFirestoreException) {
        Log.w("Firestore", "Couldn't save: ${e.code}")
        false
    }
