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
    HOME("Главная"),
    BUDS("Наушники"),
    DSP("Звук"),
    MASK("Фон"),
    TOOLS("Тесты")
}

@Immutable
data class HeadsetInfo(
    val name: String = "NO HEADSET",
    val address: String = "default",
    val typeLabel: String = "SPEAKER",
    val isHeadsetConnected: Boolean = false,
    val sampleRateHz: Int = 48000
)

@Immutable
data class AudioUiState(
    val activeTab: AppTab = AppTab.HOME,
    val engineEnabled: Boolean = false,
    val shieldMode: ShieldMode = ShieldMode.STRICT,
    val eqPreset: EqPreset = EqPreset.ANTI_LEAK,
    val eqGainsDb: List<Float> = EqPreset.ANTI_LEAK.gainsDb,
    val volumeCeilingDb: Float = -3.0f,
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
    val dspBackend: String = "OFF",
    val headset: HeadsetInfo = HeadsetInfo(),
    val paletteOpen: Boolean = false,
    val statusToast: String? = null,
    val autoProfilePerDevice: Boolean = true,
    val selectedVendor: HeadsetVendor = HeadsetVendor.GENERIC,
    val vendorBattery: VendorBatteryState = VendorBatteryState(),
    val runtimeError: String? = null,
    val customEq: Boolean = false,
    val sleepMinutesRemaining: Int = 0
) {
    val vendorProfile: VendorProfile
        get() = HeadsetCatalog.profileFor(selectedVendor)

    val effectiveGainsDb: List<Float>
        get() = eqGainsDb.mapIndexed { idx, userGain ->
            if (!engineEnabled) 0f else (userGain + shieldMode.bandOffsetsDb[idx] +
                (if (headset.isHeadsetConnected) vendorProfile.extraOffsetsDb[idx] else 0f)).coerceIn(-15f, 12f)
        }
}

val EQ_FREQUENCIES_HZ = floatArrayOf(
    31f, 63f, 125f, 250f, 500f, 1000f, 2000f, 4000f, 8000f, 16000f
)

val EQ_LABELS = listOf("31", "63", "125", "250", "500", "1k", "2k", "4k", "8k", "16k")

enum class CommandCategory(val label: String) {
    SHIELD("SHIELD"),
    VENDOR("BRAND"),
    DSP("Звук"),
    MASK("Фон"),
    AWARENESS("MIC"),
    TOOLS("Тесты")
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
    QuickCommand("stop_all", "Остановить всё", "Звук, микрофон и тестовые сигналы", "", CommandCategory.TOOLS, "stop off выключить остановить"),
    QuickCommand("shield_library", "Коррекция: LIBRARY", "Самая глубокая коррекция высоких частот", "", CommandCategory.SHIELD, "quiet library тише библиотека"),
    QuickCommand("shield_strict", "Коррекция: STRICT", "Выраженная коррекция области 2–8 кГц", "", CommandCategory.SHIELD, "shield strict метро офис"),
    QuickCommand("shield_soft", "Коррекция: SOFT", "Мягкая коррекция высоких частот", "", CommandCategory.SHIELD, "shield soft мягкий"),
    QuickCommand("shield_off", "Коррекция: OFF", "Убрать дополнительную коррекцию Shield", "", CommandCategory.SHIELD, "shield off bypass выключить"),
    QuickCommand("preset_anti_leak", "EQ: Anti-Leak", "Тёплый тембр, приглушённые высокие частоты", "", CommandCategory.DSP, "eq anti leak эквалайзер"),
    QuickCommand("preset_nothing", "EQ: Nothing(W)", "Тёплая настройка эквалайзера", "", CommandCategory.DSP, "eq nothing бас"),
    QuickCommand("preset_metro", "EQ: Metro", "Эквалайзер с акцентом на низкие частоты", "", CommandCategory.DSP, "eq metro метро"),
    QuickCommand("preset_voice", "EQ: Voice", "Акцент на частоты речи", "", CommandCategory.DSP, "eq voice речь подкаст"),
    QuickCommand("preset_night", "EQ: Night", "Мягкая настройка для спокойного прослушивания", "", CommandCategory.DSP, "eq night ночь"),
    QuickCommand("preset_flat", "EQ: Flat", "Вернуть 10 полос эквалайзера к нулю", "", CommandCategory.DSP, "eq flat reset сброс"),
    QuickCommand("mask_brown", "Фон: Brown", "Низкочастотный фоновый шум", "", CommandCategory.MASK, "brown шум коричневый"),
    QuickCommand("mask_pink", "Фон: Pink", "Розовый фоновый шум", "", CommandCategory.MASK, "pink шум розовый"),
    QuickCommand("mask_cabin", "Фон: Cabin", "Гул с низкочастотным фоном", "", CommandCategory.MASK, "cabin гул самолёт"),
    QuickCommand("mask_rain", "Фон: Rain", "Синтезированный шум дождя", "", CommandCategory.MASK, "rain дождь"),
    QuickCommand("mask_off", "Остановить фон", "Выключить маскирующий шум", "", CommandCategory.MASK, "mask off стоп фон"),
    QuickCommand("toggle_duck", "Приглушать при звуке", "Отслеживание порога громкости микрофона", "", CommandCategory.AWARENESS, "duck микрофон приглушить"),
    QuickCommand("toggle_hear", "Слышать рядом", "Воспроизводить микрофон в наушниках", "", CommandCategory.AWARENESS, "hear микрофон прозрачность"),
    QuickCommand("tool_lr", "Левый и правый канал", "Короткие сигналы слева, справа и в центре", "", CommandCategory.TOOLS, "left right stereo каналы тест"),
    QuickCommand("tool_find", "Найти наушники рядом", "Сигнал только в подключённых наушниках", "", CommandCategory.TOOLS, "find locate найти сигнал"),
    QuickCommand("timer_15", "Таймер: 15 минут", "Остановить звук и микрофон по таймеру", "", CommandCategory.TOOLS, "таймер timer сон 15"),
    QuickCommand("timer_off", "Отменить таймер", "Не останавливать звук по времени", "", CommandCategory.TOOLS, "таймер timer отменить")
)
