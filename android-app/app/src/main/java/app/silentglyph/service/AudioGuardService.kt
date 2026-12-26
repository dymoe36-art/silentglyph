package app.silentglyph.service

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import java.util.Locale
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import app.silentglyph.MainActivity
import app.silentglyph.R
import app.silentglyph.SilentGlyphApp

class AudioGuardService : Service() {

    companion object {
        const val CHANNEL_ID = "silentglyph_guard"
        const val NOTIF_ID = 1042
        const val ACTION_CYCLE_SHIELD = "app.silentglyph.action.CYCLE_SHIELD"
        const val ACTION_STOP_ALL = "app.silentglyph.action.STOP_ALL"
    }

    override fun onCreate() {
        super.onCreate()
        createChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val controller = (application as SilentGlyphApp).audioController
        when (intent?.action) {
            ACTION_CYCLE_SHIELD -> controller.cycleShieldMode()
            ACTION_STOP_ALL -> {
                controller.stopAll()
                stopSelf()
                return START_NOT_STICKY
            }
        }

        val state = controller.state.value
        if (!state.engineEnabled || !state.headset.isHeadsetConnected) { stopSelf(); return START_NOT_STICKY }
        val notification = buildNotification(
            shield = state.shieldMode.label,
            mask = state.maskSound.label,
            ceilingDb = state.volumeCeilingDb
        )

        try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val hasMicPermission = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
            val wantsMic = state.hearThroughEnabled || state.ambientDuckEnabled
            val type = if (wantsMic && hasMicPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK or
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
            } else {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
            }
            startForeground(NOTIF_ID, notification, type)
        } else {
            startForeground(NOTIF_ID, notification)
        }
        } catch (e: RuntimeException) {
            controller.stopAll("Фоновая обработка недоступна: ${e.javaClass.simpleName}")
            stopSelf()
            return START_NOT_STICKY
        }
        controller.onForegroundReady()
        return START_NOT_STICKY
    }

    private fun buildNotification(shield: String, mask: String, ceilingDb: Float): Notification {
        val openIntent = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE
        )
        val cycleIntent = PendingIntent.getService(
            this, 1, Intent(this, AudioGuardService::class.java).setAction(ACTION_CYCLE_SHIELD),
            PendingIntent.FLAG_IMMUTABLE
        )
        val stopIntent = PendingIntent.getService(
            this, 2, Intent(this, AudioGuardService::class.java).setAction(ACTION_STOP_ALL),
            PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_tile_shield)
            .setContentTitle("SILENT(0) · $shield")
            .setContentText("Фон: $mask · Порог: ${String.format(Locale.getDefault(), "%.1f", ceilingDb)} dBFS")
            .setOngoing(true)
            .setContentIntent(openIntent)
            .addAction(0, "Сменить режим", cycleIntent)
            .addAction(0, "Остановить всё", stopIntent)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }

    private fun createChannel() {
        val manager = getSystemService(NotificationManager::class.java) ?: return
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.notif_channel_name),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = getString(R.string.notif_channel_desc)
            setShowBadge(false)
        }
        manager.createNotificationChannel(channel)
    }

    override fun onDestroy() {
        (application as SilentGlyphApp).audioController.stopAll()
        super.onDestroy()
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        (application as SilentGlyphApp).audioController.stopAll()
        stopSelf()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
