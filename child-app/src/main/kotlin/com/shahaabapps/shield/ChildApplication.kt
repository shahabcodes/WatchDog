package com.shahaabapps.shield

import android.app.Application
import com.shahaabapps.shield.location.LocationFlushWorker
import com.shahaabapps.shield.location.LocationSyncWorker
import dagger.hilt.android.HiltAndroidApp
import com.shahaabapps.core.firebase.AppCheckSetup
import com.shahaabapps.core.firebase.diagnostics.DiagnosticsLogger
import com.shahaabapps.shield.enforcement.ChildZone
import com.shahaabapps.shield.enforcement.TrustedClock
import javax.inject.Inject

@HiltAndroidApp
class ChildApplication : Application() {
    @Inject lateinit var diagnostics: DiagnosticsLogger

    override fun onCreate() {
        super.onCreate()
        AppCheckSetup.install(this)
        diagnostics.start(this)
        TrustedClock.init(this)
        ChildZone.init(this)
        // Keep the location backstop + flush scheduled on every process start,
        // independent of the foreground service (which OEM battery managers may
        // kill). These publish a fix + heartbeat even when the service is dead.
        runCatching { LocationSyncWorker.schedule(this) }
        runCatching { LocationFlushWorker.schedulePeriodic(this) }
    }
}
