// SmartChamaApplication.kt
package com.smartchama.app

import android.app.Application
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreSettings
import dagger.hilt.android.HiltAndroidApp

@HiltAndroidApp
class SmartChamaApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        enableFirestorePersistence()
    }

    private fun enableFirestorePersistence() {
        val firestore = FirebaseFirestore.getInstance()
        val settings = FirebaseFirestoreSettings.Builder()
            .setPersistenceEnabled(true)   // Enable offline persistence
            .setCacheSizeBytes(FirebaseFirestoreSettings.CACHE_SIZE_UNLIMITED) // Optional: unlimited cache
            .build()
        firestore.firestoreSettings = settings
    }
}