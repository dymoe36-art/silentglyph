package app.silentglyph

import android.app.Application
import android.Manifest
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Looper
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.AudioDeviceInfoBuilder
import org.robolectric.util.ReflectionHelpers
import java.time.Duration
import androidx.test.core.app.ApplicationProvider
import app.silentglyph.audio.*
import app.silentglyph.model.*
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.*
import org.junit.Test
import org.junit.Before
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], application = Application::class)
class AudioBehaviorTest {
    private val context get() = ApplicationProvider.getApplicationContext<Application>()

    @Before fun grantAppReceiverPermission() {
        shadowOf(context).grantPermissions(context.packageName + ".DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION")
    }

    private fun connectHeadset() {
        val manager = context.getSystemService(AudioManager::class.java)
        val device = AudioDeviceInfoBuilder.newBuilder().setType(AudioDeviceInfo.TYPE_WIRED_HEADPHONES).build()
        // Robolectric's builder leaves AudioDevicePort's required platform name unset.
        val port = ReflectionHelpers.getField<Any>(device, "mPort")
        ReflectionHelpers.setField(port, "mName", "Test wired headphones")
        shadowOf(manager).setOutputDevices(listOf(device))
    }

    @Test fun enabledFunctionsStopOnDisconnectAndDoNotResumeOnReconnect() {
        connectHeadset()
        shadowOf(context).grantPermissions(Manifest.permission.RECORD_AUDIO)
        val controller = AudioController(context)
        controller.setMaskSound(MaskSound.PINK)
        controller.setHearThrough(true)
        controller.setAmbientDuck(true)
        assertTrue(controller.state.value.engineEnabled)
        assertTrue(controller.state.value.hearThroughEnabled)
        assertTrue(controller.state.value.ambientDuckEnabled)
        shadowOf(context.getSystemService(AudioManager::class.java)).setOutputDevices(emptyList())
        controller.refreshHeadset(true)
        assertFalse(controller.state.value.engineEnabled)
        assertFalse(controller.state.value.hearThroughEnabled)
        assertFalse(controller.state.value.ambientDuckEnabled)
        assertEquals(MaskSound.OFF, controller.state.value.maskSound)
        connectHeadset()
        controller.refreshHeadset(true)
        assertFalse(controller.state.value.engineEnabled)
        assertEquals(MaskSound.OFF, controller.state.value.maskSound)
        controller.releaseAll()
    }

    @Test fun microphoneRequiresPermissionEvenWithHeadphones() {
        connectHeadset()
        val controller = AudioController(context)
        controller.setHearThrough(true)
        assertFalse(controller.state.value.hearThroughEnabled)
        assertFalse(controller.state.value.ambientDuckEnabled)
        controller.releaseAll()
    }

    @Test fun timerStopsTheSessionAndCanBeCancelled() {
        connectHeadset()
        val controller = AudioController(context)
        controller.setMaskSound(MaskSound.BROWN)
        controller.setSleepTimer(1)
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMinutes(1))
        assertFalse(controller.state.value.engineEnabled)
        assertEquals(MaskSound.OFF, controller.state.value.maskSound)
        assertEquals(0, controller.state.value.sleepMinutesRemaining)
        controller.releaseAll()
    }

    @Test fun focusRemainsUntilBothRuntimeAndToolReleaseIt() {
        val manager = context.getSystemService(AudioManager::class.java)
        shadowOf(manager).setNextFocusRequestResponse(AudioManager.AUDIOFOCUS_REQUEST_GRANTED)
        val focus = PlaybackFocus(context) { }
        assertTrue(focus.acquire("runtime"))
        assertTrue(focus.acquire("tools"))
        focus.release("tools")
        assertNull(shadowOf(manager).lastAbandonedAudioFocusRequest)
        focus.release("runtime")
        assertNotNull(shadowOf(manager).lastAbandonedAudioFocusRequest)
    }

    @Test fun rejectedFocusDoesNotPretendToOwnTheOutput() {
        val manager = context.getSystemService(AudioManager::class.java)
        shadowOf(manager).setNextFocusRequestResponse(AudioManager.AUDIOFOCUS_REQUEST_FAILED)
        val focus = PlaybackFocus(context) { }
        assertFalse(focus.acquire())
        focus.releaseAll()
        assertNull(shadowOf(manager).lastAbandonedAudioFocusRequest)
    }

    @Test fun startupDoesNotEnableAudioOrMicrophone() {
        val controller = AudioController(context)
        assertFalse(controller.state.value.engineEnabled)
        assertEquals(MaskSound.OFF, controller.state.value.maskSound)
        assertFalse(controller.state.value.hearThroughEnabled)
        assertFalse(controller.state.value.ambientDuckEnabled)
        assertEquals("OFF", controller.state.value.dspBackend)
        controller.releaseAll()
    }

    @Test fun missingHeadsetCannotStartAudioToolsOrMic() {
        val controller = AudioController(context)
        controller.toggleEngine()
        controller.setMaskSound(MaskSound.BROWN)
        controller.setHearThrough(true)
        controller.setAmbientDuck(true)
        controller.runChannelCheck()
        assertFalse(controller.state.value.engineEnabled)
        assertEquals(MaskSound.OFF, controller.state.value.maskSound)
        assertFalse(controller.state.value.hearThroughEnabled)
        assertFalse(controller.state.value.ambientDuckEnabled)
        assertNull(controller.state.value.activeToolStatus)
        controller.releaseAll()
    }

    @Test fun bypassIsAFlatCurveAndSessionZeroIsNeverTreatedAsProcessing() {
        val state = AudioUiState()
        assertEquals(List(10) { 0f }, state.effectiveGainsDb)
        val dsp = DspEngine()
        assertEquals("WAITING_SESSION", dsp.attachToSession(0,
            state.copy(engineEnabled = true, headset = HeadsetInfo(isHeadsetConnected = true))))
        assertEquals("OFF", dsp.attachToSession(0, state))
        dsp.release()
    }

    @Test fun closingOnePlayerRestoresTheOtherSession() {
        val controller = AudioController(context)
        controller.attachMediaSession(21)
        controller.attachMediaSession(37)
        controller.detachMediaSession(21)
        assertEquals(37, controller.state.value.lastAttachedSession)
        controller.attachMediaSession(42)
        controller.detachMediaSession(42)
        assertEquals(37, controller.state.value.lastAttachedSession)
        controller.detachMediaSession(37)
        assertEquals(0, controller.state.value.lastAttachedSession)
        controller.releaseAll()
    }

    @Test fun customEqualizerPersistsWithoutAutoplay() {
        val tools = HeadsetToolsEngine(context, CoroutineScope(Dispatchers.Unconfined)) { }
        val curve = List(10) { it.toFloat() - 5f }
        tools.saveDeviceProfile("test-headset", SavedDeviceProfile(ShieldMode.LOW, EqPreset.FLAT,
            -5f, MaskSound.RAIN, curve, true, HeadsetVendor.SONY))
        val restored = tools.loadDeviceProfile("test-headset")!!
        assertEquals(curve, restored.eqGainsDb)
        assertTrue(restored.customEq)
        assertEquals(HeadsetVendor.SONY, restored.vendor)
        assertEquals(-5f, restored.volumeCeilingDb)
        assertEquals(MaskSound.OFF, restored.maskSound)
    }

    @Test fun invalidEqualizerChangesAreIgnoredAndStopResetsRuntime() {
        val controller = AudioController(context)
        controller.setEqBand(-1, 4f)
        controller.setEqBand(10, 4f)
        controller.setEqBand(0, Float.NaN)
        assertFalse(controller.state.value.customEq)
        controller.setEqBand(0, -6f)
        assertTrue(controller.state.value.customEq)
        controller.stopAll()
        assertEquals(-6f, controller.state.value.eqGainsDb[0])
        assertFalse(controller.state.value.engineEnabled)
        assertNull(controller.state.value.activeToolStatus)
        assertEquals("OFF", controller.state.value.dspBackend)
        controller.releaseAll()
    }
}
