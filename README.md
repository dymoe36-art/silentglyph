<div align="center">

<img src="docs/banner.jpg" alt="SILENT(0) — Anti-Leak DSP · Nothing × Raycast" width="100%" />

<br />

# `SILENT(0)`

**Анти-утечка звука, пассивная шумоизоляция и профили под популярные наушники для базового Android (без root)**  
в минималистичном дизайне **Nothing OS × Raycast**

<p>
  <a href="https://github.com/dymoe36-art/silentglyph/actions/workflows/build-apk.yml">
    <img src="https://github.com/dymoe36-art/silentglyph/actions/workflows/build-apk.yml/badge.svg" alt="Build APK" />
  </a>
  <img src="https://img.shields.io/badge/Android-9%2B%20(API%2028%2B)-0D0D0D?style=flat&logo=android&logoColor=F5F5F5&labelColor=000000" alt="Android 9+" />
  <img src="https://img.shields.io/badge/Kotlin-2.0.21-0D0D0D?style=flat&logo=kotlin&logoColor=F5F5F5&labelColor=000000" alt="Kotlin" />
  <img src="https://img.shields.io/badge/Jetpack%20Compose-OLED%20Dark-D71921?style=flat&labelColor=000000" alt="Jetpack Compose" />
  <img src="https://img.shields.io/badge/Root-Not%20Required-2ECC71?style=flat&labelColor=000000" alt="No Root" />
</p>

<p>
  <a href="#интерфейс">Интерфейс</a> •
  <a href="#бренды-и-протоколы">Бренды</a> •
  <a href="#что-реально-работает">Возможности</a> •
  <a href="#команды-raycast-k">Команды ⌘K</a> •
  <a href="#установка-и-сборка">Скачать APK</a>
</p>

</div>

---

## Интерфейс

<p align="center">
  <img src="docs/app-ui.png" alt="SILENT(0) UI — Nothing × Raycast" width="100%" />
</p>

- **Glyph Shield Ring** — фирменное сегментированное кольцо переключения режимов утечки (`OFF` → `SOFT` → `STRICT` → `LIBRARY`) в один тап.
- **Raycast Command Palette (`⌘K`)** — мгновенный поиск и запуск команд, пресетов EQ, шумовой маскировки, профилей брендов и тестов на русском и английском.
- **5-вкладочный HUD** — `HOME` · `BUDS` · `DSP` · `MASK` · `TOOLS` в чистом OLED `#000000` с хирургическим акцентом `#D71921`.
- **Quick Settings Tile** — плитка в шторке Android для включения Anti-Leak Shield без открытия приложения.

> Интерактивный веб-прототип с живым Web Audio генератором шума и тестом каналов `L/R` лежит в [`preview/index.html`](preview/index.html).

---

## Бренды и протоколы

<p align="center">
  <img src="docs/brands-showcase.jpg" alt="Nothing Ear · AirPods · Sony · Galaxy Buds" width="100%" />
</p>

Приложение определяет подключённую гарнитуру по имени/типу устройства и автоматически загружает **акустический профиль утечки**, рекомендованный `ShieldMode`, пресет EQ, потолок громкости и бренд-адаптер.

| Бренд / линейка | Риск утечки | Кодек | Статус протокола на Android | Что доступно |
| :--- | :---: | :---: | :---: | :--- |
| **Nothing Ear / Ear (a) / CMF** | `●●●○○` 3/5 | `LHDC 5.0 / AAC` | `SPP ADAPTER` | RFCOMM SPP-адаптер (`0x55 0x60 0x01` + CRC16) для ANC, Low Lag, In-Ear Pause + Bass Enhance |
| **Apple AirPods / Beats** | `●●●●●` 5/5 | `AAC 256k` | `BLE 0x004C` | Реальный BLE-парсер Apple Continuity (`L / R / CASE` батарея, зарядка) + Open-Fit Guard. Аппаратный ANC закрыт приватным AAP (`0x1001`) |
| **Sony WF / WH-1000XM** | `●●○○○` 2/5 | `LDAC 990k` | `SPP ADAPTER` | UUID Sound Connect v1/v2, ANC/Ambient и слайдер Ambient Level `0..20` + Speak-to-Chat (mic) |
| **Samsung Galaxy Buds** | `●●●○○` 3/5 | `SSC / AAC` | `SPP ADAPTER` | RFCOMM-фрейминг (`0xFD / 0xDD` + CRC16-CCITT) для Noise Controls, Touch Lock + Voice Detect |
| **Huawei FreeBuds** | `●●●●○` 4/5 | `LDAC / L2HC` | `ACOUSTIC DSP` | Поправка под полуоткрытый корпус + Anti-Leak notch |
| **Marshall Minor / Major** | `●●●●○` 4/5 | `SBC / AAC` | `ACOUSTIC DSP` | Компенсация утечки накладных/вкладышей на `2.5–6 кГц` |
| **Xiaomi / Redmi / Poco** | `●●●○○` 3/5 | `LHDC / AAC` | `ACOUSTIC DSP` | Срез резкого пика `3–5 кГц` + Brown Mask |
| **JBL Tour / Tune** | `●●●○○` 3/5 | `SBC / AAC` | `ACOUSTIC DSP` | De-Ess высоких `4–10 кГц` для тихих комнат |
| **Soundcore Liberty / Space** | `●●○○○` 2/5 | `LDAC / AAC` | `ACOUSTIC DSP` | Смягчение саб-баса и лимитер для сна |
| **Sennheiser Momentum** | `●●○○○` 2/5 | `aptX Adaptive` | `ACOUSTIC DSP` | Прозрачный лимитер с сохранением тембра |
| **Bose QuietComfort** | `●○○○○` 1/5 | `aptX / AAC` | `ACOUSTIC DSP` | Лёгкий трим верхов, сохраняющий посадку QC |
| **Wired 3.5 / USB-C DAC** | `●●○○○` 2/5 | `PCM 48 kHz` | `ACOUSTIC DSP` | Минимальная задержка для Hear-Through и точного лимитера |

> SPP-команды для Nothing / Sony / Galaxy Buds требуют, чтобы официальное приложение бренда не удерживало единственный RFCOMM-сокет. Если сокет занят — движок прозрачно работает через акустический Anti-Leak DSP.

---

## Что реально работает

### Работает на базовом Android (без root, API 28+)
- **Anti-Leak Shield (`DynamicsProcessing`)** — режет зону слышимости наружу `2–8 кГц` (до `-11 дB`), включает 3-полосную компрессию (MBC) и жёсткий `Limiter` ceiling, чтобы контент оставался разборчивым на меньшей громкости. Fallback на `Equalizer` + `LoudnessEnhancer`, если прошивка режет глобальную сессию `0`.
- **10-band EQ + пресеты** — `ANTI-LEAK`, `NOTHING(W)`, `METRO`, `VOICE`, `NIGHT`, `FLAT` + поправки бренда.
- **Пассивная маскировка шума (`AudioTrack`)** — процедурный синтез `BROWN`, `PINK`, `CABIN`, `RAIN` в стерео без внешних аудиофайлов.
- **Микрофон (`AudioRecord` + `NoiseSuppressor` / `AEC` / `AGC`)**:
  - `Ambient Duck` — автоматически приглушает медиа, когда рядом кто-то говорит.
  - `Hear-Through` — прозрачность с полосовым фильтром речи `250–3400 Гц` и noise gate.
- **Утилиты** — проверка `L / R` каналов, выдув воды/пыли (`165 Гц`), `Find My Buds` (нарастающий писк), автосохранение профиля на каждую гарнитуру.

### Честные ограничения физики и ОС
- Настоящее **ANC** в противофазе программно на пассивных наушниках невозможно из-за задержки Bluetooth/OS (нужны встроенные микрофоны и DSP `<50 мкс`). В качестве замены используется пассивная маскировка (`BROWN` / `CABIN`).
- Полные `0 дБ` наружу на открытых наушниках невозможны физически — но срез `2–8 кГц` + компрессия + лимитер заметно снижают слышимость для окружающих.
- Аппаратный ANC **AirPods** на Android заблокирован приватным протоколом AAP L2CAP (`0x1001`).

---

## Команды Raycast (`⌘K`)

| Команда | Действие | Ключевые слова |
| :--- | :--- | :--- |
| `Leak Shield: LIBRARY` | Макс. защита от утечки `-11 dB` | `leak`, `library`, `тише`, `библиотека` |
| `Leak Shield: STRICT` | Баланс для транспорта и офиса | `strict`, `metro`, `шумоизоляция` |
| `Mask: Brown / Pink / Cabin / Rain` | Включить генератор маскирующего шума | `brown`, `cabin`, `rain`, `anc` |
| `Brand: Nothing / AirPods / Sony / Buds...` | Переключить профиль наушников | `nothing`, `airpods`, `sony`, `buds`, `jbl` |
| `Toggle Ambient Duck` | Авто-приглушение при речи рядом | `duck`, `mic`, `voice` |
| `L/R Check · Water Eject · Find Buds` | Диагностика и очистка наушников | `left`, `clean`, `water`, `find` |

---

## Установка и сборка

### Способ 1 — Скачать готовый APK (1 клик)
Скачайте `app-debug.apk` из раздела [**Releases → Latest**](https://github.com/dymoe36-art/silentglyph/releases/latest) или последний артефакт **`silentglyph-debug-apk`** во вкладке [**Actions → Build SilentGlyph APK**](https://github.com/dymoe36-art/silentglyph/actions/workflows/build-apk.yml), затем установите на Android 9+.

### Способ 2 — Локально в Android Studio
```bash
git clone https://github.com/dymoe36-art/silentglyph.git
```
Откройте папку [`android-app/`](android-app/) в Android Studio и нажмите **Build → Build Bundle(s) / APK(s) → Build APK(s)**.

---

## Структура проекта

```text
silentglyph/
├── .github/workflows/build-apk.yml     # Автосборка debug APK в CI
├── docs/                               # Баннеры и скриншоты для README
├── preview/index.html                  # Интерактивный прототип (Web Audio + ⌘K)
└── android-app/
    └── app/src/main/java/app/silentglyph/
        ├── audio/                      # DspEngine, SoundMaskingEngine, AwarenessEngine, Tools
        ├── model/                      # AudioModels, VendorModels (13 профилей брендов)
        ├── vendor/                     # AirPods BLE 0x004C, Nothing/Sony/Samsung SPP
        ├── service/                    # AudioGuardService, QuickShieldTileService, SessionReceiver
        └── ui/                         # Nothing × Raycast Jetpack Compose UI + VendorSection
```

<div align="center">
  <br />
  <sub>Built with <code>DynamicsProcessing</code>, <code>Jetpack Compose</code> & zero root.</sub>
</div>
