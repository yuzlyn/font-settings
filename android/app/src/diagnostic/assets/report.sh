# Read-only. Emit fixed labels, numeric counts and module slot IDs only.
[ "$(id -u)" = 0 ] || exit 1
m=/data/adb/modules/font-settings
echo root=ok
if [ -x /data/adb/ksud ]; then echo manager=KernelSU
elif [ -x /data/adb/apd ]; then echo manager=APatch
elif command -v magisk >/dev/null; then echo manager=Magisk
else echo manager=unknown; fi
[ -f /data/adb/nomount/disable ] && echo nomount=disabled
[ -d /data/adb/modules_update/font-settings ] && echo staged=yes
if [ -f "$m/module.prop" ]; then
  sed -n '/^versionCode=[0-9][0-9]*$/p' "$m/module.prop"
  for flag in disable remove skip_mount data/pending_reboot; do
    [ -e "$m/$flag" ] && echo "flag=$flag"
  done
  if grep -qx 0 "$m/data/fallback" 2>/dev/null; then echo fallback=0; else echo fallback=1; fi
else echo module=missing; fi
set -- $(pidof system_server)
live=/proc/${1:-1}/root
[ -n "$1" ] || echo system_server=unknown
for role in chinese western; do
  [ -f "$m/data/$role.list" ] || continue
  while read -r name var rest; do
    case "$name" in
      FontSettingChinese.ttf|FontSettingWestern.ttf|FontSettingChinese-[0-9].ttf|FontSettingWestern-[0-9].ttf) ;;
      *) echo "$role slot=unknown"; continue;;
    esac
    f="$m/system/fonts/$name"
    size=$(stat -c %s "$f" 2>/dev/null)
    visible=$(stat -c %s "$live/system/fonts/$name" 2>/dev/null)
    label=other
    ls -Z "$f" 2>/dev/null | grep -q 'u:object_r:system_file:s0' && label=system_file
    echo "$role $name bytes=${size:-missing} visible=${visible:-missing} label=$label"
  done < "$m/data/$role.list"
done
for rel in system/etc/fonts.xml system/etc/font_fallback.xml system_ext/etc/fonts_base.xml product/etc/fonts_customization.xml; do
  file="$m/system/${rel#system/}"
  [ -f "$file" ] || file="$m/$rel"
  state=absent
  if [ -f "$file" ]; then
    state=mismatch
    cmp -s "$file" "$live/$rel" && state=matched
  fi
  echo "$rel overlay=$state"
  if [ -r "$live/$rel" ]; then
    awk '/<family[ >]/{zh=($0~/lang="[^"]*(zh|yue)/); if(zh)n++}
      /FontSettingChinese/{c++} /FontSettingWestern/{w++}
      zh && /\.(ttf|otf|ttc|otc)/ && !/FontSetting/{stock++}
      /<\/family>/{zh=0}
      END{print "zhFamilies=" n+0,"customHanLines=" c+0,"customLatinLines=" w+0,"otherZhLines=" stock+0}' "$live/$rel"
  else echo live=unavailable; fi
done
dumpsys font 2>/dev/null | awk '/Family /{family=1;zh=($0~/lang="[^"]*(zh|yue)/)}
  match($0,/FontSetting(Chinese|Western)(-[0-9])?\.ttf/){slot=substr($0,RSTART,RLENGTH);if(!seen[slot]++)print "loaded=" slot}
  zh && /\.tt[fc]|\.ot[fc]/ && !/FontSetting/{other++}
  END{if(!family)print "runtime=unknown";else print "otherZhRecords=" other+0}'
# Never copy raw logcat lines, paths or package names into the report.
logcat -b system -b main -d -t 8000 2>/dev/null | awk '{s=tolower($0); lines++}
  s~/systemfonts|fontsetting(chinese|western)|fontlistparser|minikin/{
    if(s~/denied|eacces/)denied++;else if(s~/enoent|not found/)missing++;else if(s~/invalid|fail|error/)errors++}
  END{if(!lines)print "logcat=unavailable";else print "recentFontErrors denied=" denied+0,"missing=" missing+0,"other=" errors+0}'
