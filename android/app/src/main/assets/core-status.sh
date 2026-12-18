# Read-only probe. Staged modules cannot be edited until they become active.
[ "$(id -u)" = 0 ] || exit 1
active=/data/adb/modules/font-settings
staged=/data/adb/modules_update/font-settings
if [ -x /data/adb/ksud ]; then echo manager=KernelSU
elif [ -x /data/adb/ksu/bin/ksud ]; then echo manager=KernelSU-bin
elif [ -x /data/adb/apd ]; then echo manager=APatch
elif [ -x /data/adb/ap/bin/apd ]; then echo manager=APatch-bin
elif command -v magisk >/dev/null 2>&1; then echo manager=Magisk
else echo manager=unknown
fi
for dir in "$active" "$staged"; do
  [ -f "$dir/module.prop" ] || continue
  prefix=active
  [ "$dir" = "$active" ] || prefix=staged
  sed -n "s/^versionCode=/${prefix}_code=/p;s/^version=/${prefix}_version=/p" "$dir/module.prop"
done
if [ -f "$active/remove" ]; then echo state=removing
elif [ -d "$staged" ]; then echo state=staged
elif [ -f "$active/disable" ]; then echo state=disabled
elif [ ! -f "$active/module.prop" ]; then echo state=missing
elif [ ! -x "$active/tools/fontctl.sh" ]; then echo state=broken
else echo state=active
fi
if grep -q 'Bootloop Prevented' /data/adb/modules/nomount/module.prop 2>/dev/null; then echo protected=1; fi
set -- $(pidof system_server)
root=/proc/${1:-1}/root
if [ ! -r "$root/system/etc/fonts.xml" ]; then echo mount=unknown
else
  checked=0; mismatch=0
  for path in system/etc/fonts.xml system/etc/font_fallback.xml system_ext/etc/fonts_base.xml; do
    overlay="$active/system/${path#system/}"
    [ -s "$overlay" ] || continue
    checked=1
    cmp -s "$overlay" "$root/$path" || mismatch=1
  done
  for file in "$active"/system/fonts/*; do
    [ -s "$file" ] || continue
    live="$root/system/fonts/${file##*/}"
    [ -s "$live" ] && [ "$(stat -c %s "$file")" = "$(stat -c %s "$live")" ] || mismatch=1
  done
  if [ "$checked" = 0 ]; then echo mount=unknown
  elif [ "$mismatch" = 1 ]; then echo mount=mismatch
  else echo mount=matched; fi
fi
