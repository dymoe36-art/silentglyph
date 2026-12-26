package app.silentglyph.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.silentglyph.audio.AudioController
import app.silentglyph.model.*

@Composable
fun BudsVendorTab(state: AudioUiState, controller: AudioController, onRequestBtPermissions: () -> Unit) {
    PageTitle("Ваши наушники", "Устройство, сохранённый звук и доступные возможности.")
    DeviceStatus(state) { controller.refreshHeadset(true) }
    SectionSurface {
        Text("Акустический профиль", style = MaterialTheme.typography.titleMedium)
        Text("${state.selectedVendor.displayName}. Это стартовая настройка EQ, не измерение конкретной модели.")
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            HeadsetCatalog.all.forEach { profile ->
                FilterChip(selected = state.selectedVendor == profile.vendor,
                    onClick = { controller.selectVendor(profile.vendor) }, label = { Text(profile.vendor.shortBadge) })
            }
        }
        Text("Профиль не переключает кодек, ANC или настройки прошивки.", style = MaterialTheme.typography.bodySmall)
    }
    if (state.selectedVendor == HeadsetVendor.AIRPODS) SectionSurface {
        Text("Батарея через Bluetooth", style = MaterialTheme.typography.titleMedium)
        val battery = state.vendorBattery
        Text("Левый: ${battery.left?.let { "≈$it%" } ?: "нет данных"}\nПравый: ${battery.right?.let { "≈$it%" } ?: "нет данных"}\nФутляр: ${battery.casePercent?.let { "≈$it%" } ?: "нет данных"}")
        Text("Показываем только объявления с адресом подключённого устройства. Если адрес скрыт или меняется, данные недоступны.", style = MaterialTheme.typography.bodySmall)
        OutlinedButton(onClick = onRequestBtPermissions) { Text("Проверить батарею") }
    }
    SectionSurface {
        Text("Аппаратный ANC", style = MaterialTheme.typography.titleMedium)
        Text("Используйте кнопку на наушниках или приложение производителя. SILENT(0) не подтверждает состояние ANC и не отправляет непроверенные команды прошивке.")
    }
    SectionSurface {
        Text("После переподключения", style = MaterialTheme.typography.titleMedium)
        Text("EQ и цифровой порог сохраняются для устройства. Маскировка и микрофон не запускаются автоматически. При отключении наушников звук останавливается.")
    }
}
