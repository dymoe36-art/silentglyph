package app.silentglyph.audio

import android.content.Context
import android.content.BroadcastReceiver
import android.content.IntentFilter
import android.content.Intent
import android.Manifest
import android.content.pm.PackageManager
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import androidx.core.content.ContextCompat
import app.silentglyph.model.AppTab
import app.silentglyph.model.AudioUiState
import app.silentglyph.model.EqPreset
import app.silentglyph.model.HeadsetCatalog
import app.silentglyph.model.HeadsetVendor
import app.silentglyph.model.MaskSound
import app.silentglyph.model.ShieldMode
import app.silentglyph.model.VendorBatteryState
import app.silentglyph.service.AudioGuardService
import app.silentglyph.vendor.VendorAdapterRegistry
import app.silentglyph.vendor.VendorProtocolAdapter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay

class AudioController(private val context: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val dspEngine = DspEngine()
    private val playbackFocus = PlaybackFocus(context) { stopAll("Звук прерван другим приложением") }
    private val maskingEngine = SoundMaskingEngine(context, scope, ::onRuntimeFailure)
    private val awarenessEngine = AwarenessEngine(context, scope,
        onTelemetry = { level, triggered ->
            _state.update { it.copy(micLevel = level, ambientTriggered = triggered) }
        }, onError = ::onRuntimeFailure)
    private val toolsEngine = HeadsetToolsEngine(context, scope, onError = ::showMessage,
        acquireFocus = { playbackFocus.acquire("tools") },
        releaseFocus = { playbackFocus.release("tools") }) { status ->
        _state.update { it.copy(activeToolStatus = status) }
    }
    private var activeAdapter: VendorProtocolAdapter? = null
    private val mediaSessions = linkedSetOf<Int>()
    private var foregroundReady = false
    private var requestedMicrophone = false
    private var sleepJob: Job? = null
    private val noisyReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.action == AudioManager.ACTION_AUDIO_BECOMING_NOISY) stopAll("Наушники отключены. Звук остановлен.")
        }
    }
    private val deviceCallback = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>) = refreshHeadset(true)
        override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>) = refreshHeadset(true)
    }

    private val _state = MutableStateFlow(AudioUiState())
    val state: StateFlow<AudioUiState> = _state.asStateFlow()

    init {
        ContextCompat.registerReceiver(context, noisyReceiver,
            IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY), ContextCompat.RECEIVER_NOT_EXPORTED)
        refreshHeadset(applySavedProfile = true)
        (context.getSystemService(Context.AUDIO_SERVICE) as AudioManager)
            .registerAudioDeviceCallback(deviceCallback, Handler(Looper.getMainLooper()))
    }

    fun refreshHeadset(applySavedProfile: Boolean = false) {
        val info = toolsEngine.inspectActiveHeadset()
        val detectedVendor = HeadsetCatalog.detectVendor(info.name, info.typeLabel)
        val previous = _state.value.headset
        val deviceChanged = previous.address != info.address || previous.isHeadsetConnected != info.isHeadsetConnected
        if (previous.isHeadsetConnected && !info.isHeadsetConnected) stopAll("Наушники отключены. Звук остановлен.")
        var vendorSwitched = false
        _state.update { current ->
            val saved = if (deviceChanged && applySavedProfile && current.autoProfilePerDevice) {
                toolsEngine.loadDeviceProfile(info.address)
            } else null

            val deviceVendor = saved?.vendor ?: detectedVendor
            vendorSwitched = deviceChanged && info.isHeadsetConnected && deviceVendor != current.selectedVendor
            val nextVendor = if (vendorSwitched) deviceVendor else current.selectedVendor
            val profile = HeadsetCatalog.profileFor(nextVendor)
            val applyVendorRec = vendorSwitched && applySavedProfile

            val nextShield = saved?.shieldMode ?: if (applyVendorRec) profile.recommendedShield else current.shieldMode
            val nextPreset = saved?.eqPreset ?: if (applyVendorRec) profile.recommendedPreset else current.eqPreset
            val nextCeiling = saved?.volumeCeilingDb ?: if (applyVendorRec) profile.recommendedCeilingDb else current.volumeCeilingDb
            val nextMask = if (deviceChanged) MaskSound.OFF else current.maskSound

            current.copy(
                headset = info,
                selectedVendor = nextVendor,
                vendorBattery = if (vendorSwitched) VendorBatteryState() else current.vendorBattery,
                shieldMode = nextShield,
                eqPreset = nextPreset,
                eqGainsDb = saved?.eqGainsDb ?: if (applyVendorRec) profile.recommendedPreset.gainsDb else current.eqGainsDb,
                volumeCeilingDb = nextCeiling,
                maskSound = nextMask,
                customEq = saved?.customEq ?: current.customEq
            )
        }
        if (deviceChanged || vendorSwitched) {
            restartVendorTelemetry()
        }
        syncEngines()
    }

    fun attachMediaSession(sessionId: Int) {
        if (sessionId <= 0) return
        mediaSessions.remove(sessionId)
        mediaSessions.add(sessionId)
        _state.update { it.copy(lastAttachedSession = sessionId) }
        syncEngines()
    }

    fun detachMediaSession(sessionId: Int) {
        mediaSessions.remove(sessionId)
        _state.update { it.copy(lastAttachedSession = mediaSessions.lastOrNull() ?: 0) }
        syncEngines()
    }

    fun showMessage(message: String) = _state.update { it.copy(statusToast = message) }

    private fun canStartAudio(): Boolean {
        if (!_state.value.headset.isHeadsetConnected) {
            showMessage("Сначала подключите наушники")
            return false
        }
        return true
    }

    private fun canStartMicrophone(): Boolean {
        if (!canStartAudio()) return false
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            showMessage("Нужен доступ к микрофону")
            return false
        }
        return true
    }

    fun setTab(tab: AppTab) = _state.update { it.copy(activeTab = tab) }

    fun setPaletteOpen(open: Boolean) = _state.update { it.copy(paletteOpen = open) }

    fun clearToast() = _state.update { it.copy(statusToast = null) }

    fun toggleEngine() {
        if (_state.value.engineEnabled) {
            stopAll()
        } else if (canStartAudio()) {
            _state.update { it.copy(engineEnabled = true, runtimeError = null) }
            syncEngines()
        }
    }

    fun cycleShieldMode() {
        val next = _state.value.shieldMode.next()
        setShieldMode(next)
    }

    fun setShieldMode(mode: ShieldMode) {
        if (mode != ShieldMode.OFF && !canStartAudio()) return
        _state.update {
            it.copy(
                engineEnabled = true,
                shieldMode = mode,
                statusToast = "Коррекция: ${mode.label}"
            )
        }
        persistCurrentProfile()
        syncEngines()
    }

    fun applyPreset(preset: EqPreset) {
        if (!canStartAudio()) return
        _state.update {
            it.copy(
                engineEnabled = true,
                eqPreset = preset,
                eqGainsDb = preset.gainsDb,
                customEq = false,
                statusToast = "EQ → ${preset.label}"
            )
        }
        persistCurrentProfile()
        syncEngines()
    }

    fun setEqBand(index: Int, gainDb: Float) {
        if (index !in _state.value.eqGainsDb.indices || !gainDb.isFinite()) return
        _state.update { current ->
            val updated = current.eqGainsDb.toMutableList()
            updated[index] = gainDb.coerceIn(-12f, 12f)
            current.copy(eqGainsDb = updated, customEq = true)
        }
        persistCurrentProfile()
        syncEngines()
    }

    fun setVolumeCeiling(ceilingDb: Float) {
        _state.update { it.copy(volumeCeilingDb = ceilingDb.coerceIn(-12f, 0f)) }
        persistCurrentProfile()
        syncEngines()
    }

    fun setMaskSound(sound: MaskSound) {
        if (sound != MaskSound.OFF && !canStartAudio()) return
        _state.update {
            it.copy(
                engineEnabled = if (sound != MaskSound.OFF) true else it.engineEnabled,
                maskSound = sound,
                statusToast = if (sound == MaskSound.OFF) "Фон остановлен" else "Фон: ${sound.label}"
            )
        }
        persistCurrentProfile()
        syncEngines()
    }

    fun setMaskVolume(volume: Float) {
        _state.update { it.copy(maskVolume = volume.coerceIn(0f, 1f)) }
        syncEngines()
    }

    fun setHearThrough(enabled: Boolean) {
        if (enabled && !canStartMicrophone()) return
        _state.update {
            it.copy(
                engineEnabled = if (enabled) true else it.engineEnabled,
                hearThroughEnabled = enabled,
                statusToast = if (enabled) "Микрофон включён в наушниках" else "Микрофон остановлен"
            )
        }
        syncEngines()
    }

    fun setHearThroughGain(gain: Float) {
        _state.update { it.copy(hearThroughGain = gain.coerceIn(0f, 1.5f)) }
        syncEngines()
    }

    fun setAmbientDuck(enabled: Boolean) {
        if (enabled && !canStartMicrophone()) return
        _state.update {
            it.copy(
                engineEnabled = if (enabled) true else it.engineEnabled,
                ambientDuckEnabled = enabled,
                statusToast = if (enabled) "Приглушение включено" else "Приглушение выключено"
            )
        }
        syncEngines()
    }

    fun setAmbientDuckThreshold(threshold: Float) {
        _state.update { it.copy(ambientDuckThreshold = threshold.coerceIn(0.1f, 0.9f)) }
        syncEngines()
    }

    fun selectVendor(vendor: HeadsetVendor, applyRecommendations: Boolean = true) {
        val profile = HeadsetCatalog.profileFor(vendor)
        _state.update { current ->
            val nextPreset = if (applyRecommendations) profile.recommendedPreset else current.eqPreset
            current.copy(
                selectedVendor = vendor,
                vendorBattery = VendorBatteryState(),
                shieldMode = if (applyRecommendations) profile.recommendedShield else current.shieldMode,
                eqPreset = nextPreset,
                eqGainsDb = if (applyRecommendations) nextPreset.gainsDb else current.eqGainsDb,
                volumeCeilingDb = if (applyRecommendations) profile.recommendedCeilingDb else current.volumeCeilingDb,
                maskSound = current.maskSound,
                customEq = if (applyRecommendations) false else current.customEq,
                statusToast = "Профиль: ${vendor.shortBadge}"
            )
        }
        persistCurrentProfile()
        restartVendorTelemetry()
        syncEngines()
    }

    fun restartVendorTelemetry() {
        activeAdapter?.stopTelemetry()
        val s = _state.value
        if (!s.headset.isHeadsetConnected || s.selectedVendor != HeadsetVendor.AIRPODS) {
            activeAdapter = null
            return
        }
        val adapter = VendorAdapterRegistry.adapterFor(s.selectedVendor)
        activeAdapter = adapter
        adapter.startTelemetry(context, s.headset.address) { batt ->
            _state.update { it.copy(vendorBattery = batt) }
        }
    }

    fun runChannelCheck() {
        if (!canStartAudio()) return
        stopAll("Проверка каналов")
        toolsEngine.runChannelCheck()
    }
    fun runFindMyBuds() {
        if (!canStartAudio()) return
        stopAll("Поиск наушников")
        toolsEngine.runFindMyBuds()
    }
    fun cancelTool() = toolsEngine.cancelTool()

    fun executeCommand(id: String) {
        when (id) {
            "stop_all" -> stopAll()
            "timer_15" -> setSleepTimer(15)
            "timer_off" -> setSleepTimer(0)
            "shield_library" -> setShieldMode(ShieldMode.LIBRARY)
            "shield_strict" -> setShieldMode(ShieldMode.STRICT)
            "shield_soft" -> setShieldMode(ShieldMode.LOW)
            "shield_off" -> setShieldMode(ShieldMode.OFF)
            "preset_anti_leak" -> applyPreset(EqPreset.ANTI_LEAK)
            "preset_nothing" -> applyPreset(EqPreset.NOTHING_WARM)
            "preset_metro" -> applyPreset(EqPreset.METRO_MASK)
            "preset_voice" -> applyPreset(EqPreset.VOICE_CLARITY)
            "preset_night" -> applyPreset(EqPreset.NIGHT_SOFT)
            "preset_flat" -> applyPreset(EqPreset.FLAT)
            "mask_brown" -> setMaskSound(MaskSound.BROWN)
            "mask_pink" -> setMaskSound(MaskSound.PINK)
            "mask_cabin" -> setMaskSound(MaskSound.CABIN)
            "mask_rain" -> setMaskSound(MaskSound.RAIN)
            "mask_off" -> setMaskSound(MaskSound.OFF)
            "toggle_duck" -> setAmbientDuck(!_state.value.ambientDuckEnabled)
            "toggle_hear" -> setHearThrough(!_state.value.hearThroughEnabled)
            "tool_lr" -> runChannelCheck()
            "tool_find" -> runFindMyBuds()
            "vendor_nothing" -> selectVendor(HeadsetVendor.NOTHING)
            "vendor_airpods" -> selectVendor(HeadsetVendor.AIRPODS)
            "vendor_sony" -> selectVendor(HeadsetVendor.SONY)
            "vendor_samsung" -> selectVendor(HeadsetVendor.SAMSUNG_BUDS)
            "vendor_soundcore" -> selectVendor(HeadsetVendor.SOUNDCORE)
            "vendor_xiaomi" -> selectVendor(HeadsetVendor.XIAOMI)
            "vendor_huawei" -> selectVendor(HeadsetVendor.HUAWEI)
            "vendor_bose" -> selectVendor(HeadsetVendor.BOSE)
            "vendor_jbl" -> selectVendor(HeadsetVendor.JBL)
            "vendor_sennheiser" -> selectVendor(HeadsetVendor.SENNHEISER)
            "vendor_marshall" -> selectVendor(HeadsetVendor.MARSHALL)
            "vendor_wired" -> selectVendor(HeadsetVendor.WIRED)
        }
        _state.update { it.copy(paletteOpen = false) }
    }

    private fun persistCurrentProfile() {
        val s = _state.value
        if (!s.autoProfilePerDevice || !s.headset.isHeadsetConnected) return
        toolsEngine.saveDeviceProfile(
            s.headset.address,
            SavedDeviceProfile(
                shieldMode = s.shieldMode,
                eqPreset = s.eqPreset,
                volumeCeilingDb = s.volumeCeilingDb,
                maskSound = MaskSound.OFF,
                eqGainsDb = s.eqGainsDb,
                customEq = s.customEq,
                vendor = s.selectedVendor
            )
        )
    }

    private fun syncEngines() {
        val s = _state.value
        val backend = dspEngine.attachToSession(s.lastAttachedSession, s)
        _state.update { it.copy(dspBackend = backend) }
        if (s.engineEnabled && s.headset.isHeadsetConnected) {
            try {
                val wantsMic = s.hearThroughEnabled || s.ambientDuckEnabled
                if (!foregroundReady || requestedMicrophone != wantsMic) {
                    requestedMicrophone = wantsMic
                    ContextCompat.startForegroundService(context, Intent(context, AudioGuardService::class.java))
                } else {
                    updateRuntime()
                }
                // A newly requested microphone starts only after service type promotion.

            } catch (e: RuntimeException) {
                onRuntimeFailure("Не удалось запустить фоновый звук: ${e.javaClass.simpleName}")
            }
        } else {
            foregroundReady = false
            maskingEngine.stop()
            awarenessEngine.stop()
            context.stopService(Intent(context, AudioGuardService::class.java))
        }
    }

    fun onForegroundReady() {
        foregroundReady = true
        updateRuntime()
    }

    private fun updateRuntime() {
        val s = _state.value
        val active = s.engineEnabled && s.headset.isHeadsetConnected && foregroundReady
        val needsFocus = active && (s.maskSound != MaskSound.OFF || s.hearThroughEnabled)
        if (needsFocus && !playbackFocus.acquire()) {
            stopAll("Аудиовыход занят другим приложением")
            return
        }
        if (!needsFocus && s.activeToolStatus == null) playbackFocus.release()
        maskingEngine.update(if (active) s.maskSound else MaskSound.OFF, s.maskVolume)
        awarenessEngine.update(
            hearThroughEnabled = active && s.hearThroughEnabled,
            hearGain = s.hearThroughGain,
            duckEnabled = active && s.ambientDuckEnabled,
            threshold = s.ambientDuckThreshold
        )
    }

    private fun onRuntimeFailure(message: String) {
        scope.launch {
            stopAll(message)
            _state.update { it.copy(runtimeError = message) }
        }
    }

    fun setSleepTimer(minutes: Int) {
        sleepJob?.cancel()
        val duration = minutes.coerceIn(0, 120)
        _state.update { it.copy(sleepMinutesRemaining = duration) }
        if (duration == 0) return
        sleepJob = scope.launch {
            for (remaining in duration downTo 1) {
                _state.update { it.copy(sleepMinutesRemaining = remaining) }
                delay(60_000)
            }
            stopAll("Таймер завершён. Звук и микрофон остановлены.")
        }
    }

    fun stopAll(message: String = "Звук и микрофон остановлены") {
        sleepJob?.cancel()
        sleepJob = null
        _state.update { it.copy(engineEnabled = false, maskSound = MaskSound.OFF,
            hearThroughEnabled = false, ambientDuckEnabled = false, micLevel = 0f,
            ambientTriggered = false, activeToolStatus = null, sleepMinutesRemaining = 0, statusToast = message, dspBackend = "OFF") }
        foregroundReady = false
        requestedMicrophone = false
        playbackFocus.releaseAll()
        toolsEngine.cancelTool()
        maskingEngine.stop()
        awarenessEngine.stop()
        dspEngine.release()
        context.stopService(Intent(context, AudioGuardService::class.java))
    }

    fun releaseAll() {
        stopAll()
        runCatching { context.unregisterReceiver(noisyReceiver) }
        (context.getSystemService(Context.AUDIO_SERVICE) as AudioManager).unregisterAudioDeviceCallback(deviceCallback)
        activeAdapter?.stopTelemetry()
        activeAdapter = null
        maskingEngine.stop()
        awarenessEngine.stop()
        toolsEngine.cancelTool()
        dspEngine.release()
    }
}
