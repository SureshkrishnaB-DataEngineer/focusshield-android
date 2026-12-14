package io.github.sureshkrishnab.focusshield.viewmodels

import io.github.sureshkrishnab.focusshield.models.AppCatalogRules
import io.github.sureshkrishnab.focusshield.models.AppCategory
import io.github.sureshkrishnab.focusshield.models.BlockingPermissionsState
import io.github.sureshkrishnab.focusshield.models.FocusApp
import io.github.sureshkrishnab.focusshield.repositories.InMemoryFocusAppsRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FocusAppsViewModelTest {

    private fun createViewModel(
        apps: List<FocusApp> = InMemoryFocusAppsRepository.defaultSampleApps(),
        permissions: BlockingPermissionsState = BlockingPermissionsState()
    ): FocusAppsViewModel {
        return FocusAppsViewModel(
            repository = InMemoryFocusAppsRepository(
                initialApps = apps,
                initialPermissions = permissions
            )
        )
    }

    @Test
    fun initialApps_areSplitIntoPopularAndOtherSortedAlphabetically() {
        val vm = createViewModel()
        val state = vm.uiState.value

        assertEquals(
            listOf("Instagram", "JioHotstar", "Netflix", "Prime Video", "X", "YouTube"),
            state.popularApps.map { it.displayName }
        )
        assertEquals(
            listOf("Amazon Shopping", "Spotify", "WhatsApp"),
            state.otherApps.map { it.displayName }
        )
        assertEquals(4, state.totalBlockedCount)
        assertFalse(state.areAllPopularBlocked)
    }

    @Test
    fun excludedSystemAndOwnApps_areNeverShown() {
        val apps = listOf(
            FocusApp(AppCatalogRules.DEFAULT_OWN_PACKAGE, "FocusShield", isPopular = false),
            FocusApp("com.android.settings", "Settings", isPopular = false),
            FocusApp("com.android.dialer", "Phone", isPopular = false),
            FocusApp("com.instagram.android", "Instagram", AppCategory.SOCIAL, isPopular = true)
        )
        val vm = createViewModel(apps = apps)
        val state = vm.uiState.value

        assertEquals(1, state.totalAppsCount)
        assertEquals(listOf("com.instagram.android"), state.popularApps.map { it.packageName })
        assertTrue(state.otherApps.isEmpty())
    }

    @Test
    fun toggleAppBlocked_updatesSwitchAndTotalBlockedCount() {
        val vm = createViewModel()

        vm.toggleAppBlocked("com.whatsapp")
        assertEquals(5, vm.uiState.value.totalBlockedCount)
        assertTrue(vm.uiState.value.otherApps.first { it.packageName == "com.whatsapp" }.isBlocked)

        vm.toggleAppBlocked("com.whatsapp")
        assertEquals(4, vm.uiState.value.totalBlockedCount)
        assertFalse(vm.uiState.value.otherApps.first { it.packageName == "com.whatsapp" }.isBlocked)
    }

    @Test
    fun toggleAllPopularApps_blocksAndUnblocksPopularWithoutAffectingOthers() {
        val vm = createViewModel()
        vm.toggleAppBlocked("com.whatsapp")
        assertEquals(5, vm.uiState.value.totalBlockedCount)

        vm.toggleAllPopularApps()
        assertTrue(vm.uiState.value.areAllPopularBlocked)
        assertEquals(7, vm.uiState.value.totalBlockedCount)
        assertTrue(vm.uiState.value.otherApps.first { it.packageName == "com.whatsapp" }.isBlocked)

        vm.toggleAllPopularApps()
        assertFalse(vm.uiState.value.areAllPopularBlocked)
        assertEquals(1, vm.uiState.value.totalBlockedCount)
        assertTrue(vm.uiState.value.otherApps.first { it.packageName == "com.whatsapp" }.isBlocked)
    }

    @Test
    fun searchQuery_filtersCaseInsensitivelyAndClearRestoresAll() {
        val vm = createViewModel()

        vm.onSearchQueryChange("  you ")
        assertEquals(listOf("YouTube"), vm.uiState.value.popularApps.map { it.displayName })
        assertTrue(vm.uiState.value.otherApps.isEmpty())
        assertTrue(vm.uiState.value.isFiltering)

        vm.clearSearch()
        assertEquals(6, vm.uiState.value.popularApps.size)
        assertEquals(3, vm.uiState.value.otherApps.size)
        assertFalse(vm.uiState.value.isFiltering)
    }

    @Test
    fun blockedOnlyFilter_showsOnlyBlockedAppsAndClearFiltersResetsBoth() {
        val vm = createViewModel()

        vm.toggleBlockedOnlyFilter()
        assertTrue(vm.uiState.value.showBlockedOnly)
        assertEquals(4, vm.uiState.value.popularApps.size)
        assertTrue(vm.uiState.value.otherApps.isEmpty())

        vm.onSearchQueryChange("does-not-exist")
        assertFalse(vm.uiState.value.hasVisibleApps)

        vm.clearFilters()
        assertFalse(vm.uiState.value.showBlockedOnly)
        assertEquals("", vm.uiState.value.searchQuery)
        assertTrue(vm.uiState.value.hasVisibleApps)
        assertEquals(6, vm.uiState.value.popularApps.size)
    }

    @Test
    fun permissionsState_reportsReadyOnlyWhenBothGranted() {
        val missingBoth = createViewModel(permissions = BlockingPermissionsState(false, false))
        assertFalse(missingBoth.uiState.value.permissionsState.isReady)

        val missingOverlay = createViewModel(permissions = BlockingPermissionsState(true, false))
        assertFalse(missingOverlay.uiState.value.permissionsState.isReady)

        val ready = createViewModel(permissions = BlockingPermissionsState(true, true))
        assertTrue(ready.uiState.value.permissionsState.isReady)
    }
}