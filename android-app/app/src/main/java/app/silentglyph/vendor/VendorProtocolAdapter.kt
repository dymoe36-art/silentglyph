package app.silentglyph.vendor

import android.content.Context
import app.silentglyph.model.HeadsetVendor
import app.silentglyph.model.VendorBatteryState

/** Read-only telemetry. No unverified firmware commands are exposed. */
interface VendorProtocolAdapter {
    val vendor: HeadsetVendor
    fun startTelemetry(context: Context, deviceAddress: String, onBattery: (VendorBatteryState) -> Unit) {}
    fun stopTelemetry() {}
}

private class NoTelemetryAdapter(override val vendor: HeadsetVendor) : VendorProtocolAdapter

object VendorAdapterRegistry {
    private val airpods = AirPodsProtocolAdapter()
    fun adapterFor(vendor: HeadsetVendor): VendorProtocolAdapter =
        if (vendor == HeadsetVendor.AIRPODS) airpods else NoTelemetryAdapter(vendor)
}
