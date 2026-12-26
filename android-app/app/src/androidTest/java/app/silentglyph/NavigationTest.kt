package app.silentglyph

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.Rule
import org.junit.Test

class NavigationTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Test fun disconnectedDeviceAndTabsAreUsable() {
        compose.onNodeWithText("Тише вокруг.").assertIsDisplayed()
        compose.onNodeWithText("Подключите наушники").assertIsDisplayed()
        compose.onNodeWithText("Звук").performClick()
        compose.onNodeWithText("Ваш звук").assertIsDisplayed()
        compose.onNodeWithText("Фон", useUnmergedTree = true).performClick()
        compose.onNodeWithText("Своя атмосфера").assertIsDisplayed()
        compose.onNodeWithText("Тесты").performClick()
        compose.onNodeWithText("Проверка наушников").assertIsDisplayed()
        compose.onNodeWithText("Наушники").performClick()
        compose.onNodeWithText("Ваши наушники").assertIsDisplayed()
    }

    @Test fun microphonePermissionIsNotRequestedWithoutAHeadset() {
        compose.onNodeWithText("Слышать рядом").performScrollTo().performClick()
        compose.onNodeWithText("Сначала подключите наушники").assertIsDisplayed()
    }
}
