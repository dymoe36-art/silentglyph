package app.silentglyph.model

import androidx.compose.runtime.Immutable

enum class ShieldMode(
    val label: String,
    val shortCode: String,
    val description: String,
    val leakReductionDb: Float,
    val ceilingDb: Float,
    val bandOffsetsDb: FloatArray
) {
    OFF(
        label = "OFF",
        shortCode = "00",
        description = "Bypass leakage attenuation",
        leakReductionDb = 0f,
        ceilingDb = 0f,
        bandOffsetsDb = floatArrayOf(0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f)
    ),
    LOW(
        label = "SOFT",
        shortCode = "01",
        description = "Mild 2–6 kHz trim for quiet offices",
        leakReductionDb = -3.5f,
        ceilingDb = -1.5f,
        bandOffsetsDb = floatArrayOf(0f, 0.5f, 0.5f, 0f, 0f, -0.5f, -2.0f, -3.5f, -2.5f, -1.5f)
    ),
    STRICT(
        label = "STRICT",
        shortCode = "02",
        description = "Anti-bleed notch + compression for transit",
        leakReductionDb = -7.5f,
        ceilingDb = -4.0f,
        bandOffsetsDb = floatArrayOf(-0.5f, 1.0f, 1.0f, 0.5f, 0f, -1.5f, -4.5f, -7.5f, -6.0f, -3.5f)
    ),
    LIBRARY(
        label = "LIBRARY",
        shortCode = "03",
        description = "Maximum privacy near silent neighbors",
        leakReductionDb = -11.0f,
        ceilingDb = -7.5f,
        bandOffsetsDb = floatArrayOf(-1.5f, 1.0f, 1.5f, 1.0f, 0f, -3.0f, -7.0f, -11.0f, -9.5f, -6.0f)
    );

    fun next(): ShieldMode {
        val all = entries
        return all[(ordinal + 1) % all.size]
    }
}

enum class EqPreset(
    val id: String,
    val label: String,
    val subtitle: String,
    val gainsDb: List<Float>
) {
    ANTI_LEAK(
        id = "anti_leak",
        label = "ANTI-LEAK",
        subtitle = "Warm body, tamed sibilance",
        gainsDb = listOf(1.5f, 2.0f, 1.0f, 0f, 0f, -1.0f, -3.0f, -4.5f, -3.5f, -2.0f)
    ),
    NOTHING_WARM(
        id = "nothing_warm",
        label = "NOTHING(W)",
        subtitle = "Punchy sub, crisp controlled highs",
        gainsDb = listOf(3.0f, 2.5f, 0.5f, -1.0f, 0f, 1.0f, 0.5f, -0.5f, 1.0f, 1.5f)
    ),
    METRO_MASK(
        id = "metro_mask",
        label = "METRO",
        subtitle = "Sub-bass lift to cut rumble perception",
        gainsDb = listOf(4.0f, 3.5f, 2.0f, 0.5f, -0.5f, 0.5f, 1.0f, -1.5f, -2.0f, -1.5f)
    ),
    VOICE_CLARITY(
        id = "voice_clarity",
        label = "VOICE",
        subtitle = "Podcasts & speech at low volume",
        gainsDb = listOf(-4.0f, -2.5f, -1.0f, 1.5f, 3.0f, 3.5f, 1.5f, -1.0f, -2.5f, -3.0f)
    ),
    NIGHT_SOFT(
        id = "night_soft",
        label = "NIGHT",
        subtitle = "Reduced transients for late listening",
        gainsDb = listOf(1.0f, 1.5f, 0.5f, 0f, 0.5f, 0f, -2.0f, -4.0f, -5.0f, -4.0f)
    ),
    FLAT(
        id = "flat",
        label = "FLAT",
        subtitle = "Neutral reference response",
        gainsDb = listOf(0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f)
    )
}

enum class MaskSound(val label: String, val tag: String) {
    OFF("OFF", "00"),
    BROWN("BROWN", "BR"),
    PINK("PINK", "PK"),
    CABIN("CABIN", "CB"),
    RAIN("RAIN", "RN")
}

enum class AppTab(val label: String) {
    HOME("HOME"),
    BUDS("BUDS"),
    DSP("DSP"),
    MASK("MASK"),
    TOOLS("TOOLS")
}

@Immutable
data class HeadsetInfo(
    val name: String = "NO HEADSET",
    val address: String = "default",
    val typeLabel: String = "SPEAKER",
    val isHeadsetConnected: Boolean = false,
    val batteryPercent: Int? = null,
    val sampleRateHz: Int = 48000,
    val supportsDynamics: Boolean = true
)

@Immutable
data class AudioUiState(
    val activeTab: AppTab = AppTab.HOME,
    val engineEnabled: Boolean = true,
    val shieldMode: ShieldMode = ShieldMode.STRICT,
    val eqPreset: EqPreset = EqPreset.ANTI_LEAK,
    val eqGainsDb: List<Float> = EqPreset.ANTI_LEAK.gainsDb,
    val volumeCeilingDb: Float = -3.0f,
    val bassBoostPercent: Int = 25,
    val spatialWidthPercent: Int = 15,
    val monoDownmixRequested: Boolean = false,
    val maskSound: MaskSound = MaskSound.OFF,
    val maskVolume: Float = 0.28f,
    val hearThroughEnabled: Boolean = false,
    val hearThroughGain: Float = 0.55f,
    val ambientDuckEnabled: Boolean = false,
    val ambientDuckThreshold: Float = 0.35f,
    val ambientTriggered: Boolean = false,
    val micLevel: Float = 0f,
    val activeToolStatus: String? = null,
    val lastAttachedSession: Int = 0,
    val dspBackend: String = "DYNAMICS_PROC",
    val headset: HeadsetInfo = HeadsetInfo(),
    val paletteOpen: Boolean = false,
    val statusToast: String? = null,
    val autoProfilePerDevice: Boolean = true,
    val selectedVendor: HeadsetVendor = HeadsetVendor.NOTHING,
    val vendorBattery: VendorBatteryState = VendorBatteryState(),
    val hardwareAncMode: HardwareAncMode = HardwareAncMode.ANC_HIGH,
    val vendorAmbientLevel: Int = 10,
    val vendorFeatureStates: Map<String, Boolean> = emptyMap(),
    val vendorStatusNote: String? = null
) {
    val vendorProfile: VendorProfile
        get() = HeadsetCatalog.profileFor(selectedVendor)

    val effectiveGainsDb: List<Float>
        get() = eqGainsDb.mapIndexed { idx, userGain ->
            (userGain + shieldMode.bandOffsetsDb[idx] + vendorProfile.extraOffsetsDb[idx]).coerceIn(-15f, 12f)
        }
}

val EQ_FREQUENCIES_HZ = floatArrayOf(
    31f, 63f, 125f, 250f, 500f, 1000f, 2000f, 4000f, 8000f, 16000f
)

val EQ_LABELS = listOf("31", "63", "125", "250", "500", "1k", "2k", "4k", "8k", "16k")

enum class CommandCategory(val label: String) {
    SHIELD("SHIELD"),
    VENDOR("BRAND"),
    DSP("DSP"),
    MASK("MASK"),
    AWARENESS("MIC"),
    TOOLS("TOOLS")
}

data class QuickCommand(
    val id: String,
    val title: String,
    val subtitle: String,
    val shortcut: String,
    val category: CommandCategory,
    val keywords: String
)

val RAYCAST_COMMANDS = listOf(
    QuickCommand("shield_library", "Leak Shield: LIBRARY", "Max -11 dB bleed cut + -7.5 dB ceiling", "⌘1", CommandCategory.SHIELD, "leak shield library quiet silence privacy тише библиотека"),
    QuickCommand("shield_strict", "Leak Shield: STRICT", "Cut 2–8 kHz leakage for transit & office", "⌘2", CommandCategory.SHIELD, "leak shield strict metro office шумоизоляция метро"),
    QuickCommand("shield_soft", "Leak Shield: SOFT", "Light sibilance softening", "⌘3", CommandCategory.SHIELD, "leak shield soft mild"),
    QuickCommand("shield_off", "Leak Shield: OFF", "Bypass anti-leak notch", "⌘0", CommandCategory.SHIELD, "leak off bypass disable выкл"),
    QuickCommand("preset_anti_leak", "EQ: Anti-Leak", "Warm body, recessed bleed frequencies", "E1", CommandCategory.DSP, "eq preset anti leak"),
    QuickCommand("preset_nothing", "EQ: Nothing(W)", "Balanced punch & controlled treble", "E2", CommandCategory.DSP, "eq warm nothing bass"),
    QuickCommand("preset_metro", "EQ: Metro Mask", "Low-end lift to beat train rumble", "E3", CommandCategory.DSP, "eq metro subway bass"),
    QuickCommand("preset_voice", "EQ: Voice Clarity", "Clear podcasts at low volume", "E4", CommandCategory.DSP, "eq voice podcast speech"),
    QuickCommand("preset_night", "EQ: Night Soft", "Gentle late-night curve", "E5", CommandCategory.DSP, "eq night sleep soft"),
    QuickCommand("preset_flat", "EQ: Flat", "Reset all 10 bands to 0 dB", "E0", CommandCategory.DSP, "eq flat reset zero"),
    QuickCommand("mask_brown", "Mask: Brown Noise", "Deep rumble masking (passive ANC feel)", "M1", CommandCategory.MASK, "mask brown noise rumble anc"),
    QuickCommand("mask_pink", "Mask: Pink Noise", "Balanced office chatter masker", "M2", CommandCategory.MASK, "mask pink chatter office"),
    QuickCommand("mask_cabin", "Mask: Cabin Hum", "Smooth airplane / train drone", "M3", CommandCategory.MASK, "mask cabin plane hum drone"),
    QuickCommand("mask_rain", "Mask: Soft Rain", "Filtered organic rain texture", "M4", CommandCategory.MASK, "mask rain water"),
    QuickCommand("mask_off", "Mask: Stop", "Stop procedural noise masking", "M0", CommandCategory.MASK, "mask stop off"),
    QuickCommand("toggle_duck", "Toggle Ambient Duck", "Auto-lower media when someone speaks near you", "A1", CommandCategory.AWARENESS, "duck pause awareness mic voice call"),
    QuickCommand("toggle_hear", "Toggle Hear-Through", "Live mic pass-through with voice bandpass", "A2", CommandCategory.AWARENESS, "hear through transparency ambient mic"),
    QuickCommand("tool_lr", "Run L/R Channel Check", "Verify left, right, and center stereo routing", "T1", CommandCategory.TOOLS, "left right channel stereo test check"),
    QuickCommand("tool_clean", "Earbud Water/Dust Eject", "165 Hz pulsed sweep to clear grille", "T2", CommandCategory.TOOLS, "clean water dust eject speaker"),
    QuickCommand("tool_find", "Find My Buds Chirp", "Ramping locate tone (remove buds first!)", "T3", CommandCategory.TOOLS, "find buds locate chirp beep"),
    QuickCommand("vendor_nothing", "Brand: Nothing Ear / CMF", "SPP profile, warm curve & vented leak notch", "B1", CommandCategory.VENDOR, "vendor brand nothing ear cmf нафинг нотинг наушники"),
    QuickCommand("vendor_airpods", "Brand: Apple AirPods", "BLE battery + open-fit Library bleed guard", "B2", CommandCategory.VENDOR, "vendor brand apple airpods beats аирподс эйрподс эппл"),
    QuickCommand("vendor_sony", "Brand: Sony WF / WH", "LDAC profile & SPP ambient level (0–20)", "B3", CommandCategory.VENDOR, "vendor brand sony wf wh linkbuds сони"),
    QuickCommand("vendor_samsung", "Brand: Galaxy Buds", "Samsung RFCOMM framing & voice detect", "B4", CommandCategory.VENDOR, "vendor brand samsung galaxy buds самсунг бадс гэлакси"),
    QuickCommand("vendor_soundcore", "Brand: Soundcore Liberty", "Sub-boom tame & soft night ceiling", "B5", CommandCategory.VENDOR, "vendor brand soundcore anker liberty space анкер саундкор"),
    QuickCommand("vendor_xiaomi", "Brand: Xiaomi / Redmi Buds", "4 kHz vocal peak notch & metro pairing", "B6", CommandCategory.VENDOR, "vendor brand xiaomi redmi poco buds сяоми редми"),
    QuickCommand("vendor_huawei", "Brand: Huawei FreeBuds", "Open-fit FreeBuds privacy compensation", "B7", CommandCategory.VENDOR, "vendor brand huawei freebuds honor хуавей фрибадс"),
    QuickCommand("vendor_bose", "Brand: Bose QuietComfort", "Low-cut acoustic preset for sealed cups", "B8", CommandCategory.VENDOR, "vendor brand bose quietcomfort qc боуз"),
    QuickCommand("vendor_jbl", "Brand: JBL Tour / Tune", "De-ess treble peak for quiet rooms", "B9", CommandCategory.VENDOR, "vendor brand jbl tour tune live джбл"),
    QuickCommand("vendor_sennheiser", "Brand: Sennheiser Momentum", "Reference safe limiter preserving mids", "B0", CommandCategory.VENDOR, "vendor brand sennheiser momentum accentum сеннхайзер"),
    QuickCommand("vendor_marshall", "Brand: Marshall Minor/Major", "On-ear spill guard for presence frequencies", "BM", CommandCategory.VENDOR, "vendor brand marshall minor major motif маршалл"),
    QuickCommand("vendor_wired", "Brand: Wired 3.5 / USB-C", "Zero-latency PCM monitoring profile", "BW", CommandCategory.VENDOR, "vendor brand wired usb dac 3.5 analog проводные кабель")
)
