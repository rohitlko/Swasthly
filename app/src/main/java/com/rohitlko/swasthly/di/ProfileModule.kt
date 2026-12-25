package com.rohitlko.swasthly.di

import com.google.firebase.firestore.FirebaseFirestore
import com.rohitlko.swasthly.data.profile.FirestoreProfileRepository
import com.rohitlko.swasthly.data.profile.ProfileRepository
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import java.time.Clock

@Module
@InstallIn(SingletonComponent::class)
abstract class ProfileModule {

    @Binds
    abstract fun bindProfileRepository(impl: FirestoreProfileRepository): ProfileRepository

    companion object {
        /** Works offline without extra setup: Firestore keeps a copy on the phone by default. */
        @Provides
        fun provideFirestore(): FirebaseFirestore = FirebaseFirestore.getInstance()

        @Provides
        fun provideClock(): Clock = Clock.systemDefaultZone()
    }
}
