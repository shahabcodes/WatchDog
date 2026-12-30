package com.shahaabapps.shield.location

import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.media.VolumeProvider
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.app.NotificationCompat
import com.shahaabapps.core.firebase.auth.AuthRepository
import com.shahaabapps.core.firebase.device.DeviceRepository
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.shield.MILLIS_PER_MINUTE
import com.shahaabapps.shield.R
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Plays a loud alarm and shows a full-screen notification when the parent rings
 * the device. Survives being backgrounded because it is driven by the
 * (foreground) [GeofenceSyncService].
 */
@Singleton
class RingController @Inject constructor(
    @ApplicationContext private val context: Context,
    private val deviceRepository: DeviceRepository,
    private val authRepository: AuthRepository,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var player: MediaPlayer? = null
    private var lastMessage: String = ""
    private var mediaSession: MediaSession? = null
    private var screenOffReceiver: BroadcastReceiver? = null

    /** True while the child's own button stops the ring, so that stop is not told as one from elsewhere. */
    private var stopping = false
    private val _endedElsewhere = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    /** A ring that was sounding was stopped from elsewhere (a parent stopped it): the ring screen closes. */
    val endedElsewhere: SharedFlow<Unit> = _endedElsewhere.asSharedFlow()

    fun start(message: String) {
        lastMessage = message
        ensureChannel()
        showNotification(message)
        startAlarm()
        cancelSnoozeAlarm()
        // Capture hardware buttons even when no ring UI is in the foreground:
        // volume keys (via a MediaSession) and power (via screen-off) stop the ring.
        startVolumeCapture()
        registerScreenOff()
        // Try to bring the full-screen alarm up directly (works when allowed);
        // otherwise the notification's full-screen intent handles it.
        runCatching { context.startActivity(RingActivity.intent(context, message)) }
    }

    /**
     * The child stopped the ring (button, volume, power): silence it here and
     * now, then mark it answered so the parent knows. Done in this process, not
     * through the location service, which Android can refuse to start from the
     * background (that left the alarm playing).
     */
    fun dismiss() {
        stopping = true
        stop()
        stopping = false
        val childId = authRepository.currentUserIdOrNull() ?: return
        scope.launch { runCatching { deviceRepository.clearRing(childId) } }
    }

    private fun startVolumeCapture() {
        runCatching {
            val session = MediaSession(context, "shield_ring")
            session.setPlaybackState(
                PlaybackState.Builder()
                    .setState(PlaybackState.STATE_PLAYING, 0, 1f)
                    .build(),
            )
            session.setPlaybackToRemote(
                object : VolumeProvider(VOLUME_CONTROL_RELATIVE, REMOTE_MAX_VOLUME, REMOTE_CURRENT_VOLUME) {
                    override fun onAdjustVolume(direction: Int) { dismiss() }
                    override fun onSetVolumeTo(volume: Int) { dismiss() }
                },
            )
            session.isActive = true
            mediaSession = session
        }
    }

    private fun registerScreenOff() {
        if (screenOffReceiver != null) return
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context, i: Intent) {
                if (i.action == Intent.ACTION_SCREEN_OFF) dismiss()
            }
        }
        runCatching { context.registerReceiver(receiver, IntentFilter(Intent.ACTION_SCREEN_OFF)) }
        screenOffReceiver = receiver
    }

    private fun releaseButtonCapture() {
        runCatching { mediaSession?.isActive = false }
        runCatching { mediaSession?.release() }
        mediaSession = null
        screenOffReceiver?.let { r -> runCatching { context.unregisterReceiver(r) } }
        screenOffReceiver = null
    }

    /**
     * Stop the alarm now, then ring again after [SNOOZE_MINUTES] minutes.
     *
     * The exact alarm is only set where it is allowed: below Android 12 it needs no
     * permission, and from 12 on only when canScheduleExactAlarms() says so; otherwise
     * an inexact alarm is used. Lint can't see that guard, hence the suppression.
     */
    @SuppressLint("MissingPermission")
    fun snooze() {
        stopAlarmOnly()
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val triggerAt = System.currentTimeMillis() + SNOOZE_MINUTES * MILLIS_PER_MINUTE
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !am.canScheduleExactAlarms()) {
                am.set(AlarmManager.RTC_WAKEUP, triggerAt, snoozePendingIntent())
            } else {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, snoozePendingIntent())
            }
        }
    }

    /** Fully stop: silence the alarm, clear the notification, cancel any snooze. */
    fun stop() {
        val wasRinging = player != null
        stopAlarmOnly()
        cancelSnoozeAlarm()
        notificationManager().cancel(RING_NOTIFICATION_ID)
        if (wasRinging && !stopping) _endedElsewhere.tryEmit(Unit)
    }

    fun lastMessage(): String = lastMessage

    private fun startAlarm() {
        stopAlarmOnly()
        val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
        runCatching {
            player = MediaPlayer().apply {
                setDataSource(context, uri)
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build(),
                )
                isLooping = true
                prepare()
                start()
            }
        }
        // Raise alarm volume so the ring is audible.
        runCatching {
            val audio = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            val max = audio.getStreamMaxVolume(AudioManager.STREAM_ALARM)
            audio.setStreamVolume(AudioManager.STREAM_ALARM, max, 0)
        }
        vibrate()
    }

    private fun stopAlarmOnly() {
        runCatching {
            player?.stop()
            player?.release()
        }
        player = null
        runCatching { vibrator()?.cancel() }
        releaseButtonCapture()
    }

    private fun vibrate() {
        val vibrator = vibrator() ?: return
        runCatching { vibrator.vibrate(VibrationEffect.createWaveform(VIBRATION_PATTERN_MS, 0)) }
    }

    private fun vibrator(): Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
    }

    private fun showNotification(message: String) {
        val fullScreen = PendingIntent.getActivity(
            context,
            0,
            RingActivity.intent(context, message),
            pendingFlags(),
        )
        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle(str(R.string.k_your_family_is_trying_to_reach_you))
            .setContentText(message.ifBlank { str(R.string.k_tap_to_open_okiddo_kids) })
            .setStyle(NotificationCompat.BigTextStyle().bigText(message.ifBlank { str(R.string.k_tap_to_open_okiddo_kids) }))
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setOngoing(true)
            .setAutoCancel(false)
            .setFullScreenIntent(fullScreen, true)
            .addAction(0, str(
                R.string.k_snooze_x_m,
                SNOOZE_MINUTES,
            ), servicePendingIntent(GeofenceSyncService.ACTION_RING_SNOOZE, REQUEST_SNOOZE))
            .addAction(0, str(R.string.kc_dismiss), servicePendingIntent(GeofenceSyncService.ACTION_RING_DISMISS, REQUEST_DISMISS))
        runCatching { notificationManager().notify(RING_NOTIFICATION_ID, builder.build()) }
    }

    private fun servicePendingIntent(action: String, requestCode: Int): PendingIntent {
        val intent = Intent(context, GeofenceSyncService::class.java).setAction(action)
        return PendingIntent.getForegroundService(context, requestCode, intent, pendingFlags())
    }

    private fun snoozePendingIntent(): PendingIntent =
        servicePendingIntent(GeofenceSyncService.ACTION_RING_RESUME, REQUEST_RESUME)

    private fun cancelSnoozeAlarm() {
        runCatching {
            val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            am.cancel(snoozePendingIntent())
        }
    }

    private fun ensureChannel() {
        val manager = notificationManager()
        // Made again every time: an existing channel only takes the new name and description (the app's language).
        val channel = NotificationChannel(
            CHANNEL_ID,
            str(R.string.k_ring_device),
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = str(R.string.k_alerts_when_a_parent_rings_this)
            setSound(null, null) // sound handled by the alarm player
            enableVibration(false)
        }
        manager.createNotificationChannel(channel)
    }

    private fun notificationManager() =
        context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    private fun pendingFlags(): Int = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    } else {
        PendingIntent.FLAG_UPDATE_CURRENT
    }

    private companion object {
        const val CHANNEL_ID = "ring_device"
        const val RING_NOTIFICATION_ID = 43
        const val SNOOZE_MINUTES = 5

        /** Wait, buzz, pause (ms), repeated from the start while ringing. */
        val VIBRATION_PATTERN_MS = longArrayOf(0, 800, 500)

        /** The volume keys stop the ring: a fake remote volume reports them here. */
        const val REMOTE_MAX_VOLUME = 100
        const val REMOTE_CURRENT_VOLUME = 50

        // Distinct PendingIntent request codes for the ring's service actions.
        const val REQUEST_SNOOZE = 1
        const val REQUEST_DISMISS = 2
        const val REQUEST_RESUME = 3
    }
}
