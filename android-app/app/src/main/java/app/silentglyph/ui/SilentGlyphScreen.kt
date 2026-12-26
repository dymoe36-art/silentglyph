package app.silentglyph.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import app.silentglyph.audio.AudioController
import app.silentglyph.model.AppTab
import app.silentglyph.model.AudioUiState
import app.silentglyph.model.EQ_LABELS
import app.silentglyph.model.EqPreset
import app.silentglyph.model.MaskSound
import app.silentglyph.model.ShieldMode
import app.silentglyph.ui.components.GlyphShieldRing
import app.silentglyph.ui.components.RaycastCommandDialog
import app.silentglyph.ui.components.RaycastCommandTrigger
import app.silentglyph.ui.components.ResponseCurveCanvas
import app.silentglyph.ui.theme.NothingColors
import kotlinx.coroutines.delay

@Composable
fun SilentGlyphScreen(controller: AudioController) {
    val state by controller.state.collectAsState()
    val context = LocalContext.current

    val micPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) controller.setAmbientDuck(true)
    }

    val notifyPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }

    val btPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        if (results.values.any { it }) {
            controller.restartVendorTelemetry()
        }
    }

    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context, Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) notifyPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    LaunchedEffect(state.statusToast) {
        if (state.statusToast != null) {
            delay(1800)
            controller.clearToast()
        }
    }

    fun requestMicThen(action: () -> Unit) {
        val granted = ContextCompat.checkSelfPermission(
            context, Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) action() else micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
    }

    fun requestBtPermissions() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val perms = arrayOf(
                Manifest.permission.BLUETOOTH_SCAN,
                Manifest.permission.BLUETOOTH_CONNECT
            )
            val missing = perms.filter {
                ContextCompat.checkSelfPermission(context, it) != PackageManager.PERMISSION_GRANTED
            }
            if (missing.isEmpty()) {
                controller.restartVendorTelemetry()
            } else {
                btPermLauncher.launch(missing.toTypedArray())
            }
        } else {
            controller.restartVendorTelemetry()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(NothingColors.Void)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            TopHeaderBar(state = state, onToggleEngine = controller::toggleEngine)

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                when (state.activeTab) {
                    AppTab.HOME -> HomeTab(
                        state = state,
                        controller = controller,
                        onToggleDuck = {
                            if (state.ambientDuckEnabled) controller.setAmbientDuck(false)
                            else requestMicThen { controller.setAmbientDuck(true) }
                        },
                        onToggleHear = {
                            if (state.hearThroughEnabled) controller.setHearThrough(false)
                            else requestMicThen { controller.setHearThrough(true) }
                        }
                    )
                    AppTab.BUDS -> BudsVendorTab(
                        state = state,
                        controller = controller,
                        onRequestBtPermissions = ::requestBtPermissions
                    )
                    AppTab.DSP -> DspTab(state = state, controller = controller)
                    AppTab.MASK -> MaskTab(
                        state = state,
                        controller = controller,
                        onToggleDuck = {
                            if (state.ambientDuckEnabled) controller.setAmbientDuck(false)
                            else requestMicThen { controller.setAmbientDuck(true) }
                        },
                        onToggleHear = {
                            if (state.hearThroughEnabled) controller.setHearThrough(false)
                            else requestMicThen { controller.setHearThrough(true) }
                        }
                    )
                    AppTab.TOOLS -> ToolsTab(state = state, controller = controller)
                }
            }

            BottomTabPill(
                activeTab = state.activeTab,
                onSelect = controller::setTab
            )
        }

        AnimatedVisibility(
            visible = state.statusToast != null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 64.dp)
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(NothingColors.SurfaceRaised)
                    .border(1.dp, NothingColors.Red, RoundedCornerShape(999.dp))
                    .padding(horizontal = 14.dp, vertical = 6.dp)
            ) {
                Text(
                    text = state.statusToast.orEmpty(),
                    fontFamily = FontFamily.Monospace,
                    fontSize = 10.sp,
                    letterSpacing = 1.4.sp,
                    color = NothingColors.White
                )
            }
        }

        if (state.paletteOpen) {
            RaycastCommandDialog(
                onDismiss = { controller.setPaletteOpen(false) },
                onExecute = { cmdId ->
                    when (cmdId) {
                        "toggle_duck" -> if (state.ambientDuckEnabled) controller.setAmbientDuck(false)
                        else requestMicThen { controller.setAmbientDuck(true) }
                        "toggle_hear" -> if (state.hearThroughEnabled) controller.setHearThrough(false)
                        else requestMicThen { controller.setHearThrough(true) }
                        else -> controller.executeCommand(cmdId)
                    }
                    controller.setPaletteOpen(false)
                }
            )
        }
    }
}

@Composable
private fun TopHeaderBar(state: AudioUiState, onToggleEngine: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column {
            Text(
                text = "SILENT(0)",
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                fontSize = 19.sp,
                letterSpacing = 2.6.sp,
                color = NothingColors.White
            )
            Text(
                text = "${state.headset.typeLabel} · ${state.headset.sampleRateHz / 1000} kHz · ${state.dspBackend}",
                fontFamily = FontFamily.Monospace,
                fontSize = 9.sp,
                letterSpacing = 1.sp,
                color = NothingColors.Muted
            )
        }
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(999.dp))
                .background(if (state.engineEnabled) NothingColors.SurfaceRaised else NothingColors.Void)
                .border(
                    1.dp,
                    if (state.engineEnabled) NothingColors.BorderStrong else NothingColors.Border,
                    RoundedCornerShape(999.dp)
                )
                .clickable(onClick = onToggleEngine)
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(if (state.engineEnabled) NothingColors.Red else NothingColors.Subtle)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = if (state.engineEnabled) "ARMED" else "OFF",
                fontFamily = FontFamily.Monospace,
                fontSize = 10.sp,
                letterSpacing = 1.2.sp,
                color = NothingColors.White
            )
        }
    }
}

@Composable
private fun HomeTab(
    state: AudioUiState,
    controller: AudioController,
    onToggleDuck: () -> Unit,
    onToggleHear: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        RaycastCommandTrigger(onClick = { controller.setPaletteOpen(true) })

        Spacer(Modifier.height(14.dp))

        // Connected device pill card
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(NothingColors.Surface)
                .border(1.dp, NothingColors.Border, RoundedCornerShape(14.dp))
                .clickable { controller.refreshHeadset(applySavedProfile = true) }
                .padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "OUTPUT DEVICE",
                    fontFamily = FontFamily.Monospace,
                    fontSize = 9.sp,
                    letterSpacing = 1.3.sp,
                    color = NothingColors.Muted
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = state.headset.name,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.sp,
                    color = NothingColors.White
                )
                Spacer(Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(Color(state.selectedVendor.accentHex))
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "${state.selectedVendor.shortBadge} · ${state.vendorProfile.codecHint}",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 9.sp,
                        letterSpacing = 0.8.sp,
                        color = NothingColors.Muted
                    )
                }
            }
            Spacer(Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(NothingColors.SurfaceRaised)
                    .border(1.dp, NothingColors.BorderStrong, RoundedCornerShape(8.dp))
                    .clickable { controller.setTab(AppTab.BUDS) }
                    .padding(horizontal = 9.dp, vertical = 5.dp)
            ) {
                Text(
                    text = "BUDS",
                    fontFamily = FontFamily.Monospace,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp,
                    color = NothingColors.White
                )
            }
        }

        Spacer(Modifier.height(18.dp))

        GlyphShieldRing(
            mode = state.shieldMode,
            engineEnabled = state.engineEnabled,
            ceilingDb = state.volumeCeilingDb,
            onClick = controller::cycleShieldMode
        )

        Text(
            text = state.shieldMode.description,
            fontSize = 12.sp,
            color = NothingColors.Muted
        )

        Spacer(Modifier.height(16.dp))

        // 4 Shield mode quick chips
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ShieldMode.entries.forEach { mode ->
                val selected = state.shieldMode == mode && state.engineEnabled
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (selected) NothingColors.White else NothingColors.Surface)
                        .border(
                            1.dp,
                            if (selected) NothingColors.White else NothingColors.Border,
                            RoundedCornerShape(10.dp)
                        )
                        .clickable { controller.setShieldMode(mode) }
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = mode.label,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (selected) NothingColors.Void else NothingColors.White
                    )
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        // 2x2 Action Matrix
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            ToggleModuleCard(
                title = "BROWN MASK",
                value = if (state.maskSound == MaskSound.BROWN) "ACTIVE" else state.maskSound.label,
                active = state.maskSound != MaskSound.OFF,
                onClick = {
                    controller.setMaskSound(
                        if (state.maskSound == MaskSound.BROWN) MaskSound.OFF else MaskSound.BROWN
                    )
                },
                modifier = Modifier.weight(1f)
            )
            ToggleModuleCard(
                title = "AUTO DUCK",
                value = if (state.ambientTriggered) "DUCKING" else if (state.ambientDuckEnabled) "LISTENING" else "OFF",
                active = state.ambientDuckEnabled,
                alert = state.ambientTriggered,
                onClick = onToggleDuck,
                modifier = Modifier.weight(1f)
            )
        }
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            ToggleModuleCard(
                title = "HEAR-THRU",
                value = if (state.hearThroughEnabled) "LIVE MIC" else "OFF",
                active = state.hearThroughEnabled,
                onClick = onToggleHear,
                modifier = Modifier.weight(1f)
            )
            ToggleModuleCard(
                title = "EQ PRESET",
                value = state.eqPreset.label,
                active = state.eqPreset != EqPreset.FLAT,
                onClick = { controller.setTab(AppTab.DSP) },
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(Modifier.height(20.dp))
    }
}

@Composable
private fun DspTab(state: AudioUiState, controller: AudioController) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp)
    ) {
        Text("ANTI-LEAK CURVE", style = androidx.compose.material3.MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(4.dp))
        Text(
            "Dashed = EQ · Solid = final output with 2–8 kHz leakage notch (red zone).",
            fontSize = 11.sp,
            color = NothingColors.Muted
        )
        Spacer(Modifier.height(10.dp))

        ResponseCurveCanvas(
            rawGainsDb = state.eqGainsDb,
            effectiveGainsDb = state.effectiveGainsDb
        )

        Spacer(Modifier.height(14.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            EqPreset.entries.forEach { preset ->
                val active = state.eqPreset == preset
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(if (active) NothingColors.White else NothingColors.Surface)
                        .border(1.dp, if (active) NothingColors.White else NothingColors.Border, RoundedCornerShape(999.dp))
                        .clickable { controller.applyPreset(preset) }
                        .padding(horizontal = 12.dp, vertical = 7.dp)
                ) {
                    Text(
                        text = preset.label,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (active) NothingColors.Void else NothingColors.White
                    )
                }
            }
        }

        Spacer(Modifier.height(16.dp))

        MetricSliderCard(
            label = "VOLUME GUARD CEILING",
            valueText = "${String.format("%.1f", state.volumeCeilingDb)} dB",
            value = state.volumeCeilingDb,
            range = -12f..0f,
            accentRed = true,
            onChange = controller::setVolumeCeiling
        )
        Spacer(Modifier.height(10.dp))
        MetricSliderCard(
            label = "BASS BODY BOOST",
            valueText = "${state.bassBoostPercent}%",
            value = state.bassBoostPercent.toFloat(),
            range = 0f..100f,
            onChange = { controller.setBassBoost(it.toInt()) }
        )
        Spacer(Modifier.height(10.dp))
        MetricSliderCard(
            label = "SPATIAL WIDTH",
            valueText = if (state.monoDownmixRequested) "LOCKED" else "${state.spatialWidthPercent}%",
            value = state.spatialWidthPercent.toFloat(),
            range = 0f..100f,
            onChange = { controller.setSpatialWidth(it.toInt()) }
        )

        Spacer(Modifier.height(14.dp))
        SectionCard(title = "10-BAND EQUALIZER") {
            state.eqGainsDb.forEachIndexed { idx, gain ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = EQ_LABELS[idx],
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.sp,
                        color = if (idx in 6..8) NothingColors.Red else NothingColors.Muted,
                        modifier = Modifier.width(34.dp)
                    )
                    Slider(
                        value = gain,
                        onValueChange = { controller.setEqBand(idx, it) },
                        valueRange = -12f..12f,
                        colors = SliderDefaults.colors(
                            thumbColor = NothingColors.White,
                            activeTrackColor = if (idx in 6..8) NothingColors.Red else NothingColors.White,
                            inactiveTrackColor = NothingColors.Border
                        ),
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "${if (gain > 0f) "+" else ""}${String.format("%.0f", gain)}",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.sp,
                        color = NothingColors.White,
                        modifier = Modifier.width(28.dp)
                    )
                }
            }
        }
        Spacer(Modifier.height(20.dp))
    }
}

@Composable
private fun MaskTab(
    state: AudioUiState,
    controller: AudioController,
    onToggleDuck: () -> Unit,
    onToggleHear: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp)
    ) {
        Text("PASSIVE SOUND MASKING", style = androidx.compose.material3.MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(4.dp))
        Text(
            "Procedural stereo masking when your buds lack hardware ANC chips.",
            fontSize = 11.sp,
            color = NothingColors.Muted
        )
        Spacer(Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            MaskSound.entries.forEach { sound ->
                val selected = state.maskSound == sound
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (selected) NothingColors.Red else NothingColors.Surface)
                        .border(1.dp, if (selected) NothingColors.Red else NothingColors.Border, RoundedCornerShape(10.dp))
                        .clickable { controller.setMaskSound(sound) }
                        .padding(vertical = 11.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = sound.tag,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        color = NothingColors.White
                    )
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        MetricSliderCard(
            label = "MASK LEVEL (${state.maskSound.label})",
            valueText = "${(state.maskVolume * 100).toInt()}%",
            value = state.maskVolume,
            range = 0f..1f,
            accentRed = state.maskSound != MaskSound.OFF,
            onChange = controller::setMaskVolume
        )

        Spacer(Modifier.height(18.dp))
        Text("MICROPHONE AWARENESS", style = androidx.compose.material3.MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(10.dp))

        // Live mic bar
        SectionCard(title = if (state.ambientTriggered) "VOICE DETECTED · DUCKING" else "AMBIENT INPUT LEVEL") {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(10.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(NothingColors.Void)
                    .border(1.dp, NothingColors.Border, RoundedCornerShape(999.dp))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(state.micLevel.coerceIn(0.02f, 1f))
                        .height(10.dp)
                        .background(if (state.ambientTriggered) NothingColors.Red else NothingColors.White)
                )
            }
        }

        Spacer(Modifier.height(10.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            ToggleModuleCard(
                title = "AMBIENT DUCK",
                value = if (state.ambientDuckEnabled) "ON" else "OFF",
                active = state.ambientDuckEnabled,
                alert = state.ambientTriggered,
                onClick = onToggleDuck,
                modifier = Modifier.weight(1f)
            )
            ToggleModuleCard(
                title = "HEAR-THROUGH",
                value = if (state.hearThroughEnabled) "LIVE" else "OFF",
                active = state.hearThroughEnabled,
                onClick = onToggleHear,
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(Modifier.height(10.dp))
        MetricSliderCard(
            label = "DUCK TRIGGER SENSITIVITY",
            valueText = "${(state.ambientDuckThreshold * 100).toInt()}%",
            value = state.ambientDuckThreshold,
            range = 0.1f..0.9f,
            onChange = controller::setAmbientDuckThreshold
        )
        Spacer(Modifier.height(10.dp))
        MetricSliderCard(
            label = "HEAR-THROUGH VOICE GAIN",
            valueText = "${(state.hearThroughGain * 100).toInt()}%",
            value = state.hearThroughGain,
            range = 0.1f..1.4f,
            onChange = controller::setHearThroughGain
        )
        Spacer(Modifier.height(20.dp))
    }
}

@Composable
private fun ToolsTab(state: AudioUiState, controller: AudioController) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp)
    ) {
        Text("HEADSET UTILITIES", style = androidx.compose.material3.MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(10.dp))

        if (state.activeToolStatus != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(NothingColors.RedDim)
                    .border(1.dp, NothingColors.Red, RoundedCornerShape(12.dp))
                    .clickable { controller.cancelTool() }
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = state.activeToolStatus,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.sp,
                    color = NothingColors.White
                )
                Text(
                    text = "STOP",
                    fontFamily = FontFamily.Monospace,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = NothingColors.Red
                )
            }
            Spacer(Modifier.height(10.dp))
        }

        ActionRowCard("L / R STEREO CHECK", "Play 440 Hz / 523 Hz / center tones", "RUN", controller::runChannelCheck)
        Spacer(Modifier.height(8.dp))
        ActionRowCard("WATER / DUST EJECT", "165 Hz pulsed sweep for speaker grille", "4 SEC", controller::runWaterDustEject)
        Spacer(Modifier.height(8.dp))
        ActionRowCard("FIND MY BUDS CHIRP", "Ramping 2.8 kHz tone · remove buds first", "PING", controller::runFindMyBuds)
        Spacer(Modifier.height(8.dp))
        ActionRowCard(
            "LOCK STEREO WIDTH",
            if (state.monoDownmixRequested) "Virtualizer forced to 0%" else "Disable stereo widening for single-bud use",
            if (state.monoDownmixRequested) "ON" else "OFF",
            controller::toggleMonoDownmix
        )

        Spacer(Modifier.height(18.dp))
        SectionCard(title = "STOCK ANDROID REALITY CHECK") {
            RealityLine("WORKS", "Anti-Leak EQ notch (2–8 kHz) + MBC + Limiter", true)
            RealityLine("WORKS", "Procedural masking (Brown / Pink / Cabin / Rain)", true)
            RealityLine("WORKS", "Hardware mic NoiseSuppressor + Ambient Duck", true)
            RealityLine("WORKS", "Quick Settings Tile + per-headset saved profile", true)
            RealityLine("LIMIT", "True ANC needs built-in mics & <50 µs DSP chip", false)
            RealityLine("LIMIT", "Open-back headphones cannot hit literal 0 dB leak", false)
        }
        Spacer(Modifier.height(20.dp))
    }
}

@Composable
private fun RealityLine(tag: String, text: String, ok: Boolean) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = tag,
            fontFamily = FontFamily.Monospace,
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            color = if (ok) NothingColors.LiveGreen else NothingColors.Red,
            modifier = Modifier.width(46.dp)
        )
        Text(text = text, fontSize = 11.sp, color = NothingColors.Muted)
    }
}

@Composable
private fun ToggleModuleCard(
    title: String,
    value: String,
    active: Boolean,
    alert: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(if (alert) NothingColors.RedDim else NothingColors.Surface)
            .border(
                1.dp,
                when {
                    alert -> NothingColors.Red
                    active -> NothingColors.White
                    else -> NothingColors.Border
                },
                RoundedCornerShape(14.dp)
            )
            .clickable(onClick = onClick)
            .padding(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(
                        when {
                            alert -> NothingColors.Red
                            active -> NothingColors.White
                            else -> NothingColors.Subtle
                        }
                    )
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = title,
                fontFamily = FontFamily.Monospace,
                fontSize = 9.sp,
                letterSpacing = 1.1.sp,
                color = NothingColors.Muted
            )
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = value,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            fontSize = 13.sp,
            color = NothingColors.White
        )
    }
}

@Composable
private fun ActionRowCard(title: String, subtitle: String, badge: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(NothingColors.Surface)
            .border(1.dp, NothingColors.Border, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 13.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                fontFamily = FontFamily.Monospace,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = NothingColors.White
            )
            Spacer(Modifier.height(2.dp))
            Text(text = subtitle, fontSize = 11.sp, color = NothingColors.Muted)
        }
        Spacer(Modifier.width(10.dp))
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .background(NothingColors.SurfaceRaised)
                .border(1.dp, NothingColors.BorderStrong, RoundedCornerShape(8.dp))
                .padding(horizontal = 9.dp, vertical = 5.dp)
        ) {
            Text(
                text = badge,
                fontFamily = FontFamily.Monospace,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                color = NothingColors.White
            )
        }
    }
}

@Composable
private fun MetricSliderCard(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    accentRed: Boolean = false,
    onChange: (Float) -> Unit
) {
    SectionCard(title = label, rightLabel = valueText) {
        Slider(
            value = value,
            onValueChange = onChange,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = NothingColors.White,
                activeTrackColor = if (accentRed) NothingColors.Red else NothingColors.White,
                inactiveTrackColor = NothingColors.Border
            )
        )
    }
}

@Composable
private fun SectionCard(
    title: String,
    rightLabel: String? = null,
    content: @Composable () -> Unit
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
                text = title,
                fontFamily = FontFamily.Monospace,
                fontSize = 10.sp,
                letterSpacing = 1.2.sp,
                color = NothingColors.Muted
            )
            if (rightLabel != null) {
                Text(
                    text = rightLabel,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = NothingColors.White
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        content()
    }
}

@Composable
private fun BottomTabPill(activeTab: AppTab, onSelect: (AppTab) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 12.dp)
            .clip(RoundedCornerShape(999.dp))
            .background(NothingColors.Surface)
            .border(1.dp, NothingColors.BorderStrong, RoundedCornerShape(999.dp))
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        AppTab.entries.forEach { tab ->
            val selected = tab == activeTab
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(999.dp))
                    .background(if (selected) NothingColors.White else NothingColors.Void)
                    .clickable { onSelect(tab) }
                    .padding(vertical = 9.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = tab.label,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.6.sp,
                    color = if (selected) NothingColors.Void else NothingColors.Muted,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}
