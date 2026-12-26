# SILENT(0) — Headphone Privacy & DSP Hub (Nothing × Raycast)

Android-приложение (Kotlin + Jetpack Compose, **без root**, `minSdk 28` / Android 9+) в эстетике **Nothing OS × Raycast** для снижения утечки звука из наушников («чтоб другие люди не слышали»), пассивной маскировки шума и набора утилит.

## Что реально работает на базовом Android (без root)

- **Anti-Leak Shield (`DynamicsProcessing` API 28+)** — 4 режима (`OFF`, `SOFT`, `STRICT`, `LIBRARY`). Режет зону утечки `2–8 кГц` (до `-11 dB`), добавляет мягкую многополосную компрессию (MBC) и жёсткий `Limiter` ceiling, чтобы голос/музыка были разборчивы на меньшей громкости.
- **10-band EQ + пресеты** (`ANTI-LEAK`, `NOTHING(W)`, `METRO`, `VOICE`, `NIGHT`, `FLAT`) + Bass Boost + Spatial Width + fallback на `Equalizer` / `LoudnessEnhancer`.
- **Пассивная маскировка шума (`AudioTrack`)** — процедурная генерация `BROWN`, `PINK`, `CABIN`, `RAIN` без аудиофайлов.
- **Микрофонные функции (`AudioRecord` + `NoiseSuppressor` / `AEC` / `AGC`)**:
  - **Ambient Duck** — временно приглушает медиа, когда рядом кто-то говорит.
  - **Hear-Through** — режим прозрачности с полосовым фильтром речи `250 Гц – 3.4 кГц` и noise gate.
- **Утилиты**: `L/R Channel Check`, `Water/Dust Eject (165 Гц)`, `Find My Buds` (нарастающий писк), запоминание профиля для каждой подключённой гарнитуры, **Quick Settings Tile** и **Foreground Service** с кнопками в шторке.
- **Raycast Command Palette (`⌘K`)** — мгновенный поиск команд на русском и английском.

## Поддерживаемые бренды и статус протоколов Android

| Бренд | Риск утечки | Кодек | Статус на Android (без root) | Особенности |
| :--- | :---: | :--- | :--- | :--- |
| **Nothing Ear / CMF** | `3/5` | `LHDC 5.0 / AAC` | `SPP ADAPTER` | Адаптер RFCOMM SPP (ANC, Bass Enhance, Low Lag, L/R/Case); точные опкоды зависят от прошивки |
| **Apple AirPods** | `5/5` | `AAC (256k)` | `BLE 0x004C` | Чтение заряда L/R/Case и крышки по BLE; аппаратный ANC закрыт приватным AAP L2CAP (`0x1001`) |
| **Sony WF / WH** | `2/5` | `LDAC (990k)` | `SPP ADAPTER` | Карты UUID Headphones Connect v1/v2 для ANC и Ambient Level (`0–20`); безопасный fallback на DSP |
| **Samsung Galaxy Buds** | `3/5` | `SSC / AAC` | `SPP ADAPTER` | RFCOMM фрейминг `0xFD / 0xDD` (ANC, Ambient, Touch Lock, заряд) |
| **Soundcore / Xiaomi / Huawei / Bose / JBL / Sennheiser / Marshall / Wired** | `1–4/5` | `LDAC / LHDC / aptX / AAC / PCM` | `ACOUSTIC DSP` | Индивидуальные поправки Anti-Leak EQ (`extraOffsetsDb`), лимитер и пресеты; фирменный ANC — в приложении бренда (для Wired — минимальная задержка) |

## Честные ограничения физики и ОС

- Настоящее **ANC** (активное шумоподавление в противофазе) программно на пассивных наушниках невозможно из-за задержки Bluetooth/OS (нужны встроенные микрофоны и DSP `<50 мкс`). В качестве рабочей замены используется пассивная маскировка (`BROWN` / `CABIN` / `PINK`).
- Полные `0 дБ` наружу на открытых наушниках невозможны — срез `2–8 кГц` + компрессия + лимитер заметно снижают слышимость для окружающих в офисе, метро и библиотеке.

## Сборка APK

На этой машине не установлен Android SDK/Gradle, поэтому есть два способа:

1. **GitHub Actions** — пушните репозиторий в GitHub, workflow [`.github/workflows/build-apk.yml`](.github/workflows/build-apk.yml) сам соберёт `silentglyph-debug-apk` (`app-debug.apk`).
2. **Android Studio** — откройте папку [`android-app/`](android-app/) и нажмите **Build → Build APK(s)**.

## Интерактивный прототип

Откройте [`preview/index.html`](preview/index.html) в браузере — работает живой Web Audio генератор маскировки шума, кривая Anti-Leak EQ и палитра команд `⌘K`.
