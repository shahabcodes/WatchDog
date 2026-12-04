package com.shahaabapps.watchdog

import android.app.Application
import com.shahaabapps.watchdog.messaging.WatchdogMessagingService
import dagger.hilt.android.HiltAndroidApp
import com.shahaabapps.core.firebase.AppCheckSetup
import com.shahaabapps.core.firebase.diagnostics.DiagnosticsLogger
import javax.inject.Inject

@HiltAndroidApp
class ParentApplication : Application() {
    @Inject lateinit var diagnostics: DiagnosticsLogger

    override fun onCreate() {
        super.onCreate()
        AppCheckSetup.install(this)
        diagnostics.start(this)
        // Create the geofence-alerts channel up front so background push
        // notifications (which reference it) are shown on Android O+.
        WatchdogMessagingService.ensureChannel(this)
    }
}
