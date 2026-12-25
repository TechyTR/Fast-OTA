#!/system/bin/sh
MODDIR="$(dirname "$0")"
LOGDIR="/data/adb/fast-ota"
mkdir -p "$LOGDIR"
echo "$(date '+%F %T') [Fast OTA module] late_start service reached" >> "$LOGDIR/module.log"
# Files under system/ are mounted systemlessly by a compatible module manager.
