package com.rohitlko.swasthly.data.profile

import kotlinx.coroutines.flow.Flow

sealed interface ProfileStatus {
    data class Found(val profile: Profile) : ProfileStatus

    /** The server confirmed there is no profile yet. */
    data object Missing : ProfileStatus

    /** Nothing saved on this phone and no connection, so we can't tell. Updates by itself. */
    data object Offline : ProfileStatus

    data object Failed : ProfileStatus
}

interface ProfileRepository {
    fun observe(userId: String): Flow<ProfileStatus>

    /** Returns false if the server refused. Offline changes count as saved and sync later. */
    suspend fun save(userId: String, profile: Profile): Boolean
}
