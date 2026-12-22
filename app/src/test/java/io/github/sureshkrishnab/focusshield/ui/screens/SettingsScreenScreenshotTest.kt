package io.github.sureshkrishnab.focusshield.ui.screens

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.Density
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import io.github.sureshkrishnab.focusshield.R
import io.github.sureshkrishnab.focusshield.models.AppThemeMode
import io.github.sureshkrishnab.focusshield.models.BlockingPermissionsState
import io.github.sureshkrishnab.focusshield.models.FocusSettings
import io.github.sureshkrishnab.focusshield.theme.FocusShieldTheme
import io.github.sureshkrishnab.focusshield.viewmodels.SettingsLoadState
import io.github.sureshkrishnab.focusshield.viewmodels.SettingsUiState
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class SettingsScreenScreenshotTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private fun renderSettings(
        uiState: SettingsUiState,
        darkTheme: Boolean,
        fontScale: Float = 1.0f
    ) {
        composeTestRule.setContent {
            val currentDensity = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(
                    density = currentDensity.density,
                    fontScale = fontScale
                )
            ) {
                FocusShieldTheme(darkTheme = darkTheme) {
                    Surface(
                        modifier = Modifier.fillMaxSize(),
                        color = MaterialTheme.colorScheme.background
                    ) {
                        SettingsScreen(
                            uiState = uiState,
                            onOpenUsageAccessSettings = {},
                            onOpenOverlaySettings = {},
                            onSelectLeadMinutes = {},
                            onSelectDurationMinutes = {},
                            onToggleAutoEnableFocus = {},
                            onSelectThemeMode = {},
                            onRetryLoad = {}
                        )
                    }
                }
            }
        }
    }

    @Test
    @Config(qualifiers = "w412dp-h915dp-port-notnight-420dpi")
    fun settingsScreen_lightMode_permissionsMissing() {
        renderSettings(
            uiState = SettingsUiState(
                permissionsState = BlockingPermissionsState(
                    hasUsageAccess = false,
                    hasOverlayPermission = false,
                    hasNotificationPermission = false,
                    isIgnoringBatteryOptimizations = false
                ),
                settings = FocusSettings(
                    defaultLeadMinutes = 15,
                    defaultDurationMinutes = 30,
                    autoEnableFocusForNewTasks = true,
                    themeMode = AppThemeMode.SYSTEM
                ),
                blockedTodayCount = 0
            ),
            darkTheme = false
        )
        composeTestRule.onRoot().captureRoboImage("build/outputs/roborazzi/settings_light_missing.png")
    }

    @Test
    @Config(qualifiers = "w412dp-h915dp-port-night-420dpi")
    fun settingsScreen_darkMode_permissionsReady() {
        renderSettings(
            uiState = SettingsUiState(
                permissionsState = BlockingPermissionsState(
                    hasUsageAccess = true,
                    hasOverlayPermission = true,
                    hasNotificationPermission = true,
                    isIgnoringBatteryOptimizations = true
                ),
                settings = FocusSettings(
                    defaultLeadMinutes = 10,
                    defaultDurationMinutes = 45,
                    autoEnableFocusForNewTasks = true,
                    themeMode = AppThemeMode.DARK
                ),
                blockedTodayCount = 4
            ),
            darkTheme = true
        )
        composeTestRule.onRoot().captureRoboImage("build/outputs/roborazzi/settings_dark_ready.png")
    }

    @Test
    @Config(qualifiers = "w412dp-h915dp-port-notnight-420dpi")
    fun settingsScreen_largeFont() {
        renderSettings(
            uiState = SettingsUiState(
                permissionsState = BlockingPermissionsState(
                    hasUsageAccess = true,
                    hasOverlayPermission = false,
                    hasNotificationPermission = false,
                    isIgnoringBatteryOptimizations = false
                ),
                settings = FocusSettings(
                    defaultLeadMinutes = 15,
                    defaultDurationMinutes = 30,
                    autoEnableFocusForNewTasks = true,
                    themeMode = AppThemeMode.LIGHT
                ),
                blockedTodayCount = 1
            ),
            darkTheme = false,
            fontScale = 1.3f
        )
        composeTestRule.onRoot().captureRoboImage("build/outputs/roborazzi/settings_large_font.png")
    }

    @Test
    @Config(qualifiers = "w412dp-h915dp-port-notnight-420dpi")
    fun settingsScreen_errorState() {
        renderSettings(
            uiState = SettingsUiState(
                loadState = SettingsLoadState.Error(R.string.settings_error_generic)
            ),
            darkTheme = false
        )
        composeTestRule.onRoot().captureRoboImage("build/outputs/roborazzi/settings_error.png")
    }
}