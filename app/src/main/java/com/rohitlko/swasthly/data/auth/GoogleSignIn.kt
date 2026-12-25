package com.rohitlko.swasthly.data.auth

import android.content.Context
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.ClearCredentialException
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException
import com.rohitlko.swasthly.R
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

private const val TAG = "GoogleSignIn"

sealed interface GoogleSignInResult {
    data class Success(val idToken: String) : GoogleSignInResult
    data object Cancelled : GoogleSignInResult
    data class Failed(val error: AuthError) : GoogleSignInResult
}

interface GoogleSignIn {
    /** Opens Google's account picker. It needs the activity, because it shows on top of it. */
    suspend fun pickAccount(activityContext: Context): GoogleSignInResult

    /** Forgets the chosen account, so the next login asks again. */
    suspend fun forgetAccount()
}

class CredentialManagerGoogleSignIn @Inject constructor(
    @param:ApplicationContext private val appContext: Context,
) : GoogleSignIn {

    private val credentialManager = CredentialManager.create(appContext)

    override suspend fun pickAccount(activityContext: Context): GoogleSignInResult {
        // This ID is generated from google-services.json.
        val webClientId = appContext.getString(R.string.default_web_client_id)
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(GetSignInWithGoogleOption.Builder(webClientId).build())
            .build()

        return try {
            val credential = credentialManager.getCredential(activityContext, request).credential
            if (credential is CustomCredential &&
                credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
            ) {
                GoogleSignInResult.Success(GoogleIdTokenCredential.createFrom(credential.data).idToken)
            } else {
                GoogleSignInResult.Failed(AuthError.Unknown)
            }
        } catch (e: GetCredentialCancellationException) {
            // Google also reports some setup mistakes as "cancelled", so leave a trace in the log.
            Log.i(TAG, "Cancelled: ${e.message}")
            GoogleSignInResult.Cancelled
        } catch (e: NoCredentialException) {
            Log.w(TAG, "No credential: ${e.message}")
            GoogleSignInResult.Failed(AuthError.NoGoogleAccount)
        } catch (e: GetCredentialException) {
            Log.w(TAG, "Failed: ${e.type} ${e.message}")
            GoogleSignInResult.Failed(AuthError.Unknown)
        } catch (e: GoogleIdTokenParsingException) {
            Log.w(TAG, "Unreadable Google response", e)
            GoogleSignInResult.Failed(AuthError.Unknown)
        }
    }

    override suspend fun forgetAccount() {
        try {
            credentialManager.clearCredentialState(ClearCredentialStateRequest())
        } catch (e: ClearCredentialException) {
            Log.w(TAG, "Couldn't clear the chosen account: ${e.message}")
        }
    }
}
