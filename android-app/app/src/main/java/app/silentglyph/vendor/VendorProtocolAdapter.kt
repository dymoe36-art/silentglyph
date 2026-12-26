package app.silentglyph.vendor

import android.content.Context
import app.silentglyph.model.HardwareAncMode
import app.silentglyph.model.HeadsetVendor
import app.silentglyph.model.VendorBatteryState

data class VendorCommandResult(
    val sentOverHardware: Boolean,
    val message: String
)

interface VendorProtocolAdapter {
    val vendor: HeadsetVendor
    fun startTelemetry(
        context: Context,
        deviceAddress: String,
        onBattery: (VendorBatteryState) -> Unit
    ) {}
    fun stopTelemetry() {}
    fun setAncMode(context: Context, deviceAddress: String, mode: HardwareAncMode): VendorCommandResult
    fun setAmbientLevel(context: Context, deviceAddress: String, level: Int): VendorCommandResult =
        VendorCommandResult(false, "Ambient level not exposed by ${vendor.displayName}")
    fun setSpecialFeature(context: Context, deviceAddress: String, featureId: String, enabled: Boolean): VendorCommandResult =
        VendorCommandResult(false, "Handled in Acoustic DSP layer")
}

class GenericAcousticAdapter(override val vendor: HeadsetVendor) : VendorProtocolAdapter {
    override fun setAncMode(
        context: Context,
        deviceAddress: String,
        mode: HardwareAncMode
    ): VendorCommandResult = VendorCommandResult(
        sentOverHardware = false,
        message = "${vendor.shortBadge}: use headset button/app · Anti-Leak DSP active"
    )
}

object VendorAdapterRegistry {
    private val nothing = NothingProtocolAdapter()
    private val airpods = AirPodsProtocolAdapter()
    private val sony = SonyProtocolAdapter()
    private val samsung = SamsungBudsProtocolAdapter()

    fun adapterFor(vendor: HeadsetVendor): VendorProtocolAdapter = when (vendor) {
        HeadsetVendor.NOTHING -> nothing
        HeadsetVendor.AIRPODS -> airpods
        HeadsetVendor.SONY -> sony
        HeadsetVendor.SAMSUNG_BUDS -> samsung
        else -> GenericAcousticAdapter(vendor)
    }
}
