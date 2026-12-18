#!/system/bin/sh
# Run with adb shell "su -c 'sh -s'" < diagnose.sh. No writes or restarts.
[ "$(id -u)" = 0 ] || { echo 'Root required'; exit 1; }
mod=/data/adb/modules/font-settings
echo "model=$(getprop ro.product.model) android=$(getprop ro.build.version.release)"
[ -d "$mod" ] || { echo 'font-settings missing'; exit 1; }
grep '^version=' "$mod/module.prop"
for flag in disable remove skip_mount data/pending_reboot; do
  [ ! -e "$mod/$flag" ] || echo "flag=$flag"
done
if grep -q 'Bootloop Prevented' /data/adb/modules/nomount/module.prop 2>/dev/null; then
  echo 'NoMount reports Bootloop Prevented'
fi
fallback=$(cat "$mod/data/fallback" 2>/dev/null)
[ "$fallback" = 0 ] || fallback=1
echo "fallback=$fallback"
for role in chinese western; do
  echo "$role list (slot, variable)"
  awk '{print $1,$2}' "$mod/data/$role.list"
done
set -- $(pidof system_server)
live=/proc/${1:-1}/root
for root in "$mod/system" "$live/system"; do
  echo "Fonts in $root"
  ls -lZ "$root"/fonts/FontSetting*.ttf 2>/dev/null || echo 'No visible module fonts'
done
for rel in system/etc/fonts.xml system/etc/font_fallback.xml system_ext/etc/fonts_base.xml product/etc/fonts_customization.xml; do
  for file in "$mod/system/${rel#system/}" "$live/$rel"; do
    [ -f "$file" ] || continue
    echo "$file"
    awk '
      { xml=xml " " $0 }
      END {
        while ((i=index(xml,"<!--"))) {
          tail=substr(xml,i+4); j=index(tail,"-->"); if (!j) break
          xml=substr(xml,1,i-1) substr(tail,j+3)
        }
        n=split(xml, families, "</family>")
        for (i=1;i<n;i++) {
          family=families[i]
          if (family ~ /FontSettingWestern/) western++
          if (!match(family,/lang="[^"]*(zh|yue)[^"]*"/)) continue
          lang=substr(family,RSTART,RLENGTH); zh++
          while (match(family,/[A-Za-z0-9._-]+\.(ttf|ttc|otf|otc)/)) {
            name=substr(family,RSTART,RLENGTH)
            if (!seen[lang,name]++) print lang,name
            family=substr(family,RSTART+RLENGTH)
          }
        }
        print "zh families=" zh+0, "western overlays=" western+0
      }' "$file"
  done
done
echo 'Runtime fonts (dumpsys font)'
dumpsys font 2>&1 | awk '
  /Family / {zh=($0 ~ /lang="[^"]*(zh|yue)/)}
  (zh || /FontSetting/) && match($0,/\/[^ ,]+\.(ttf|ttc|otf|otc)/) {
    path=substr($0,RSTART,RLENGTH); if (!seen[path]++) print path
    found=1
  }
  END { if (!found) print "No matching runtime records or dump unavailable" }'
echo 'Font load errors (last 20 matches)'
logcat -b system -b main -d -t 5000 2>/dev/null | grep -Ei 'SystemFonts|FontSetting(Chinese|Western)' | grep -Ei 'fail|denied|EACCES|ENOENT|invalid|error' | tail -20
