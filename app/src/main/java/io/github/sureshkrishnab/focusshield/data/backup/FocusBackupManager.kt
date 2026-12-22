package io.github.sureshkrishnab.focusshield.data.backup

import android.content.Context
import android.net.Uri
import io.github.sureshkrishnab.focusshield.data.local.BlockedAppDao
import io.github.sureshkrishnab.focusshield.data.local.BlockedAppEntity
import io.github.sureshkrishnab.focusshield.data.local.TaskDao
import io.github.sureshkrishnab.focusshield.data.local.TaskEntity
import io.github.sureshkrishnab.focusshield.data.local.toModel
import io.github.sureshkrishnab.focusshield.models.AppThemeMode
import io.github.sureshkrishnab.focusshield.models.FocusSettings
import io.github.sureshkrishnab.focusshield.models.FocusTask
import io.github.sureshkrishnab.focusshield.models.FocusWindowCalculator
import io.github.sureshkrishnab.focusshield.repositories.InMemorySettingsRepository
import io.github.sureshkrishnab.focusshield.repositories.SettingsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

data class FocusBackupPayload(
    val version: Int = CURRENT_VERSION,
    val exportedAtMillis: Long,
    val tasks: List<FocusTask>,
    val blockedPackages: Set<String>,
    val settings: FocusSettings
) {
    companion object {
        const val CURRENT_VERSION = 1
    }
}

data class FocusBackupRestoreResult(
    val restoredTasksCount: Int,
    val restoredBlockedAppsCount: Int
)

object FocusBackupSerializer {
    private const val KEY_VERSION = "version"
    private const val KEY_EXPORTED_AT = "exportedAtMillis"
    private const val KEY_TASKS = "tasks"
    private const val KEY_BLOCKED_PACKAGES = "blockedPackages"
    private const val KEY_SETTINGS = "settings"

    private const val KEY_TITLE = "title"
    private const val KEY_START_TIME = "startTimeMillis"
    private const val KEY_DURATION_MINUTES = "durationMinutes"
    private const val KEY_LEAD_MINUTES = "leadMinutes"
    private const val KEY_FOCUS_ENABLED = "isFocusEnabled"
    private const val KEY_COMPLETED = "isCompleted"

    private const val KEY_DEFAULT_LEAD = "defaultLeadMinutes"
    private const val KEY_DEFAULT_DURATION = "defaultDurationMinutes"
    private const val KEY_AUTO_ENABLE = "autoEnableFocusForNewTasks"
    private const val KEY_THEME_MODE = "themeMode"

    fun encode(payload: FocusBackupPayload): String {
        val tasksArray = JSONArray()
        for (task in payload.tasks) {
            val taskObj = JSONObject().apply {
                put(KEY_TITLE, task.title)
                put(KEY_START_TIME, task.startTimeMillis)
                put(KEY_DURATION_MINUTES, task.durationMinutes)
                put(KEY_LEAD_MINUTES, task.leadMinutes)
                put(KEY_FOCUS_ENABLED, task.isFocusEnabled)
                put(KEY_COMPLETED, task.isCompleted)
            }
            tasksArray.put(taskObj)
        }

        val blockedArray = JSONArray()
        for (pkg in payload.blockedPackages.sorted()) {
            if (pkg.isNotBlank()) {
                blockedArray.put(pkg.trim())
            }
        }

        val settingsObj = JSONObject().apply {
            put(KEY_DEFAULT_LEAD, payload.settings.defaultLeadMinutes)
            put(KEY_DEFAULT_DURATION, payload.settings.defaultDurationMinutes)
            put(KEY_AUTO_ENABLE, payload.settings.autoEnableFocusForNewTasks)
            put(KEY_THEME_MODE, payload.settings.themeMode.name)
        }

        val root = JSONObject().apply {
            put(KEY_VERSION, payload.version)
            put(KEY_EXPORTED_AT, payload.exportedAtMillis)
            put(KEY_TASKS, tasksArray)
            put(KEY_BLOCKED_PACKAGES, blockedArray)
            put(KEY_SETTINGS, settingsObj)
        }
        return root.toString(2)
    }

    fun decode(json: String): Result<FocusBackupPayload> {
        return runCatching {
            val root = JSONObject(json)
            val version = root.optInt(KEY_VERSION, -1)
            require(version == FocusBackupPayload.CURRENT_VERSION) {
                "Unsupported backup version: $version"
            }

            val exportedAt = root.optLong(KEY_EXPORTED_AT, 0L).coerceAtLeast(0L)

            val parsedTasks = mutableListOf<FocusTask>()
            val tasksArray = root.optJSONArray(KEY_TASKS) ?: JSONArray()
            for (i in 0 until tasksArray.length()) {
                val obj = tasksArray.optJSONObject(i) ?: continue
                val title = obj.optString(KEY_TITLE, "").trim()
                if (title.isEmpty()) continue
                val startTimeMillis = obj.optLong(KEY_START_TIME, 0L)
                if (startTimeMillis <= 0L) continue
                val durationMinutes = obj.optInt(
                    KEY_DURATION_MINUTES,
                    FocusWindowCalculator.DEFAULT_DURATION_MINUTES
                ).coerceIn(1, InMemorySettingsRepository.MAX_DURATION_MINUTES)
                val leadMinutes = obj.optInt(
                    KEY_LEAD_MINUTES,
                    FocusWindowCalculator.DEFAULT_LEAD_MINUTES
                ).coerceIn(0, InMemorySettingsRepository.MAX_LEAD_MINUTES)
                parsedTasks += FocusTask(
                    id = 0L,
                    title = title,
                    startTimeMillis = startTimeMillis,
                    durationMinutes = durationMinutes,
                    leadMinutes = leadMinutes,
                    isFocusEnabled = obj.optBoolean(KEY_FOCUS_ENABLED, true),
                    isCompleted = obj.optBoolean(KEY_COMPLETED, false)
                )
            }

            val blockedPackages = mutableSetOf<String>()
            val blockedArray = root.optJSONArray(KEY_BLOCKED_PACKAGES) ?: JSONArray()
            for (i in 0 until blockedArray.length()) {
                val pkg = blockedArray.optString(i, "").trim()
                if (pkg.isNotEmpty()) {
                    blockedPackages += pkg
                }
            }

            val settingsObj = root.optJSONObject(KEY_SETTINGS)
            val themeName = settingsObj?.optString(KEY_THEME_MODE, AppThemeMode.SYSTEM.name)
            val themeMode = AppThemeMode.entries.firstOrNull { it.name == themeName }
                ?: AppThemeMode.SYSTEM
            val settings = InMemorySettingsRepository.sanitize(
                FocusSettings(
                    defaultLeadMinutes = settingsObj?.optInt(
                        KEY_DEFAULT_LEAD,
                        FocusWindowCalculator.DEFAULT_LEAD_MINUTES
                    ) ?: FocusWindowCalculator.DEFAULT_LEAD_MINUTES,
                    defaultDurationMinutes = settingsObj?.optInt(
                        KEY_DEFAULT_DURATION,
                        FocusWindowCalculator.DEFAULT_DURATION_MINUTES
                    ) ?: FocusWindowCalculator.DEFAULT_DURATION_MINUTES,
                    autoEnableFocusForNewTasks = settingsObj?.optBoolean(
                        KEY_AUTO_ENABLE,
                        true
                    ) ?: true,
                    themeMode = themeMode
                )
            )

            FocusBackupPayload(
                version = version,
                exportedAtMillis = exportedAt,
                tasks = parsedTasks,
                blockedPackages = blockedPackages,
                settings = settings
            )
        }
    }
}

class FocusBackupManager(
    context: Context,
    private val taskDao: TaskDao,
    private val blockedAppDao: BlockedAppDao,
    private val settingsRepository: SettingsRepository,
    private val onDataRestored: () -> Unit = {}
) {
    private val appContext = context.applicationContext

    suspend fun exportToUri(uri: Uri, nowMillis: Long = System.currentTimeMillis()): Result<Int> {
        return withContext(Dispatchers.IO) {
            runCatching {
                val tasks = taskDao.getAllTasks().map { it.toModel() }
                val blocked = blockedAppDao.getBlockedPackageNames().toSet()
                val settings = settingsRepository.settings.value

                val encoded = FocusBackupSerializer.encode(
                    FocusBackupPayload(
                        exportedAtMillis = nowMillis,
                        tasks = tasks,
                        blockedPackages = blocked,
                        settings = settings
                    )
                )

                val stream = appContext.contentResolver.openOutputStream(uri)
                    ?: error("Could not open backup destination")
                stream.bufferedWriter(Charsets.UTF_8).use { writer ->
                    writer.write(encoded)
                }
                tasks.size
            }
        }
    }

    suspend fun restoreFromUri(uri: Uri): Result<FocusBackupRestoreResult> {
        return withContext(Dispatchers.IO) {
            runCatching {
                val stream = appContext.contentResolver.openInputStream(uri)
                    ?: error("Could not open backup file")
                val rawJson = stream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                val payload = FocusBackupSerializer.decode(rawJson).getOrThrow()

                taskDao.deleteAllTasks()
                for (task in payload.tasks) {
                    taskDao.insertTask(
                        TaskEntity(
                            id = 0L,
                            title = task.title,
                            startTimeMillis = task.startTimeMillis,
                            durationMinutes = task.durationMinutes,
                            leadMinutes = task.leadMinutes,
                            isFocusEnabled = task.isFocusEnabled,
                            isCompleted = task.isCompleted
                        )
                    )
                }

                val existingEntries = blockedAppDao.getAll()
                val updatedEntries = mutableListOf<BlockedAppEntity>()
                val seenPackages = mutableSetOf<String>()
                for (entry in existingEntries) {
                    seenPackages += entry.packageName
                    updatedEntries += entry.copy(isBlocked = entry.packageName in payload.blockedPackages)
                }
                for (pkg in payload.blockedPackages) {
                    if (pkg !in seenPackages) {
                        updatedEntries += BlockedAppEntity(packageName = pkg, isBlocked = true)
                    }
                }
                if (updatedEntries.isNotEmpty()) {
                    blockedAppDao.upsertAll(updatedEntries)
                }

                settingsRepository.setDefaultLeadMinutes(payload.settings.defaultLeadMinutes)
                settingsRepository.setDefaultDurationMinutes(payload.settings.defaultDurationMinutes)
                settingsRepository.setAutoEnableFocusForNewTasks(payload.settings.autoEnableFocusForNewTasks)
                settingsRepository.setThemeMode(payload.settings.themeMode)

                onDataRestored()

                FocusBackupRestoreResult(
                    restoredTasksCount = payload.tasks.size,
                    restoredBlockedAppsCount = payload.blockedPackages.size
                )
            }
        }
    }

    companion object {
        const val DEFAULT_FILE_NAME = "focusshield-backup.json"
    }
}
