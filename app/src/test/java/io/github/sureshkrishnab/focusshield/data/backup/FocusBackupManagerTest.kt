package io.github.sureshkrishnab.focusshield.data.backup

import android.content.Context
import android.net.Uri
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.sureshkrishnab.focusshield.data.local.BlockedAppEntity
import io.github.sureshkrishnab.focusshield.data.local.FocusShieldDatabase
import io.github.sureshkrishnab.focusshield.data.local.TaskEntity
import io.github.sureshkrishnab.focusshield.models.AppThemeMode
import io.github.sureshkrishnab.focusshield.models.FocusSettings
import io.github.sureshkrishnab.focusshield.models.FocusTask
import io.github.sureshkrishnab.focusshield.repositories.InMemorySettingsRepository
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.io.File

@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class FocusBackupManagerTest {

    private lateinit var context: Context
    private lateinit var database: FocusShieldDatabase
    private lateinit var settingsRepository: InMemorySettingsRepository
    private lateinit var tempFile: File

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        database = Room.inMemoryDatabaseBuilder(context, FocusShieldDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        settingsRepository = InMemorySettingsRepository()
        tempFile = File(context.cacheDir, "focusshield-test-backup.json")
    }

    @After
    fun tearDown() {
        database.close()
        tempFile.delete()
    }

    @Test
    fun serializer_roundTripsTasksBlockedAppsAndSettings() {
        val payload = FocusBackupPayload(
            exportedAtMillis = 1_700_000_000_000L,
            tasks = listOf(
                FocusTask(
                    id = 42L,
                    title = "Write documentation",
                    startTimeMillis = 1_700_000_600_000L,
                    durationMinutes = 45,
                    leadMinutes = 10,
                    isFocusEnabled = true,
                    isCompleted = false
                )
            ),
            blockedPackages = setOf("com.instagram.android", "com.google.android.youtube"),
            settings = FocusSettings(
                defaultLeadMinutes = 10,
                defaultDurationMinutes = 45,
                autoEnableFocusForNewTasks = false,
                themeMode = AppThemeMode.DARK
            )
        )

        val json = FocusBackupSerializer.encode(payload)
        val decoded = FocusBackupSerializer.decode(json).getOrThrow()

        assertEquals(FocusBackupPayload.CURRENT_VERSION, decoded.version)
        assertEquals(1, decoded.tasks.size)
        assertEquals("Write documentation", decoded.tasks.first().title)
        assertEquals(45, decoded.tasks.first().durationMinutes)
        assertEquals(10, decoded.tasks.first().leadMinutes)
        assertEquals(setOf("com.instagram.android", "com.google.android.youtube"), decoded.blockedPackages)
        assertEquals(AppThemeMode.DARK, decoded.settings.themeMode)
        assertEquals(false, decoded.settings.autoEnableFocusForNewTasks)
    }

    @Test
    fun serializer_rejectsUnsupportedVersionAndMalformedJson() {
        assertTrue(FocusBackupSerializer.decode("not json").isFailure)
        assertTrue(FocusBackupSerializer.decode("""{"version": 99}""").isFailure)
    }

    @Test
    fun backupManager_exportsAndRestoresDatabaseAndSettings() = runBlocking {
        database.taskDao().insertTask(
            TaskEntity(
                title = "Study Kotlin",
                startTimeMillis = 1_700_000_600_000L,
                durationMinutes = 60,
                leadMinutes = 15,
                isFocusEnabled = true,
                isCompleted = false
            )
        )
        database.blockedAppDao().upsert(BlockedAppEntity("com.instagram.android", isBlocked = true))
        database.blockedAppDao().upsert(BlockedAppEntity("com.example.allowed", isBlocked = false))
        settingsRepository.setDefaultLeadMinutes(10)
        settingsRepository.setDefaultDurationMinutes(60)
        settingsRepository.setThemeMode(AppThemeMode.DARK)

        var restoredCallbackCount = 0
        val manager = FocusBackupManager(
            context = context,
            taskDao = database.taskDao(),
            blockedAppDao = database.blockedAppDao(),
            settingsRepository = settingsRepository,
            database = database,
            onDataRestored = { restoredCallbackCount += 1 }
        )

        val uri = Uri.fromFile(tempFile)
        val exportResult = manager.exportToUri(uri, nowMillis = 1_700_000_000_000L)
        assertEquals(1, exportResult.getOrThrow())

        // Mutate state to verify restore overwrites cleanly
        database.taskDao().deleteAllTasks()
        database.blockedAppDao().upsert(BlockedAppEntity("com.instagram.android", isBlocked = false))
        settingsRepository.setThemeMode(AppThemeMode.LIGHT)

        val restoreResult = manager.restoreFromUri(uri).getOrThrow()
        assertEquals(1, restoreResult.restoredTasksCount)
        assertEquals(1, restoreResult.restoredBlockedAppsCount)
        assertEquals(1, restoredCallbackCount)

        val restoredTasks = database.taskDao().getAllTasks()
        assertEquals(1, restoredTasks.size)
        assertEquals("Study Kotlin", restoredTasks.first().title)
        assertEquals(listOf("com.instagram.android"), database.blockedAppDao().getBlockedPackageNames())
        assertEquals(AppThemeMode.DARK, settingsRepository.settings.value.themeMode)
        assertEquals(60, settingsRepository.settings.value.defaultDurationMinutes)
    }

    @Test
    fun serializer_rejectsOversizedBackupAndFiltersExcludedPackages() {
        val oversized = "a".repeat(FocusBackupPayload.MAX_BACKUP_BYTES + 10)
        assertTrue(oversized.byteInputStream().use {
            runCatching { FocusBackupSerializer.readUtf8Bounded(it) }.isFailure
        })

        val payload = FocusBackupPayload(
            exportedAtMillis = 1_700_000_000_000L,
            tasks = emptyList(),
            blockedPackages = setOf(
                "com.instagram.android",
                "com.android.settings",
                "com.custom.launcher"
            ),
            settings = FocusSettings()
        )
        val decoded = FocusBackupSerializer.decode(
            json = FocusBackupSerializer.encode(payload),
            additionalExcludedPackages = setOf("com.custom.launcher")
        ).getOrThrow()

        assertEquals(setOf("com.instagram.android"), decoded.blockedPackages)
    }
}
