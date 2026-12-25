package com.rohitlko.swasthly.di

import com.google.firebase.auth.FirebaseAuth
import com.rohitlko.swasthly.data.auth.AuthRepository
import com.rohitlko.swasthly.data.auth.CredentialManagerGoogleSignIn
import com.rohitlko.swasthly.data.auth.FirebaseAuthRepository
import com.rohitlko.swasthly.data.auth.GoogleSignIn
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
abstract class AuthModule {

    @Binds
    abstract fun bindAuthRepository(impl: FirebaseAuthRepository): AuthRepository

    @Binds
    abstract fun bindGoogleSignIn(impl: CredentialManagerGoogleSignIn): GoogleSignIn

    companion object {
        @Provides
        fun provideFirebaseAuth(): FirebaseAuth = FirebaseAuth.getInstance()
    }
}
