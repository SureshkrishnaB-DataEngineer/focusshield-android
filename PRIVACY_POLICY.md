# Privacy Policy — FocusShield

**Effective Date:** December 22, 2026
**App:** FocusShield (`io.github.sureshkrishnab.focusshield`)

## Summary

FocusShield is a **100% offline** Android productivity app. It does **not** request the `INTERNET` permission, does **not** use accounts, analytics, advertising SDKs, or cloud servers, and does **not** collect, transmit, or sell any personal data.

## Data Stored on Your Device

All app data stays strictly inside your device's private app storage:

- **Tasks:** Task titles, start times, durations, lead times, focus toggle state, and completion state (Room SQLite database `focusshield.db`).
- **Blocked Apps List:** Package names and on/off blocking flags you choose for your installed apps (`focusshield.db`).
- **App Preferences:** Default lead time, default duration, auto-enable preference, and theme choice (`SharedPreferences`).
- **Runtime State:** Temporary 5-minute emergency pause expiry, daily blocked-distractions count, and next alarm schedule metadata (`SharedPreferences`, excluded from Android Auto Backup and device transfer).

## Sensitive Android Permissions

FocusShield requests only the permissions needed for distraction blocking during scheduled focus windows:

1. **Usage Access (`PACKAGE_USAGE_STATS`)**
   - **What is accessed:** The package name of the app currently open on your screen.
   - **When:** Only while a user-scheduled focus window is active (and not paused).
   - **Why:** To detect when you open an app you chose to block and display the Focus Shield screen.
   - **Where it goes:** Processed strictly in memory on your phone. App usage history is never stored long-term, logged, or sent anywhere.

2. **Display Over Other Apps (`SYSTEM_ALERT_WINDOW`)**
   - **Why:** To show the full-screen Focus Shield screen when a blocked app is opened during an active focus window.

3. **Notifications (`POST_NOTIFICATIONS`, Android 13+)**
   - **Why:** To show a calm, silent status notification with the active task name and remaining focus time while monitoring is active.

4. **Boot & Schedule Recovery (`RECEIVE_BOOT_COMPLETED`, `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_SPECIAL_USE`)**
   - **Why:** To re-arm your scheduled focus windows after a phone restart, app update, or time/timezone change and keep blocking reliable during active focus windows.

FocusShield does **not** request `INTERNET` or `QUERY_ALL_PACKAGES`.

## Manual Backup & Restore

When you tap **Export backup**, FocusShield saves a plaintext JSON file containing your tasks, blocked apps, and preferences to a location you pick using Android's system file picker (Storage Access Framework). FocusShield has no access to any other files on your device. You are responsible for protecting any backup file you export or copy elsewhere.

## Android System Backup

FocusShield enables standard Android backup for your tasks, blocked apps, and preferences. Ephemeral runtime pause/counter and alarm schedule files are explicitly excluded from cloud backup and device transfer.

## Children's Privacy

FocusShield does not collect personal information from anyone, including children.

## Data Deletion

You can delete individual tasks, clear completed tasks, or wipe all app data anytime via Android **Settings → Apps → FocusShield → Storage → Clear storage**, or by uninstalling the app.

## Changes to This Policy

Updates to this policy will be published in this repository's `PRIVACY_POLICY.md` file with an updated effective date.

## Contact

For questions or support regarding FocusShield privacy practices, open an issue in the GitHub repository:
https://github.com/SureshkrishnaB-DataEngineer/focusshield-android/issues
