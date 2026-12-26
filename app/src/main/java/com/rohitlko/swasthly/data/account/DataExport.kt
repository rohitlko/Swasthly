package com.rohitlko.swasthly.data.account

import android.content.Context
import android.provider.DocumentsContract
import android.util.Log
import androidx.core.net.toUri
import com.google.firebase.Timestamp
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.IOException
import java.time.Instant
import javax.inject.Inject

/** Everything saved for one account, as text that people and other apps can read. */
internal fun exportText(email: String, now: Instant, data: Map<String, Any?>): String =
    JSONObject(mapOf("app" to "Swasthly", "exportedAt" to now.toString(), "email" to email, "data" to data.readable()))
        .toString(2)

/** Firestore has its own type for times. */
private fun Any?.readable(): Any? = when (this) {
    is Timestamp -> Instant.ofEpochSecond(seconds, nanoseconds.toLong()).toString()
    is Map<*, *> -> mapValues { it.value.readable() }
    is List<*> -> map { it.readable() }
    else -> this
}

/** A file the user chose, at the address Android's file picker gave. */
interface UserFiles {
    suspend fun write(address: String, text: String): Boolean

    /** The picker already made an empty file, which nobody needs after a problem. */
    suspend fun remove(address: String)
}

class AndroidUserFiles @Inject constructor(@ApplicationContext private val context: Context) : UserFiles {

    override suspend fun write(address: String, text: String): Boolean = withContext(Dispatchers.IO) {
        try {
            val stream = context.contentResolver.openOutputStream(address.toUri(), "wt")
            stream?.use { it.write(text.toByteArray()) }
            stream != null
        } catch (e: IOException) {
            failed(e)
        } catch (e: SecurityException) {
            failed(e)
        }
    }

    override suspend fun remove(address: String) {
        withContext(Dispatchers.IO) {
            // The apps behind the picker throw all kinds of errors, and an empty file does no harm.
            runCatching { DocumentsContract.deleteDocument(context.contentResolver, address.toUri()) }
        }
    }

    private fun failed(e: Exception): Boolean {
        Log.w("UserFiles", "Couldn't write: ${e.javaClass.simpleName}")
        return false
    }
}
