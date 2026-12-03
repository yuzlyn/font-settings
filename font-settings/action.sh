#!/system/bin/sh
# KernelSU 模块卡片的「操作」按钮：安装或更新配套 App。
#
# 安装阶段（customize.sh）里的静默安装可能被部分 ROM 拦截，这里给用户一个
# 主动触发的入口，输出会直接显示在模块管理器里。

MODDIR=${0%/*}
APK="$MODDIR/app/FontSettings.apk"

if [ ! -f "$APK" ]; then
  echo "未找到配套 App：$APK"
  exit 1
fi

if ! command -v pm >/dev/null 2>&1; then
  echo "当前环境没有 pm 命令，无法安装。"
  echo "请用文件管理器打开：$APK"
  exit 1
fi

echo "正在安装配套 App…"
if pm install -r "$APK" >/dev/null 2>&1; then
  echo "已安装，可在桌面打开「字體設定」。"
else
  echo "安装失败（可能被系统拦截）。"
  echo "请手动安装：$APK"
  exit 1
fi
