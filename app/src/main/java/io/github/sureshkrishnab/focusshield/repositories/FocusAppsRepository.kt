package io.github.sureshkrishnab.focusshield.repositories

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import io.github.sureshkrishnab.focusshield.models.AppCatalogRules
import io.github.sureshkrishnab.focusshield.models.AppCategory
import io.github.sureshkrishnab.focusshield.models.BlockingPermissionsState
import io.github.sureshkrishnab.focusshield.models.FocusApp
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

interface FocusAppsRepository {
    val apps: StateFlow<List<FocusApp>>
    val permissionsState: StateFlow<BlockingPermissionsState>

    fun toggleAppBlocked(packageName: String)
    fun setPopularAppsBlocked(blocked: Boolean)
    fun refreshApps()
}

class InMemoryFocusAppsRepository(
    initialApps: List<FocusApp> = defaultSampleApps(),
    initialPermissions: BlockingPermissionsState = BlockingPermissionsState()
) : FocusAppsRepository {

    private val _apps = MutableStateFlow(
        initialApps.filterNot { AppCatalogRules.isExcluded(it.packageName) }
    )
    override val apps: StateFlow<List<FocusApp>> = _apps.asStateFlow()

    private val _permissionsState = MutableStateFlow(initialPermissions)
    override val permissionsState: StateFlow<BlockingPermissionsState> = _permissionsState.asStateFlow()

    override fun toggleAppBlocked(packageName: String) {
        _apps.update { current ->
            current.map { app ->
                if (app.packageName == packageName) {
                    app.copy(isBlocked = !app.isBlocked)
                } else {
                    app
                }
            }
        }
    }

    override fun setPopularAppsBlocked(blocked: Boolean) {
        _apps.update { current ->
            current.map { app ->
                if (app.isPopular) app.copy(isBlocked = blocked) else app
            }
        }
    }

    override fun refreshApps() {
        // In-memory data is already up to date.
    }

    companion object {
        fun defaultSampleApps(): List<FocusApp> = listOf(
            FocusApp(
                packageName = "com.instagram.android",
                displayName = "Instagram",
                category = AppCategory.SOCIAL,
                isPopular = true,
                isBlocked = true
            ),
            FocusApp(
                packageName = "com.google.android.youtube",
                displayName = "YouTube",
                category = AppCategory.VIDEO,
                isPopular = true,
                isBlocked = true
            ),
            FocusApp(
                packageName = "com.netflix.mediaclient",
                displayName = "Netflix",
                category = AppCategory.VIDEO,
                isPopular = true,
                isBlocked = true
            ),
            FocusApp(
                packageName = "com.amazon.avod.thirdpartyclient",
                displayName = "Prime Video",
                category = AppCategory.VIDEO,
                isPopular = true,
                isBlocked = false
            ),
            FocusApp(
                packageName = "in.startv.hotstar",
                displayName = "JioHotstar",
                category = AppCategory.VIDEO,
                isPopular = true,
                isBlocked = true
            ),
            FocusApp(
                packageName = "com.twitter.android",
                displayName = "X",
                category = AppCategory.SOCIAL,
                isPopular = true,
                isBlocked = false
            ),
            FocusApp(
                packageName = "com.whatsapp",
                displayName = "WhatsApp",
                category = AppCategory.SOCIAL,
                isPopular = false,
                isBlocked = false
            ),
            FocusApp(
                packageName = "com.spotify.music",
                displayName = "Spotify",
                category = AppCategory.VIDEO,
                isPopular = false,
                isBlocked = false
            ),
            FocusApp(
                packageName = "in.amazon.mShop.android.shopping",
                displayName = "Amazon Shopping",
                category = AppCategory.SHOPPING,
                isPopular = false,
                isBlocked = false
            )
        )
    }
}

class InstalledFocusAppsRepository(
    context: Context
) : FocusAppsRepository {

    private val appContext = context.applicationContext
    private val blockedOverrides = mutableMapOf<String, Boolean>()

    private val _apps = MutableStateFlow<List<FocusApp>>(emptyList())
    override val apps: StateFlow<List<FocusApp>> = _apps.asStateFlow()

    private val _permissionsState = MutableStateFlow(BlockingPermissionsState())
    override val permissionsState: StateFlow<BlockingPermissionsState> = _permissionsState.asStateFlow()

    init {
        refreshApps()
    }

    override fun toggleAppBlocked(packageName: String) {
        _apps.update { current ->
            current.map { app ->
                if (app.packageName == packageName) {
                    val nextBlocked = !app.isBlocked
                    blockedOverrides[packageName] = nextBlocked
                    app.copy(isBlocked = nextBlocked)
                } else {
                    app
                }
            }
        }
    }

    override fun setPopularAppsBlocked(blocked: Boolean) {
        _apps.update { current ->
            current.map { app ->
                if (app.isPopular) {
                    blockedOverrides[app.packageName] = blocked
                    app.copy(isBlocked = blocked)
                } else {
                    app
                }
            }
        }
    }

    override fun refreshApps() {
        val installed = loadInstalledLauncherApps()
        _apps.value = if (installed.isNotEmpty()) {
            installed
        } else {
            InMemoryFocusAppsRepository.defaultSampleApps()
        }
    }

    private fun loadInstalledLauncherApps(): List<FocusApp> {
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

            resolveInfos
                .mapNotNull { info ->
                    val pkg = info.activityInfo?.packageName ?: return@mapNotNull null
                    if (AppCatalogRules.isExcluded(pkg, appContext.packageName)) {
                        return@mapNotNull null
                    }
                    val label = info.loadLabel(pm).toString().trim().ifEmpty { pkg }
                    val popular = AppCatalogRules.isPopular(pkg)
                    val blocked = blockedOverrides[pkg] ?: popular
                    FocusApp(
                        packageName = pkg,
                        displayName = label,
                        category = AppCatalogRules.categoryFor(pkg),
                        isPopular = popular,
                        isBlocked = blocked
                    )
                }
                .distinctBy { it.packageName }
                .sortedBy { it.displayName.lowercase() }
        }.getOrDefault(emptyList())
    }
}