#!/system/bin/sh

MODDIR=${0%/*}

# Restore the user's uploads from the persistent backup when the module
# directory lost them (a metamodule can replace the directory wholesale when it
# applies an update). Runs early so this boot's font mount sees the files.
BACKUP_DIR="/data/adb/font-settings"
if [ -d "$BACKUP_DIR/data" ]; then
  for file in "$BACKUP_DIR"/data/chinese.list "$BACKUP_DIR"/data/western.list "$BACKUP_DIR"/data/*.b64 \
    "$BACKUP_DIR"/data/western.size "$BACKUP_DIR"/data/fallback \
    "$BACKUP_DIR"/data/emoji.mode "$BACKUP_DIR"/data/emoji-custom.font; do
    [ -f "$file" ] || continue
    target="$MODDIR/data/${file##*/}"
    [ -f "$target" ] && continue
    cp -af "$file" "$target" 2>/dev/null
  done
fi

# Anything written into the module at runtime (app font uploads, regenerated
# font configs, restored backups) inherits u:object_r:adb_data_file:s0 from
# /data/adb/modules, and system_server cannot read that label. The visible
# symptom is "SystemFonts: open failed: EACCES" followed by the stock fonts
# coming back. Force the label the stock files use.
chcon -R u:object_r:system_file:s0 "$MODDIR/system" 2>/dev/null

chmod 0644 "$MODDIR/system/fonts/FontSettingChinese.ttf" 2>/dev/null
chmod 0644 "$MODDIR/system/fonts/FontSettingWestern.ttf" 2>/dev/null
for list in chinese.list western.list; do
  [ -f "$MODDIR/data/$list" ] || continue
  while IFS= read -r entry; do
    set -- $entry
    name="$1"
    case "$name" in
      */*|*[!A-Za-z0-9._-]*) continue ;;
      FontSettingChinese.ttf|FontSettingChinese-[0-9]*.ttf|FontSettingWestern.ttf|FontSettingWestern-[0-9]*.ttf) ;;
      *) continue ;;
    esac
    if [ ! -s "$MODDIR/system/fonts/$name" ] && [ -s "$BACKUP_DIR/fonts/$name" ]; then
      cp -af "$BACKUP_DIR/fonts/$name" "$MODDIR/system/fonts/$name" 2>/dev/null
      chcon u:object_r:system_file:s0 "$MODDIR/system/fonts/$name" 2>/dev/null
    fi
    chmod 0644 "$MODDIR/system/fonts/$name" 2>/dev/null
  done < "$MODDIR/data/$list"
done
if [ -f "$MODDIR/data/emoji.targets" ]; then
  while IFS= read -r target; do
    case "$target" in
      ""|*/*|*[!A-Za-z0-9._-]*) continue ;;
    esac
    chmod 0644 "$MODDIR/system/fonts/$target" 2>/dev/null
  done < "$MODDIR/data/emoji.targets"
fi
if [ -f "$MODDIR/data/font-configs.list" ]; then
  while IFS= read -r config; do
    case "$config" in
      ""|/*|*..*) continue ;;
    esac
    chmod 0644 "$MODDIR/system/$config" 2>/dev/null
  done < "$MODDIR/data/font-configs.list"
fi
