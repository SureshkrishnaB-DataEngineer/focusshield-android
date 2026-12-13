package io.github.sureshkrishnab.focusshield.ui.screens

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.Density
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import io.github.sureshkrishnab.focusshield.theme.FocusShieldTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class StartupScreenScreenshotTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    @Config(qualifiers = "w412dp-h915dp-port-notnight-420dpi")
    fun startupScreen_lightMode() {
        composeTestRule.setContent {
            FocusShieldTheme(darkTheme = false) {
                StartupScreen()
            }
        }
        composeTestRule.onRoot().captureRoboImage("build/outputs/roborazzi/startup_light.png")
    }

    @Test
    @Config(qualifiers = "w412dp-h915dp-port-night-420dpi")
    fun startupScreen_darkMode() {
        composeTestRule.setContent {
            FocusShieldTheme(darkTheme = true) {
                StartupScreen()
            }
        }
        composeTestRule.onRoot().captureRoboImage("build/outputs/roborazzi/startup_dark.png")
    }

    @Test
    @Config(qualifiers = "w412dp-h915dp-port-notnight-420dpi")
    fun startupScreen_largeFont() {
        composeTestRule.setContent {
            val currentDensity = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(
                    density = currentDensity.density,
                    fontScale = 1.3f
                )
            ) {
                FocusShieldTheme(darkTheme = false) {
                    StartupScreen()
                }
            }
        }
        composeTestRule.onRoot().captureRoboImage("build/outputs/roborazzi/startup_large_font.png")
    }
}