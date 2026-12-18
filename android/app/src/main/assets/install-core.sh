# The caller supplies only a fixed manager ID, byte count and SHA-256 digest.
[ "$(id -u)" = 0 ] || exit 1
[ ! -d /data/adb/modules_update/font-settings ] || { echo pending_update; exit 1; }
[ ! -e /data/adb/modules/font-settings/remove ] || exit 1
umask 077
tmp=$(mktemp -d /data/adb/font-settings-install.XXXXXX) || exit 1
zip="$tmp/font-settings.zip"
trap 'rm -f "$zip"; rmdir "$tmp"' EXIT
cat > "$zip" || exit 1
[ "$(stat -c %s "$zip")" = "$2" ] || { echo short_upload; exit 1; }
digest=$(sha256sum "$zip") || exit 1
[ "${digest%% *}" = "$3" ] || { echo checksum_failed; exit 1; }
umask 022
case "$1" in
  KernelSU) /data/adb/ksud module install "$zip" ;;
  KernelSU-bin) /data/adb/ksu/bin/ksud module install "$zip" ;;
  APatch) /data/adb/apd module install "$zip" ;;
  APatch-bin) /data/adb/ap/bin/apd module install "$zip" ;;
  Magisk) magisk --install-module "$zip" ;;
  *) echo unsupported_manager; exit 1 ;;
esac
