# Fast OTA

Lightweight Android root utility for restoring selected system customizations after firmware updates.

- App: Fast OTA
- Application ID: com.nevruz.system.ota
- Kotlin + Jetpack Compose
- Android 13+ (API 33)

## Architecture
- Android APK: UI, UID 0 root check, package profiles, OGG gain processing, backups and activity log.
- Shared systemless module scaffold: KernelSU / Magisk layout. No Xposed or LSPosed dependency.
- OTA restore: compare saved build fingerprint and current state, then verify compatibility before offering re-application.

## Modules
1. Root Checker — verifies the app's su shell actually runs with UID 0.
2. Debloat Manager — inventory and reversible, explicitly selected package state changes.
3. Sound Studio — import Lock / Unlock OGG, independently adjust gain, preserve originals and stage a systemless overlay.
4. OTA Restore — validate saved customizations after firmware updates.
5. Activity Log — timestamped operation and result history, stored privately by the app.

## Safety
No blind package disabling. Never overwrite original system audio without a backup. Do not automatically reapply modifications on an unrecognized firmware build. Module installation is performed through a compatible KernelSU or Magisk manager until manager-specific APIs are verified.
