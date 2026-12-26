package app.silentglyph

import android.app.Application
import app.silentglyph.audio.AudioController

class SilentGlyphApp : Application() {
    lateinit var audioController: AudioController
        private set

    override fun onCreate() {
        super.onCreate()
        audioController = AudioController(this)
    }
}
