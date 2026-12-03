package com.shahaabapps.core.firebase

import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.firestore
import com.google.firebase.functions.functions
import com.google.firebase.storage.storage

/**
 * Points Firebase at the local emulator suite, in debug builds made with
 * `-PfirebaseEmulator=true` only (see core/firebase/build.gradle.kts). The
 * Android emulator reaches the PC as 10.0.2.2. Called before any Firebase use.
 */
object FirebaseEmulators {
    private const val HOST = "10.0.2.2"
    @Volatile private var connected = false

    val enabled: Boolean get() = BuildConfig.FIREBASE_EMULATOR

    @Synchronized
    fun connect() {
        if (!enabled || connected) return
        connected = true
        runCatching { Firebase.auth.useEmulator(HOST, 9099) }
        runCatching { Firebase.firestore.useEmulator(HOST, 8080) }
        runCatching { Firebase.functions.useEmulator(HOST, 5001) }
        runCatching { Firebase.storage.useEmulator(HOST, 9199) }
    }
}
