package app.silentglyph.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.silentglyph.audio.AudioController
import app.silentglyph.model.*
import app.silentglyph.ui.components.GlyphShieldRing
import app.silentglyph.ui.components.RaycastCommandDialog
import app.silentglyph.ui.components.ResponseCurveCanvas
import app.silentglyph.ui.theme.NothingColors

@Composable
fun SilentGlyphScreen(controller: AudioController) {
    val state by controller.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val contentScroll = rememberScrollState()
    LaunchedEffect(state.activeTab) { contentScroll.scrollTo(0) }
    var pendingMic by rememberSaveable { mutableStateOf<String?>(null) }
    var confirmLocate by rememberSaveable { mutableStateOf(false) }
    var notificationAsked by rememberSaveable { mutableStateOf(false) }
    val snackbar = remember { SnackbarHostState() }
    val micLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        val feature = pendingMic
        pendingMic = null
        if (granted) {
            if (feature == "hear") controller.setHearThrough(true)
            if (feature == "duck") controller.setAmbientDuck(true)
        } else controller.showMessage("Доступ к микрофону не предоставлен")
    }
    val notificationLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    LaunchedEffect(state.engineEnabled) {
        if (state.engineEnabled && !notificationAsked && Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            notificationAsked = true
            notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
    val bluetoothLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        controller.refreshHeadset()
        controller.restartVendorTelemetry()
    }
    fun toggleMic(feature: String) {
        val active = if (feature == "hear") state.hearThroughEnabled else state.ambientDuckEnabled
        if (active) {
            if (feature == "hear") controller.setHearThrough(false) else controller.setAmbientDuck(false)
        } else if (!state.headset.isHeadsetConnected) {
            controller.showMessage("Сначала подключите наушники")
        } else if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
            if (feature == "hear") controller.setHearThrough(true) else controller.setAmbientDuck(true)
        } else {
            pendingMic = feature
            micLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }
    fun execute(id: String) {
        when (id) {
            "toggle_hear" -> toggleMic("hear")
            "toggle_duck" -> toggleMic("duck")
            "tool_find" -> confirmLocate = true
            else -> controller.executeCommand(id)
        }
        controller.setPaletteOpen(false)
    }
    LaunchedEffect(state.statusToast) {
        state.statusToast?.let { snackbar.showSnackbar(it); controller.clearToast() }
    }
    Scaffold(
        containerColor = NothingColors.Void,
        snackbarHost = { SnackbarHost(snackbar) },
        bottomBar = {
            NavigationBar(containerColor = NothingColors.Surface, tonalElevation = 0.dp) {
                AppTab.entries.forEach { tab ->
                    val icon = when (tab) {
                        AppTab.HOME -> Icons.Outlined.RadioButtonChecked
                        AppTab.BUDS -> Icons.Outlined.Headphones
                        AppTab.DSP -> Icons.Outlined.Tune
                        AppTab.MASK -> Icons.Outlined.GraphicEq
                        AppTab.TOOLS -> Icons.Outlined.Build
                    }
                    NavigationBarItem(selected = state.activeTab == tab,
                        onClick = { controller.setTab(tab) },
                        icon = { Icon(icon, contentDescription = null) },
                        label = { Text(tab.label, fontSize = 12.sp, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis) },
                        colors = NavigationBarItemDefaults.colors(indicatorColor = NothingColors.SurfaceRaised,
                            selectedIconColor = NothingColors.White, selectedTextColor = NothingColors.White,
                            unselectedIconColor = NothingColors.Muted, unselectedTextColor = NothingColors.Muted))
                }
            }
        }
    ) { insets ->
        Column(Modifier.fillMaxSize().padding(insets)) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Column {
                    Text("SILENT(0)", fontSize = 23.sp, fontWeight = FontWeight.Bold, letterSpacing = (-1).sp)
                    Text(if (state.engineEnabled) "Звук включён" else "Все функции остановлены", style = MaterialTheme.typography.bodySmall)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { controller.setPaletteOpen(true) }) {
                        Icon(Icons.Outlined.Search, contentDescription = "Поиск команд")
                    }
                    Switch(colors = silentSwitchColors(), checked = state.engineEnabled, onCheckedChange = { controller.toggleEngine() },
                        thumbContent = { Icon(Icons.Outlined.PowerSettingsNew, contentDescription = "Общий выключатель", modifier = Modifier.size(16.dp)) })
                }
            }
            Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(contentScroll).padding(horizontal = 24.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp)) {
                when (state.activeTab) {
                    AppTab.HOME -> {
                        PageTitle("Тише вокруг.", "Настройте звук для себя и тех, кто рядом.")
                        DeviceStatus(state, onClick = { controller.setTab(AppTab.BUDS) })
                        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                            GlyphShieldRing(state.shieldMode, state.engineEnabled, state.volumeCeilingDb, controller::cycleShieldMode)
                            Text("Нажмите на кольцо, чтобы сменить режим", style = MaterialTheme.typography.bodySmall)
                        }
                        ModeSelector(state, controller)
                        RuntimeStatus(state)
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            FeatureTile("Фоновый шум", if (state.maskSound == MaskSound.OFF) "Выключен" else state.maskSound.label,
                                state.engineEnabled && state.maskSound != MaskSound.OFF, { controller.setTab(AppTab.MASK) }, Modifier.weight(1f))
                            FeatureTile("Слышать рядом", if (state.hearThroughEnabled) "Микрофон включён" else "Выключено",
                                state.hearThroughEnabled, { toggleMic("hear") }, Modifier.weight(1f))
                        }
                        SettingToggle("Приглушать при звуке", "Снижает громкость при превышении порога микрофона. Это не распознавание речи.",
                            state.ambientDuckEnabled, { toggleMic("duck") })
                    }
                    AppTab.BUDS -> BudsVendorTab(state, controller) {
                        val permissions = if (Build.VERSION.SDK_INT >= 31) arrayOf(Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT)
                            else arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)
                        bluetoothLauncher.launch(permissions)
                    }
                    AppTab.DSP -> {
                        PageTitle("Ваш звук", "Коррекция для совместимых плееров. Изменения сохраняются для этих наушников.")
                        RuntimeStatus(state)
                        ResponseCurveCanvas(state.eqGainsDb, state.effectiveGainsDb)
                        Text("Пунктир: ваш EQ. Линия: целевая коррекция, не измерение звука.", style = MaterialTheme.typography.bodySmall)
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            EqPreset.entries.forEach { preset ->
                                FilterChip(selected = !state.customEq && state.eqPreset == preset, onClick = { controller.applyPreset(preset) }, label = { Text(preset.label) })
                            }
                        }
                        SettingSlider("Порог лимитера", "${"%.1f".format(state.volumeCeilingDb)} dBFS", state.volumeCeilingDb, -12f..0f, controller::setVolumeCeiling,
                            "Доступен только с DynamicsProcessing. Это цифровой порог, не громкость у уха.")
                        SectionSurface {
                            Text(if (state.customEq) "Эквалайзер · свой" else "Эквалайзер · ${state.eqPreset.label}", style = MaterialTheme.typography.titleMedium)
                            state.eqGainsDb.forEachIndexed { index, gain ->
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(EQ_LABELS[index], Modifier.width(36.dp), style = MaterialTheme.typography.bodySmall)
                                    Slider(value = gain, onValueChange = { controller.setEqBand(index, it) }, valueRange = -12f..12f, modifier = Modifier.weight(1f))
                                    Text("%+.0f".format(gain), Modifier.width(36.dp), style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                        Text("Громкость и утечка зависят от посадки, наушников и источника. Приложение не измеряет их и не гарантирует защиту слуха.", style = MaterialTheme.typography.bodySmall)
                    }
                    AppTab.MASK -> {
                        PageTitle("Своя атмосфера", "Фоновый шум может маскировать окружение. Он не создаёт ANC и не уменьшает внешний шум физически.")
                        FlowMaskSelector(state, controller)
                        SettingSlider("Уровень фона", "${(state.maskVolume * 100).toInt()}%", state.maskVolume, 0f..1f, controller::setMaskVolume)
                        SettingToggle("Слышать рядом", "Воспроизводит микрофон в наушниках с задержкой. Работает только с подключёнными наушниками.",
                            state.hearThroughEnabled, { toggleMic("hear") })
                        if (state.hearThroughEnabled) SettingSlider("Усиление микрофона", "${(state.hearThroughGain * 100).toInt()}%", state.hearThroughGain, 0f..1f, controller::setHearThroughGain)
                        SettingToggle("Приглушать при звуке", "Временно уменьшает системную громкость. При ручном изменении громкости приложение не восстанавливает прежнее значение.",
                            state.ambientDuckEnabled, { toggleMic("duck") })
                        if (state.ambientDuckEnabled) SettingSlider("Порог срабатывания", "${(state.ambientDuckThreshold * 100).toInt()}%", state.ambientDuckThreshold, 0.1f..0.9f, controller::setAmbientDuckThreshold)
                        SectionSurface {
                            Text("Таймер остановки", style = MaterialTheme.typography.titleMedium)
                            Text(if (state.sleepMinutesRemaining > 0) "Осталось ${state.sleepMinutesRemaining} мин" else "Звук не остановится по таймеру", style = MaterialTheme.typography.bodySmall)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(0, 15, 30, 60).forEach { minutes ->
                                    FilterChip(selected = state.sleepMinutesRemaining == minutes, onClick = { controller.setSleepTimer(minutes) },
                                        label = { Text(if (minutes == 0) "Выкл" else "$minutes мин") })
                                }
                            }
                        }
                        if (state.hearThroughEnabled || state.ambientDuckEnabled) SectionSurface {
                            Text(if (state.ambientTriggered) "Звук приглушён" else "Уровень микрофона", style = MaterialTheme.typography.titleMedium)
                            LinearProgressIndicator(progress = { state.micLevel }, modifier = Modifier.fillMaxWidth())
                            Text("Аудио обрабатывается на устройстве. Запись не сохраняется.", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    AppTab.TOOLS -> {
                        PageTitle("Проверка наушников", "Короткие тесты с невысоким уровнем сигнала. Системная громкость влияет на результат.")
                        DeviceStatus(state) { controller.refreshHeadset(true) }
                        if (state.activeToolStatus != null) SectionSurface {
                            Text(state.activeToolStatus ?: "", style = MaterialTheme.typography.titleMedium)
                            OutlinedButton(onClick = controller::cancelTool, modifier = Modifier.fillMaxWidth()) { Text("Остановить тест") }
                        }
                        ToolAction("Левый и правый канал", "Поочерёдные сигналы слева, справа и в центре.", "Проверить", controller::runChannelCheck)
                        ToolAction("Найти рядом", "Короткий сигнал в подключённых наушниках. Не геолокация.", "Подать сигнал", { confirmLocate = true })
                        SectionSurface {
                            Text("Что доступно", style = MaterialTheme.typography.titleMedium)
                            Text("Фоновый шум и тест каналов работают независимо от поддержки EQ плеером. Для коррекции нужен плеер, который объявляет аудиосессию. Аппаратный ANC меняется на наушниках или в приложении производителя.")
                            Text("Звуковая «очистка» удалена: её эффективность на этих наушниках не проверена.", style = MaterialTheme.typography.bodySmall)
                        }
                        Button(onClick = { controller.stopAll() }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text("Остановить всё") }
                    }
                }
                Spacer(Modifier.height(12.dp))
            }
        }
    }
    if (state.paletteOpen) RaycastCommandDialog(onDismiss = { controller.setPaletteOpen(false) }, onExecute = ::execute)
    if (confirmLocate) AlertDialog(onDismissRequest = { confirmLocate = false },
        title = { Text("Снимите наушники") },
        text = { Text("Будет воспроизведён короткий сигнал. Установите небольшую системную громкость перед запуском.") },
        confirmButton = { TextButton(onClick = { confirmLocate = false; controller.runFindMyBuds() }) { Text("Подать сигнал") } },
        dismissButton = { TextButton(onClick = { confirmLocate = false }) { Text("Отмена") } })
}

@Composable
internal fun PageTitle(title: String, subtitle: String) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, style = MaterialTheme.typography.headlineLarge)
        Text(subtitle, color = NothingColors.Muted)
    }
}

@Composable
internal fun SectionSurface(content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().background(NothingColors.Surface, RoundedCornerShape(20.dp)).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp), content = content)
}

@Composable
internal fun DeviceStatus(state: AudioUiState, onClick: () -> Unit) {
    Surface(onClick = onClick, color = NothingColors.Surface, shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(20.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Icon(Icons.Outlined.Headphones, contentDescription = null, tint = if (state.headset.isHeadsetConnected) NothingColors.White else NothingColors.Muted)
            Column(Modifier.weight(1f)) {
                Text(if (state.headset.isHeadsetConnected) state.headset.name else "Подключите наушники", fontWeight = FontWeight.Medium)
                Text(if (state.headset.isHeadsetConnected) state.headset.typeLabel else "Bluetooth, USB-C или 3,5 мм", style = MaterialTheme.typography.bodySmall)
            }
            Icon(Icons.Outlined.ChevronRight, contentDescription = "Открыть настройки наушников")
        }
    }
}

@Composable
private fun RuntimeStatus(state: AudioUiState) {
    val (title, detail) = when {
        state.runtimeError != null -> "Не удалось запустить" to state.runtimeError
        !state.headset.isHeadsetConnected -> "Ожидаем наушники" to "Звук не будет автоматически выведен на динамик."
        !state.engineEnabled -> "Готово к настройке" to "Включите общий переключатель или выберите режим."
        state.dspBackend == "WAITING_SESSION" -> "EQ ожидает плеер" to "Запустите музыку в плеере с поддержкой аудиоэффектов. Шум и микрофон работают отдельно."
        state.dspBackend == "DYNAMICS_PROC" -> "Коррекция подключена" to "EQ, компрессия и цифровой лимитер · сессия ${state.lastAttachedSession}"
        state.dspBackend == "EQ_ONLY" -> "Доступен только EQ" to "Лимитер и компрессия на этой сессии недоступны."
        else -> "Коррекция недоступна" to "Устройство или плеер не предоставили аудиоэффекты."
    }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Text(title, fontWeight = FontWeight.Medium, color = if (state.runtimeError != null) NothingColors.Alert else NothingColors.White)
        Text(detail ?: "", style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun ModeSelector(state: AudioUiState, controller: AudioController) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        ShieldMode.entries.forEach { mode ->
            val selected = state.engineEnabled && state.shieldMode == mode
            Surface(onClick = { controller.setShieldMode(mode) }, modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                color = if (selected) NothingColors.White else NothingColors.SurfaceRaised, shape = RoundedCornerShape(12.dp)) {
                Box(contentAlignment = Alignment.Center) { Text(mode.label, fontSize = 12.sp, color = if (selected) NothingColors.Void else NothingColors.White) }
            }
        }
    }
}

@Composable
private fun FeatureTile(title: String, value: String, active: Boolean, onClick: () -> Unit, modifier: Modifier) {
    Surface(onClick = onClick, modifier = modifier, shape = RoundedCornerShape(20.dp), color = NothingColors.Surface) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(title, style = MaterialTheme.typography.bodySmall)
            Text(value, fontWeight = FontWeight.Medium, color = if (active) NothingColors.White else NothingColors.Muted)
        }
    }
}

@Composable
internal fun SettingToggle(title: String, description: String, checked: Boolean, onToggle: () -> Unit) {
    SectionSurface {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(title, modifier = Modifier.weight(1f), fontWeight = FontWeight.Medium)
            Switch(colors = silentSwitchColors(), checked = checked, onCheckedChange = { onToggle() })
        }
        Text(description, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
internal fun SettingSlider(title: String, valueText: String, value: Float, range: ClosedFloatingPointRange<Float>, onChange: (Float) -> Unit, description: String? = null) {
    SectionSurface {
        Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
            Text(title, modifier = Modifier.weight(1f), fontWeight = FontWeight.Medium)
            Text(valueText, style = MaterialTheme.typography.bodySmall)
        }
        Slider(value = value, onValueChange = onChange, valueRange = range)
        description?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FlowMaskSelector(state: AudioUiState, controller: AudioController) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        MaskSound.entries.forEach { sound ->
            FilterChip(selected = state.maskSound == sound, onClick = { controller.setMaskSound(sound) },
                label = { Text(if (sound == MaskSound.OFF) "Выключен" else sound.label) })
        }
    }
}

@Composable
private fun ToolAction(title: String, description: String, action: String, onClick: () -> Unit) {
    SectionSurface {
        Text(title, style = MaterialTheme.typography.titleMedium)
        Text(description, style = MaterialTheme.typography.bodySmall)
        OutlinedButton(onClick = onClick, modifier = Modifier.heightIn(min = 48.dp)) { Text(action) }
    }
}

@Composable
private fun silentSwitchColors() = SwitchDefaults.colors(
    checkedThumbColor = NothingColors.White,
    checkedTrackColor = NothingColors.Red,
    checkedIconColor = NothingColors.Void,
    uncheckedThumbColor = NothingColors.Muted,
    uncheckedTrackColor = NothingColors.SurfaceRaised,
    uncheckedBorderColor = NothingColors.BorderStrong,
    uncheckedIconColor = NothingColors.Void
)
