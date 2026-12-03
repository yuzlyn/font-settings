# Font Settings

- 作者：**yuzlyn**
- 版本：**v2.5.6**
- 模块 ID：`font-settings`

这是一个适用于 Android 8.0+ 的通用 KernelSU 字体模块，不限定手机品牌或 ROM。模块提供离线 WebUI，中文与西文各自可上传多个 `.ttf` 字体并按顺序组成 font-family 回退链（缺字自动回退，支持拖拽排序），上传可变字体后可调节 `100`–`900` 字重，并可自订 Emoji（上传自己的 `.ttf/.otf`；自 v2.5.4 起不再内置 Emoji 套件）。所有替换均通过 KernelSU systemless mount 生效，不直接修改系统分区。

**已适配 ColorOS 17（Android 17）**，ColorOS 16 同样支持；Android 17 把 `fonts.xml` 降级为兼容文件、默认字体改由 `font_fallback.xml` 提供，本版已按新结构处理。

## 下载

- [font-settings_v2.5.6_KSU.zip](https://github.com/yuzlyn/font-settings/releases/download/v2.5.6/font-settings_v2.5.6_KSU.zip)，`25,826,292` 字节，SHA-256：`0C90804F7E83C894F39F5F6F8E799EAAECE65EBF657D0721AD48452BAD176F8F`。

自 v2.5.4 起只有单一安装包：内置 Emoji 套件已移除，Emoji 仅保留「系統預設」与「自行上传」两种；原先的完整包/精简包之分随之取消。v2.5.5 起包内附带配套 App（`app/FontSettings.apk`，约 646 KB），安装模块时会尝试自动安装。

v2.5.6 重新设计 App 图标：倾斜 7° 的薄荷色字版挖空 T，加一颗柠檬色强调点，全部按 72dp 安全圆重排（字版外接半径 31、强调点 33.7），在圆形、圆角矩形、方圆、水滴四种遮罩下都不裁切；并提供同构的 monochrome 层，开启「主题图标」时形状不变、只随壁纸换色。顶栏去掉左侧徽标，标题直接落在 16dp 内容边距上。

v2.5.5 安装包内置配套 App（`app/FontSettings.apk`），`customize.sh` 会尝试 `pm install` 静默安装，失败不影响模块安装；KernelSU 模块卡片的「操作」按钮（`action.sh`）可随时重试。App 图标换成 Material Symbols Rounded 的 `text_fields` 实心字形，并补上 Android 13+ 主题图标所需的 `monochrome` 单色层（桌面会跟随壁纸取色）。

v2.5.4 移除内置 Emoji 套件（iOS / Google / Blobmoji / Facebook，约 146 MB），安装包由 163 MB 降到 25 MB，升级时自动把旧的 Emoji 选择回落为系统默认并清理覆盖文件。新增 `.ttc` / `.otf` 上传：TTC 会按界面语言挑选 SC/TC 字面并抽出单一 face，CFF 轮廓原样保留。顶栏重写为安全区拥有者（`64dp + 状态栏`，滚动只换材质不改变高度/内距/字号，横屏避开刘海）；排版改为分轨缩放——文字跟随系统字级 1:1、图标 70%、间距 45%、容器不变，桌面端自动切换左侧导航栏。本机 WebUI 的 `cgi-bin/exec` 增加命令白名单，只放行模块实际使用的 11 类命令，堵死任意 root 执行。

v2.5.3 适配 Android 17 / ColorOS 17。系统升级后模块原先会沿用升级前备份的 ROM 字体配置来生成 overlay，导致替换字体与新版系统的字体表对不上（表现为字体完全没生效），现在会比较备份与系统实际文件，不一致时重新抓取。Android 17 把 `fonts.xml` 降级为兼容文件，`sans-serif` 改由 `font_fallback.xml` 的单个可变槽位提供，直接改写会让替换后只剩 400 字重、粗体退化为伪粗体，现已自动展开为 `100`–`900` 九档，并补充 `roboto` family 映射。另修正运行期生成的配置文件 SELinux 标签（`adb_data_file` → `system_file`），避免 `system_server` 读取被拒导致整份字体配置加载失败。

v2.5.2 重写 WebUI：移除 Material Web 运行时，改为自行实现的 Material 3 Expressive 渲染层，`app.js` 由 425 KiB 降到 90 KiB，图标字体按实际使用的 27 个图标重建；顶栏改为滚动收起的 large app bar，新增底部弹层、操作超过两个时纵向堆叠的对话框与 Expressive 滑块，触摸目标统一到 48dp。修复图标名不在子集时退化为文字、快速切换标签/返回时被上一段淡出定时器隐藏、英文窄屏横向溢出；新增真机 `live-check`（真实 root 后端）与 `device-check`（设备 busybox httpd 的 MIME/静态资源）与 56 项无头断言。

v2.5.1 修复 WebUI 若干问题：拖拽字族间歇性拖不动（改用触摸事件并阻止滚动接管，去掉卡顿）、拖拽重排成功后偶发白屏、弹窗底部按钮与长文本溢出、最近路径列表不显示路径文字、底栏切换动画方向反转、启动与屏幕更新增加错误兜底。

v2.5.0 将内置默认字体改为可变字体 `NotoSansTC > NotoSansSC > NotoSansJP`（中文）与 `Google Sans Code`（西文），替换原来的 `PingRoundSCVF` / `CaesiumVF`，完整包体积约 `171 MB`；WebUI 重构为 6 屏结构（`字型設定` / `漢字字型` / `拉丁文字型` / `Emoji 設定` / `介紹` / `關於`）并新增底部导航栏（字型 / 介紹 / 關於），配色、动效与组件保持 Material 3 Expressive。

v2.4.0 按 Material 3 Expressive 重写整个 WebUI。前端改为独立源码目录 `webui/`，用 esbuild 打包成单个离线 `app.js`，组件全部来自 Google 官方 Material Web（列表、FAB、下拉、对话框、滑杆、开关、输入框、进度），字体改为本地 `Roboto Flex` 可变字体与按需裁剪的 `Material Symbols Rounded`；页面结构变为 `字型設定` / `中文字型` / `西文字型` 三屏加 `Emoji 設定`、`缺字回退` 两个设置页，中文字型从右滑入、西文字型从左滑入，返回时反向播放（含系统返回手势）；新增 380×220dp 预览面板与「已有字族」exposed dropdown（选项来自字体链真实字体文件与设备字族），列表改为 M3 Expressive 分段样式（72dp 行高、3dp 间隔、28/8dp 圆角），重启 FAB 叠放在「關於」列表组上；配色改为「可取用系统强调色、取不到时回退到文档指定的紫色方案」，浅色/深色跟随系统。上传、删除、拖拽排序、字重/字号滑杆、Emoji 选择等原有功能保持不变，浏览器本地状态改用 IndexedDB 持久化。

v2.3.6 修复删除全部字体后无法恢复系统默认、个别用户重启不开机的问题。此前把所有中英文字体删除后，链为空时生成器仍会回退引用模块自带的默认字体文件（这些文件已随删除一并移除），生成的字型 XML 会指向不存在的文件，部分设备重启时因此卡在开机界面；同时删光字体也并不能真正回到系统默认（配置仍注入内置字体）。现在链为空时生成器原样输出设备原始字族——不引用任何缺失文件，重启后即为系统默认字体，WebUI 的计数处会提示“使用系统默认字体（重启后生效）”。另外修复了模块升级偶发丢失全部上传字体的问题：`customize.sh` 之前只在内置默认字体仍存在时才保留字体链，删除过默认字体的用户（链中只剩 `-N` 槽位文件）升级后上传字体被静默清空，现在只要模块目录里有任何已上传字体都会完整保留。

v2.3.5 修复个别设备安装后 WebUI 显示“KernelSU 连接失败”的问题。根因是安装时 `customize.sh` 未执行（模块文件保持打包时的默认权限），`tools/fontctl.sh` 与 `webroot/cgi-bin/exec` 没有可执行位，WebUI 每次调用都以“Permission denied”失败，同时字体配置备份与 Emoji/字号等设置也没有保留。现在 `service.sh` 开机后自愈：自动恢复关键脚本的可执行位，并在字体配置备份缺失时重新生成，即使安装过程异常也能保证 WebUI 正常连接。如果你的手机出现该症状，安装 v2.3.5 并重启一次即可恢复；已丢失的上传字体和 Emoji 设置需要重新上传。

v2.3.4 修复 v2.3.3 的两个问题，并让 Magisk 不依赖任何第三方应用即可打开 WebUI。KernelSU 官方 WebUI 与 KsuWebUIStandalone、MMRL 一样都从 `mui.kernelsu.org` 加载页面，因此 v2.3.3 按域名判断文件选择器不可用的做法会误伤 KernelSU，导致“添加字体”弹出路径导入对话框而不是系统选择器；现在改为动态探测——点击“添加字体”后先尝试打开系统选择器，只有宿主静默忽略（约 1 秒内没有任何页面可见性/取消/变更信号，典型是 Magisk 上的 KsuWebUIStandalone 或 MMRL）时才回退到路径导入对话框，KernelSU、APatch 原生 WebUI 和浏览器保持一键选择器。模块新增内置本机 WebUI 服务：开机后由 `service.sh` 用 busybox httpd 监听 `127.0.0.1:7125`，任何浏览器打开 `http://127.0.0.1:7125` 即可使用完整功能（页面在缺少 KernelSU bridge 时自动改用 `POST /cgi-bin/exec` 执行 root 命令）；Magisk 用户无需安装 KsuWebUIStandalone 或 MMRL，KernelSU 用户也可以直接在浏览器中操作。

v2.3.3 为可变字体新增字重选项。上传可变字体后，对应卡片会显示 `100`–`900` 的字重滑块（默认 `400`，与原行为一致）；调整后按槽位偏移重写字体 XML 的 `wght` 轴值（原槽位字重 + 设定字重 − 400，钳制在 `100`–`900`），粗细层级保留。此外为没有系统文件选择器的宿主准备了“从路径导入”对话框：粘贴字体绝对路径即可从设备直接读取并复用完整的校验、隔离与分块上传管线；v2.3.3 起初按页面域名切换该对话框，v2.3.4 起改为动态探测并默认保留系统选择器。

v2.3.2 优化上传字体速度：分块从 48 KiB 提高到 80 KiB（base64 编码后仍低于 `execve` 128 KiB 参数上限），并移除逐块动画帧等待；当 WebView 支持 `CompressionStream` 且设备 toybox 提供 `gzip` 时，分块先由浏览器 gzip 压缩、设备端以 `base64 -d | gzip -dc` 解压追加，传输量约减半，典型 20 MB 中文字体的桥接往返次数从约 430 次降到 130 次左右；任一端不支持时自动回退原始 base64 分块。字体隔离的 SFNT 校验和改为就地计算，不再为每个字体表分配对齐拷贝，降低大字体处理的内存峰值。

v2.3.1 修复“缺字回退”开启时，系统兜底字体与用户字体生成同名 `<family>`，导致部分设备默认 `sans-serif` 回退到系统字体、西文字体未生效的问题。现在系统兜底以未命名 `<family>` 追加在链末，用户字体始终优先。

v2.3.0 新增自组 font-family 多字体回退链。中文与西文各自可上传最多 8 个字体，在 WebUI 中拖拽排序，按顺序组成回退链；上传字体缺少的字形自动回退到后续字体。新增“缺字回退”开关，可决定是否在链末追加系统字体作为最终兜底。后端为每个链级字体生成独立的 `<family>`，并保留原字族字重与 `fallbackFor` 关系。

v2.2.7 将西文字号调节改为直接重写西文字体文件的 `head.unitsPerEm`，不再只依赖部分 ROM 可能忽略的字体 XML `size` 属性。上传西文字体和调整滑块都会重新生成缩放后的字体文件，范围为 `20%` 到 `100%`，默认 `100%`。

v2.2.6 将西文字号调节范围改为 `20%` 到 `80%`，默认值改为 `60%`，方便排查和缓解部分西文字体即使 `80%` 仍偏大的情况。

v2.2.5 新增西文字号调节。WebUI 可在 `80%` 到 `110%` 间调整西文字体 XML 的 `size` 属性，默认改为 `90%`，用于缓解部分西文字体字面过大、挤占相邻行导致显示混乱的问题。

v2.2.4 新增精简安装包，移除所有内置 Emoji 字体预设，显著减小下载体积；完整包仍保留全部 Emoji 预设。

v2.2.3 新增持久化 Monet 取色缓存。WebUI 在正文首次绘制前同步应用上次成功读取的系统种子，后台检测到种子相同则不重绘，只有系统取色变化时才更新色板与缓存；页面重新获得焦点或从后台返回时会再次检测，避免启动时先显示默认绿色再跳到系统取色。

v2.2.2 在上传阶段隔离中西文字形映射。导入中文字体时会屏蔽其中的拉丁字母、数字和西文标点映射，导入西文字体时会屏蔽其中的汉字、假名、谚文、注音及 CJK 标点映射；混合字体不再抢占另一个字族。处理过程保留原字形、OpenType 布局表和可变字体轴，并重新计算 SFNT 校验和。

v2.2.1 将模块、源码目录、GitHub 仓库和安装包统一改名为 `font-settings`。KernelSU 模块 ID 同步改为 `font-settings`，安装时会尝试从旧 ID `font_setting_coloros16` 迁移已上传字体、Emoji 选择和字体配置备份。

v2.2.0 在最底部新增“捐赠作者”卡片。点击后进入独立的 MD3 赞助页面，依次显示离线支付宝与微信支付二维码，两种支付方式之间使用分隔线，并在支付区下方显示“token支援”。

v2.1.0 在 WebUI 底部新增 Telegram 群组、QQ 群和关于卡片。Telegram 与 QQ 卡片支持长按复制群组信息；关于卡片打开模块内置、支持三语言与 Monet 主题的 README 页面。

v2.0.0 将模块改为通用动态适配架构。安装时读取设备实际存在的 `/system`、`/system_ext`、`/product` 和 `/vendor` 字体 XML，只改写默认西文字族与中文语言 fallback，并为静态或可变字体重新生成正确的节点。安装程序会验证中西文字族均已识别；不支持的私有配置会中止安装，不会套用其他 ROM 的 XML。

v1.5.0 新增 WebUI 多语言支持。系统语言为 `zh-TW` 时显示符合台湾惯用语的繁体中文；`zh-CN`、`zh-HK` 及其他中文区域显示简体中文；所有非中文系统语言统一回退到 `en-US`。页面标题、操作按钮、状态提示、错误消息、对话框和无障碍标签会一并切换。

v1.4.0 将 Emoji 平铺选项改为符合 MD3 Expressive 的当前值选择行与模态单选列表，并内置 iOS / Apple、Google / Pixel、经典果冻人和 Facebook 四款字体。

v1.3.0 新增 Emoji 设置卡片、自定义 `.ttf/.otf` 上传，以及基于系统字体 XML 和 `/system/fonts` 实际文件的动态目标检测。选择状态、自定义文件和目标记录会在模块更新时保留或重建。

v1.2.1 将字体上传和配置读取的自定义波浪进度条替换为 MDUI 的标准 Material 线性进度条，上传时显示确定进度，读取配置时显示默认不确定进度动画。

v1.2.0 按 Material 3 Expressive 设置页结构重构 WebUI：使用位置固定的 48dp Top App Bar 与文档流大标题；折叠态由 40dp 标题/图标和上下各 4dp 间隙组成，大标题完全没入顶栏后才弹入紧凑标题，顶栏本身不改变高度和位置。连接状态和 Monet 色值使用带前导状态图标的 AssistChip；字体区域改为带 40dp 图标容器的 ListItem-in-Card，并加入可动态更新的 Linear Wavy Progress Indicator。页面只读取系统 Monet 取色，不提供手动配色选择。标题下方提供使用真实 GitHub 头像的作者胶囊，页面底部提供源码仓库卡片；两者均指向 yuzlyn 对应的 GitHub 页面。

v1.1.0 使用系统 Monet 种子生成完整 Material Design 3 色板，支持 Tonal Spot / Neutral 切换，并重构 Surface Container 层级、阴影和紧凑排版。

v1.0.1 修复 KernelSU 3.2.4 新版三参数异步 `ksu.exec` 接口兼容问题，同时保留旧版同步接口回退。v1.0.0 会因提前读取尚未返回的执行结果而显示“KernelSU 连接失败”。

## 兼容范围

- Android：8.0 及以上（API 26+）
- Root：KernelSU 或提供兼容 KernelSU WebUI bridge 与 systemless 模块挂载的实现
- 字体配置：Android 标准 `familyset` / `fonts-modification` XML
- 已实机验证：OPPO PHY110、ColorOS `16.0.7.200(CN01)`、Android 16 / API 36、KernelSU `3.2.4`
- 已使用夹具验证：AOSP 默认 `sans-serif`、CJK TTC 索引、`system_ext` OEM 字族及 `product` locale customization

部分厂商可能使用未公开的字体服务或非标准配置。这类设备若无法识别中西文字族，安装程序会明确中止。刷入前仍应保留可用的 adb root 和 KernelSU 救援手段。

## 安装

1. 在 KernelSU 中停用其他字体替换模块，尤其是 `PixelFonts`、`TPTQ Ping Round SC + Caesium VF` 和 `tptq_and_googlesans`。
2. 在 KernelSU 模块页面安装完整包或精简包；两者不可同时安装。
3. 重启手机，使模块及内置默认字体首次生效。
4. 回到 KernelSU 模块页面，打开本模块的 WebUI。
5. 分别选择中文和西文 TTF（每个角色可添加多个字体，并在卡片内拖拽排序组成回退链），等待进度条完成。
6. 如西文字体偏大，可在“西文字号”滑块中调整比例；范围 `20%` 到 `100%`，默认 `100%`。
7. 上传可变字体后，可在对应卡片下方用“字重”滑块在 `100` 到 `900` 间调节字重，默认 `400`。
8. 在“Emoji 设置”中保持系统默认、选择一个可用内置预设，或上传自定义 `.ttf/.otf`。
9. 点击“重启手机”，重启后使用新字体与 Emoji。

如果 KernelSU 在首次重启前允许打开 WebUI，页面会自动优先访问 `/data/adb/modules_update/font-settings`；重启后会自动回退到活动模块目录。

Magisk 没有原生 WebUI 入口，本模块开机后会在本机 `127.0.0.1:7125` 启动内置 WebUI 服务：直接用手机关联的浏览器打开 `http://127.0.0.1:7125` 即可（页面在缺少 KernelSU bridge 时自动改用 `POST /cgi-bin/exec` 执行 root 命令），也可以继续使用 KsuWebUIStandalone 或 MMRL。在这类未实现文件选择器的宿主里点击“添加字体”，页面探测到系统选择器无响应后会弹出路径导入对话框：先在文件管理器中复制字体路径，再粘贴到对话框（如 `/sdcard/Download/font.ttf`）即可导入。

## 字体要求

- 仅选择扩展名为 `.ttf` 的 SFNT/TrueType 字体。
- 单个文件最大 `512 MB`。
- 中文与西文每个角色最多添加 `8` 个字体，按列表顺序组成回退链；链末是否追加系统字体由“缺字回退”开关控制。
- 中文字体应包含所需的简体和繁体字形；同一个中文文件同时用于 `zh-Hans` 与 `zh-Hant` fallback。
- 西文字体应包含拉丁字母、数字和常用标点。
- 页面会读取 `fvar` 表并识别 `wght` 可变轴。可变字体使用权重轴映射，支持 `100`–`900` 字重调节；静态字体使用 Android 合成权重。
- 页面会在上传前按角色过滤字体的 Unicode `cmap`：中文字体不提供西文映射，西文字体不提供中日韩映射。字体本身包含两类字形也不会跨角色覆盖。
- 页面只验证字体容器和表目录，不保证字体本身无损或字形完整。

## 内置 Emoji 文件

发布包内置以下 Android 兼容的彩色 Emoji SFNT 字体：

```text
font-settings/emoji/
├── ios/AppleColorEmoji.ttf
├── google/NotoColorEmoji.ttf
├── blobmoji/Blobmoji.ttf
└── facebook/Facebook-Emoji.ttf
```

四个文件均已验证为 SFNT，并包含 Android 可用的 `CBDT/CBLC` 彩色字形表。UI 仍会检测文件是否存在，构建损坏时对应项目会显示缺失并禁用。Apple 字体资源及图稿仍归 Apple Inc. 所有，分发前应自行确认使用范围。

字体来源：

- iOS / Apple：`https://github.com/samuelngs/apple-emoji-ttf` 的 `AppleColorEmoji-Linux.ttf` Release 资产。
- Google / Pixel：`https://raw.githubusercontent.com/googlefonts/noto-emoji/main/fonts/NotoColorEmoji.ttf`。
- 经典果冻人：`https://github.com/C1710/blobmoji/releases/latest/download/Blobmoji.ttf`。
- Facebook：`https://github.com/infofintech/typography/raw/main/Facebook-Emoji.ttf`。

模块初始内置 `PingRoundSCVF.ttf` 作为中文字体、`CaesiumVF-Upright.ttf` 作为西文字体，因此安装后即使还未上传自定义文件，字体配置也不会引用缺失文件。

## WebUI

WebUI 是按 Material 3 Expressive 自行实现的独立渲染层，不再依赖 Material Web 运行时：页面与组件由 esbuild 打成单个 `webroot/app.js`（约 90 KiB），字体使用本地 `Roboto Flex`（latin / latin-ext 可变子集）与按实际用到的 27 个图标裁剪的 `Material Symbols Rounded`（约 37 KiB）。所有字体都以 data URI 内联，避免宿主把 `.woff2` 当作 `text/plain` 返回而导致图标或文字失效。

目标是竖屏手机 `412×892dp`，所有颜色都通过 M3 角色引用。浏览器或系统能提供用户强调色时（KernelSU/Android 的 Monet `system_palette`，或用 `?seed=RRGGBB` 显式指定），页面用 Material Color Utilities 的 HCT `SchemeTonalSpot` 生成完整浅色/深色方案；取不到时保留 `styles.css` 中定义的 Purple 备用配色（浅色 `primary #6750A4`，深色 `primary #D2BCFC`）。浅色/深色跟随系统 `prefers-color-scheme`，切换时只更新 token，不重排页面。

页面为三个标签页（`字型` / `介紹` / `關於`）加三个二级页（`漢字字型` / `拉丁文字型` / `Emoji`）。顶栏采用 M3 large app bar 形式：页面标题位于首屏正文（`t-display` / `t-headline`），滚动后标题收进 64dp 顶栏并把背景切换为 `surfaceContainer`。二级页从右侧滑入、返回反向播放（含系统返回手势），使用标准缓动与 450ms 时长；开启“减少动态效果”时降为 1ms。

列表为 M3 Expressive 分段样式：约 68dp 行高、3dp 间隔、组外圆角 28dp 与内侧圆角 8dp，行首是 40dp `secondaryContainer` 圆形图标容器。字型链的每一行带 28dp 序号胶囊、文件名、`#順序 · 大小 · 可变/静态` 说明与拖拽把手；拖拽改用触摸事件并在 `touchmove` 中阻止默认行为，避免被 WebView 的滚动接管。`字型` 页顶部是实时字型链预览（样张 + 漢字/拉丁首字型名）与连接、数量、待重启状态胶囊。

输入组件同样为原生实现：滑块是 16dp 粗轨道与 4×44dp 把手的 Expressive 样式，点击数值胶囊可输入精确值并做范围校验；Emoji 来源等选择使用 28dp 圆角的底部弹层（scrim、Escape 关闭、`aria-selected` 标注当前项）；对话框在操作超过两个时自动纵向堆叠，长文本与长按钮不会溢出。上传时显示线性进度，删除与重启前会弹出确认对话框。

浏览器本地状态（最近导入路径、设备状态缓存、活动记录）保存在 IndexedDB，重新载入后仍在。当 WebUI 由未实现系统文件选择器的宿主承载（如 Magisk 上的 KsuWebUIStandalone 或 MMRL）时，点击“新增字型”与 Emoji“自訂檔案”会先尝试打开系统选择器，宿主约 1 秒内无响应才弹出路径导入对话框：粘贴绝对路径即可从设备读取字体；KernelSU 原生 WebUI 与浏览器保持一键选择器。

v2.5.2 起的安装包即包含上述实现；只改前端时可按下文「只更新 WebUI」替换 `webroot/`，不必重打 zip。

![字型設定](./fontsetting-mobile-menu.png)

![中文字型](./fontsetting-mobile-family.png)

![深色模式](./fontsetting-dark-menu.png)

## 工作原理

- 安装时备份设备原始字体 XML，并记录实际存在的配置路径；更新模块时保留该备份，避免备份到模块自己的 overlay。
- 西文字体映射到系统默认 `sans-serif`、常见 OEM `sys-sans-en` / `op-sans-en`，以及旧 Android 的首个未命名字族。
- 中文字体只映射 `zh` / `yue` 语言 family，包括 `zh-Hans`、`zh-Hant`、`zh-Bopo` 等，不改写日文、韩文、Emoji、数学符号或 serif family。
- 生成器会移除原字体专属的 TTC `index`、PostScript 名称和轴声明；可变字体按原 XML 权重写入 `wght` 轴，静态字体交给 Android 合成权重。
- 回退链的每个字体生成一个独立的 `<family>`（首个保留原 `name`/`lang`，后续级别去掉 `name` 避免命名冲突），按列表顺序排列；开启“缺字回退”时在链末追加原始系统字族。Android 按 `<family>` 顺序做字形回退，因此缺字会依次落到后续字体。链只保留文件实际存在的字体；某个角色的字体全部删除后，生成器原样输出设备原始字族并停止注入该角色的字体（等于恢复系统默认，且不会引用已删除的文件）。
- 西文字号以 `data/western.size` 保存，范围限制为 `20` 到 `100`。WebUI 会通过调整西文字体 `head.unitsPerEm` 生成缩放后的字体文件，生成器也会为小于 `100` 的西文字体节点写入 Android 字体 XML 的 `size` 属性作为兼容补充。
- 可变字体字重以 `data/<role>.weight` 保存，范围 `100` 到 `900`，默认 `400`。生成器为可变字体的每个槽位把 `wght` 轴值改写为“原槽位字重 + 设定字重 − 400”并钳制到 `100`–`900`，静态字体节点不受影响。
- 浏览器以 80 KiB 分块通过 KernelSU root bridge 写入临时文件；两端都支持时使用 gzip 压缩传输（`base64 -d | gzip -dc` 解压追加），否则回退原始 base64 分块。分块大小保证编码后的指令长度低于 `execve` 的 128 KiB 参数上限。
- 路径导入时，页面先经 root bridge 以 `stat` 校验文件并以 `base64` 读回字节，再复用与系统选择器相同的校验、cmap 隔离与分块上传管线。
- `service.sh` 开机后启动内置 WebUI 服务：busybox httpd 只绑定 `127.0.0.1:7125`，根目录为模块 `webroot`；busybox 依次探测 Magisk（`/data/adb/magisk/busybox`）、KernelSU（`/data/adb/ksu/bin/busybox`）与 APatch（`/data/adb/ap/bin/busybox`）位置。启动时还会自愈：恢复 `fontctl.sh`、`fontconfig.sh` 与 `cgi-bin/exec` 的可执行位，并在字体配置备份缺失时重新捕获系统字体 XML。
- 页面通过 `window.ksu` 探测桥接能力：缺少 KernelSU bridge（如用浏览器访问内置服务）时，自动改用 `POST http://127.0.0.1:7125/cgi-bin/exec`，由 busybox httpd 的 CGI 以 root 执行命令并返回“退出码 + 输出”。
- 点击“添加字体”先尝试系统文件选择器；宿主约 1 秒内没有任何页面可见性/取消/变更信号（未实现 `onShowFileChooser`）时才回退到路径导入对话框。
- 上传前由浏览器重建字体的 Unicode `cmap` 并重算 SFNT 校验和；其他字体表和字形数据保持不变。
- 提交时校验最终文件大小，把新字体写入空闲槽位（`FontSetting<Role>-<n>.ttf`）并追加到对应角色的 `data/<role>.list`，再从设备原始备份重新生成所有已识别的字体 XML。
- Emoji 应用时依次读取 Android 字体 XML 中首个未标记 `ignore="true"` 的 `und-Zsye` family，并确认对应文件实际存在于 `/system/fonts`。XML 不可用时回退扫描 `NotoColorEmoji.ttf`、`SamsungColorEmoji.ttf`、`NotoColorEmojiLegacy.ttf` 及其他 Emoji `.ttf/.otf`。
- 检测会跳过 `Flags` 和 `Compat` 字体，避免把主 Emoji 字体错误覆盖到独立旗帜或兼容补充字体。目标文件名保存在 `data/emoji.targets`，选择“保持默认”时只删除本模块记录的覆盖文件。
- 选定字体会复制并重命名为 `system/fonts/<检测到的文件名>`，由 KernelSU OverlayFS/挂载机制在下次启动覆盖系统同名文件。
- 模块更新时，`customize.sh` 会保留此前上传的字体和元数据。
- 页面会扫描已启用模块的字体 XML 和字体文件 overlay 并提示冲突，但不会自动停用或删除其他模块。

## 故障恢复

出现字体缺字、界面方框或无法正常启动时，先在 KernelSU 中停用本模块并重启。adb root 可用时，也可以执行：

```sh
adb shell su -c 'touch /data/adb/modules/font-settings/disable'
adb reboot
```

如果 WebUI 显示“KernelSU 连接失败”，请确认页面是从 KernelSU 模块列表打开，而不是使用普通浏览器直接打开 `index.html`。

如果页面提示字体模块冲突，请停用提示中的模块后重启。`Font Loader` 仅提供字体预加载能力，不挂载字体 XML，因此不被视为冲突模块。

## 项目结构

```text
font-settings/
├── module.prop
├── customize.sh
├── post-fs-data.sh
├── service.sh
├── action.sh
├── config/original/        # 安装时生成的设备原始字体 XML 备份
├── data/                   # 字体链清单 <role>.list、映射数量、Emoji 状态、字号、字重与待重启状态
├── emoji/
│   ├── ios/AppleColorEmoji.ttf
│   ├── google/NotoColorEmoji.ttf
│   ├── blobmoji/Blobmoji.ttf
│   └── facebook/Facebook-Emoji.ttf
├── system/
│   ├── fonts/
│   │   ├── FontSettingChinese.ttf    # 中文字体链（-1/-2... 为追加槽位）
│   │   ├── FontSettingWestern.ttf    # 西文字体链（-1/-2... 为追加槽位）
│   └── <动态生成的设备字体 XML>
├── tools/
│   ├── fontctl.sh          # 状态、上传、提交、删除、排序、替换和 Emoji 切换
│   ├── fontconfig.sh       # 捕获并生成设备字体配置
│   └── fontxml.awk         # family 级 XML 转换器（按回退链生成多个 family）
└── webroot/
    ├── index.html          # 生成的页面外壳（引用 app.js / styles.css / assets/fonts）
    ├── app.js              # esbuild 打包产物：应用 + 自建组件层（约 90 KiB）
    ├── styles.css          # M3 token 层、字体样式、动效与布局
    ├── font-isolation.js  # 中西文 cmap 隔离与 SFNT 重建
    ├── theme-cache.js     # 关于页的 Monet 缓存工具（主界面已改用 webui/src/theme.js）
    ├── about.html          # 内置 README 关于页面
    ├── about.js
    ├── about.css
    ├── donate.html         # 支付宝与微信支付捐赠页面
    ├── donate.css
    ├── assets/
    │   ├── fonts/          # Roboto Flex 与 Material Symbols Rounded 离线子集（图标 27 个）
    │   ├── alipay.jpg
    │   ├── wechat.png
    │   └── yuzlyn-github.png
    ├── cgi-bin/
    │   └── exec            # 内置 WebUI 服务的 root 命令执行端点（POST 命令，返回退出码+输出）
    └── vendor/             # MaterialKolor 色板与许可证（MDUI 仅供 about/donate 页面使用）

webui/                       # 前端源码（构建到 font-settings/webroot）
├── build.mjs                # 生产构建：esbuild 打包 + 资源复制 + 版本注入
├── src/
│   ├── index.html           # 页面外壳模板（__VERSION__ 由构建替换）
│   ├── app.js               # 应用外壳：路由、动效、动作与桥接接线
│   ├── theme.js             # 动态配色（系统强调色 → M3 方案，回退到紫色）
│   ├── bridge.js            # ksu / HTTP 双通道 root 命令桥
│   ├── module-api.js        # fontctl 封装、上传管线、字体校验、设备字族枚举
│   ├── store.js             # IndexedDB 本地状态（预览、路径、缓存、活动记录）
│   ├── ui.js                # 组件层：图标、列表、开关、滑块、对话框、底部弹层、snackbar
│   ├── screens/             # menu / role（汉字·拉丁）/ emoji / about / readme
│   └── assets/fonts/        # 离线字体与其 @font-face 样式表
└── tests/
    ├── harness.mjs          # 静态服务 + mock KernelSU bridge + 状态夹具
    ├── ui-smoke.mjs         # 无头冒烟测试（56 项断言，含配色、版式、a11y 与交互）
    ├── device-check.mjs     # 校验设备 busybox httpd 的 MIME、离线字体与首屏
    ├── live-check.mjs       # 对真机内置服务跑真实数据（不 mock bridge）
    └── screenshots.mjs      # 生成浅色/深色各屏幕截图，便于设计复核

android/                     # 独立 APK 前端（复用已安装模块的 WebUI，需 root + 模块）
├── settings.gradle
├── build.gradle
└── app/
    └── src/main/java/io/github/yuzlyn/fontsettings/
        ├── MainActivity.java   # WebView 宿主、启动自检、文件选择器
        ├── RootBridge.java     # window.ksu.exec 桥（su -c，异步回调）
        └── RootShell.java      # 命令执行与输出上限
```

独立 APK 前端（可选）：安装模块后可直接安装 `android/` 构建的 APK 来管理字体，界面与操作与 KernelSU WebUI 一致；构建方式见 `android/README.md`。

## 构建与验证

安装构建依赖后生成内置字体与离线页面资源，并构建前端：

```powershell
npm.cmd ci --prefix .fontsetting-build --cache .npm-cache
node build-font-setting.mjs       # 内置字体、MaterialKolor 色板与 MDUI 资源
node webui/build.mjs              # 生产构建：打包 WebUI 到 font-settings/webroot
node tests/font-isolation-test.cjs
node tests/upload-transfer-test.cjs
node webui/tests/ui-smoke.mjs     # 无头界面冒烟测试（56 项断言）
```

需要复核视觉时用 `node webui/tests/screenshots.mjs`（输出到 `webui/.screenshots/`，浅色与深色各屏幕）。真机验证分两条：`node webui/tests/live-check.mjs http://127.0.0.1:7125`（先 `adb forward tcp:7125 tcp:7125`）走真实 root bridge 读取状态、字型链并验证返回导航；`node webui/tests/device-check.mjs http://127.0.0.1:7125` 用 mock bridge 校验设备 busybox httpd 实际返回的 MIME、离线字体、图标连字与首屏结构。字体配置转换器夹具测试需要在 Android shell 中运行：

```sh
sh tests/fontconfig-test.sh
```

### 只更新 WebUI（不重打 zip）

KernelSU 从模块 `webroot/` 打开页面，浏览器访问 `127.0.0.1:7125` 时用的是 `service.sh` 同步出来的 `/data/adb/font-settings/webui/` 副本，所以两处都要替换：

```powershell
adb push font-settings\webroot /data/local/tmp/new-webroot
adb shell "su -c 'cp -a /data/adb/modules/font-settings/webroot /data/local/tmp/webroot.bak'"
adb shell "su -c 'cp -af /data/local/tmp/new-webroot/. /data/adb/modules/font-settings/webroot/ && cp -af /data/local/tmp/new-webroot/. /data/adb/font-settings/webui/'"
adb shell "su -c 'chmod 0755 /data/adb/modules/font-settings/webroot/cgi-bin/exec /data/adb/font-settings/webui/cgi-bin/exec'"
```

替换后用 `node webui/tests/live-check.mjs http://127.0.0.1:7125` 确认真实数据链路，正常的备份在 `/data/local/tmp/webroot.bak`。

使用 `package-font-settings.ps1` 分别打包完整版与精简版（内部使用支持 ZIP 的 bsdtar，确保 ZIP 内路径使用 Android 兼容的 `/`）：

```powershell
.\package-font-settings.ps1 -Edition full
.\package-font-settings.ps1 -Edition lite
```

本版本已在 OPPO PHY110（Android 16 / API 36 / KernelSU 3.2.4）实机验证：动态生成的字体配置可解析且 magic mount 生效、无 minikin/font 报错；中英文字体链的添加、删除、排序与缺字回退后端命令均通过；字重偏移、钳制与非法值回退通过 fontconfig 夹具测试，`weight-set` 写入、状态回读与字体配置重生成在设备上验证；“删除全部字体恢复系统默认”用例通过夹具验证（生成结果与原设备配置逐字节一致、零 `FontSetting` 引用），单角色清空另一角色保留的混合场景同样通过，模块升级保留仅含 `-N` 槽位的字体链在设备上实测；内置 WebUI 服务与 `service.sh` 自愈流程在真实“安装异常”现场验证；WebUI 在 412×892dp 视口以 `node webui/tests/ui-smoke.mjs` 验证（图标连字、离线字体、顶栏收起、列表与链结结构、滑杆命令、对话框校验、底部弹层、深浅色 token、快速切换标签、360dp 窄屏无横向溢出、减少动态效果与后退等 56 项断言），并用 `node webui/tests/screenshots.mjs` 生成浅色/深色全部屏幕截图；构建产物已安装到实机，`live-check` 对真实后端读通状态与字型链（无字形字节传输、无页面报错）；所有 shell 脚本通过 `sh -n` 语法检查。

## 许可

本项目（模块脚本、WebUI 与后续 Android App）以 **GNU General Public License v3.0** 发布，完整条款见仓库根目录的 `LICENSE`。分发二进制（模块 zip、APK）时，请同时提供对应源代码（本仓库即可）。

历史版本（本次变更前的提交）仍按当时的 MIT License 授权，不受本次变更影响；如需旧条款，请使用对应 tag。

## 许可与来源

以下第三方组件与素材遵循各自许可证，不受本项目 GPL-3.0 影响：

- 界面组件为按 Material Design 3 规范自行实现，不捆绑第三方组件运行时；`about` 与 `donate` 页面仍使用 MDUI 2.1.5（MIT License，`webroot/vendor/MDUI-LICENSE.txt`）。
- 字体：Roboto Flex 与 Material Symbols Rounded 取自 Google Fonts，Apache License 2.0，已按用到的字符与图标子集化并离线打包在 `webroot/assets/fonts/`。
- 动态色板使用 Google Material Color Utilities 0.3.0，Apache License 2.0 已包含在 `webroot/vendor/MaterialColorUtilities-LICENSE.txt`。
- 动态生成器只使用安装设备自身的 Android 字体配置，不再内置或分发任何特定 ROM 的 XML。
- 使用或分发自定义字体前，请自行确认对应字体授权。
