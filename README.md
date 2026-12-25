# Fast OTA

A lightweight Android root utility for restoring selected system customizations after firmware updates.

- App name: Fast OTA
- Application ID: com.nevruz.system.ota
- Language: Kotlin
- UI: Jetpack Compose
- Minimum Android: 13 (API 33)

## Planned modules

1. Root Checker: verifies that the app's su shell actually runs with UID 0.
2. Debloat Manager: inventories packages, stores explicitly selected package states, disables and restores selected packages.
3. Sound Studio: imports Lock / Unlock OGG files, adjusts each independently, backs up originals and applies replacements with root.
4. OTA Restore: detects a changed build fingerprint, verifies saved customizations and offers a controlled restore.

## Safety

Fast OTA must not blindly disable system packages or reapply changes against an unknown firmware build. Package changes are user-selected and reversible. Sound replacement must preserve an original backup and verify the target path before writing.

## Build

Open the project in Android Studio and run the app configuration. GitHub Actions builds a debug APK.
