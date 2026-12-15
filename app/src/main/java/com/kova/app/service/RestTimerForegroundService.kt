package com.kova.app.service

import com.kova.app.tr
import com.kova.app.appLocale
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.content.res.Configuration
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.kova.app.KovaApplication
import com.kova.app.MainActivity
import com.kova.app.R
import com.kova.app.domain.logic.WeightFormatter
import com.kova.app.ui.state.RestTimerState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

/**
 * Keeps the rest timer running accurately in the background (even when switching apps or locking
 * the screen), shows the floating countdown pill over other apps, posts a silent Live Update
 * ongoing notification with a native SystemUI chronometer for Lock Screen / AOD, and ensures
 * finish vibration is never dropped by Android background restrictions.
 */
class RestTimerForegroundService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var observerJob: Job? = null
    private var overlay: FloatingRestTimerOverlay? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private var wakeLockExpiresAtRealtime: Long = 0L
    private var lastNotificationSignature: String = ""

    private val notificationManager: NotificationManager by lazy {
        getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    }

    override fun onCreate() {
        super.onCreate()
        ensureNotificationChannel()

        val app = application as KovaApplication
        overlay = FloatingRestTimerOverlay(
            context = this,
            onAdjust = { delta -> app.restTimerManager.adjust(delta) },
            onDismiss = { app.restTimerManager.dismiss() },
            onOpenApp = { openMainActivity() }
        )

        observerJob = serviceScope.launch {
            combine(
                app.restTimerManager.state,
                app.isAppInForeground
            ) { timerState, inForeground ->
                timerState to inForeground
            }.collect { (state, inForeground) ->
                if (!state.isVisible) {
                    overlay?.hide()
                    releaseWakeLock()
                    stopForegroundAndSelf()
                    return@collect
                }

                // Hold a bounded partial wake lock while ticking so background/locked-screen vibration fires on time
                if (state.isRunning) {
                    acquireWakeLock(state.remainingSeconds)
                } else {
                    releaseWakeLock()
                }

                // Show system floating overlay ONLY when user switched to another app
                if (inForeground) {
                    overlay?.hide()
                } else {
                    overlay?.showOrUpdate(state)
                }

                // Update silent Live Update notification (throttled so SystemUI chronometer ticks smoothly)
                val sig = computeNotificationSignature(state)
                if (sig != lastNotificationSignature) {
                    lastNotificationSignature = sig
                    runCatching {
                        notificationManager.notify(NOTIFICATION_ID, buildNotification(state))
                    }
                }
            }
        }
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        overlay?.onConfigurationChanged()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val app = application as KovaApplication
        when (intent?.action) {
            ACTION_ADJUST -> {
                val delta = intent.getIntExtra(EXTRA_DELTA_SECONDS, 0)
                if (delta != 0) app.restTimerManager.adjust(delta)
            }
            ACTION_TOGGLE_PAUSE -> {
                app.restTimerManager.togglePause()
            }
            ACTION_DISMISS -> {
                app.restTimerManager.dismiss()
                stopForegroundAndSelf()
                return START_NOT_STICKY
            }
            else -> {
                val current = app.restTimerManager.state.value
                val notification = buildNotification(current)
                startForegroundCompat(notification)
                if (!current.isVisible) {
                    stopForegroundAndSelf()
                    return START_NOT_STICKY
                }
                lastNotificationSignature = computeNotificationSignature(current)
            }
        }
        return START_NOT_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        observerJob?.cancel()
        overlay?.hide()
        overlay = null
        releaseWakeLock()
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun startForegroundCompat(notification: Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ServiceCompat.startForeground(
                this,
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun stopForegroundAndSelf() {
        runCatching {
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        }
        stopSelf()
    }

    private fun acquireWakeLock(remainingSeconds: Int) {
        runCatching {
            val pm = getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return
            val wl = wakeLock ?: pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "kova:rest_timer").also {
                it.setReferenceCounted(false)
                wakeLock = it
            }
            val now = SystemClock.elapsedRealtime()
            val neededUntil = now + (remainingSeconds.coerceIn(5, 600) + 8) * 1000L
            if (!wl.isHeld || neededUntil > wakeLockExpiresAtRealtime + 2_000L) {
                wl.acquire(neededUntil - now)
                wakeLockExpiresAtRealtime = neededUntil
            }
        }
    }

    private fun releaseWakeLock() {
        runCatching {
            wakeLock?.let { if (it.isHeld) it.release() }
            wakeLockExpiresAtRealtime = 0L
        }
    }

    private fun openMainActivity() {
        val launch = Intent(this, MainActivity::class.java).apply {
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP or
                    Intent.FLAG_ACTIVITY_REORDER_TO_FRONT
            )
        }
        runCatching { startActivity(launch) }
    }

    private fun ensureNotificationChannel() {
        runCatching { notificationManager.deleteNotificationChannel(LEGACY_CHANNEL_ID) }
        val channel = NotificationChannel(
            CHANNEL_ID,
            tr("Rest timer", "Descanso activo"),
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = tr("Countdown between sets", "Cuenta atrás del descanso entre series")
            setSound(null, null)
            enableVibration(false)
            enableLights(false)
            setShowBadge(false)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }
        notificationManager.createNotificationChannel(channel)
    }

    private fun computeNotificationSignature(state: RestTimerState): String {
        val total = state.totalSeconds.coerceAtLeast(1)
        val elapsed = (total - state.remainingSeconds).coerceIn(0, total)
        val progressKey = when {
            state.isFinished -> "done"
            !state.isRunning -> "paused:${state.remainingSeconds}"
            state.remainingSeconds <= 3 -> "final:${state.remainingSeconds}"
            else -> "bucket:${elapsed / 5}"
        }
        return "${appLocale.language}|${state.isRunning}|${state.isFinished}|${state.endEpochMillis}|${state.totalSeconds}|${state.exerciseName}|${state.accentColorInt}|$progressKey"
    }

    private fun buildNotification(state: RestTimerState): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val total = state.totalSeconds.coerceAtLeast(1)
        val elapsed = (total - state.remainingSeconds).coerceIn(0, total)

        val title = when {
            state.isFinished -> tr("Rest complete!", "¡Descanso listo!")
            !state.isRunning -> {
                if (state.exerciseName.isNotBlank()) {
                    tr("Rest paused · ${state.exerciseName}", "Descanso en pausa · ${state.exerciseName}")
                } else {
                    tr("Rest paused", "Descanso en pausa")
                }
            }
            state.exerciseName.isNotBlank() -> tr("Rest · ${state.exerciseName}", "Descanso · ${state.exerciseName}")
            else -> tr("Rest", "Descanso")
        }

        val text = when {
            state.isFinished -> {
                if (state.exerciseName.isNotBlank()) {
                    tr("Next set · ${state.exerciseName}", "Siguiente serie · ${state.exerciseName}")
                } else {
                    tr("Tap to return to your workout", "Toca para volver a tu entreno")
                }
            }
            !state.isRunning -> tr("${WeightFormatter.formatDuration(state.remainingSeconds.toLong())} left", "${WeightFormatter.formatDuration(state.remainingSeconds.toLong())} restantes")
            else -> tr("Rest for ${WeightFormatter.formatDuration(total.toLong())}", "Descanso de ${WeightFormatter.formatDuration(total.toLong())}")
        }

        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_kova)
            .setContentTitle(title)
            .setContentText(text)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setContentIntent(openIntent)

        when {
            state.isFinished -> {
                builder
                    .setOngoing(false)
                    .setShowWhen(false)
                    .setUsesChronometer(false)
            }
            state.isRunning -> {
                val endEpoch = state.endEpochMillis.takeIf { it > 0L }
                    ?: (System.currentTimeMillis() + state.remainingSeconds * 1000L)
                builder
                    .setOngoing(true)
                    .setRequestPromotedOngoing(true)
                    .setShowWhen(true)
                    .setUsesChronometer(true)
                    .setChronometerCountDown(true)
                    .setWhen(endEpoch)

                if (Build.VERSION.SDK_INT >= 36) {
                    val progressStyle = NotificationCompat.ProgressStyle()
                        .addProgressSegment(
                            NotificationCompat.ProgressStyle.Segment(total)
                                .setColor(state.accentColorInt)
                        )
                        .setProgress(elapsed)
                    builder.setStyle(progressStyle)
                } else {
                    builder.setProgress(total, state.remainingSeconds.coerceAtLeast(0), false)
                }

                builder.addAction(0, "-15s", actionPendingIntent(ACTION_ADJUST, -15, 1))
                builder.addAction(0, "+15s", actionPendingIntent(ACTION_ADJUST, 15, 2))
                builder.addAction(0, tr("Skip", "Saltar"), actionPendingIntent(ACTION_DISMISS, 0, 3))
            }
            else -> {
                builder
                    .setOngoing(true)
                    .setRequestPromotedOngoing(true)
                    .setShowWhen(false)
                    .setUsesChronometer(false)

                if (Build.VERSION.SDK_INT >= 36) {
                    val progressStyle = NotificationCompat.ProgressStyle()
                        .addProgressSegment(
                            NotificationCompat.ProgressStyle.Segment(total)
                                .setColor(state.accentColorInt)
                        )
                        .setProgress(elapsed)
                    builder.setStyle(progressStyle)
                } else {
                    builder.setProgress(total, state.remainingSeconds.coerceAtLeast(0), false)
                }

                builder.addAction(0, tr("Resume", "Reanudar"), actionPendingIntent(ACTION_TOGGLE_PAUSE, 0, 4))
                builder.addAction(0, "+15s", actionPendingIntent(ACTION_ADJUST, 15, 2))
                builder.addAction(0, tr("Skip", "Saltar"), actionPendingIntent(ACTION_DISMISS, 0, 3))
            }
        }

        return builder.build()
    }

    private fun actionPendingIntent(action: String, delta: Int, requestCode: Int): PendingIntent {
        val intent = Intent(this, RestTimerForegroundService::class.java).apply {
            this.action = action
            if (delta != 0) putExtra(EXTRA_DELTA_SECONDS, delta)
        }
        return PendingIntent.getService(
            this,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    companion object {
        private const val LEGACY_CHANNEL_ID = "kova_rest_timer_v1"
        private const val CHANNEL_ID = "kova_rest_timer_v2"
        private const val NOTIFICATION_ID = 4101
        private const val ACTION_START = "com.kova.app.action.REST_START"
        private const val ACTION_ADJUST = "com.kova.app.action.REST_ADJUST"
        private const val ACTION_TOGGLE_PAUSE = "com.kova.app.action.REST_TOGGLE_PAUSE"
        private const val ACTION_DISMISS = "com.kova.app.action.REST_DISMISS"
        private const val EXTRA_DELTA_SECONDS = "extra_delta_seconds"

        fun start(context: Context) {
            val intent = Intent(context, RestTimerForegroundService::class.java).apply {
                action = ACTION_START
            }
            runCatching {
                ContextCompat.startForegroundService(context, intent)
            }
        }
    }
}
