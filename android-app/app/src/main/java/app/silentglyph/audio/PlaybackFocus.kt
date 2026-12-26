package app.silentglyph.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Handler
import android.os.Looper

/** Own generated audio yields to calls and other focus owners, without automatic resumption. */
class PlaybackFocus(context: Context, onInterrupted: () -> Unit) {
    private val manager = context.getSystemService(AudioManager::class.java)
    private var held = false
    private val owners = mutableSetOf<String>()
    private val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
        .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
        .setOnAudioFocusChangeListener({ change ->
            if (change == AudioManager.AUDIOFOCUS_LOSS || change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT ||
                change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK) {
                synchronized(this) { held = false; owners.clear() }
                onInterrupted()
            }
        }, Handler(Looper.getMainLooper()))
        .build()

    @Synchronized
    fun acquire(owner: String = "runtime"): Boolean {
        if (held) { owners.add(owner); return true }
        held = manager.requestAudioFocus(request) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        if (held) owners.add(owner)
        return held
    }

    @Synchronized
    fun release(owner: String = "runtime") {
        owners.remove(owner)
        if (owners.isEmpty() && held) {
            manager.abandonAudioFocusRequest(request)
            held = false
        }
    }

    @Synchronized
    fun releaseAll() {
        owners.clear()
        if (held) manager.abandonAudioFocusRequest(request)
        held = false
    }
}
