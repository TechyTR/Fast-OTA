# Fast OTA

Lightweight Android utility for restoring selected system customizations after firmware updates.

- App: Fast OTA
- Application ID: com.nevruz.system.ota
- Kotlin + Jetpack Compose
- Android 13+ (API 33)

## Access modes
- Automatic: planned mode selection for choosing an available backend.
- Shizuku: runs supported commands with the Shizuku server identity. On a non-rooted setup this is usually shell UID 2000, not UID 0. Users must install, start/pair Shizuku and grant Fast OTA permission.
- SU: runs commands through the installed root manager and must verify that the app receives UID 0.

Shizuku is not a universal substitute for root. Shell-level access can perform supported package-manager operations, but cannot write protected system locations or install privileged systemless overlays. Applying Lock/Unlock sounds to protected system paths requires SU or a separately installed compatible module.

## Architecture
- Android APK: access selection, UID 0 root check, Shizuku connection check, package profiles, OGG gain processing, backups and activity log.
- Shared systemless module scaffold: KernelSU / Magisk layout. No Xposed or LSPosed dependency.
- OTA restore: compare saved build fingerprint and current state, then verify compatibility before offering re-application.

## Modules
1. Root Checker — verifies the app's su shell actually runs with UID 0.
2. Access Manager — selects Automatic, Shizuku or SU; checks Shizuku binder and permission and can execute a harmless `id` verification.
3. Debloat Manager — inventory and reversible, explicitly selected package state changes. Operations must be capability-checked for the selected backend.
4. Sound Studio — import Lock / Unlock OGG, independently adjust gain, preserve originals and stage a systemless overlay. Applying protected system files requires SU.
5. OTA Restore — validate saved customizations after firmware updates.
6. Activity Log — timestamped operation and result history, stored privately by the app.

## Safety
No blind package disabling. Never overwrite original system audio without a backup. Do not automatically reapply modifications on an unrecognized firmware build. Module installation is performed through a compatible KernelSU or Magisk manager until manager-specific APIs are verified.
