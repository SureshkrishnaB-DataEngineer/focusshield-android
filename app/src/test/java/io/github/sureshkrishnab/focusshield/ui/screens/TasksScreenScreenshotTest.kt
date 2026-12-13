package io.github.sureshkrishnab.focusshield.ui.screens

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.Density
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import io.github.sureshkrishnab.focusshield.models.FocusTask
import io.github.sureshkrishnab.focusshield.navigation.FocusShieldApp
import io.github.sureshkrishnab.focusshield.repositories.InMemoryTaskRepository
import io.github.sureshkrishnab.focusshield.theme.FocusShieldTheme
import io.github.sureshkrishnab.focusshield.viewmodels.TasksViewModel
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class TasksScreenScreenshotTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val minuteMs = 60_000L
    private val fixedNow = 1_700_000_000_000L

    private fun sampleUpcomingViewModel(): TasksViewModel {
        val tasks = listOf(
            FocusTask(
                id = 1L,
                title = "Finish SQL practice",
                startTimeMillis = fixedNow + 25 * minuteMs,
                durationMinutes = 45,
                isFocusEnabled = true,
                isCompleted = false
            ),
            FocusTask(
                id = 2L,
                title = "Review daily project notes",
                startTimeMillis = fixedNow + 120 * minuteMs,
                durationMinutes = 30,
                isFocusEnabled = true,
                isCompleted = false
            ),
            FocusTask(
                id = 3L,
                title = "Morning plan checklist",
                startTimeMillis = fixedNow - 180 * minuteMs,
                durationMinutes = 15,
                isFocusEnabled = false,
                isCompleted = true
            )
        )
        return TasksViewModel(
            repository = InMemoryTaskRepository(initialTasks = tasks),
            clock = { fixedNow }
        )
    }

    private fun sampleActiveFocusViewModel(): TasksViewModel {
        val tasks = listOf(
            FocusTask(
                id = 1L,
                title = "Deep work: DataStage job",
                startTimeMillis = fixedNow + 5 * minuteMs,
                durationMinutes = 30,
                isFocusEnabled = true,
                isCompleted = false
            ),
            FocusTask(
                id = 2L,
                title = "Prepare evening checklist",
                startTimeMillis = fixedNow + 90 * minuteMs,
                durationMinutes = 15,
                isFocusEnabled = false,
                isCompleted = false
            )
        )
        return TasksViewModel(
            repository = InMemoryTaskRepository(initialTasks = tasks),
            clock = { fixedNow }
        )
    }

    @Test
    @Config(qualifiers = "w412dp-h915dp-port-notnight-420dpi")
    fun tasksScreen_lightMode() {
        val viewModel = sampleUpcomingViewModel()
        composeTestRule.setContent {
            FocusShieldTheme(darkTheme = false) {
                FocusShieldApp(
                    tasksViewModel = viewModel,
                    enableAutoRefresh = false
                )
            }
        }
        composeTestRule.onRoot().captureRoboImage("build/outputs/roborazzi/tasks_light.png")
    }

    @Test
    @Config(qualifiers = "w412dp-h915dp-port-night-420dpi")
    fun tasksScreen_darkMode_focusActive() {
        val viewModel = sampleActiveFocusViewModel()
        composeTestRule.setContent {
            FocusShieldTheme(darkTheme = true) {
                FocusShieldApp(
                    tasksViewModel = viewModel,
                    enableAutoRefresh = false
                )
            }
        }
        composeTestRule.onRoot().captureRoboImage("build/outputs/roborazzi/tasks_dark_active.png")
    }

    @Test
    @Config(qualifiers = "w412dp-h915dp-port-notnight-420dpi")
    fun tasksScreen_largeFont() {
        val viewModel = sampleUpcomingViewModel()
        composeTestRule.setContent {
            val currentDensity = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(
                    density = currentDensity.density,
                    fontScale = 1.3f
                )
            ) {
                FocusShieldTheme(darkTheme = false) {
                    FocusShieldApp(
                        tasksViewModel = viewModel,
                        enableAutoRefresh = false
                    )
                }
            }
        }
        composeTestRule.onRoot().captureRoboImage("build/outputs/roborazzi/tasks_large_font.png")
    }

    @Test
    @Config(qualifiers = "w412dp-h915dp-port-notnight-420dpi")
    fun tasksScreen_emptyState() {
        val viewModel = TasksViewModel(
            repository = InMemoryTaskRepository(initialTasks = emptyList()),
            clock = { fixedNow }
        )
        composeTestRule.setContent {
            FocusShieldTheme(darkTheme = false) {
                FocusShieldApp(
                    tasksViewModel = viewModel,
                    enableAutoRefresh = false
                )
            }
        }
        composeTestRule.onRoot().captureRoboImage("build/outputs/roborazzi/tasks_empty.png")
    }
}