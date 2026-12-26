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
                controller.releaseAll()
                stopSelf()
                return START_NOT_STICKY
            }
        }

        val state = controller.state.value
        val notification = buildNotification(
            shield = state.shieldMode.label,
            mask = state.maskSound.label,
            ceilingDb = state.volumeCeilingDb
        )

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val hasMicPermission = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
            val wantsMic = state.hearThroughEnabled || state.ambientDuckEnabled
            val type = if (wantsMic && hasMicPermission) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK or
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
            } else {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
            }
            startForeground(NOTIF_ID, notification, type)
        } else {
            startForeground(NOTIF_ID, notification)
        }
        return START_STICKY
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
            .setContentTitle("SILENT(0) · SHIELD $shield")
            .setContentText("CEILING ${String.format("%.1f", ceilingDb)} dB · MASK $mask")
            .setOngoing(true)
            .setContentIntent(openIntent)
            .addAction(0, "Cycle Shield", cycleIntent)
            .addAction(0, "Stop", stopIntent)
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

    override fun onBind(intent: Intent?): IBinder? = null
}
