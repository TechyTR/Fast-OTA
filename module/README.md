# Fast OTA systemless module

Shared KernelSU / Magisk module scaffold. No replacement audio payload is included yet.

Fast OTA will stage selected files at:
- system/media/audio/ui/Lock.ogg
- system/media/audio/ui/Unlock.ogg

The module manager mounts files from system/ as a systemless overlay. The app must preserve original audio backups before creating or updating a module ZIP.

Install this ZIP through the installed KernelSU or Magisk manager. Automated installation remains disabled until manager-specific APIs and compatibility are verified.
