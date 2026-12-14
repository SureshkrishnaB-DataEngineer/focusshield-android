package io.github.sureshkrishnab.focusshield.ui.screens

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.Density
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import io.github.sureshkrishnab.focusshield.models.AppCategory
import io.github.sureshkrishnab.focusshield.models.FocusShieldPhase
import io.github.sureshkrishnab.focusshield.models.FocusShieldSession
import io.github.sureshkrishnab.focusshield.theme.FocusShieldTheme
import io.github.sureshkrishnab.focusshield.viewmodels.FocusShieldUiState
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class FocusShieldScreenScreenshotTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val minuteMs = 60_000L

    private fun renderShield(
        uiState: FocusShieldUiState,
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
                    FocusShieldScreen(
                        uiState = uiState,
                        onReturnToFocus = {},
                        onMarkTaskDone = {},
                        onHoldProgressUpdate = {},
                        onCancelHold = {},
                        onResumeFocusNow = {},
                        loadRealIcons = false
                    )
                }
            }
        }
    }

    @Test
    @Config(qualifiers = "w412dp-h915dp-port-notnight-420dpi")
    fun focusShield_lightMode_active() {
        renderShield(
            uiState = FocusShieldUiState(
                session = FocusShieldSession(
                    taskId = 1L,
                    taskTitle = "Finish SQL practice",
                    blockedAppPackage = "com.instagram.android",
                    blockedAppName = "Instagram",
                    blockedAppCategory = AppCategory.SOCIAL,
                    initialFocusMillis = 25 * minuteMs,
                    isPreviewMode = false
                ),
                phase = FocusShieldPhase.ACTIVE,
                remainingFocusMillis = 24 * minuteMs + 42_000L
            ),
            darkTheme = false
        )
        composeTestRule.onRoot().captureRoboImage("build/outputs/roborazzi/shield_light_active.png")
    }

    @Test
    @Config(qualifiers = "w412dp-h915dp-port-night-420dpi")
    fun focusShield_darkMode_holdingUnlock() {
        renderShield(
            uiState = FocusShieldUiState(
                session = FocusShieldSession(
                    taskId = 2L,
                    taskTitle = "Deep work: DataStage job",
                    blockedAppPackage = "com.google.android.youtube",
                    blockedAppName = "YouTube",
                    blockedAppCategory = AppCategory.VIDEO,
                    initialFocusMillis = 35 * minuteMs,
                    isPreviewMode = false
                ),
                phase = FocusShieldPhase.ACTIVE,
                remainingFocusMillis = 31 * minuteMs + 18_000L,
                holdProgress = 0.6f,
                isHoldingUnlock = true,
                holdRemainingSeconds = 4
            ),
            darkTheme = true
        )
        composeTestRule.onRoot().captureRoboImage("build/outputs/roborazzi/shield_dark_holding.png")
    }

    @Test
    @Config(qualifiers = "w412dp-h915dp-port-notnight-420dpi")
    fun focusShield_largeFont_previewMode() {
        renderShield(
            uiState = FocusShieldUiState(
                session = FocusShieldSession(
                    taskId = null,
                    taskTitle = "Finish SQL practice",
                    blockedAppPackage = "com.instagram.android",
                    blockedAppName = "Instagram",
                    blockedAppCategory = AppCategory.SOCIAL,
                    initialFocusMillis = 25 * minuteMs,
                    isPreviewMode = true
                ),
                phase = FocusShieldPhase.ACTIVE,
                remainingFocusMillis = 25 * minuteMs
            ),
            darkTheme = false,
            fontScale = 1.3f
        )
        composeTestRule.onRoot().captureRoboImage("build/outputs/roborazzi/shield_large_font.png")
    }

    @Test
    @Config(qualifiers = "w412dp-h915dp-port-night-420dpi")
    fun focusShield_darkMode_emergencyPaused() {
        renderShield(
            uiState = FocusShieldUiState(
                session = FocusShieldSession(
                    taskId = 1L,
                    taskTitle = "Finish SQL practice",
                    blockedAppPackage = "com.netflix.mediaclient",
                    blockedAppName = "Netflix",
                    blockedAppCategory = AppCategory.VIDEO,
                    initialFocusMillis = 25 * minuteMs,
                    isPreviewMode = false
                ),
                phase = FocusShieldPhase.PAUSED,
                remainingFocusMillis = 20 * minuteMs,
                remainingPauseMillis = 4 * minuteMs + 38_000L
            ),
            darkTheme = true
        )
        composeTestRule.onRoot().captureRoboImage("build/outputs/roborazzi/shield_paused.png")
    }
}