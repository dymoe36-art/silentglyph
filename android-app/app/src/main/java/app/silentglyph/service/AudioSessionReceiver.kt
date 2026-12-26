package app.silentglyph.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.media.audiofx.AudioEffect
import app.silentglyph.SilentGlyphApp

/**
 * Attaches Anti-Leak DSP to the active music/podcast player session automatically whenever
 * Spotify, YouTube Music, or other apps announce an audio effect session.
 */
class AudioSessionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val sessionId = intent.getIntExtra(AudioEffect.EXTRA_AUDIO_SESSION, 0)
        if (sessionId == 0) return
        val controller = (context.applicationContext as? SilentGlyphApp)?.audioController ?: return
        when (intent.action) {
            AudioEffect.ACTION_OPEN_AUDIO_EFFECT_CONTROL_SESSION -> controller.attachMediaSession(sessionId)
            AudioEffect.ACTION_CLOSE_AUDIO_EFFECT_CONTROL_SESSION -> controller.detachMediaSession(sessionId)
        }
    }
}
