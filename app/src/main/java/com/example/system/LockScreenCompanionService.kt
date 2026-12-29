package com.example.system

import android.app.KeyguardManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.example.MainActivity
import com.example.R
import com.example.data.model.IntegrationStatusSnapshot
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Foreground companion service listening for ACTION_SCREEN_ON and ACTION_SCREEN_OFF
 * broadcasts when the user explicitly opts into PD Lock Screen Integration.
 *
 * Exposes a genuine live `isRunning` StateFlow so the UI never reports "Enabled & Running"
 * when Android or Samsung One UI has stopped the service.
 */
class LockScreenCompanionService : Service() {

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent?) {
            when (intent?.action) {
                Intent.ACTION_SCREEN_ON -> presentLockScreenActivity(context)
                Intent.ACTION_SCREEN_OFF -> cancelWakeNotification(context)
            }
        }
    }

    private var receiverRegistered = false

    override fun onCreate() {
        super.onCreate()
        _isRunning.value = true
        createNotificationChannels()
        val notification = buildPersistentNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }

        if (!receiverRegistered) {
            val filter = IntentFilter().apply {
                addAction(Intent.ACTION_SCREEN_ON)
                addAction(Intent.ACTION_SCREEN_OFF)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                registerReceiver(screenReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
            } else {
                registerReceiver(screenReceiver, filter)
            }
            receiverRegistered = true
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }
        _isRunning.value = true
        return START_STICKY
    }

    override fun onDestroy() {
        _isRunning.value = false
        cancelWakeNotification(this)
        if (receiverRegistered) {
            try {
                unregisterReceiver(screenReceiver)
            } catch (_: Exception) {}
            receiverRegistered = false
        }
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun presentLockScreenActivity(context: Context) {
        try {
            val fullScreenIntent = Intent(context, LockScreenActivity::class.java).apply {
                addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_SINGLE_TOP or
                        Intent.FLAG_ACTIVITY_CLEAR_TOP or
                        Intent.FLAG_ACTIVITY_NO_USER_ACTION
                )
            }
            val pendingIntent = PendingIntent.getActivity(
                context,
                REQ_FULL_SCREEN,
                fullScreenIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            // Post high-priority full-screen intent notification first (supported path on Android 10+)
            val nm = context.getSystemService(NotificationManager::class.java)
            val wakeNotif = NotificationCompat.Builder(context, WAKE_CHANNEL_ID)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle(getString(R.string.app_name))
                .setContentText(getString(R.string.swipe_up_to_unlock))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setCategory(NotificationCompat.CATEGORY_ALARM)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .setAutoCancel(true)
                .setFullScreenIntent(pendingIntent, true)
                .setContentIntent(pendingIntent)
                .build()
            nm?.notify(WAKE_NOTIFICATION_ID, wakeNotif)

            // Also attempt direct activity launch if system permits (e.g., unlocked/OEM rules)
            try {
                context.startActivity(fullScreenIntent)
            } catch (_: Exception) {
                // Full-screen notification above handles presentation gracefully
            }
        } catch (_: Exception) {
            // Never crash service under strict OEM background policies
        }
    }

    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(NotificationManager::class.java) ?: return
            val serviceChannel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.notification_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.notification_channel_desc)
                setShowBadge(false)
            }
            val wakeChannel = NotificationChannel(
                WAKE_CHANNEL_ID,
                "PD Lock Screen Wake Display",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Presents PD Lock Screen when the display wakes in Active Mode."
                setSound(null, null)
                enableVibration(false)
                setShowBadge(false)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            }
            nm.createNotificationChannel(serviceChannel)
            nm.createNotificationChannel(wakeChannel)
        }
    }

    private fun buildPersistentNotification(): Notification {
        val openAppIntent = Intent(this, MainActivity::class.java)
        val openPending = PendingIntent.getActivity(
            this,
            0,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(getString(R.string.notification_service_title))
            .setContentText(getString(R.string.notification_service_text))
            .setContentIntent(openPending)
            .setOngoing(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }

    companion object {
        const val CHANNEL_ID = "pd_lock_screen_service_channel"
        const val WAKE_CHANNEL_ID = "pd_lock_screen_wake_channel"
        const val NOTIFICATION_ID = 4101
        const val WAKE_NOTIFICATION_ID = 4102
        const val REQ_FULL_SCREEN = 4103
        const val ACTION_STOP = "com.example.action.STOP_LOCK_COMPANION"

        private val _isRunning = MutableStateFlow(false)
        val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

        fun cancelWakeNotification(context: Context) {
            try {
                val nm = context.getSystemService(NotificationManager::class.java)
                nm?.cancel(WAKE_NOTIFICATION_ID)
            } catch (_: Exception) {}
        }

        fun inspectIntegrationStatus(context: Context, userEnabled: Boolean): IntegrationStatusSnapshot {
            val nm = context.getSystemService(NotificationManager::class.java)
            val pm = context.getSystemService(PowerManager::class.java)
            val km = context.getSystemService(KeyguardManager::class.java)

            val notifAllowed = NotificationManagerCompat.from(context).areNotificationsEnabled()
            val batteryUnrestricted = try {
                pm?.isIgnoringBatteryOptimizations(context.packageName) == true
            } catch (_: Exception) {
                false
            }
            val fullScreenAllowed = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                nm?.canUseFullScreenIntent() == true
            } else {
                true
            }
            return IntegrationStatusSnapshot(
                userEnabled = userEnabled,
                isServiceActuallyRunning = _isRunning.value,
                areNotificationsAllowed = notifAllowed,
                isBatteryUnrestricted = batteryUnrestricted,
                canUseFullScreenIntent = fullScreenAllowed,
                isDeviceKeyguardSecure = km?.isKeyguardSecure == true,
            )
        }

        fun start(context: Context) {
            val intent = Intent(context, LockScreenCompanionService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            val intent = Intent(context, LockScreenCompanionService::class.java)
            context.stopService(intent)
            _isRunning.value = false
        }
    }
}
