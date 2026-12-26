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

/** Starting EQ suggestions, not measured acoustic calibrations or hardware capabilities. */
@Immutable
data class VendorProfile(
    val vendor: HeadsetVendor,
    val matchKeywords: List<String>,
    val recommendedShield: ShieldMode,
    val recommendedPreset: EqPreset,
    val recommendedCeilingDb: Float,
    val extraOffsetsDb: List<Float>
)

object HeadsetCatalog {
    val all = listOf(
        VendorProfile(
            vendor = HeadsetVendor.NOTHING,
            matchKeywords = listOf("nothing", "ear (", "ear(1)", "ear(2)", "ear stick", "ear open", "cmf buds", "cmf neckband"),
            recommendedShield = ShieldMode.STRICT,
            recommendedPreset = EqPreset.NOTHING_WARM,
            recommendedCeilingDb = -3.0f,
            extraOffsetsDb = listOf(0.5f, 0.5f, 0f, 0f, 0f, -0.5f, -1.5f, -2.0f, -1.0f, 0f)
        ),
        VendorProfile(
            vendor = HeadsetVendor.AIRPODS,
            matchKeywords = listOf("airpods", "beats", "powerbeats", "studio buds", "solo buds"),
            recommendedShield = ShieldMode.LIBRARY,
            recommendedPreset = EqPreset.ANTI_LEAK,
            recommendedCeilingDb = -5.5f,
            extraOffsetsDb = listOf(1.5f, 1.5f, 0.5f, 0f, -0.5f, -1.5f, -3.5f, -4.0f, -3.0f, -1.5f)
        ),
        VendorProfile(
            vendor = HeadsetVendor.SONY,
            matchKeywords = listOf("sony", "wf-1000", "wh-1000", "linkbuds", "ult wear", "wf-c", "wh-ch"),
            recommendedShield = ShieldMode.LOW,
            recommendedPreset = EqPreset.FLAT,
            recommendedCeilingDb = -2.0f,
            extraOffsetsDb = listOf(0f, 0f, 0f, 0f, 0f, 0f, -0.5f, -1.5f, -1.0f, 0f)
        ),
        VendorProfile(
            vendor = HeadsetVendor.SAMSUNG_BUDS,
            matchKeywords = listOf("galaxy buds", "buds2", "buds3", "buds fe", "buds pro", "buds live"),
            recommendedShield = ShieldMode.STRICT,
            recommendedPreset = EqPreset.ANTI_LEAK,
            recommendedCeilingDb = -3.5f,
            extraOffsetsDb = listOf(0.5f, 0.5f, 0f, 0f, 0f, -0.5f, -1.5f, -2.5f, -2.0f, -0.5f)
        ),
        VendorProfile(
            vendor = HeadsetVendor.SOUNDCORE,
            matchKeywords = listOf("soundcore", "liberty", "space a40", "space one", "space q45", "life q30", "life p3"),
            recommendedShield = ShieldMode.LOW,
            recommendedPreset = EqPreset.NIGHT_SOFT,
            recommendedCeilingDb = -3.0f,
            extraOffsetsDb = listOf(-1.0f, -0.5f, 0f, 0f, 0f, 0f, -1.0f, -2.0f, -1.5f, -1.0f)
        ),
        VendorProfile(
            vendor = HeadsetVendor.XIAOMI,
            matchKeywords = listOf("xiaomi", "redmi", "poco", "buds 4", "buds 5", "buds 6"),
            recommendedShield = ShieldMode.STRICT,
            recommendedPreset = EqPreset.ANTI_LEAK,
            recommendedCeilingDb = -3.5f,
            extraOffsetsDb = listOf(0.5f, 0.5f, 0f, 0f, 0f, -0.5f, -1.5f, -2.0f, -1.5f, -1.0f)
        ),
        VendorProfile(
            vendor = HeadsetVendor.HUAWEI,
            matchKeywords = listOf("huawei", "freebuds", "freelace", "honor earbuds"),
            recommendedShield = ShieldMode.LIBRARY,
            recommendedPreset = EqPreset.ANTI_LEAK,
            recommendedCeilingDb = -4.5f,
            extraOffsetsDb = listOf(1.0f, 1.0f, 0.5f, 0f, -0.5f, -1.0f, -2.5f, -3.5f, -2.5f, -1.0f)
        ),
        VendorProfile(
            vendor = HeadsetVendor.BOSE,
            matchKeywords = listOf("bose", "quietcomfort", "qc35", "qc45", "qc ultra"),
            recommendedShield = ShieldMode.LOW,
            recommendedPreset = EqPreset.NOTHING_WARM,
            recommendedCeilingDb = -2.0f,
            extraOffsetsDb = listOf(0f, 0f, 0f, 0f, 0f, 0f, -0.5f, -1.0f, -0.5f, 0f)
        ),
        VendorProfile(
            vendor = HeadsetVendor.JBL,
            matchKeywords = listOf("jbl", "tour pro", "tune", "live pro", "endurance"),
            recommendedShield = ShieldMode.STRICT,
            recommendedPreset = EqPreset.ANTI_LEAK,
            recommendedCeilingDb = -3.5f,
            extraOffsetsDb = listOf(-0.5f, 0f, 0f, 0f, 0f, -0.5f, -1.5f, -2.5f, -2.5f, -1.5f)
        ),
        VendorProfile(
            vendor = HeadsetVendor.SENNHEISER,
            matchKeywords = listOf("sennheiser", "momentum", "accentum", "hd ", "ie "),
            recommendedShield = ShieldMode.LOW,
            recommendedPreset = EqPreset.FLAT,
            recommendedCeilingDb = -2.0f,
            extraOffsetsDb = listOf(0f, 0f, 0f, 0f, 0f, 0f, -0.5f, -1.0f, -1.0f, -0.5f)
        ),
        VendorProfile(
            vendor = HeadsetVendor.MARSHALL,
            matchKeywords = listOf("marshall", "minor", "major", "motif"),
            recommendedShield = ShieldMode.STRICT,
            recommendedPreset = EqPreset.ANTI_LEAK,
            recommendedCeilingDb = -4.5f,
            extraOffsetsDb = listOf(1.0f, 0.5f, 0f, 0f, -0.5f, -1.0f, -2.5f, -3.5f, -2.5f, -1.0f)
        ),
        VendorProfile(
            vendor = HeadsetVendor.WIRED,
            matchKeywords = listOf("wired", "usb", "dac", "3.5", "analog"),
            recommendedShield = ShieldMode.LOW,
            recommendedPreset = EqPreset.FLAT,
            recommendedCeilingDb = -2.0f,
            extraOffsetsDb = listOf(0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f)
        ),
        VendorProfile(
            vendor = HeadsetVendor.GENERIC,
            matchKeywords = emptyList(),
            recommendedShield = ShieldMode.STRICT,
            recommendedPreset = EqPreset.ANTI_LEAK,
            recommendedCeilingDb = -3.0f,
            extraOffsetsDb = listOf(0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f)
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
