#!/system/bin/sh

ui_print "*******************************"
ui_print " font settings"
ui_print " by yuzlyn"
ui_print "*******************************"

sdk="$(getprop ro.build.version.sdk)"
case "$sdk" in ''|*[!0-9]*) abort "! 无法读取 Android API 版本" ;; esac
[ "$sdk" -ge 26 ] || abort "! 仅支持 Android 8.0 及以上版本（API 26+）"

MODID=font-settings
LEGACY_MODID=font_setting_coloros16
OLDMOD="/data/adb/modules/$MODID"
[ -d "$OLDMOD" ] || OLDMOD="/data/adb/modules/$LEGACY_MODID"
# Persistent copy of the user's uploads, kept outside the module directory so a
# metamodule replacing that directory cannot destroy it.
BACKUP_DIR="/data/adb/$MODID"

# The installed lists are authoritative, including intentionally empty lists.
# Only migrate referenced slots. A 2.x persistent backup can contain deleted
# uploads, stale metadata and a very large number of orphaned font files.
mkdir -p "$MODPATH/data" "$MODPATH/system/fonts" || abort "! 无法建立字库"
for role in chinese western; do
  case "$role" in chinese) prefix=FontSettingChinese ;; western) prefix=FontSettingWestern ;; esac
  list="$OLDMOD/data/$role.list"
  [ -f "$list" ] || list="$BACKUP_DIR/data/$role.list"
  if [ -f "$list" ]; then
    cp -af "$list" "$MODPATH/data/$role.list" || abort "! 无法保留字库顺序"
  elif [ -s "$OLDMOD/system/fonts/$prefix.ttf" ] || [ -s "$BACKUP_DIR/fonts/$prefix.ttf" ]; then
    # Legacy single-slot installations have no ordered list.
    var=$(cat "$OLDMOD/data/$role.variable" 2>/dev/null)
    name=$(cat "$OLDMOD/data/$role.name.b64" 2>/dev/null)
    printf '%s.ttf %s %s\n' "$prefix" "${var:-0}" "$name" > "$MODPATH/data/$role.list" || abort "! 字库迁移失败"
  else
    continue
  fi
  while read -r slot var name || [ -n "$slot" ]; do
    case "$slot" in
      ''|*/*|*[!A-Za-z0-9._-]*) continue ;;
      "$prefix.ttf"|"$prefix"-[0-9]*.ttf) ;;
      *) continue ;;
    esac
    source_font="$OLDMOD/system/fonts/$slot"
    [ -s "$source_font" ] || source_font="$BACKUP_DIR/fonts/$slot"
    [ -s "$source_font" ] || abort "! 缺少字体 $slot，请先修复旧字库"
    cp -af "$source_font" "$MODPATH/system/fonts/" || abort "! 字体迁移失败"
  done < "$MODPATH/data/$role.list"
done
for file in chinese.variable western.variable chinese.name.b64 western.name.b64 western.size \
    fallback chinese.weight western.weight emoji-custom.font emoji.name.b64 emoji.mode; do
  saved="$OLDMOD/data/$file"
  [ -f "$saved" ] || saved="$BACKUP_DIR/data/$file"
  [ -f "$saved" ] || continue
  cp -af "$saved" "$MODPATH/data/" || abort "! 无法保留 $file"
done

# Preserve clean ROM originals during an upgrade with active overlays.
if [ -d "$OLDMOD/config/original" ]; then
  mkdir -p "$MODPATH/config/original"
  cp -af "$OLDMOD/config/original/." "$MODPATH/config/original/" || abort "! 无法保留系统字体配置"
fi

config_result="$(sh "$MODPATH/tools/fontconfig.sh" prepare 2>&1)"
if [ "$?" -ne 0 ]; then
  ui_print "! 无法适配此设备的字体配置"
  ui_print "! $config_result"
  abort "! 未修改系统，请将安装日志反馈给开发者"
fi
ui_print "- 已动态适配系统字体配置"
ui_print "- 西文字体映射：$(cat "$MODPATH/data/western.targets" 2>/dev/null) 项"
ui_print "- 中文字体映射：$(cat "$MODPATH/data/chinese.targets" 2>/dev/null) 项"

emoji_mode="$(cat "$MODPATH/data/emoji.mode" 2>/dev/null)"
case "$emoji_mode" in
  # Only a user-supplied font survives an update; the bundled packs are gone,
  # so an old preset selection falls back to the system default.
  custom)
    if sh "$MODPATH/tools/fontctl.sh" emoji-set custom >/dev/null 2>&1; then
      ui_print "- 保留自定义 Emoji"
    else
      printf '%s\n' default > "$MODPATH/data/emoji.mode"
      ui_print "! 无法恢复原 Emoji 设置，已改为系统默认"
    fi
    ;;
  *) printf '%s\n' default > "$MODPATH/data/emoji.mode" ;;
esac

set_perm_recursive "$MODPATH" 0 0 0755 0644
set_perm "$MODPATH/customize.sh" 0 0 0755
set_perm "$MODPATH/post-fs-data.sh" 0 0 0755
set_perm "$MODPATH/service.sh" 0 0 0755
set_perm "$MODPATH/action.sh" 0 0 0755
set_perm "$MODPATH/tools/fontctl.sh" 0 0 0755
set_perm "$MODPATH/tools/fontconfig.sh" 0 0 0755
set_perm "$MODPATH/tools/fontxml.awk" 0 0 0644
set_perm "$MODPATH/tools/diagnose.sh" 0 0 0755
touch "$MODPATH/data/pending_reboot"
ui_print "- 安装完成，请重新启动后打开 Font Settings"
