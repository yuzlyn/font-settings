#!/system/bin/sh
# One-shot housekeeping. No network service or persistent worker.
MODDIR=${0%/*}
count=0
while [ "$(getprop sys.boot_completed)" != 1 ]; do
  [ "$count" -lt 180 ] || exit 0
  sleep 1
  count=$((count + 1))
done
rm -f "$MODDIR/data/pending_reboot"
