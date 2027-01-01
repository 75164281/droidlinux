# DroidLinux（v0.0.8）

在 Android 手机 / 平板上运行的 Linux 容器小工具：用 **proot**（免 root）跑各种 Linux 发行版，另外提供一个**实验性**的 chroot 模式（需要已 root 的设备）。开源极客向，不上架应用商店。

- 应用名：**DroidLinux**　包名：**`com.ymd.linux`**　版本：**0.0.8**（versionCode 8）　作者：**YMD**
- 支持：Android 8.0+（minSdk 26），仅 arm64-v8a
- 目标 API：compileSdk 37 / targetSdk 37（Android 17）；proot 从 `nativeLibraryDir`（只读系统目录）执行
- 界面：**原生 Jetpack Compose**，连续曲率圆角 + 液态玻璃磨砂卡片
- 液态玻璃：使用 [Kyant0/AndroidLiquidGlass](https://github.com/Kyant0/AndroidLiquidGlass)（`io.github.kyant0:backdrop:1.0.6` + `shapes:1.2.0`）

## v0.0.8 更新内容

0. 完整源码包（包含 proot / loader / libandroid-shmem / talloc 源码与构建脚本，排除 build/.cxx/.kotlin 等临时产物）与公开的 debug 签名。
1. 终端升级：更小字号；横屏左侧为运行状态栏，键盘默认悬浮缩小；未悬浮时固定左侧分界；状态栏与悬浮键盘共用悬浮开关并支持竖屏悬浮；悬浮键盘任意空白处拖动；终端双指捏合缩放、双指横滑切换终端。
2. 液态玻璃触摸修复：移植官方 DragGestureInspector / DampedDragAnimation / InteractiveHighlight / LiquidSlider，修复滑动与点击冲突。
3. 启动修复：移除 `/usr/bin/env` 依赖，直接注入 guest 环境并提供 PROOT_TMP_DIR / PROOT_LOADER / PROOT_L2S_DIR 等变量；按 rootfs 实际结构自适应选择 shell（含 merged-usr）；升级 proot 说明。
4. 全局缩放（75%/100%/125%/150%/自定义/自动适配）与应用内三档文字大小（不跟随系统字体）。
5. 下载系统：主页直显 Alpine、Debian、Ubuntu、Fedora、openSUSE、Rocky Linux、Manjaro ARM、Deepin、Kali、Arch Linux ARM、Void，共 11 个；「更多」收起不实时加载，点开具体系统才获取版本；版本抽屉纵向滚动（最老→最新）；每系统可配镜像站；断点续传、断线自动重连、不设超时；自动校验（SHA-256）；下载完确认后导入（可取消）；拿不到 ARM64 的条目不提供下载。
6. 终端配色 / 莫奈取色 / 版本列表统一为页内纵向滚动小框。
7. 全局动画统一；主题模式/主题/背景/缩放等改为圆角矩形滑动选择器（文字随滑块实时变色）；自定义渐变 8 个方向 + 动态渐变、2–8 个色标；底部隐形边界统一为较长的一条，无分界线，壁纸连续；顶部边界固定按大标题 + 三行描述计算；卡片默认纯色（透明/磨砂关闭），透明度 0.1s 结算，磨砂按性能 0.5/1/2s 节流。
8. ADB Shell 页面：连接无线调试 / 连接 Shizuku 按钮与状态；子进程设置自动读取当前状态并提供 Android 14+ 开发者选项方案与 Android 13 及以下无线调试 / Shizuku 方案；ADB 命令执行与临时终端，不影响主终端。
9. 后台运行与多终端：退出终端进后台不结束会话；主页运行中卡片标「运行中」、加高、显示内存/CPU%、停止与悬浮窗按钮；悬浮窗支持固定/取消固定、关闭、快速输入、折叠侧边条、双击展开并切换终端；未固定可拖动、拖到侧边自动缩进。
10. 详细日志开关（详细记录运行细节）；所有导出统一到 `Download/DroidLinux/`（`log/`、`terminal_history/`、`backup/`）；备份与恢复支持单个容器完整导出为独立 tar.gz 并随时导入；存储页可清容器、下载缓存、日志；复用已有「高级」区收纳隐藏/进阶设置。
11. 强调色 + 辅助色体系：每个主题可独立设置强调色与辅助色（深浅各一套）；36 组莫奈预设全部配备对比辅助色；大部分界面使用强调色，辅助色用于小按钮（DChip）等小面积点缀；强调色饱和度分级，边缘描线保持低饱和度。

## 签名（公开 debug 签名）

`debug.keystore` 已随源码公开，release 与 debug 构建都使用它：

- 密钥库：`debug.keystore`
- Key alias：`androiddebugkey`
- Store password：`android`
- Key password：`android`
- SHA-256：`9D:E3:7F:C2:AC:56:EF:64:C3:3A:62:27:B4:27:5D:58:71:02:09:C6:74:EA:15:C0:79:07:55:40:C0:E9:33:83`

## v0.0.7 更新内容

1. **导航栏恢复原样**：竖屏底部恢复原来的通栏横排导航栏；横屏时导航栏仍保持横排并固定在左下角（宽 232dp）。底部边界线完全隐形，只保留不可见的裁切边界，页面内容仍不会越过 Dock。
2. **卡片磨砂回退**：撤销 0.0.6 的噪点模拟磨砂与默认关闭，恢复 0.0.5 的真实 Backdrop 磨砂（默认透明度 68%、磨砂 18dp）；旧版 0.0.6 的 1/0 默认值会自动迁移回来。
3. **液态玻璃按钮**：DButton 按 AndroidLiquidGlass 官方 LiquidButton 源码移植（vibrancy + blur(2dp) + lens(12/24dp)、交互高光、按压回弹与弹簧位移），无 Backdrop 的弹窗内自动回退为纯色按钮。
4. **滑块与开关位置固定**：DSlider 修复横竖屏切换后仍使用旧轨道宽度的问题；轨道滑块改为严格贴齐两端（进度 0 贴左、进度 1 贴右，点击位置与滑块中心一致）；DSwitch 同样按固定几何尺寸绘制，横屏/竖屏位置一致。

## v0.0.6 更新内容

1. **Dock 适配与触控修复**：横屏触控失灵通过 `systemGestureExclusion` 避开系统返回手势区修复；导航栏整体缩短（竖屏 232dp 水平居中；小屏横屏 54×192dp 左侧垂直居中；大屏横屏左下角）。竖屏底部新增边界线，页面内容整体裁到线以上。
2. **下载系统与官方版本实时同步**：修复 Ubuntu「最新版」误列未发布完的 27.04 的问题——只列出确实存在 arm64 rootfs 的版本，并优先进度最新的点发布目录；解析指定版本失败不再偷偷回退默认链接；「更多」弹窗底部固定下载按钮，文案随所选版本在「下载最新版 / 下载 XX 版本」间切换，卡片「最新版本」标识始终跟官方同步。
3. **莫奈取色与终端配色**：莫奈预设扩充到 36 组；终端配色改为点击后弹出纵向滚动列表选择，不再用横向滑动或大网格。
4. **虚拟键盘响应式重做**：小屏竖屏回归较高的圆角矩形键帽，大屏/横屏使用方形键帽；QWERTY 三排逐排右移错位，方向键保持倒 T 形；特殊键（Esc/Tab/Caps/Ctrl/Alt/符号）按电脑键盘组织。
5. **新建按钮**：主界面「新建」移到屏幕水平居中靠下（底部边界线之上）。
6. **统一页面标题栏与 FPS**：容器、下载、设置及所有设置子页统一标题 + 副标题与间距；FPS 固定在右上角，标题栏为其留出位置。
7. **底部边界与遮挡修复**：竖屏底部栏上方画一条边界线，关于页开源信息、诊断日志及所有页面只在线以上滚动，不再被 Dock 遮挡。
8. **外观页分段控件与多色标渐变**：跟随系统/浅色/深色、主题一/主题二/自定义、背景模式、渐变方向都改为同一圆角矩形分段控件；自定义主题色独立成框；导出/导入主题改为分段操作；自定义渐变支持 2–8 个色标、4 个方向。
9. **卡片透明/磨砂默认关闭与性能优化**：默认 100% 不透明、0 磨砂；拖动滑块只更新临时预览值并走轻量染色，松手才提交设置；只有壁纸背景且开启透明/磨砂才用真实 Backdrop 模糊，其他背景用半透明染色 + 顶部反光 + 轻量噪点纹理模拟；卡片细粒度读取设置，减少无关重组。
10. **官方液态玻璃控件**：滑块和开关按 AndroidLiquidGlass 官方 `LiquidSlider` / `LiquidToggle` 源码移植（DampedDragAnimation 按压拉伸、透镜、弹簧吸附）。
11. **全功能无级取色器**：所有自定义颜色入口（主题色、渐变色标、卡片色、终端配色）统一为：大面积 HSV 任意取色区 + 彩虹色相渐变条 + 原颜色/新颜色两个色块 + HEX 颜色代码输入（支持 #RRGGBB / #AARRGGBB）。

## 构建

```bash
./gradlew assembleDebug
```

Debug 版使用 debug 签名。构建需要 Android SDK Platform 37 与 Build-Tools 37.0.0、NDK 26。

## 许可说明

本项目主体代码采用 Apache License 2.0，允许他人修改、再分发，包括闭源使用。

但项目包含并链接了 GPL-2.0 的 proot（`third_party/proot` 源码及 `jniLibs` 下的 `libproot*.so`）。因此，任何包含 proot 的完整分发物（如 APK）须整体遵循 GPL-2.0：可以修改，但再分发时必须提供对应源码并保持 GPL-2.0，不得闭源。

`third_party/talloc` 为 LGPL-3.0-or-later。

### License

The main codebase of this project is licensed under the Apache License 2.0, which allows others to modify and redistribute it, including for closed-source use.

However, the project includes and links proot, which is licensed under GPL-2.0 (the source in `third_party/proot` and the `libproot*.so` binaries under `jniLibs`). Therefore, any complete distribution that contains proot (such as the APK) must be licensed as a whole under GPL-2.0: modification is allowed, but redistribution must provide the corresponding source code and remain under GPL-2.0 — it may not be closed source.

`third_party/talloc` is LGPL-3.0-or-later.
