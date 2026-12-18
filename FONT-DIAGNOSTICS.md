# 中文变成方框，英文正常，怎样提交日志？

**请先保留出现方框时的状态。** 暂时不要更新字体模块、换字体、清除数据或重启。先打开出现问题的页面，再尽快收集日志。全程不需要电脑。

如果中文看不清，请按英文按钮操作。**Install Font Diagnostics → Grant Root → 1. Collect → 2. Save TXT → Attach the TXT to a GitHub issue.**

## 1. 安装诊断工具

[下载 Font Diagnostics 测试版 APK](https://github.com/yuzlyn/font-settings/releases/download/v3.0.0-diag.1/FontSettings-Diagnostics-v3.0.0-diag.1.apk)

这是独立的只读工具，可以和你原来的 App 共存。直接安装 APK，不要在模块管理器里刷入。它不会替换字体、安装模块或重启手机。请只从本项目下载。

## 2. 收集并保存

1. 打开 **Font Diagnostics**，看页面顶部 `Aa` 后面的中文是否也变成了方框。
2. 点 **1. Collect**。如果弹出 Root 请求，请确认应用名再授权。使用 KernelSU 或 APatch 时，可以在管理器中单独给 `io.github.yuzlyn.fontsettings.diagnostics` 授权，然后返回重试。
3. 显示 **Root OK** 表示已取得权限。显示 **Partial** 表示只有部分结果，无法授权时也可以提交这份日志。
4. 点 **2. Save TXT**，在系统文件选择器中选择下载目录并保存。看到 **Saved** 后，找到 `font-diagnostics.txt`。如果无法保存，可以长按报告文字，全选并复制。

## 3. 发给维护者

[打开 GitHub Issue 提交页面](https://github.com/yuzlyn/font-settings/issues/new?title=Chinese+characters+appear+as+boxes)。把 TXT 文件附在正文里，补充下面的信息，再提交。如果你和维护者已有私聊，也可以直接把 TXT 发给对方。

```text
手机型号、系统版本和 ROM：
Root 管理器及挂载方式（不知道可留空）：
字体模块版本、所选中文和英文字体名称：
从哪一步开始出现方框：
哪些页面受影响（系统设置、所有应用、仅某个应用）：
诊断工具顶部 Aa 后面的中文是否正常：
是否启用缺字回退、是否同时用了其他字体或主题模块：
```

GitHub Issue 是公开的。请先打开 TXT 检查内容。报告包含机型、Android 版本、语言地区、固定样本文字的绘制结果、模块槽位与文件大小、挂载状态以及近期字体错误计数。不会自动上传，也不附带字体文件或完整系统日志。截图可选，请遮住通知、账号等私人信息。无需发送完整 logcat 或字体文件。

提交后可以撤销 **Font Diagnostics** 的 Root 授权并卸载它，原来的字体设置会保留。如果方框已经影响手机操作，收集完日志后可在 Root 管理器中只停用 `font-settings` 并重启，先恢复系统字体。
