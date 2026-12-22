package io.github.sureshkrishnab.focusshield.permissions

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import android.telecom.TelecomManager

/**
 * Dynamically resolves system-critical packages (home launchers, dialers, and Settings apps)
 * across phone brands so FocusShield never blocks them even if they are not in the static list.
 */
object SystemProtectedPackagesResolver {

    fun resolve(context: Context): Set<String> {
        val appContext = context.applicationContext
        val pm = appContext.packageManager
        val protected = mutableSetOf<String>()

        protected += appContext.packageName

        // Home launchers (e.g., Pixel Launcher, One UI Home, Nova Launcher)
        protected += queryPackagesForIntent(
            pm = pm,
            intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        )

        // Dialer / Phone handlers
        protected += queryPackagesForIntent(
            pm = pm,
            intent = Intent(Intent.ACTION_DIAL)
        )

        // Default dialer via TelecomManager
        runCatching {
            val telecomManager = appContext.getSystemService(Context.TELECOM_SERVICE) as? TelecomManager
            val defaultDialer = telecomManager?.defaultDialerPackage
            if (!defaultDialer.isNullOrBlank()) {
                protected += defaultDialer
            }
        }

        // Settings handlers
        protected += queryPackagesForIntent(
            pm = pm,
            intent = Intent(Settings.ACTION_SETTINGS)
        )

        return protected
    }

    private fun queryPackagesForIntent(
        pm: PackageManager,
        intent: Intent
    ): Set<String> {
        return runCatching {
            val resolved = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.queryIntentActivities(
                    intent,
                    PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DEFAULT_ONLY.toLong())
                )
            } else {
                @Suppress("DEPRECATION")
                pm.queryIntentActivities(intent, PackageManager.MATCH_DEFAULT_ONLY)
            }
            resolved
                .mapNotNull { it.activityInfo?.packageName?.takeIf { pkg -> pkg.isNotBlank() } }
                .toSet()
        }.getOrDefault(emptySet())
    }
}
