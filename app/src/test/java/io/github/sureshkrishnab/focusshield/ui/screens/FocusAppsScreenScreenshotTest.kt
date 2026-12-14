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
import io.github.sureshkrishnab.focusshield.models.BlockingPermissionsState
import io.github.sureshkrishnab.focusshield.repositories.InMemoryFocusAppsRepository
import io.github.sureshkrishnab.focusshield.theme.FocusShieldTheme
import io.github.sureshkrishnab.focusshield.viewmodels.FocusAppsViewModel
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class FocusAppsScreenScreenshotTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private fun renderFocusApps(
        viewModel: FocusAppsViewModel,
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
                        FocusAppsScreen(
                            uiState = viewModel.uiState.value,
                            onSearchQueryChange = {},
                            onClearSearch = {},
                            onToggleBlockedOnly = {},
                            onClearFilters = {},
                            onToggleAppBlocked = {},
                            onToggleAllPopular = {},
                            onOpenSettingsClick = {},
                            onRetryLoad = {},
                            loadRealIcons = false
                        )
                    }
                }
            }
        }
    }

    @Test
    @Config(qualifiers = "w412dp-h915dp-port-notnight-420dpi")
    fun focusAppsScreen_lightMode_permissionsMissing() {
        val vm = FocusAppsViewModel(
            repository = InMemoryFocusAppsRepository(
                initialPermissions = BlockingPermissionsState(
                    hasUsageAccess = false,
                    hasOverlayPermission = false
                )
            )
        )
        renderFocusApps(viewModel = vm, darkTheme = false)
        composeTestRule.onRoot().captureRoboImage("build/outputs/roborazzi/focus_apps_light.png")
    }

    @Test
    @Config(qualifiers = "w412dp-h915dp-port-night-420dpi")
    fun focusAppsScreen_darkMode_permissionsReady() {
        val vm = FocusAppsViewModel(
            repository = InMemoryFocusAppsRepository(
                initialPermissions = BlockingPermissionsState(
                    hasUsageAccess = true,
                    hasOverlayPermission = true
                )
            )
        )
        renderFocusApps(viewModel = vm, darkTheme = true)
        composeTestRule.onRoot().captureRoboImage("build/outputs/roborazzi/focus_apps_dark_ready.png")
    }

    @Test
    @Config(qualifiers = "w412dp-h915dp-port-notnight-420dpi")
    fun focusAppsScreen_largeFont() {
        val vm = FocusAppsViewModel(
            repository = InMemoryFocusAppsRepository(
                initialPermissions = BlockingPermissionsState(
                    hasUsageAccess = false,
                    hasOverlayPermission = false
                )
            )
        )
        renderFocusApps(viewModel = vm, darkTheme = false, fontScale = 1.3f)
        composeTestRule.onRoot().captureRoboImage("build/outputs/roborazzi/focus_apps_large_font.png")
    }

    @Test
    @Config(qualifiers = "w412dp-h915dp-port-notnight-420dpi")
    fun focusAppsScreen_emptySearchState() {
        val vm = FocusAppsViewModel(
            repository = InMemoryFocusAppsRepository(
                initialPermissions = BlockingPermissionsState(
                    hasUsageAccess = true,
                    hasOverlayPermission = true
                )
            )
        )
        vm.onSearchQueryChange("zxy-not-installed")
        renderFocusApps(viewModel = vm, darkTheme = false)
        composeTestRule.onRoot().captureRoboImage("build/outputs/roborazzi/focus_apps_empty.png")
    }
}