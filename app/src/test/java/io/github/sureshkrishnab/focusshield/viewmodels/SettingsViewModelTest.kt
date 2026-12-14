package io.github.sureshkrishnab.focusshield.viewmodels

import io.github.sureshkrishnab.focusshield.models.AppThemeMode
import io.github.sureshkrishnab.focusshield.models.BlockingPermissionsState
import io.github.sureshkrishnab.focusshield.models.FocusSettings
import io.github.sureshkrishnab.focusshield.repositories.InMemorySettingsRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsViewModelTest {

    @Test
    fun initialState_loadsDefaultPreferencesAndPermissions() {
        val vm = SettingsViewModel(
            repository = InMemorySettingsRepository(),
            permissionChecker = {
                BlockingPermissionsState(
                    hasUsageAccess = true,
                    hasOverlayPermission = false
                )
            },
            appVersionName = "0.4.0"
        )

        val state = vm.uiState.value
        assertEquals(SettingsLoadState.Ready, state.loadState)
        assertEquals(15, state.settings.defaultLeadMinutes)
        assertEquals(30, state.settings.defaultDurationMinutes)
        assertTrue(state.settings.autoEnableFocusForNewTasks)
        assertEquals(AppThemeMode.SYSTEM, state.settings.themeMode)
        assertTrue(state.permissionsState.hasUsageAccess)
        assertFalse(state.permissionsState.hasOverlayPermission)
        assertFalse(state.permissionsState.isReady)
        assertEquals("0.4.0", state.appVersionName)
    }

    @Test
    fun setDefaultLeadMinutes_updatesValueAndClampsInvalidInputs() {
        val vm = SettingsViewModel(repository = InMemorySettingsRepository())

        vm.setDefaultLeadMinutes(10)
        assertEquals(10, vm.uiState.value.settings.defaultLeadMinutes)

        vm.setDefaultLeadMinutes(-5)
        assertEquals(0, vm.uiState.value.settings.defaultLeadMinutes)

        vm.setDefaultLeadMinutes(500)
        assertEquals(120, vm.uiState.value.settings.defaultLeadMinutes)
    }

    @Test
    fun setDefaultDurationMinutes_updatesValueAndClampsInvalidInputs() {
        val vm = SettingsViewModel(repository = InMemorySettingsRepository())

        vm.setDefaultDurationMinutes(45)
        assertEquals(45, vm.uiState.value.settings.defaultDurationMinutes)

        vm.setDefaultDurationMinutes(0)
        assertEquals(1, vm.uiState.value.settings.defaultDurationMinutes)

        vm.setDefaultDurationMinutes(999)
        assertEquals(240, vm.uiState.value.settings.defaultDurationMinutes)
    }

    @Test
    fun setAutoEnableFocusForNewTasks_updatesFlag() {
        val vm = SettingsViewModel(repository = InMemorySettingsRepository())

        vm.setAutoEnableFocusForNewTasks(false)
        assertFalse(vm.uiState.value.settings.autoEnableFocusForNewTasks)

        vm.setAutoEnableFocusForNewTasks(true)
        assertTrue(vm.uiState.value.settings.autoEnableFocusForNewTasks)
    }

    @Test
    fun setThemeMode_switchesAcrossAllThemeOptions() {
        val vm = SettingsViewModel(repository = InMemorySettingsRepository())

        vm.setThemeMode(AppThemeMode.DARK)
        assertEquals(AppThemeMode.DARK, vm.uiState.value.settings.themeMode)

        vm.setThemeMode(AppThemeMode.LIGHT)
        assertEquals(AppThemeMode.LIGHT, vm.uiState.value.settings.themeMode)

        vm.setThemeMode(AppThemeMode.SYSTEM)
        assertEquals(AppThemeMode.SYSTEM, vm.uiState.value.settings.themeMode)
    }

    @Test
    fun refreshPermissions_updatesWhenUserGrantsPermissionsInSystemSettings() {
        var currentPermissions = BlockingPermissionsState(
            hasUsageAccess = false,
            hasOverlayPermission = false
        )
        val vm = SettingsViewModel(
            repository = InMemorySettingsRepository(
                initialSettings = FocusSettings(defaultLeadMinutes = 5)
            ),
            permissionChecker = { currentPermissions }
        )

        assertFalse(vm.uiState.value.permissionsState.isReady)

        currentPermissions = BlockingPermissionsState(
            hasUsageAccess = true,
            hasOverlayPermission = true
        )
        vm.refreshPermissions()

        assertTrue(vm.uiState.value.permissionsState.isReady)
        assertEquals(5, vm.uiState.value.settings.defaultLeadMinutes)
    }
}