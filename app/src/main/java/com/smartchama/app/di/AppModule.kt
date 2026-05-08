package com.smartchama.app.di

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.smartchama.app.data.ChamaRepository
import com.smartchama.app.domain.CalculateInsightsUseCase
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides
    @Singleton
    fun provideFirebaseAuth(): FirebaseAuth = FirebaseAuth.getInstance()

    @Provides
    @Singleton
    fun provideFirestore(): FirebaseFirestore = FirebaseFirestore.getInstance()

    @Provides
    @Singleton
    fun provideChamaRepository(
        firestore: FirebaseFirestore,
        auth: FirebaseAuth
    ): ChamaRepository = ChamaRepository(firestore, auth)

    @Provides
    @Singleton
    fun provideInsightsUseCase(): CalculateInsightsUseCase = CalculateInsightsUseCase()
}