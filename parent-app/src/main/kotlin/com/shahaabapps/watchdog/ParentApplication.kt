package com.shahaabapps.watchdog

import android.app.Application
import android.content.Context
import android.content.res.Configuration
import com.shahaabapps.core.firebase.AppCheckSetup
import com.shahaabapps.core.firebase.ServerChannel
import com.shahaabapps.core.firebase.diagnostics.DiagnosticsLogger
import com.shahaabapps.core.ui.text.AppText
import com.shahaabapps.watchdog.messaging.WatchdogMessagingService
import com.shahaabapps.watchdog.ui.AppLock
import com.shahaabapps.watchdog.ui.AppLook
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject

@HiltAndroidApp
class ParentApplication : Application() {
    @Inject lateinit var diagnostics: DiagnosticsLogger

    override fun attachBaseContext(base: Context) {
        super.attachBaseContext(base)
        AppText.install(this)
        AppLook.load(this)
        AppLock.load(this)
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        AppText.refresh()
    }

    override fun onCreate() {
        super.onCreate()
        ServerChannel.install()
        AppCheckSetup.install(this)
        diagnostics.start(this)
        // Create the geofence-alerts channel up front so background push
        // notifications (which reference it) are shown on Android O+.
        WatchdogMessagingService.ensureChannel(this)
    }
}
