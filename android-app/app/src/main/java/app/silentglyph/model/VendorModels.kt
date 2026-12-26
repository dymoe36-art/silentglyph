package app.silentglyph.model

import androidx.compose.runtime.Immutable

enum class HeadsetVendor(
    val code: String,
    val displayName: String,
    val shortBadge: String,
    val accentHex: Long,
    val formFactor: String
) {
    NOTHING("NTH", "Nothing Ear / CMF", "NOTHING", 0xFFD71921, "IN-EAR"),
    AIRPODS("APL", "Apple AirPods", "AIRPODS", 0xFFF5F5F5, "OPEN/IN-EAR"),
    SONY("SNY", "Sony WF / WH", "SONY", 0xFFD4A373, "IN/OVER-EAR"),
    SAMSUNG_BUDS("SAM", "Galaxy Buds", "BUDS", 0xFF4F8EF7, "IN-EAR"),
    SOUNDCORE("ANK", "Soundcore Liberty", "ANKER", 0xFF38BDF8, "IN-EAR"),
    XIAOMI("XMI", "Xiaomi / Redmi Buds", "REDMI", 0xFFFF6900, "IN-EAR"),
    HUAWEI("HW", "Huawei FreeBuds", "HUAWEI", 0xFFE63946, "OPEN/IN-EAR"),
    BOSE("BSE", "Bose QuietComfort", "BOSE", 0xFFE5E5E5, "OVER/IN-EAR"),
    JBL("JBL", "JBL Tour / Tune", "JBL", 0xFFFF5A1F, "IN/OVER-EAR"),
    SENNHEISER("SEN", "Sennheiser Momentum", "SENN", 0xFF60A5FA, "IN/OVER-EAR"),
    MARSHALL("MSH", "Marshall Minor/Major", "MRSHL", 0xFFC2A878, "ON/IN-EAR"),
    WIRED("WIR", "Wired 3.5 / USB-C", "WIRED", 0xFF2ECC71, "IEM/DAC"),
    GENERIC("GEN", "Generic Bluetooth", "BT AUDIO", 0xFF9CA3AF, "UNIVERSAL")
}

enum class HardwareAncMode(val label: String) {
    OFF("OFF"),
    ANC_LOW("ANC LOW"),
    ANC_MID("ANC MID"),
    ANC_HIGH("ANC MAX"),
    ADAPTIVE("ADAPT"),
    TRANSPARENCY("TRANS")
}

enum class ProtocolStatus(val label: String) {
    RFCOMM_SPP("SPP ADAPTER"),
    BLE_READONLY("BLE BATTERY"),
    DSP_ONLY("ACOUSTIC DSP"),
    LOCKED_VENDOR("LOCKED AAP")
}

@Immutable
data class VendorBatteryState(
    val left: Int? = null,
    val right: Int? = null,
    val casePercent: Int? = null,
    val leftCharging: Boolean = false,
    val rightCharging: Boolean = false,
    val caseCharging: Boolean = false,
    val source: String = "UNAVAILABLE"
)

@Immutable
data class VendorSpecialToggle(
    val id: String,
    val label: String,
    val subtitle: String,
    val defaultEnabled: Boolean = false,
    val requiresProtocol: Boolean = false
)

@Immutable
data class VendorProfile(
    val vendor: HeadsetVendor,
    val matchKeywords: List<String>,
    val codecHint: String,
    val leakageRisk: Int, // 1 (sealed) .. 5 (very leaky open-fit)
    val leakageNote: String,
    val recommendedShield: ShieldMode,
    val recommendedPreset: EqPreset,
    val recommendedCeilingDb: Float,
    val recommendedMask: MaskSound,
    val protocolStatus: ProtocolStatus,
    val protocolNote: String,
    val ancModes: List<HardwareAncMode>,
    val extraOffsetsDb: List<Float>, // Brand-specific acoustic bleed compensation
    val specialToggles: List<VendorSpecialToggle>,
    val ambientLevelSupported: Boolean = false
)

object HeadsetCatalog {

    val all: List<VendorProfile> = listOf(
        VendorProfile(
            vendor = HeadsetVendor.NOTHING,
            matchKeywords = listOf("nothing", "ear (", "ear(1)", "ear(2)", "ear stick", "ear open", "cmf buds", "cmf neckband"),
            codecHint = "LHDC 5.0 / AAC",
            leakageRisk = 3,
            leakageNote = "Vented ceramic/dynamic shell — mild 3–6 kHz leak above 70% vol.",
            recommendedShield = ShieldMode.STRICT,
            recommendedPreset = EqPreset.NOTHING_WARM,
            recommendedCeilingDb = -3.0f,
            recommendedMask = MaskSound.BROWN,
            protocolStatus = ProtocolStatus.RFCOMM_SPP,
            protocolNote = "RFCOMM SPP adapter ready for ANC, Bass Enhance & L/R/Case battery. Exact opcodes vary by firmware (Ear 1/2/a/2024/CMF).",
            ancModes = listOf(HardwareAncMode.ANC_HIGH, HardwareAncMode.ANC_MID, HardwareAncMode.ANC_LOW, HardwareAncMode.ADAPTIVE, HardwareAncMode.TRANSPARENCY, HardwareAncMode.OFF),
            extraOffsetsDb = listOf(0.5f, 0.5f, 0f, 0f, 0f, -0.5f, -1.5f, -2.0f, -1.0f, 0f),
            specialToggles = listOf(
                VendorSpecialToggle("nth_bass_enhance", "Bass Enhance", "Sub-bass boost for lower perceived vol", true),
                VendorSpecialToggle("nth_low_lag", "Low Lag Mode", "Game / video latency hint (SPP)", false, true),
                VendorSpecialToggle("nth_in_ear", "In-Ear Pause", "Auto-pause when removed", true, true),
                VendorSpecialToggle("nth_personalized", "Personal Sound", "Gentle mid lift at quiet levels", false)
            )
        ),
        VendorProfile(
            vendor = HeadsetVendor.AIRPODS,
            matchKeywords = listOf("airpods", "beats", "powerbeats", "studio buds", "solo buds"),
            codecHint = "AAC (256k)",
            leakageRisk = 5,
            leakageNote = "Open-fit AirPods 2/3/4 leak strongly at 2–6 kHz. Aggressive Anti-Leak notch enabled.",
            recommendedShield = ShieldMode.LIBRARY,
            recommendedPreset = EqPreset.ANTI_LEAK,
            recommendedCeilingDb = -5.5f,
            recommendedMask = MaskSound.PINK,
            protocolStatus = ProtocolStatus.BLE_READONLY,
            protocolNote = "Live BLE Continuity (0x004C) parses L/R/Case battery & lid state without root. Hardware ANC toggle uses private AAP L2CAP (0x1001) — use stem press.",
            ancModes = listOf(HardwareAncMode.ANC_HIGH, HardwareAncMode.ADAPTIVE, HardwareAncMode.TRANSPARENCY, HardwareAncMode.OFF),
            extraOffsetsDb = listOf(1.5f, 1.5f, 0.5f, 0f, -0.5f, -1.5f, -3.5f, -4.0f, -3.0f, -1.5f),
            specialToggles = listOf(
                VendorSpecialToggle("apl_open_guard", "Open-Fit Bleed Guard", "Extra -3.5 dB on 2–6 kHz sibilance", true),
                VendorSpecialToggle("apl_ble_scan", "BLE Battery Scanner", "Decode 0x004C proximity frames", true),
                VendorSpecialToggle("apl_conv_duck", "Conversation Duck", "Android mic replacement for Conv. Awareness", false),
                VendorSpecialToggle("apl_head_bal", "AAC Headroom Cap", "Prevent clipping on hot masters", true)
            )
        ),
        VendorProfile(
            vendor = HeadsetVendor.SONY,
            matchKeywords = listOf("sony", "wf-1000", "wh-1000", "linkbuds", "ult wear", "wf-c", "wh-ch"),
            codecHint = "LDAC (990k)",
            leakageRisk = 2,
            leakageNote = "Deep silicone / memory-foam seal keeps leakage low. Mild upper-mid trim preserves LDAC clarity.",
            recommendedShield = ShieldMode.LOW,
            recommendedPreset = EqPreset.FLAT,
            recommendedCeilingDb = -2.0f,
            recommendedMask = MaskSound.OFF,
            protocolStatus = ProtocolStatus.RFCOMM_SPP,
            protocolNote = "Sony Headphones Connect v1/v2 SPP UUIDs mapped for Ambient Level (0–20) & ANC toggle. Fallback DSP applies safely if Sony app holds socket.",
            ancModes = listOf(HardwareAncMode.ANC_HIGH, HardwareAncMode.TRANSPARENCY, HardwareAncMode.OFF),
            extraOffsetsDb = listOf(0f, 0f, 0f, 0f, 0f, 0f, -0.5f, -1.5f, -1.0f, 0f),
            specialToggles = listOf(
                VendorSpecialToggle("sny_speak_chat", "Speak-to-Chat (Mic)", "Software voice-duck mirrors Sony feature", false),
                VendorSpecialToggle("sny_dsee", "LDAC Clarity Hint", "Keep treble open above 10 kHz", true),
                VendorSpecialToggle("sny_focus_voice", "Voice Pass-Through", "Emphasize announcements in ambient", false, true)
            ),
            ambientLevelSupported = true
        ),
        VendorProfile(
            vendor = HeadsetVendor.SAMSUNG_BUDS,
            matchKeywords = listOf("galaxy buds", "buds2", "buds3", "buds fe", "buds pro", "buds live"),
            codecHint = "SSC / AAC",
            leakageRisk = 3,
            leakageNote = "Buds Live/3 open-fit leak more than Pro/2. Adaptive notch balances warmth & privacy.",
            recommendedShield = ShieldMode.STRICT,
            recommendedPreset = EqPreset.ANTI_LEAK,
            recommendedCeilingDb = -3.5f,
            recommendedMask = MaskSound.BROWN,
            protocolStatus = ProtocolStatus.RFCOMM_SPP,
            protocolNote = "Samsung RFCOMM SOM/EOM framing (0xFD / 0xDD) included for Buds ANC, Ambient Sound, Touch Lock & L/R/Case telemetry.",
            ancModes = listOf(HardwareAncMode.ANC_HIGH, HardwareAncMode.ADAPTIVE, HardwareAncMode.TRANSPARENCY, HardwareAncMode.OFF),
            extraOffsetsDb = listOf(0.5f, 0.5f, 0f, 0f, 0f, -0.5f, -1.5f, -2.5f, -2.0f, -0.5f),
            specialToggles = listOf(
                VendorSpecialToggle("sam_voice_detect", "Voice Detect", "Auto-drop media on speech", false),
                VendorSpecialToggle("sam_touch_lock", "Touch Lock", "Block accidental taps via SPP", false, true),
                VendorSpecialToggle("sam_360_calm", "Tight Stereo Stage", "Reduce phase bleed at night", true)
            )
        ),
        VendorProfile(
            vendor = HeadsetVendor.SOUNDCORE,
            matchKeywords = listOf("soundcore", "liberty", "space a40", "space one", "space q45", "life q30", "life p3"),
            codecHint = "LDAC / AAC",
            leakageRisk = 2,
            leakageNote = "Bass-forward tuning can mask highs; gentle treble cap lowers nearby audibility.",
            recommendedShield = ShieldMode.LOW,
            recommendedPreset = EqPreset.NIGHT_SOFT,
            recommendedCeilingDb = -3.0f,
            recommendedMask = MaskSound.CABIN,
            protocolStatus = ProtocolStatus.DSP_ONLY,
            protocolNote = "Acoustic Anti-Leak preset + limiter ready. Hardware HearID / ANC modes stay in Soundcore app.",
            ancModes = listOf(HardwareAncMode.ANC_HIGH, HardwareAncMode.TRANSPARENCY, HardwareAncMode.OFF),
            extraOffsetsDb = listOf(-1.0f, -0.5f, 0f, 0f, 0f, 0f, -1.0f, -2.0f, -1.5f, -1.0f),
            specialToggles = listOf(
                VendorSpecialToggle("ank_bass_tame", "Tame Sub-Boom", "Reduce rumble vibration leakage", true),
                VendorSpecialToggle("ank_sleep", "Sleep Limiter", "Softer transients for bedtime", false)
            )
        ),
        VendorProfile(
            vendor = HeadsetVendor.XIAOMI,
            matchKeywords = listOf("xiaomi", "redmi", "poco", "buds 4", "buds 5", "buds 6"),
            codecHint = "LHDC / AAC",
            leakageRisk = 3,
            leakageNote = "Compact stem buds tend to peak around 3–5 kHz; notch cuts harsh vocal bleed.",
            recommendedShield = ShieldMode.STRICT,
            recommendedPreset = EqPreset.ANTI_LEAK,
            recommendedCeilingDb = -3.5f,
            recommendedMask = MaskSound.BROWN,
            protocolStatus = ProtocolStatus.DSP_ONLY,
            protocolNote = "Stock Android Anti-Leak DSP & mic awareness tuned for Redmi/Xiaomi buds. Vendor ANC uses Xiaomi Earbuds app.",
            ancModes = listOf(HardwareAncMode.ANC_HIGH, HardwareAncMode.ADAPTIVE, HardwareAncMode.TRANSPARENCY, HardwareAncMode.OFF),
            extraOffsetsDb = listOf(0.5f, 0.5f, 0f, 0f, 0f, -0.5f, -1.5f, -2.0f, -1.5f, -1.0f),
            specialToggles = listOf(
                VendorSpecialToggle("xmi_vocal_tame", "Tame 4 kHz Peak", "Cut sharp vocal leakage", true),
                VendorSpecialToggle("xmi_metro", "Metro Mask Boost", "Pair with Brown noise in subway", false)
            )
        ),
        VendorProfile(
            vendor = HeadsetVendor.HUAWEI,
            matchKeywords = listOf("huawei", "freebuds", "freelace", "honor earbuds"),
            codecHint = "LDAC / L2HC",
            leakageRisk = 4,
            leakageNote = "Open-fit FreeBuds (3/4/5) behave like AirPods — strong mid-high bleed without EQ guard.",
            recommendedShield = ShieldMode.LIBRARY,
            recommendedPreset = EqPreset.ANTI_LEAK,
            recommendedCeilingDb = -4.5f,
            recommendedMask = MaskSound.PINK,
            protocolStatus = ProtocolStatus.DSP_ONLY,
            protocolNote = "Acoustic Anti-Leak notch tuned for open-fit FreeBuds geometry. Hardware ANC managed in AI Life.",
            ancModes = listOf(HardwareAncMode.ANC_HIGH, HardwareAncMode.ADAPTIVE, HardwareAncMode.TRANSPARENCY, HardwareAncMode.OFF),
            extraOffsetsDb = listOf(1.0f, 1.0f, 0.5f, 0f, -0.5f, -1.0f, -2.5f, -3.5f, -2.5f, -1.0f),
            specialToggles = listOf(
                VendorSpecialToggle("hw_open_fit", "Open-Fit Privacy", "Compensates semi-open acoustic leak", true)
            )
        ),
        VendorProfile(
            vendor = HeadsetVendor.BOSE,
            matchKeywords = listOf("bose", "quietcomfort", "qc35", "qc45", "qc ultra"),
            codecHint = "aptX / AAC",
            leakageRisk = 1,
            leakageNote = "Strong passive isolation on QC earcups. Minimal EQ cut keeps signature richness.",
            recommendedShield = ShieldMode.LOW,
            recommendedPreset = EqPreset.NOTHING_WARM,
            recommendedCeilingDb = -2.0f,
            recommendedMask = MaskSound.OFF,
            protocolStatus = ProtocolStatus.DSP_ONLY,
            protocolNote = "Low-bleed acoustic preset & volume guard active. Hardware Aware/Quiet modes controlled via earcup button or Bose app.",
            ancModes = listOf(HardwareAncMode.ANC_HIGH, HardwareAncMode.TRANSPARENCY, HardwareAncMode.OFF),
            extraOffsetsDb = listOf(0f, 0f, 0f, 0f, 0f, 0f, -0.5f, -1.0f, -0.5f, 0f),
            specialToggles = listOf(
                VendorSpecialToggle("bse_flight", "Flight Masking", "Cabin drone for long-haul comfort", false)
            )
        ),
        VendorProfile(
            vendor = HeadsetVendor.JBL,
            matchKeywords = listOf("jbl", "tour pro", "tune", "live pro", "endurance"),
            codecHint = "SBC / AAC",
            leakageRisk = 3,
            leakageNote = "Punchy V-shaped highs can hiss quietly in silent rooms. Trim 4–10 kHz for privacy.",
            recommendedShield = ShieldMode.STRICT,
            recommendedPreset = EqPreset.ANTI_LEAK,
            recommendedCeilingDb = -3.5f,
            recommendedMask = MaskSound.BROWN,
            protocolStatus = ProtocolStatus.DSP_ONLY,
            protocolNote = "DSP Anti-Leak curve trims JBL treble peak; hardware TalkThru / Ambient Aware via JBL Headphones app.",
            ancModes = listOf(HardwareAncMode.ANC_HIGH, HardwareAncMode.TRANSPARENCY, HardwareAncMode.OFF),
            extraOffsetsDb = listOf(-0.5f, 0f, 0f, 0f, 0f, -0.5f, -1.5f, -2.5f, -2.5f, -1.5f),
            specialToggles = listOf(
                VendorSpecialToggle("jbl_deess", "De-Ess Highs", "Reduce bright cymbal hiss", true)
            )
        ),
        VendorProfile(
            vendor = HeadsetVendor.SENNHEISER,
            matchKeywords = listOf("sennheiser", "momentum", "accentum", "hd ", "ie "),
            codecHint = "aptX Adaptive",
            leakageRisk = 2,
            leakageNote = "Balanced dynamic driver tuning — mild notch keeps natural timbre with lower spill.",
            recommendedShield = ShieldMode.LOW,
            recommendedPreset = EqPreset.FLAT,
            recommendedCeilingDb = -2.0f,
            recommendedMask = MaskSound.OFF,
            protocolStatus = ProtocolStatus.DSP_ONLY,
            protocolNote = "Preserves Sennheiser midrange tone while capping peak bleed via DynamicsProcessing limiter.",
            ancModes = listOf(HardwareAncMode.ANC_HIGH, HardwareAncMode.TRANSPARENCY, HardwareAncMode.OFF),
            extraOffsetsDb = listOf(0f, 0f, 0f, 0f, 0f, 0f, -0.5f, -1.0f, -1.0f, -0.5f),
            specialToggles = listOf(
                VendorSpecialToggle("sen_ref", "Reference Safe Cap", "Transparent limiter only", true)
            )
        ),
        VendorProfile(
            vendor = HeadsetVendor.MARSHALL,
            matchKeywords = listOf("marshall", "minor", "major", "motif"),
            codecHint = "SBC / AAC",
            leakageRisk = 4,
            leakageNote = "On-ear Major / open Minor leak noticeably in quiet spaces. Use Strict/Library shield.",
            recommendedShield = ShieldMode.STRICT,
            recommendedPreset = EqPreset.ANTI_LEAK,
            recommendedCeilingDb = -4.5f,
            recommendedMask = MaskSound.BROWN,
            protocolStatus = ProtocolStatus.DSP_ONLY,
            protocolNote = "On-ear/open-fit compensation trims guitar-presence 2.5–6 kHz leak frequencies.",
            ancModes = listOf(HardwareAncMode.OFF),
            extraOffsetsDb = listOf(1.0f, 0.5f, 0f, 0f, -0.5f, -1.0f, -2.5f, -3.5f, -2.5f, -1.0f),
            specialToggles = listOf(
                VendorSpecialToggle("msh_on_ear", "On-Ear Spill Guard", "Tame rock presence leak", true)
            )
        ),
        VendorProfile(
            vendor = HeadsetVendor.WIRED,
            matchKeywords = listOf("wired", "usb", "dac", "3.5", "analog"),
            codecHint = "PCM 48 kHz",
            leakageRisk = 2,
            leakageNote = "Zero Bluetooth latency — ideal for Hear-Through monitoring and exact limiter control.",
            recommendedShield = ShieldMode.LOW,
            recommendedPreset = EqPreset.FLAT,
            recommendedCeilingDb = -2.0f,
            recommendedMask = MaskSound.OFF,
            protocolStatus = ProtocolStatus.DSP_ONLY,
            protocolNote = "Lowest possible stock-Android latency for Hear-Through & DynamicsProcessing.",
            ancModes = listOf(HardwareAncMode.OFF),
            extraOffsetsDb = listOf(0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f),
            specialToggles = listOf(
                VendorSpecialToggle("wir_low_lat", "Monitor Safe Mode", "Wired low-latency pass-through ready", true)
            )
        ),
        VendorProfile(
            vendor = HeadsetVendor.GENERIC,
            matchKeywords = emptyList(),
            codecHint = "SBC / AAC",
            leakageRisk = 3,
            leakageNote = "Universal anti-bleed EQ + limiter compatible with any stock Android headset.",
            recommendedShield = ShieldMode.STRICT,
            recommendedPreset = EqPreset.ANTI_LEAK,
            recommendedCeilingDb = -3.0f,
            recommendedMask = MaskSound.OFF,
            protocolStatus = ProtocolStatus.DSP_ONLY,
            protocolNote = "Standard Android AudioEffect + DynamicsProcessing pipeline (no vendor protocol required).",
            ancModes = listOf(HardwareAncMode.OFF),
            extraOffsetsDb = listOf(0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f),
            specialToggles = listOf(
                VendorSpecialToggle("gen_universal", "Universal Leak Guard", "Balanced 2–8 kHz notch", true)
            )
        )
    )

    fun profileFor(vendor: HeadsetVendor): VendorProfile =
        all.firstOrNull { it.vendor == vendor } ?: all.last()

    fun detectVendor(deviceName: String, typeLabel: String): HeadsetVendor {
        val norm = deviceName.lowercase()
        if (typeLabel.contains("WIRED", ignoreCase = true) || typeLabel.contains("USB", ignoreCase = true)) {
            return HeadsetVendor.WIRED
        }
        return all.firstOrNull { profile ->
            profile.matchKeywords.any { kw -> norm.contains(kw) }
        }?.vendor ?: HeadsetVendor.GENERIC
    }
}
