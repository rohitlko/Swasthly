package com.rohitlko.swasthly.data.account

import kotlinx.coroutines.flow.MutableStateFlow

class FakeAccountData : AccountData {
    val consent = MutableStateFlow(Consent.Given)
    val deleted = mutableListOf<String>()
    var accepts = true

    override fun observeConsent(userId: String) = consent

    override suspend fun giveConsent(userId: String): Boolean {
        if (accepts) consent.value = Consent.Given
        return accepts
    }

    override suspend fun readAll(userId: String) = if (accepts) mapOf("profile" to mapOf("user" to userId)) else null

    override suspend fun deleteAll(userId: String): Boolean {
        if (accepts) deleted += userId
        return accepts
    }
}
