package app.silentglyph.audio

import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import app.silentglyph.model.AppTab
import app.silentglyph.model.AudioUiState
import app.silentglyph.model.EqPreset
import app.silentglyph.model.HardwareAncMode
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

class AudioController(private val context: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val dspEngine = DspEngine()
    private val maskingEngine = SoundMaskingEngine(scope)
    private val awarenessEngine = AwarenessEngine(context, scope) { level, triggered ->
        _state.update { it.copy(micLevel = level, ambientTriggered = triggered) }
    }
    private val toolsEngine = HeadsetToolsEngine(context, scope) { status ->
        _state.update { it.copy(activeToolStatus = status) }
    }
    private var activeAdapter: VendorProtocolAdapter? = null

    private val _state = MutableStateFlow(AudioUiState())
    val state: StateFlow<AudioUiState> = _state.asStateFlow()

    init {
        _state.update { current ->
            current.copy(
                vendorFeatureStates = HeadsetCatalog.profileFor(HeadsetVendor.NOTHING)
                    .specialToggles
                    .associate { it.id to it.defaultEnabled }
            )
        }
        refreshHeadset(applySavedProfile = true)
        syncEngines()
    }

    fun refreshHeadset(applySavedProfile: Boolean = false) {
        val info = toolsEngine.inspectActiveHeadset()
        val detectedVendor = HeadsetCatalog.detectVendor(info.name, info.typeLabel)
        var vendorSwitched = false
        _state.update { current ->
            val saved = if (applySavedProfile && current.autoProfilePerDevice) {
                toolsEngine.loadDeviceProfile(info.address)
            } else null

            vendorSwitched = info.isHeadsetConnected && detectedVendor != current.selectedVendor
            val nextVendor = if (vendorSwitched) detectedVendor else current.selectedVendor
            val profile = HeadsetCatalog.profileFor(nextVendor)
            val applyVendorRec = vendorSwitched && applySavedProfile

            val nextShield = saved?.shieldMode ?: if (applyVendorRec) profile.recommendedShield else current.shieldMode
            val nextPreset = saved?.eqPreset ?: if (applyVendorRec) profile.recommendedPreset else current.eqPreset
            val nextCeiling = saved?.volumeCeilingDb ?: if (applyVendorRec) profile.recommendedCeilingDb else current.volumeCeilingDb
            val nextMask = saved?.maskSound ?: if (applyVendorRec) profile.recommendedMask else current.maskSound

            current.copy(
                headset = info,
                selectedVendor = nextVendor,
                vendorBattery = if (vendorSwitched) VendorBatteryState() else current.vendorBattery,
                hardwareAncMode = if (vendorSwitched) {
                    profile.ancModes.firstOrNull() ?: HardwareAncMode.OFF
                } else current.hardwareAncMode,
                vendorFeatureStates = if (vendorSwitched) {
                    profile.specialToggles.associate { it.id to it.defaultEnabled }
                } else current.vendorFeatureStates,
                vendorStatusNote = if (vendorSwitched) null else current.vendorStatusNote,
                shieldMode = nextShield,
                eqPreset = nextPreset,
                eqGainsDb = saved?.eqPreset?.gainsDb ?: if (applyVendorRec) profile.recommendedPreset.gainsDb else current.eqGainsDb,
                volumeCeilingDb = nextCeiling,
                maskSound = nextMask
            )
        }
        if (vendorSwitched || info.isHeadsetConnected || activeAdapter != null) {
            restartVendorTelemetry()
        }
        syncEngines()
    }

    fun attachMediaSession(sessionId: Int) {
        val backend = dspEngine.attachToSession(sessionId, _state.value)
        _state.update { it.copy(lastAttachedSession = sessionId, dspBackend = backend) }
    }

    fun detachMediaSession(sessionId: Int) {
        if (_state.value.lastAttachedSession == sessionId) {
            attachMediaSession(0)
        }
    }

    fun setTab(tab: AppTab) = _state.update { it.copy(activeTab = tab) }

    fun setPaletteOpen(open: Boolean) = _state.update { it.copy(paletteOpen = open) }

    fun clearToast() = _state.update { it.copy(statusToast = null) }

    fun toggleEngine() {
        _state.update {
            it.copy(
                engineEnabled = !it.engineEnabled,
                statusToast = if (!it.engineEnabled) "ENGINE ONLINE" else "ENGINE BYPASSED"
            )
        }
        syncEngines()
    }

    fun cycleShieldMode() {
        val next = _state.value.shieldMode.next()
        setShieldMode(next)
    }

    fun setShieldMode(mode: ShieldMode) {
        _state.update {
            it.copy(
                engineEnabled = true,
                shieldMode = mode,
                statusToast = "SHIELD → ${mode.label}"
            )
        }
        persistCurrentProfile()
        syncEngines()
    }

    fun applyPreset(preset: EqPreset) {
        _state.update {
            it.copy(
                engineEnabled = true,
                eqPreset = preset,
                eqGainsDb = preset.gainsDb,
                statusToast = "EQ → ${preset.label}"
            )
        }
        persistCurrentProfile()
        syncEngines()
    }

    fun setEqBand(index: Int, gainDb: Float) {
        _state.update { current ->
            val updated = current.eqGainsDb.toMutableList()
            updated[index] = gainDb.coerceIn(-12f, 12f)
            current.copy(eqGainsDb = updated)
        }
        syncEngines()
    }

    fun setVolumeCeiling(ceilingDb: Float) {
        _state.update { it.copy(volumeCeilingDb = ceilingDb.coerceIn(-12f, 0f)) }
        persistCurrentProfile()
        syncEngines()
    }

    fun setBassBoost(percent: Int) {
        _state.update { it.copy(bassBoostPercent = percent.coerceIn(0, 100)) }
        syncEngines()
    }

    fun setSpatialWidth(percent: Int) {
        _state.update { it.copy(spatialWidthPercent = percent.coerceIn(0, 100)) }
        syncEngines()
    }

    fun toggleMonoDownmix() {
        _state.update {
            it.copy(
                monoDownmixRequested = !it.monoDownmixRequested,
                statusToast = if (!it.monoDownmixRequested) "WIDTH LOCKED (MONO)" else "STEREO ACTIVE"
            )
        }
        syncEngines()
    }

    fun setMaskSound(sound: MaskSound) {
        _state.update {
            it.copy(
                maskSound = sound,
                statusToast = if (sound == MaskSound.OFF) "MASK STOPPED" else "MASK → ${sound.label}"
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
        _state.update {
            it.copy(
                hearThroughEnabled = enabled,
                statusToast = if (enabled) "HEAR-THROUGH LIVE" else "HEAR-THROUGH OFF"
            )
        }
        syncEngines()
    }

    fun setHearThroughGain(gain: Float) {
        _state.update { it.copy(hearThroughGain = gain.coerceIn(0f, 1.5f)) }
        syncEngines()
    }

    fun setAmbientDuck(enabled: Boolean) {
        _state.update {
            it.copy(
                ambientDuckEnabled = enabled,
                statusToast = if (enabled) "AMBIENT DUCK ON" else "AMBIENT DUCK OFF"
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
                hardwareAncMode = profile.ancModes.firstOrNull() ?: HardwareAncMode.OFF,
                vendorFeatureStates = profile.specialToggles.associate { it.id to it.defaultEnabled },
                vendorStatusNote = null,
                shieldMode = if (applyRecommendations) profile.recommendedShield else current.shieldMode,
                eqPreset = nextPreset,
                eqGainsDb = if (applyRecommendations) nextPreset.gainsDb else current.eqGainsDb,
                volumeCeilingDb = if (applyRecommendations) profile.recommendedCeilingDb else current.volumeCeilingDb,
                maskSound = if (applyRecommendations) profile.recommendedMask else current.maskSound,
                statusToast = "PROFILE → ${vendor.shortBadge}"
            )
        }
        restartVendorTelemetry()
        syncEngines()
    }

    fun setHardwareAnc(mode: HardwareAncMode) {
        val s = _state.value
        _state.update { it.copy(hardwareAncMode = mode) }
        scope.launch(Dispatchers.IO) {
            val result = VendorAdapterRegistry.adapterFor(s.selectedVendor)
                .setAncMode(context, s.headset.address, mode)
            _state.update {
                it.copy(
                    vendorStatusNote = result.message,
                    statusToast = result.message
                )
            }
        }
    }

    fun setVendorAmbientLevel(level: Int) {
        val clamped = level.coerceIn(0, 20)
        val s = _state.value
        _state.update { it.copy(vendorAmbientLevel = clamped) }
        scope.launch(Dispatchers.IO) {
            val result = VendorAdapterRegistry.adapterFor(s.selectedVendor)
                .setAmbientLevel(context, s.headset.address, clamped)
            _state.update { it.copy(vendorStatusNote = result.message) }
        }
    }

    fun toggleVendorFeature(featureId: String) {
        val s = _state.value
        val currentValue = s.vendorFeatureStates[featureId] ?: false
        val nextValue = !currentValue
        val updatedFeatures = s.vendorFeatureStates.toMutableMap().apply {
            this[featureId] = nextValue
        }
        val syncDuck = featureId == "apl_conv_duck" || featureId == "sny_speak_chat" || featureId == "sam_voice_detect"
        _state.update { current ->
            current.copy(
                vendorFeatureStates = updatedFeatures,
                ambientDuckEnabled = if (syncDuck) nextValue else current.ambientDuckEnabled
            )
        }
        if (syncDuck) {
            syncEngines()
        }
        val toggle = s.vendorProfile.specialToggles.firstOrNull { it.id == featureId }
        if (toggle?.requiresProtocol == true) {
            scope.launch(Dispatchers.IO) {
                val result = VendorAdapterRegistry.adapterFor(s.selectedVendor)
                    .setSpecialFeature(context, s.headset.address, featureId, nextValue)
                _state.update { it.copy(vendorStatusNote = result.message) }
            }
        }
    }

    fun restartVendorTelemetry() {
        activeAdapter?.stopTelemetry()
        val s = _state.value
        val adapter = VendorAdapterRegistry.adapterFor(s.selectedVendor)
        activeAdapter = adapter
        adapter.startTelemetry(context, s.headset.address) { batt ->
            _state.update { it.copy(vendorBattery = batt) }
        }
    }

    fun runChannelCheck() = toolsEngine.runChannelCheck()
    fun runWaterDustEject() = toolsEngine.runWaterDustEject()
    fun runFindMyBuds() = toolsEngine.runFindMyBuds()
    fun cancelTool() = toolsEngine.cancelTool()

    fun executeCommand(id: String) {
        when (id) {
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
            "tool_clean" -> runWaterDustEject()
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
        if (!s.autoProfilePerDevice) return
        toolsEngine.saveDeviceProfile(
            s.headset.address,
            SavedDeviceProfile(
                shieldMode = s.shieldMode,
                eqPreset = s.eqPreset,
                volumeCeilingDb = s.volumeCeilingDb,
                maskSound = s.maskSound
            )
        )
    }

    private fun syncEngines() {
        val s = _state.value
        val backend = dspEngine.attachToSession(s.lastAttachedSession, s)
        if (backend != s.dspBackend) {
            _state.update { it.copy(dspBackend = backend) }
        }
        maskingEngine.update(s.maskSound, s.maskVolume)
        awarenessEngine.update(
            hearThroughEnabled = s.hearThroughEnabled,
            hearGain = s.hearThroughGain,
            duckEnabled = s.ambientDuckEnabled,
            threshold = s.ambientDuckThreshold
        )

        val shouldRunService = s.engineEnabled &&
            (s.shieldMode != ShieldMode.OFF || s.maskSound != MaskSound.OFF || s.hearThroughEnabled || s.ambientDuckEnabled)
        runCatching {
            val intent = Intent(context, AudioGuardService::class.java)
            if (shouldRunService) {
                ContextCompat.startForegroundService(context, intent)
            } else {
                context.stopService(intent)
            }
        }
    }

    fun releaseAll() {
        activeAdapter?.stopTelemetry()
        activeAdapter = null
        maskingEngine.stop()
        awarenessEngine.stop()
        toolsEngine.cancelTool()
        dspEngine.release()
    }
}
