package io.github.sureshkrishnab.focusshield.models

enum class AppCategory {
    SOCIAL,
    VIDEO,
    GAMES,
    SHOPPING,
    OTHER
}

data class FocusApp(
    val packageName: String,
    val displayName: String,
    val category: AppCategory = AppCategory.OTHER,
    val isPopular: Boolean = false,
    val isBlocked: Boolean = false
)

data class BlockingPermissionsState(
    val hasUsageAccess: Boolean = false,
    val hasOverlayPermission: Boolean = false,
    val hasNotificationPermission: Boolean = true,
    val isIgnoringBatteryOptimizations: Boolean = false
) {
    val isReady: Boolean
        get() = hasUsageAccess && hasOverlayPermission
}

object AppCatalogRules {
    const val DEFAULT_OWN_PACKAGE = "io.github.sureshkrishnab.focusshield"

    val excludedPackages: Set<String> = setOf(
        DEFAULT_OWN_PACKAGE,
        "$DEFAULT_OWN_PACKAGE.debug",
        "com.android.settings",
        "com.android.systemui",
        "com.android.dialer",
        "com.google.android.dialer",
        "com.samsung.android.dialer",
        "com.android.phone",
        "com.android.contacts",
        "com.google.android.contacts",
        "com.android.deskclock",
        "com.google.android.deskclock",
        "com.sec.android.app.clockpackage",
        "com.android.emergency",
        "com.google.android.packageinstaller"
    )

    val popularAppCategories: Map<String, AppCategory> = mapOf(
        "com.instagram.android" to AppCategory.SOCIAL,
        "com.google.android.youtube" to AppCategory.VIDEO,
        "com.netflix.mediaclient" to AppCategory.VIDEO,
        "com.amazon.avod.thirdpartyclient" to AppCategory.VIDEO,
        "in.startv.hotstar" to AppCategory.VIDEO,
        "com.twitter.android" to AppCategory.SOCIAL,
        "com.snapchat.android" to AppCategory.SOCIAL,
        "com.facebook.katana" to AppCategory.SOCIAL,
        "com.reddit.frontpage" to AppCategory.SOCIAL,
        "com.zhiliaoapp.musically" to AppCategory.VIDEO,
        "tv.twitch.android.app" to AppCategory.VIDEO,
        "com.pinterest" to AppCategory.SOCIAL,
        "com.jio.media.ondemand" to AppCategory.VIDEO,
        "com.sonyliv" to AppCategory.VIDEO,
        "com.graymatrix.did" to AppCategory.VIDEO
    )

    val otherKnownCategories: Map<String, AppCategory> = mapOf(
        "com.whatsapp" to AppCategory.SOCIAL,
        "org.telegram.messenger" to AppCategory.SOCIAL,
        "com.spotify.music" to AppCategory.VIDEO,
        "in.amazon.mShop.android.shopping" to AppCategory.SHOPPING,
        "com.flipkart.android" to AppCategory.SHOPPING,
        "in.swiggy.android" to AppCategory.SHOPPING,
        "com.application.zomato" to AppCategory.SHOPPING,
        "com.pubg.imobile" to AppCategory.GAMES
    )

    fun isExcluded(
        packageName: String,
        ownPackageName: String = DEFAULT_OWN_PACKAGE,
        additionalExcludedPackages: Set<String> = emptySet()
    ): Boolean {
        return packageName == ownPackageName ||
            packageName in excludedPackages ||
            packageName in additionalExcludedPackages
    }

    fun isPopular(packageName: String): Boolean {
        return packageName in popularAppCategories
    }

    fun categoryFor(packageName: String): AppCategory {
        return popularAppCategories[packageName]
            ?: otherKnownCategories[packageName]
            ?: AppCategory.OTHER
    }
}