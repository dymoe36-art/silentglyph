package app.silentglyph

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import app.silentglyph.ui.SilentGlyphScreen
import app.silentglyph.ui.theme.SilentGlyphTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val controller = (application as SilentGlyphApp).audioController
        controller.refreshHeadset(applySavedProfile = true)

        setContent {
            SilentGlyphTheme {
                SilentGlyphScreen(controller = controller)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        (application as SilentGlyphApp).audioController.refreshHeadset(applySavedProfile = false)
    }
}
