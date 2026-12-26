package app.silentglyph.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.silentglyph.audio.AudioController
import app.silentglyph.model.AudioUiState
import app.silentglyph.model.HardwareAncMode
import app.silentglyph.model.HeadsetCatalog
import app.silentglyph.model.HeadsetVendor
import app.silentglyph.model.ProtocolStatus
import app.silentglyph.model.VendorBatteryState
import app.silentglyph.model.VendorProfile
import app.silentglyph.model.VendorSpecialToggle
import app.silentglyph.ui.theme.NothingColors
import kotlin.math.roundToInt

@Composable
fun BudsVendorTab(
    state: AudioUiState,
    controller: AudioController,
    onRequestBtPermissions: () -> Unit
) {
    val profile = state.vendorProfile
    val accent = Color(profile.vendor.accentHex)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp)
    ) {
        Text(
            text = "HEADSET BRAND PROFILE",
            style = androidx.compose.material3.MaterialTheme.typography.titleMedium
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = "Vendor acoustic bleed tuning, telemetry & hardware controls.",
            fontSize = 11.sp,
            color = NothingColors.Muted
        )

        Spacer(Modifier.height(12.dp))

        // 1. Horizontal brand selector chips
        BrandSelectorStrip(
            selectedVendor = state.selectedVendor,
            onSelect = { vendor -> controller.selectVendor(vendor) }
        )

        Spacer(Modifier.height(14.dp))

        // 2. Hero card for selected brand
        VendorHeroCard(
            profile = profile,
            accent = accent
        )

        Spacer(Modifier.height(12.dp))

        // 3. Battery Telemetry row
        BatteryTelemetryCard(
            vendor = state.selectedVendor,
            battery = state.vendorBattery,
            onScanBle = onRequestBtPermissions
        )

        Spacer(Modifier.height(12.dp))

        // 4. Hardware ANC / Ambient Mode chips + optional Sony 0..20 level slider
        HardwareAncCard(
            profile = profile,
            activeMode = state.hardwareAncMode,
            ambientLevel = state.vendorAmbientLevel,
            accent = accent,
            onSelectMode = controller::setHardwareAnc,
            onAmbientLevelChange = controller::setVendorAmbientLevel
        )

        Spacer(Modifier.height(12.dp))

        // 5. Brand-specific Special Toggles
        if (profile.specialToggles.isNotEmpty()) {
            VendorTogglesSection(
                toggles = profile.specialToggles,
                featureStates = state.vendorFeatureStates,
                accent = accent,
                onToggle = controller::toggleVendorFeature
            )
            Spacer(Modifier.height(12.dp))
        }

        // 6. Honest Protocol Status note
        ProtocolStatusCard(
            profile = profile,
            liveStatusNote = state.vendorStatusNote,
            accent = accent
        )

        Spacer(Modifier.height(20.dp))
    }
}

@Composable
private fun BrandSelectorStrip(
    selectedVendor: HeadsetVendor,
    onSelect: (HeadsetVendor) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        HeadsetCatalog.all.forEach { item ->
            val selected = item.vendor == selectedVendor
            val dotColor = Color(item.vendor.accentHex)
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(if (selected) NothingColors.SurfaceRaised else NothingColors.Surface)
                    .border(
                        1.dp,
                        if (selected) dotColor else NothingColors.Border,
                        RoundedCornerShape(999.dp)
                    )
                    .clickable { onSelect(item.vendor) }
                    .padding(horizontal = 11.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(dotColor)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = item.vendor.shortBadge,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 10.sp,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    letterSpacing = 0.9.sp,
                    color = if (selected) NothingColors.White else NothingColors.Muted,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}

@Composable
private fun VendorHeroCard(
    profile: VendorProfile,
    accent: Color
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(NothingColors.Surface)
            .border(1.dp, NothingColors.BorderStrong, RoundedCornerShape(14.dp))
            .padding(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(accent)
                    )
                    Spacer(Modifier.width(7.dp))
                    Text(
                        text = profile.vendor.formFactor,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 9.sp,
                        letterSpacing = 1.2.sp,
                        color = NothingColors.Muted
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = profile.vendor.displayName,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    color = NothingColors.White
                )
            }

            // Protocol status pill
            val pillColor = when (profile.protocolStatus) {
                ProtocolStatus.RFCOMM_SPP -> NothingColors.LiveGreen
                ProtocolStatus.BLE_READONLY -> accent
                ProtocolStatus.LOCKED_VENDOR -> NothingColors.Red
                ProtocolStatus.DSP_ONLY -> NothingColors.Muted
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(NothingColors.SurfaceRaised)
                    .border(1.dp, pillColor.copy(alpha = 0.65f), RoundedCornerShape(999.dp))
                    .padding(horizontal = 9.dp, vertical = 4.dp)
            ) {
                Text(
                    text = profile.protocolStatus.label,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 8.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.9.sp,
                    color = pillColor,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        // Codec badge + 5-dot Leakage Risk meter
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(NothingColors.Void)
                    .border(1.dp, NothingColors.Border, RoundedCornerShape(6.dp))
                    .padding(horizontal = 8.dp, vertical = 3.dp)
            ) {
                Text(
                    text = profile.codecHint,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 9.sp,
                    letterSpacing = 0.8.sp,
                    color = NothingColors.White
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "LEAK RISK",
                    fontFamily = FontFamily.Monospace,
                    fontSize = 9.sp,
                    letterSpacing = 1.sp,
                    color = NothingColors.Muted
                )
                Spacer(Modifier.width(7.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    for (level in 1..5) {
                        val active = level <= profile.leakageRisk
                        val dotColor = when {
                            !active -> NothingColors.Border
                            profile.leakageRisk >= 4 -> NothingColors.Red
                            else -> NothingColors.White
                        }
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(dotColor)
                        )
                    }
                }
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "${profile.leakageRisk}/5",
                    fontFamily = FontFamily.Monospace,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (profile.leakageRisk >= 4) NothingColors.Red else NothingColors.White
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        Text(
            text = profile.leakageNote,
            fontSize = 11.sp,
            lineHeight = 16.sp,
            color = NothingColors.Muted
        )
    }
}

@Composable
private fun BatteryTelemetryCard(
    vendor: HeadsetVendor,
    battery: VendorBatteryState,
    onScanBle: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(NothingColors.Surface)
            .border(1.dp, NothingColors.Border, RoundedCornerShape(14.dp))
            .padding(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "BATTERY TELEMETRY",
                    fontFamily = FontFamily.Monospace,
                    fontSize = 10.sp,
                    letterSpacing = 1.2.sp,
                    color = NothingColors.Muted
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = battery.source,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 9.sp,
                    letterSpacing = 0.8.sp,
                    color = if (battery.source.contains("LIVE", ignoreCase = true)) {
                        NothingColors.LiveGreen
                    } else {
                        NothingColors.Subtle
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (vendor == HeadsetVendor.AIRPODS) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(NothingColors.SurfaceRaised)
                        .border(1.dp, NothingColors.BorderStrong, RoundedCornerShape(8.dp))
                        .clickable(onClick = onScanBle)
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = "SCAN BLE",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.9.sp,
                        color = NothingColors.White,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            BatteryCell(
                label = "LEFT",
                percent = battery.left,
                charging = battery.leftCharging,
                modifier = Modifier.weight(1f)
            )
            BatteryCell(
                label = "RIGHT",
                percent = battery.right,
                charging = battery.rightCharging,
                modifier = Modifier.weight(1f)
            )
            BatteryCell(
                label = "CASE",
                percent = battery.casePercent,
                charging = battery.caseCharging,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun BatteryCell(
    label: String,
    percent: Int?,
    charging: Boolean,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(NothingColors.Void)
            .border(1.dp, NothingColors.Border, RoundedCornerShape(10.dp))
            .padding(vertical = 10.dp, horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = label,
            fontFamily = FontFamily.Monospace,
            fontSize = 9.sp,
            letterSpacing = 1.1.sp,
            color = NothingColors.Muted
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = if (percent != null) "$percent%" else "--",
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            fontSize = 15.sp,
            color = when {
                percent == null -> NothingColors.Subtle
                percent <= 20 && !charging -> NothingColors.Red
                else -> NothingColors.White
            }
        )
        if (charging) {
            Spacer(Modifier.height(3.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(5.dp)
                        .clip(CircleShape)
                        .background(NothingColors.LiveGreen)
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = "CHG",
                    fontFamily = FontFamily.Monospace,
                    fontSize = 8.sp,
                    letterSpacing = 0.8.sp,
                    color = NothingColors.LiveGreen
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HardwareAncCard(
    profile: VendorProfile,
    activeMode: HardwareAncMode,
    ambientLevel: Int,
    accent: Color,
    onSelectMode: (HardwareAncMode) -> Unit,
    onAmbientLevelChange: (Int) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(NothingColors.Surface)
            .border(1.dp, NothingColors.Border, RoundedCornerShape(14.dp))
            .padding(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "HARDWARE ANC / AMBIENT",
                fontFamily = FontFamily.Monospace,
                fontSize = 10.sp,
                letterSpacing = 1.2.sp,
                color = NothingColors.Muted
            )
            Text(
                text = activeMode.label,
                fontFamily = FontFamily.Monospace,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                color = NothingColors.White
            )
        }

        Spacer(Modifier.height(10.dp))

        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            profile.ancModes.forEach { mode ->
                val selected = mode == activeMode
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(9.dp))
                        .background(if (selected) NothingColors.White else NothingColors.Void)
                        .border(
                            1.dp,
                            if (selected) NothingColors.White else NothingColors.Border,
                            RoundedCornerShape(9.dp)
                        )
                        .clickable { onSelectMode(mode) }
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = mode.label,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp,
                        color = if (selected) NothingColors.Void else NothingColors.White,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }

        if (profile.ambientLevelSupported) {
            Spacer(Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "AMBIENT SOUND LEVEL",
                    fontFamily = FontFamily.Monospace,
                    fontSize = 9.sp,
                    letterSpacing = 1.1.sp,
                    color = NothingColors.Muted
                )
                Text(
                    text = "$ambientLevel / 20",
                    fontFamily = FontFamily.Monospace,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = NothingColors.White
                )
            }
            Slider(
                value = ambientLevel.coerceIn(0, 20).toFloat(),
                onValueChange = { onAmbientLevelChange(it.roundToInt().coerceIn(0, 20)) },
                valueRange = 0f..20f,
                steps = 19,
                colors = SliderDefaults.colors(
                    thumbColor = NothingColors.White,
                    activeTrackColor = accent,
                    inactiveTrackColor = NothingColors.Border
                )
            )
        }
    }
}

@Composable
private fun VendorTogglesSection(
    toggles: List<VendorSpecialToggle>,
    featureStates: Map<String, Boolean>,
    accent: Color,
    onToggle: (String) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = "BRAND FEATURES",
            fontFamily = FontFamily.Monospace,
            fontSize = 10.sp,
            letterSpacing = 1.2.sp,
            color = NothingColors.Muted,
            modifier = Modifier.padding(start = 2.dp, bottom = 8.dp)
        )
        toggles.forEachIndexed { idx, toggle ->
            val enabled = featureStates[toggle.id] ?: toggle.defaultEnabled
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(NothingColors.Surface)
                    .border(
                        1.dp,
                        if (enabled) NothingColors.BorderStrong else NothingColors.Border,
                        RoundedCornerShape(14.dp)
                    )
                    .clickable { onToggle(toggle.id) }
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(if (enabled) accent else NothingColors.Subtle)
                        )
                        Spacer(Modifier.width(7.dp))
                        Text(
                            text = toggle.label,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = NothingColors.White
                        )
                        if (toggle.requiresProtocol) {
                            Spacer(Modifier.width(6.dp))
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(5.dp))
                                    .background(NothingColors.SurfaceRaised)
                                    .border(1.dp, NothingColors.Border, RoundedCornerShape(5.dp))
                                    .padding(horizontal = 5.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = "SPP",
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 8.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.8.sp,
                                    color = NothingColors.Muted
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = toggle.subtitle,
                        fontSize = 11.sp,
                        color = NothingColors.Muted
                    )
                }

                Spacer(Modifier.width(10.dp))

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (enabled) NothingColors.White else NothingColors.Void)
                        .border(
                            1.dp,
                            if (enabled) NothingColors.White else NothingColors.Border,
                            RoundedCornerShape(8.dp)
                        )
                        .padding(horizontal = 9.dp, vertical = 5.dp)
                ) {
                    Text(
                        text = if (enabled) "ON" else "OFF",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (enabled) NothingColors.Void else NothingColors.Muted
                    )
                }
            }
            if (idx != toggles.lastIndex) {
                Spacer(Modifier.height(8.dp))
            }
        }
    }
}

@Composable
private fun ProtocolStatusCard(
    profile: VendorProfile,
    liveStatusNote: String?,
    accent: Color
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(NothingColors.Surface)
            .border(1.dp, NothingColors.Border, RoundedCornerShape(14.dp))
            .padding(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "PROTOCOL STATUS",
                fontFamily = FontFamily.Monospace,
                fontSize = 10.sp,
                letterSpacing = 1.2.sp,
                color = NothingColors.Muted
            )
            Text(
                text = profile.protocolStatus.label,
                fontFamily = FontFamily.Monospace,
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.8.sp,
                color = accent
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = profile.protocolNote,
            fontSize = 11.sp,
            lineHeight = 16.sp,
            color = NothingColors.Muted
        )
        if (!liveStatusNote.isNullOrBlank()) {
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(NothingColors.Void)
                    .border(1.dp, NothingColors.Border, RoundedCornerShape(8.dp))
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(5.dp)
                        .clip(CircleShape)
                        .background(NothingColors.LiveGreen)
                )
                Spacer(Modifier.width(7.dp))
                Text(
                    text = liveStatusNote,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 10.sp,
                    color = NothingColors.White
                )
            }
        }
    }
}
