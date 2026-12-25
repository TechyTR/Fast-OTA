# Fast OTA 1.2.0

Lightweight Android system utility for Android 13+ (API 33), built with Kotlin and Jetpack Compose.

- Application ID: `com.nevruz.system.ota`
- Minimum SDK: 33
- Target SDK: 36
- Access backends: Automatic, Shizuku, SU

## Implemented in this build

- Root Checker verifies the actual `uid=0` result.
- Access Manager routes commands through the selected backend. Automatic tries SU first and falls back to Shizuku only when permission is available.
- Debloat Manager scans system packages and supports explicitly selected disable/restore operations. Nothing is preselected; review package names carefully.
- Sound Studio imports and previews separate Lock.ogg / Unlock.ogg files and exports a KernelSU/Magisk-compatible systemless overlay ZIP.
- OTA Restore compares the saved Android build fingerprint with the current one. It does not blindly reapply modifications.
- Activity Log stores timestamped operation results in app-private storage.

## Access requirements

- Shizuku must be installed, paired, started and authorized. Standard Shizuku runs with shell-level privileges (usually UID 2000), not UID 0.
- SU operations require a working root manager and explicit authorization.
- Automatic mode prefers SU and falls back to authorized Shizuku.

## Sound overlay

Import either or both OGG files, then export the ZIP. Install it manually through a compatible KernelSU or Magisk manager and reboot. The ZIP uses the systemless paths:

- `system/media/audio/ui/Lock.ogg`
- `system/media/audio/ui/Unlock.ogg`

The current preview sliders affect playback preview only. The original OGG files are copied unchanged into the module; file-level gain re-encoding is not implemented in this release. Keep a backup of the original sounds. Do not use direct writes to the read-only system partition.

## OTA behavior

Save a firmware snapshot before an update. After an update, Fast OTA reports whether the build fingerprint changed. Re-check module compatibility before manually reinstalling an overlay. A matching fingerprint is not proof that every third-party module is safe.

## Debloat safety

Only disable packages you have positively identified. Some system packages are required for telephony, setup, security, updates, biometrics, and core UI. The app does not perform blanket debloating.

## Build

GitHub Actions builds a debug APK and uploads it as the `Fast-OTA-debug` artifact.
