package io.github.sureshkrishnab.focusshield.repositories

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import io.github.sureshkrishnab.focusshield.data.local.BlockedAppDao
import io.github.sureshkrishnab.focusshield.data.local.BlockedAppEntity
import io.github.sureshkrishnab.focusshield.models.AppCatalogRules
import io.github.sureshkrishnab.focusshield.models.AppCategory
import io.github.sureshkrishnab.focusshield.models.BlockingPermissionsState
import io.github.sureshkrishnab.focusshield.models.FocusApp
import io.github.sureshkrishnab.focusshield.permissions.SystemProtectedPackagesResolver
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class RoomFocusAppsRepository(
    context: Context,
    private val blockedAppDao: BlockedAppDao,
    private val ioScope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
    private val onBlockedAppsChanged: () -> Unit = {}
) : FocusAppsRepository {

    private data class InstalledAppInfo(
        val packageName: String,
        val displayName: String,
        val category: AppCategory,
        val isPopular: Boolean
    )

    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val installedAppsFlow = MutableStateFlow<List<InstalledAppInfo>>(emptyList())

    private val _apps = MutableStateFlow<List<FocusApp>>(emptyList())
    override val apps: StateFlow<List<FocusApp>> = _apps.asStateFlow()

    private val _permissionsState = MutableStateFlow(BlockingPermissionsState())
    override val permissionsState: StateFlow<BlockingPermissionsState> = _permissionsState.asStateFlow()

    init {
        ioScope.launch {
            combine(installedAppsFlow, blockedAppDao.observeAll()) { installed, savedEntries ->
                val savedMap = savedEntries.associate { it.packageName to it.isBlocked }
                installed.map { info ->
                    FocusApp(
                        packageName = info.packageName,
                        displayName = info.displayName,
                        category = info.category,
                        isPopular = info.isPopular,
                        isBlocked = savedMap[info.packageName] ?: false
                    )
                }
            }.collect { merged ->
                _apps.value = merged
            }
        }
        refreshApps()
    }

    override fun toggleAppBlocked(packageName: String) {
        val target = _apps.value.firstOrNull { it.packageName == packageName } ?: return
        val nextBlocked = !target.isBlocked

        _apps.update { current ->
            current.map { app ->
                if (app.packageName == packageName) app.copy(isBlocked = nextBlocked) else app
            }
        }

        ioScope.launch {
            blockedAppDao.upsert(
                BlockedAppEntity(
                    packageName = packageName,
                    isBlocked = nextBlocked
                )
            )
            onBlockedAppsChanged()
        }
    }

    override fun setPopularAppsBlocked(blocked: Boolean) {
        val popularPackages = _apps.value
            .filter { it.isPopular }
            .map { it.packageName }
        if (popularPackages.isEmpty()) return

        _apps.update { current ->
            current.map { app ->
                if (app.isPopular) app.copy(isBlocked = blocked) else app
            }
        }

        ioScope.launch {
            blockedAppDao.upsertAll(
                popularPackages.map { pkg ->
                    BlockedAppEntity(
                        packageName = pkg,
                        isBlocked = blocked
                    )
                }
            )
            onBlockedAppsChanged()
        }
    }

    override fun refreshApps() {
        ioScope.launch {
            val installed = loadInstalledLauncherApps()
            if (!prefs.getBoolean(KEY_DEFAULTS_SEEDED, false)) {
                if (installed.isNotEmpty() && blockedAppDao.countAll() == 0) {
                    blockedAppDao.upsertAll(
                        installed.map { info ->
                            BlockedAppEntity(
                                packageName = info.packageName,
                                isBlocked = info.isPopular
                            )
                        }
                    )
                }
                prefs.edit().putBoolean(KEY_DEFAULTS_SEEDED, true).apply()
            }
            installedAppsFlow.value = installed
        }
    }

    private fun loadInstalledLauncherApps(): List<InstalledAppInfo> {
        return runCatching {
            val pm = appContext.packageManager
            val launcherIntent = Intent(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_LAUNCHER)
            }
            val resolveInfos = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.queryIntentActivities(
                    launcherIntent,
                    PackageManager.ResolveInfoFlags.of(0L)
                )
            } else {
                @Suppress("DEPRECATION")
                pm.queryIntentActivities(launcherIntent, 0)
            }

            val protectedPackages = SystemProtectedPackagesResolver.resolve(appContext)
            resolveInfos
                .mapNotNull { info ->
                    val pkg = info.activityInfo?.packageName ?: return@mapNotNull null
                    if (AppCatalogRules.isExcluded(pkg, appContext.packageName, protectedPackages)) {
                        return@mapNotNull null
                    }
                    val label = info.loadLabel(pm).toString().trim().ifEmpty { pkg }
                    InstalledAppInfo(
                        packageName = pkg,
                        displayName = label,
                        category = AppCatalogRules.categoryFor(pkg),
                        isPopular = AppCatalogRules.isPopular(pkg)
                    )
                }
                .distinctBy { it.packageName }
                .sortedBy { it.displayName.lowercase() }
        }.getOrDefault(emptyList())
    }

    companion object {
        private const val PREFS_NAME = "focusshield_focus_apps_prefs"
        private const val KEY_DEFAULTS_SEEDED = "popular_defaults_seeded"
    }
}