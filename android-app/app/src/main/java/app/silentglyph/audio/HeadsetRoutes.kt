package app.silentglyph.audio

import android.content.Context
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.media.AudioRouting
import android.media.AudioTrack
import android.os.Build
import android.os.Handler
import android.os.Looper

internal object HeadsetRoutes {
    fun isHeadset(type: Int): Boolean = type in setOf(
        AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
        AudioDeviceInfo.TYPE_WIRED_HEADPHONES, AudioDeviceInfo.TYPE_WIRED_HEADSET,
        AudioDeviceInfo.TYPE_USB_HEADSET, AudioDeviceInfo.TYPE_USB_DEVICE) ||
        (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && type == AudioDeviceInfo.TYPE_BLE_HEADSET)

    fun find(context: Context): AudioDeviceInfo? = context.getSystemService(AudioManager::class.java)
        .getDevices(AudioManager.GET_DEVICES_OUTPUTS).firstOrNull { isHeadset(it.type) }

    fun protect(track: AudioTrack, context: Context, onLost: () -> Unit) {
        val device = checkNotNull(find(context)) { "Headphones disconnected" }
        check(track.setPreferredDevice(device)) { "Headphone routing rejected" }
        track.addOnRoutingChangedListener(AudioRouting.OnRoutingChangedListener { routing ->
            val route = routing.routedDevice
            if (route != null && !isHeadset(route.type)) {
                runCatching { track.pause(); track.flush() }
                onLost()
            }
        }, Handler(Looper.getMainLooper()))
    }
}
