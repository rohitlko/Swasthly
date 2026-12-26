package com.rohitlko.swasthly.data.account

import androidx.test.platform.app.InstrumentationRegistry
import com.google.android.gms.tasks.Tasks
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.firestore.CollectionReference
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Source
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.net.InetSocketAddress
import java.net.Socket

private const val COMPUTER = "10.0.2.2"
private const val PORT = 8098

/**
 * Reads and deletes from a test database on this computer, never from the real one. Skipped if it isn't
 * running. See CLAUDE.md for how to start it.
 */
class AccountDataTest {

    @Test
    fun copiesAndDeletesEverythingOfOneUserOnly() {
        assumeTrue("The test database isn't running", isRunning())
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val options = FirebaseOptions.Builder()
            .setProjectId("demo-swasthly").setApplicationId("1:1:android:1").setApiKey("not-a-key").build()
        val app = FirebaseApp.initializeApp(context, options, "deletion-test")
        try {
            val firestore = FirebaseFirestore.getInstance(app).apply { useEmulator(COMPUTER, PORT) }
            val me = firestore.collection("users").document("me")
            val other = firestore.collection("users").document("other")
            listOf(me, other).forEach { user ->
                Tasks.await(user.set(mapOf("x" to 1)))
                // More than one batch.
                fill(user.collection("foodLog"), 650)
                (COLLECTIONS - "foodLog").forEach { fill(user.collection(it), 3) }
                SETTINGS.forEach { Tasks.await(user.collection("settings").document(it).set(mapOf("x" to 1))) }
            }

            val copy = runBlocking { FirestoreAccountData(firestore).readAll("me") }!!
            assertEquals(mapOf("x" to 1L), copy["profile"])
            assertEquals(SETTINGS.toSet(), (copy["settings"] as Map<*, *>).keys)
            assertEquals(650, (copy["foodLog"] as Map<*, *>).size)
            (COLLECTIONS - "foodLog").forEach { assertEquals(it, 3, (copy[it] as Map<*, *>).size) }

            assertTrue(runBlocking { FirestoreAccountData(firestore).deleteAll("me") })

            (COLLECTIONS + "settings").forEach { assertEquals(it, 0, count(me.collection(it))) }
            assertFalse(Tasks.await(me.get(Source.SERVER)).exists())
            assertTrue(Tasks.await(other.get(Source.SERVER)).exists())
            assertEquals(650, count(other.collection("foodLog")))
            assertEquals(SETTINGS.size, count(other.collection("settings")))
            // Trying again, for example after a problem, is fine.
            assertTrue(runBlocking { FirestoreAccountData(firestore).deleteAll("me") })
            assertTrue(runBlocking { FirestoreAccountData(firestore).deleteAll("other") })
        } finally {
            app.delete()
        }
    }

    private fun fill(collection: CollectionReference, count: Int) = (1..count).chunked(400).forEach { numbers ->
        val batch = collection.firestore.batch()
        numbers.forEach { batch.set(collection.document("d$it"), mapOf("x" to it)) }
        Tasks.await(batch.commit())
    }

    private fun count(collection: CollectionReference) = Tasks.await(collection.get(Source.SERVER)).size()

    private fun isRunning() = try {
        Socket().use { it.connect(InetSocketAddress(COMPUTER, PORT), 1_000) }
        true
    } catch (_: java.io.IOException) {
        false
    }
}
