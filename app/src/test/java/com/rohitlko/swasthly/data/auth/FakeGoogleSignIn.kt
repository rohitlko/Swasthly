package com.rohitlko.swasthly.data.auth

import android.content.Context

class FakeGoogleSignIn : GoogleSignIn {
    var result: GoogleSignInResult = GoogleSignInResult.Cancelled
    var timesForgotten = 0

    override suspend fun pickAccount(activityContext: Context) = result

    override suspend fun forgetAccount() {
        timesForgotten++
    }
}
