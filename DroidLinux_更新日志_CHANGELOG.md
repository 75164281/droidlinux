# DroidLinux 更新日志 · Changelog

> **说明：这不是 README。** 本文件只记录 DroidLinux 各版本的更新内容，不是项目介绍，也不包含安装、构建或使用教程。
>
> **Note: this is not a README.** This file only records what changed in each DroidLinux release. It is not a project introduction, and contains no installation, build or usage guide.

**语言 / Language：** [简体中文](#简体中文) · [English](#english)

---

## 简体中文

### DroidLinux 0.3.4 更新内容（7 条）

#### 第 1 条 · 简化开屏动画与 Logo 重播

- 启动第一屏只显示图标底色的圆角矩形方框，取消放大铺满全屏的效果。
- 随后白色终端符号以更快、非线性、流畅且带弹性的动画完成一遍。
- 动画播放期间同时预热加载容器信息。
- 点击左上角 Droid Linux 图标徽标、点击关于页的 Droid Linux 图标/版本位置，以及进入并加载关于页时，都会完整播放这套动画。

#### 第 2 条 · 完善英语本地化与英文排版

- 全面排查英文模式下未翻译、中英混杂和生硬直译的地方，统一使用美式英语。
- 终端日志输出也要翻译本地化，包括日志中的数字、单位等表达。
- 完成莫奈取色页面、各类小标题和说明描述的翻译。
- 修复切换到英文后部分选项文字不居中，以及「软件」页分类标题未对齐的问题。
- 完善下载页各发行版介绍翻译，并补充更完整的介绍内容。
- 兼顾后续多语言翻译质量。

#### 第 3 条 · 重做容器放大进入过渡动画

- 优化容器放大进入过渡动画（总时长 500ms）。

#### 第 4 条 · 修复并重新校准键盘布局

- 纠正上下颠倒的回车 L 键。
- 键盘切换按钮移到最右边。
- 修正斜杠键位置。
- 方向键倒 T 布局整体再向左贴近一些。
- 按标准键盘比例重新调整 QWER/ASDF/ZXCV 三行字母键间距。
- 符号键盘的符号名称翻译成英文，并在后续其他语言中同步做按键文案本地化。

#### 第 5 条 · 终端与键盘自定义 + 选区复制粘贴

- 功能栏及其他各类可点击按键均可自定义，不限于标准键盘已有键位。
- 任意字母、数字、符号都可自定义，电脑键盘上有的按键和标准键盘没有的自定义按键或输入都支持。
- 新增并强化终端选区复制粘贴，优化旧版操作手感。
- 不调用安卓系统默认选区样式，改为自研的终端风格操作菜单。

#### 第 6 条 · 修复「设置 → 备份与恢复」打开卡顿

- 排查卡顿原因；如果是在加载数据，则改为页面打开完成后再异步加载。

#### 第 7 条 · 统一所有弹窗样式与动画

- 统一全局弹窗的视觉样式和出现/消失动画规范。
- 包括但不限于：主页面终端右上角三点菜单、下载系统的下载设置编辑弹窗、镜像站弹窗、终端与键盘的按键编辑弹窗、外观中的自定义颜色弹窗。

### DroidLinux 0.3.3 更新内容（7 条）

#### 第 1 条 · 开屏动画触发与首屏闪烁修复

- 刚进入 App 时先只显示背景，页面保持空白，不能先闪出已有容器列表再重播浮入动画。
- 等开屏大 Logo 完成动画并缩小飞到左上角落位后，再执行标题、介绍、容器列表依次浮入的整页浮动动画。
- 开屏中央大 Logo 必须播放完整的图标倒下动画。

#### 第 2 条 · 开屏大 Logo 动画细化

- 背景色最开始是一个小圆点，先向上弹一下，然后流出并铺开。
- 中央浮现白色倒三角形和白色横杠。
- 随后缓慢渐变染色为蓝绿色。
- 整体在放大展示后，一边缩小回原尺寸，一边向左（逆时针）旋转 90°，使用非线性缓动。
- 绿色条纹随之倒下，落地带一点反弹后稳定。
- 整体动效要求非线性、顺滑且有弹性，之后再缩小飞到左上角徽标位置。

#### 第 3 条 · 容器「放大进入」重做

- 重做的是「放大进入」模式，不是全屏淡入淡出。
- 打开时使用匀速线性放大动画，一边放大到全屏，一边让卡片信息慢慢淡出、终端背景慢慢淡入。
- 卡片边缘描边线的加深加重也同步渐变。
- 所有变化必须同步、丝滑连贯；出现任何卡顿或错误刷新都视为不对。
- 退出时同样使用匀速线性动画：终端内容与背景慢慢淡出，卡片信息慢慢淡入，同时缩放回卡片形态，描边渐变恢复。

#### 第 4 条 · 停止容器卡片内确认样式

- 确认卡片的长宽与原容器卡片保持一致，用淡入淡出切换。
- 左侧停止图标外框与卡片左侧发行版图标外框大小一致。
- 按钮文字「确认停止」改为「停止」。
- 左侧图标保留红色；右侧停止按钮不用红色，改用强调色或加强饱和度的强调色。
- 取消或确认后淡入淡出切回原卡片信息。

#### 第 5 条 · 横屏工具栏 / 键盘比例与键盘布局

- 横屏模式下的工具栏 / 键盘栏长宽比例改为与竖屏统一。
- 方向键改成倒梯形布局：上键居中在上，左、下、右键排在下方。
- 回车键延伸出一块，做成 L 形。
- 旁边的斜杠键可调整到右侧配合布局。

#### 第 6 条 · 全部系统改为官方源，清理无官方 rootfs 的系统

- 无论 Deepin 还是其他系统，优先且只使用官方 rootfs / 官方镜像源；官方源没有的系统一律从下载页移除。
- 镜像站只对确实配置了对应镜像的系统生效，其余直连官方源，不再让所有 LXC 系统默认共用同一个不完整镜像。
- Deepin 改用官方 `deepin-community/deepin-rootfs` 的 ARM64 包，版本显示官方版本（如 v1.7.0），不再显示 proot-distro。
- 已核对官方来源，保留：Alpine、Ubuntu、Fedora、Debian（官方 cloud generic arm64 tar.xz）、openSUSE（官方 aarch64 rootfs）、Arch Linux ARM、Void、Manjaro ARM、Deepin、Rocky Linux（官方 Container Base）、CentOS Stream（官方 Container Base）、Oracle Linux（官方 arm64 rootfs）、AlmaLinux（官方提供 LXC/Incus 镜像）、ALT Linux（官方 rootfs-systemd）、Gentoo（官方 stage3 arm64）、openEuler（官方 docker rootfs）、Kali（官方 NetHunter minimal arm64 rootfs）、OpenWrt（官方 armsr armv8 rootfs）。
- 排除：Devuan（官方只有 ISO/live 和板卡镜像，无官方 rootfs tar）、Arch Linux（官方仅支持 x86_64，ARM64 已有 Arch Linux ARM，移除重复项）、BusyBox（官方不提供 rootfs）。
- 保留系统的下载解析全部改到官方索引 / 官方地址；LXC 仅保留官方明确提供或背书的镜像来源，不再用第三方索引补缺；不再保留「暂无可用」。

#### 第 7 条 · 下载系统列表浮入动画范围修复

- 组件浮入动画只作用于列表最前面几个条目。
- 后面的条目自动正常加载并保持完全不透明，不再出现越往下滑越淡的问题。

### DroidLinux 0.3.2 更新内容（7 条）

#### 第 1 条 · 动画设置（设置 → 外观）

- 页面切换可选简单切换或整页组件依次浮动。
- 全局动画速度可自定义。
- 新增「容器打开动画」开关，用于切换放大式进入或全屏淡入淡出。

#### 第 2 条 · 容器进入/返回动画

- 改为跟手、干净利落的系统风格。
- 点击后立刻响应，卡片底色平滑过渡到终端背景，再自然放大到全屏；总时长约 0.35～0.5 秒，用弹簧或减速缓动。
- 返回按相反顺序收回，速度与进入相当，内容、信息栏和工具栏快速依次浮现。

#### 第 3 条 · 图标改版与「竖条倒下」动画

- 绿色下划线改为竖条，贴在蓝色 `>` 右侧并与它中心齐平。
- 竖条以线性动画倒下，落地轻微反弹，最终变成现在的绿色横条，恢复现有图标。
- 进入「关于」页面或每次点击左上角小图标时播放一次。

#### 第 4 条 · 竖屏终端工具栏/键盘加宽

- 放大到左右边距与下方信息栏对齐。
- 信息栏展开时最顶部与工具栏最顶部重合。

#### 第 5 条 · 终端设置面板局部预览

- 横屏只占左半屏，左右间距与信息栏、工具栏一致。
- 竖屏左右对齐信息栏与工具栏，上边对齐工具栏顶部、下边对齐信息栏底部。
- 两者都保持滚动容器，方便预览。

#### 第 6 条 · 停止容器卡片内确认

- 不弹对话框。
- 容器卡片用淡入淡出切换成是否退出的警告确认界面，确认或取消后再淡入淡回原来的容器信息。

#### 第 7 条 · 全局语言设置

- 新增语言选项，目前仅中文和美式英语两种，英文按美式英语翻译。

### DroidLinux 0.3.0 更新内容（11 条）

#### 第 1 条 · 设置页修正

- 设置主页及「外观」「终端与键盘」等所有二级页的返回箭头，中心点与同一行标题文字中心严格对齐。
- 改进「全局缩放」的效果和设置方式。
- 「主题色描边」从「外观」移出，不再在外观页显示，改放到「高级」设置。

#### 第 2 条 · 终端配色与字体自定义

- 终端主题配色支持自定义，界面复用设置里主题配色那套，但与系统主题互相独立。
- 支持导入自己的字体文件，做格式校验和加载失败回退，确保字符网格、宽字符对齐正常。
- 支持自定义终端配色、光标色等细节。

#### 第 3 条 · 主界面卡片转场动画

- 进入终端：先快后慢的非线性曲线（Emphasized decelerate 风格）。
- 退出返回主界面：先慢后快的非线性曲线（Emphasized accelerate 风格）。
- 在现有动画时长基础上整体等比例放慢，让扩散、变色过程看得更清楚。

#### 第 4 条 · 移除 material-icons-extended 依赖

- 当前用到的 30 个图标改成自绘矢量路径或 vector drawable，删除该依赖以减小 APK 体积。
- 保持现有图标形状和视觉风格。
- 不启用 R8、资源混淆和资源压缩，其他构建配置不动。

#### 第 5 条 · 强调色为纯白（无彩色）时偏红的算法修复

- 修复配色推导：不再把白色当成 0° 红色并把饱和度抬到 0.30。
- 保留「同一色相、不同层级不同饱和度」的原则，选白色时各层级得到不同深浅的灰白，不带红色相。

#### 第 6 条 · 软件下载列表静默安装

- 自动识别各发行版的包管理器与包格式（APT/.deb、DNF/.rpm、Pacman、Zypper、APK 等），确认容器内对应命令是否存在。
- 不支持的软件明确显示「当前系统不支持」。
- 对应关系查资料整理，可写成内置表或在线清单。
- 静默安装目标容器只允许选择当前正在运行的容器。

#### 第 7 条 · 开屏动画

- 启动时显示应用图标放大动画。
- 图标中的蓝色、绿色终端图案通过动画丝滑地过渡、演变成界面组件，过渡方式由我设计，要求连贯自然。

#### 第 8 条 · 官方壁纸库

- 「设置 → 背景」里，只有背景模式滑块滑到「壁纸」时，下方才出现壁纸库收纳框，样式与配色取色、终端配色、下载页版本选择等收纳框一致。
- 默认展示两张内置官方壁纸（深色流体丝带、黑银液态曲面），横向小缩略图排列，可点选。
- 默认使用有质感的那张壁纸，默认开启模糊，模糊值 11。
- 删除「调色」滑块，改为「饱和」滑块；透明改为完整 0～100 范围。
- 饱和、模糊、透明都显示具体数值，可点击自定义。
- 三者都不实时计算，参数停稳后算好缓存再应用，避免掉帧。
- 卡片透明度默认值改为 48%。

#### 第 9 条 · 诊断日志改进

- 每次进入 App 算一段新日志，按会话分别保存。
- 「导出」弹窗选择导出哪些日志，支持单选或全选；「清空」弹窗可选当前、选中的几段或全选。
- 下方放收纳抽屉，在应用内读取之前的日志，样式与莫奈取色、终端配色、下载系统信息等抽屉一致。
- 「导出」「清空」右侧空白区域放「日志保留次数」，可自定义次数或无限。
- 高级模式里的详细运行日志实时刷新，内容更详细。

#### 第 10 条 · 主页容器大小占用改为缓存

- 每个容器的大小占用不实时计算，用缓存。
- 只在退出容器或下载软件时重新计算。

#### 第 11 条 · 终端复制粘贴选取与历史记录

- 增强终端文本选取、复制、粘贴能力。
- 从这个版本起，每次打开终端运行的完整内容都记录，按容器分开保存。
- 在终端里双指从上往下滑，弹出该容器所有历史记录查看界面。

### DroidLinux 0.2.3 更新内容（3 条）

#### 第 1 条 · 终端竖屏信息栏动画与箭头

- 竖屏展开或收纳信息栏时，上方工具栏或键盘栏先淡出消失，随后信息栏再展开或收纳，让两段动作衔接，消除卡顿感。
- 修正箭头路径不对称问题：最左侧退出箭头与右侧展开、收纳箭头改为完全对称的小号线性箭头，旋转成向上、向左后粗细、长度和角度都一致，颜色跟随强调色。

#### 第 2 条 · 横屏布局微调

- 横屏固定的工具栏或键盘栏继续缩小，仍固定在左下角。
- 缩小后，上方信息栏的左右边距和宽度与工具栏保持一致，左右边缘对齐。
- 工具栏或键盘栏未悬浮时，展开的信息栏底部有明确边界，停在工具栏上边缘上方一点点，不再一直延伸到底并与其重叠。
- 工具栏或键盘栏悬浮时，信息栏延伸到页面底部边距。
- 横屏下信息栏默认展开。
- 右侧终端显示区域再向左靠一点，但不越过左侧信息栏的边界。

#### 第 3 条 · 容器卡片进入终端的展开动画

- 卡片连同圆角、主题色描边线从原位置一起放大扩散到屏幕四边，扩散过程中底色渐变为终端背景色，描边线铺满全屏后淡出消失。
- 尽可能复刻手机从桌面打开 App 的缩放转场观感，退出时反向收回。
- 横屏下同样适用。

### DroidLinux 0.2.2 更新内容（3 条）

#### 第 1 条 · 终端布局、切换与信息栏

- 竖屏尺寸比例统一：固定在底部的工具栏切换到键盘栏时，整体尺寸和长宽比保持一致，达到和悬浮模式相同的效果，不能变形。
- 无级切换：工具栏和键盘栏切换时原地过渡，不复位、不跳动，位置和尺寸连续。
- 切换动画稳定：键盘栏切换动画不能时有时无。
- 悬浮位置永不复位：悬浮模式下，工具栏或键盘栏无论如何切换，位置都不复位，除非手动拖动。
- 竖屏收纳态：底部那行保持现有内容，只把内存标签换成 FPS；展开时这一行留在原位不动，CPU、内存圆环和日志等内容显示在它上方。
- 横屏收纳态：最上面默认一行显示容器名字和 FPS，外观与竖屏收纳态一致，方向相反。
- 箭头统一：最左侧退出箭头和右侧展开或收纳箭头统一为同款小号箭头，大小、线条粗细一致，颜色跟随强调色。
- 横屏展开：展开内容显示在顶部那行下方，展开不会自动顶掉工具栏，两者可以重叠。
- 横屏悬浮联动：横屏下工具栏或键盘栏切到悬浮模式时，左侧信息栏自动扩散到整个左半屏，左右宽度不变、高度铺满，带扩散动画。
- 展开与收纳动画：横屏和竖屏的信息栏展开、收纳都要有动画。
- 横屏工具栏区域缩小：固定在左下的工具栏或键盘栏整体缩小，仍在左下角位置。
- 信息栏对齐与延伸：上方信息栏左右边距与缩小后的工具栏对齐，高度向下延伸一点。

#### 第 2 条 · 终端打开时的触摸穿透

- 终端打开后，有时会点到下层主界面的按钮，误开其他终端等。
- 处理方式：把终端当作独立界面拦截全部输入，不再响应下层按钮；不新建 Activity，作为覆盖主界面的独立层处理。

#### 第 3 条 · 主界面进入终端的转场

- 点击容器卡片进入终端时，卡片带着圆角从原位置放大，边缘扩散到屏幕四边，无缝过渡到全屏终端；退出时反向缩回卡片。
- 采用非线性的动画曲线，手感顺滑连贯。

### DroidLinux 0.2.1 更新内容

- 修复工具栏尺寸错误的问题。

### DroidLinux 0.2.0 更新内容（11 条）

#### 第 1 条 · 下载系统、版本选择与推荐置顶

- 重绘下载页系统图标，保持现有风格，优先采用官方 logo，主色与背景使用饱和度更低、更协调的配色；Fedora、Ubuntu 等效果好的图标继续保留。
- 修正 Rocky Linux 图标不正确的问题。
- 修复 Manjaro ARM logo 右半边显示不出来的问题。
- 将「下载最新版」的液态玻璃按钮样式复用到版本选择展开按钮上。
- 版本选择展开后，每个小版本不再重复显示发行版图标，左侧改为显示与图标主色对应的颜色圆点/色块，更简约。
- 确认各系统版本列表从最新到最老的全部版本都能完整读取。
- 全应用所有 MB 容量统一按 MiB（1024×1024 字节）计算，界面只标一个字母 M（如 788 M），不显示 MB/MiB 等详细单位。
- 将 Fedora、Deepin、Ubuntu 全部设为置顶推荐。

#### 第 2 条 · 滚动选择框边界滚动

- 所有可展开的滚动选择框/滚动容器（包括莫奈取色、终端键盘颜色等），在框内滑到顶部或底部后，继续滑动不能带动外层页面滚动。

#### 第 3 条 · 悬浮窗

- 打开悬浮窗时，只能绑定当前正在运行的那个容器/终端会话，不能打开或切换到其他容器。
- 悬浮窗四周可调节大小，但增加尺寸上限和下限，不能无限放大。
- 悬浮窗内终端字号再缩小一些。
- 底部「快速输入命令」和「发送」区域占用过大，需要缩小。
- 顶部固定按钮也一起缩小。
- 顶部「关闭」按钮移到最左边。
- 顶部新增「全屏」按钮，点击后回到全屏终端样式。
- 只有拖动状态下，悬浮窗接触屏幕最左侧或最右侧边缘并停留 3 秒，才收进侧边悬浮区；非拖动状态接触边缘不触发。
- 收起后点一下即可展开，不需要额外操作。
- 多个悬浮窗运行时：点一下展开第一个，再点一下切换到第二个，再点一下切换到第三个……到最后一个或没有下一个后再点一下回到第一个；始终只有当前悬浮窗展开，其余保持收纳状态。

#### 第 4 条 · 终端布局、工具栏、键盘栏与闪退修复

- 横屏状态下，上方信息栏与下方工具栏可以同时共存。
- 横屏默认（非悬浮模式）下，底部工具栏整体缩小一点，左右与上方信息栏对齐。
- 但工具栏那 7 个按钮不能跟着缩小，要保持原有大小，参考悬浮模式里做得好的样式。
- 横屏下，上方信息栏默认展开；展开后的高度延伸到几乎贴着下方工具栏，左右与工具栏对齐。
- 终端实时日志改为按可用高度显示：能显示多少行就显示多少行。
- 模拟电脑键盘与工具栏整体大小一致，长、宽都相等。
- 工具栏与电脑键盘之间采用无缝/无极切换：点键盘后在原位置以相同大小出现，不发生尺寸或位置跳变。
- 不再强求电脑键盘按键为宽高相等的正方形，可适当加高，使整个键盘缩放匹配工具栏缩放，最终整体长宽相等。
- 竖屏模式下，信息栏展开后的高度对齐到原工具栏最上面那条线。
- 收起信息栏时，工具栏要自动打开，而不是隐藏。
- 无论在竖屏还是横屏模式下，当工具栏或已切换为电脑键盘模式的工具栏处于悬浮状态时，下方默认展开；且展开/收起都不影响上方工具栏或电脑键盘模式切换区域。
- 修复竖屏模式下点击展开底部工具栏时的闪退。
- 修复竖屏模式下多次展开/收起工具栏或切换到键盘栏时的闪退；复现路径包括但不限于：任意退出终端再进入、任意切换横屏/竖屏、任意点击键盘栏与工具栏切换按钮、展开或收起信息栏；最后一步只要点一下信息栏的展开或收起就会直接闪退。需重点排查信息栏展开/收起的布局与状态更新逻辑。
- 术语统一：
  - 信息栏：显示运行状态、可展开/收起的那一栏。
  - 工具栏：底部显示工具按钮、设置、隐藏等的那一栏，不再叫「键盘栏」。
  - 工具栏切换到模拟电脑键盘模式后，可称为「键盘栏」。

#### 第 5 条 · 软件市场

- 在「软件」页面做一个软件市场，默认提供较多软件，并能在大部分不同发行版/版本之间自动匹配可安装的软件。
- 增加「静默安装」：点击后读取软件包并在后台安装，不一定是终端指令（具体机制后续确认）。
- 初期优先提供纯终端软件：编译器、终端游戏、小工具等；当前图形界面还不能用。
- 如果列出带图形界面的软件，必须明确标注「当前版本暂无图形界面，无法运行」。

#### 第 6 条 · 二级界面返回按钮与标题栏统一

- 所有二级界面的返回按钮统一为设置里那种「<」小于号样式。
- 修正各二级页面（设置里的外观、终端与键盘等）返回「<」不对齐的问题。
- 统一各二级页面标题栏的居中方式与字体粗细。
- 从终端返回主页面时的返回按钮也一并统一为同款「<」样式，并对齐、统一标题栏粗细。

#### 第 7 条 · 外观卡片与颜色选择界面

- 外观卡片删除「纯色模式」。
- 外观卡片删除「磨砂度」。
- 只保留「透明度」设置。
- 所有选颜色的界面，「取消」和「使用这个颜色」按钮目前要滑动才能看见，调整为：
  - 删除这两个按钮，改为点击屏幕外自动保存当前颜色；或
  - 把按钮放在显眼位置，通过缩放 UI 等方式保证不超出卡片范围、直接能点到。
- 兼容手机系统字体过大的情况，专门做适配。

#### 第 8 条 · 终端样式与历史

- 终端现有的 4 行配色/预设可以删掉或任意增删。
- 增加「恢复默认」，点击后恢复默认样式。
- 终端配色预设再增加几个莫奈取色风格的配色，总数增加到 10 个左右。
- 终端历史导出支持选择是哪个容器内的终端历史。
- 容器再次启动后，之前历史显示消失但实际仍可通过上键调出；新增「两指在终端上向下滑动」找回上一次会话历史的功能。

#### 第 9 条 · 主页面容器信息统一两行

- 主页每个容器的信息说明（如「Fedora · 45 · DNF · 788 M」这种系统/版本/包管理器/大小信息）统一改为两行显示，避免 Deepin 因放不下被迫换行、其他容器一行导致不统一。

#### 第 10 条 · 响应式导航栏

- 只有在手机横屏情况下，主页才把导航栏放到左侧。
- 平板、折叠屏或大屏设备即使横屏，也依然使用底部导航栏。
- 手机横屏的左侧导航栏继续使用液态玻璃库，但去掉滑块/滑动指示动画，只保留选中功能。

#### 第 11 条 · 终端进出动画

- 点击容器进入终端时，容器卡片/边框以流畅动画放大过渡到全屏（类似手机 App 打开动画）。
- 退出终端时反向缩小回到原位置。
- 动画优化为更明显的非线性缓动，更连贯、更优美，并在现有基础上稍微放慢一点。

### DroidLinux 0.1.2 更新内容

- 修复 Fedora 等容器无法启动的问题，并自动识别容器 rootfs 自动修复。

### DroidLinux 0.1.1 更新内容

- 修复所有容器系统无法启动、报错 139（SIGSEGV）的问题。

### DroidLinux 0.1.0 更新内容（11 条）

#### 第 1 条 · 所有发行版无法启动（最高优先级）

- 现象：Ubuntu、Fedora、Alpine 等全部立即报错退出，提示 `CANNOT LINK EXECUTABLE .../libproot.so: library "libtalloc.so" not found`。
- 原因：0.0.9 重新编译 `libproot.so` 时丢失了原有的 `DT_RUNPATH = $ORIGIN`。Android 从应用 native 目录直接执行 `libproot.so` 时不会自动搜索同目录，因而找不到 `libtalloc.so`、`libandroid_shmem.so`；同时清空 `DT_FLAGS_1` 只消除了警告，没有补回 RUNPATH。
- 修复方案：重新编译或使用 `patchelf` 恢复 `$ORIGIN` RUNPATH；`DT_FLAGS_1` 只去掉不支持的 `DF_1_ORIGIN` 位、保留 `PIE | NOW`；增加打包前 ELF/依赖库自动校验；真机至少验证 Ubuntu、Fedora、Alpine 能启动并执行命令。

#### 第 2 条 · 关于界面布局对齐、顶部改版与返回箭头样式

- 下方板块统一左右边界、宽度和水平边距，直接对齐；只保留 GitHub 仓库等必要板块。
- 顶部改为左右两个完全相等的圆角矩形（等宽、等高、中间留间隔），整体高度再拉长一些。
- 左侧：上方居中放终端图标，下方居中两行文字——第一行「应用名 + 版本」，第二行「编译日期时间 + 作者」。
- 右侧：改为应用/项目介绍文字，不再放检查更新和 GitHub 按钮。
- 下方 GitHub 仓库卡不写 Releases，直接提示「觉得好用的话，点一个 Star 就行了」。
- 删除自动更新：关于页不再显示检查更新/安装更新入口与状态，启动时的自动检测也一并取消。
- 返回箭头：所有子页面（设置、外观、终端与键盘等）标题左侧改为只有两条边的「<」符号，与标题垂直居中对齐。

#### 第 3 条 · 子进程设置测试简化

- 取消真实子进程探测，子进程设置页面直接显示「无法测试」。
- 仅 Android 14 及以上检测系统开发者选项的 Intent 能否打开。
- 能打开则提供跳转入口；打不开或版本低于 Android 14 就不显示测试与入口。
- 状态区如实列出系统开发者选项能否打开、是否支持测试，不支持按不可用处理。

#### 第 4 条 · 备份与恢复新增主题备份

- 在「备份与恢复」中增加「主题备份」，支持主题导出与导入。
- 复用「外观 → 主题文件」现有的逻辑、文件格式、提示和兼容性。
- 与容器备份、恢复等入口并列展示。

#### 第 5 条 · 自定义数值输入、滑块选项卡统一与滑块穿模修复

- 透明度、磨砂度、全局缩放与文字大小、终端与键盘字号等带「自定义」的选项，支持选中后手动输入精确数值（保留现有范围与单位）。
- 终端设置的历史行数（无限 / 1000 / 2000 / 5000 / 10000 行）取消横滑 DChip，改成主题设置那种滑块选项卡。
- 「终端与键盘」的光标样式（方块 / 竖线 / 下划线）及其他零散选项也统一成滑块选项卡。
- 每个选项文字必须在自己分段的水平、垂直正中心，选中时与滑块中心对齐。
- 修复滑块最右端穿模：滑块不超出滑块栏内边界，按内容区宽度计算位移并保持统一内边距，两端都不越界、不被裁切。

#### 第 6 条 · 穿模修复：适配系统状态栏 / 底部导航栏

- 排查 0.0.9 改动的 Edge-to-Edge、decorFitsSystemWindows、主题窗口属性等，找回被忽略的系统栏安全区。
- 使用 `WindowInsets` / `WindowInsetsCompat` 读取状态栏、底部导航栏（手势条/三键栏）与输入法占用区域。
- 顶部避开状态栏及挖孔区域，底部避开导航栏，横屏同时处理左右 insets。
- 终端、普通页面、弹窗、悬浮键盘和悬浮面板统一适配，不再压到系统栏上。

#### 第 7 条 · 横屏终端信息栏与真实资源占用

- 横屏终端菜单栏（工具栏/按键栏）再缩小一点，不能比 0.0.9 变大。
- 横屏信息栏默认展开，展开高度不超过工具栏范围，左右宽度与工具栏严格对齐。
- 实时日志只实时显示 1 条最新日志，支持上下滚动查看历史。
- 信息面板增加内存占用圆环、CPU 占用圆环，并显示字号、终端实时大小（列×行）等。
- 资源统计按容器对应子进程汇总内存与 CPU，每 1 秒刷新一次。
- 固定工具栏与电脑键盘保持等尺寸。
- 悬浮顶栏左上角改为直接切换「工具栏 / 电脑键盘」的按钮，不再用选项选中。
- 右侧保留锁定，删除停靠功能及按钮。
- 调节大小控件（- / 百分比 / +）放顶栏正中间。
- 顶栏不做滚动栏，改为固定栏；按钮风格与下方工具栏/键盘按钮一致。
- 小屏设备竖屏/横屏的键帽改成横向更长，不做等宽高正方形；只有大屏或悬浮模式使用等宽高键帽。
- 悬浮模式顶栏控件随窗口尺寸缩放，下方键盘按键同样按比例放大/缩小，整体键盘比例再小一点。
- 锁定后不显示「已锁定」文字，只保留按钮状态。
- 横屏悬浮模式信息栏适当加宽，只显示系统名称、当前状态、终端大小、内存圆环、CPU 圆环；不显示设置和日志。

#### 第 8 条 · 横屏导航栏移至左侧与标题栏留白压缩

- 横屏导航栏从底部移到屏幕左侧竖排，右侧大片区域用于内容。
- 横屏顶部标题栏沿用现有设计，只留少量顶部间距，不多留两行空白，也不紧贴屏幕顶端，最大化内容空间。
- 先查液态玻璃仓库有无竖向导航栏预设：有就直接用；没有就把 5 个图标旋转 90° 竖排并映射横向滑动状态，重点验证滑动交互避免 bug。

#### 第 9 条 · 全局缩放上限、自定义实时生效与滑块跟手修复

- 全局缩放最高限制为 150%，取消 200%，自定义范围上限同步收紧到 150%。
- 自定义全局缩放改为拖动过程中实时生效，不等松手。
- 排查透明度、磨砂度等滑块不跟手问题：重新核对液态玻璃仓库官方 `LiquidSlider` / `DampedDragAnimation` / 拖动手势的接入方式，修正漏用或误用，让滑块紧跟手指。

#### 第 10 条 · 终端字号变化时立即重排终端尺寸

- 更改字号后立即按新字符宽高重新计算行列数，刷新字符间距、终端网格与现有输出内容，不能等下一次视图尺寸变化。
- 行为对齐 Ubuntu 桌面终端调整窗口/字体时的即时重排，行列数、光标位置、滚动内容同步正确更新。
- 同步刷新状态栏里的实时「列×行」以及 PTY 窗口尺寸。

#### 第 11 条 · 下载系统的版本选择抽屉 UI 统一

- 以「终端设置 → 配色方案」和「外观 → 莫奈取色」抽屉为样板，统一「下载系统 → 版本选择」的展开交互与视觉（容器、标题栏、箭头、选中行、间距、圆角、动画、滚动隔离）。
- 修正 0.0.9 照搬时的 UI 差错：版本行布局、MB 文字排布、最新/选中标记、内外边距、圆角与动画。
- 展开时的高亮/加色作用在整个系统卡片，不只给「版本选择」按钮那小框加色；「更多系统」卡片同理。
- 为所有「暂无可用的」系统查找官网、镜像站及 Proot Distro 的 rootfs 来源，寻找可用的 arm64/最小容器镜像。
- 全网都找不到可用下载源的系统直接从下载系统移除，不保留在推荐或更多系统。
- 「更多系统」中有有效下载链接的全部移入「推荐」；无链接的删除，不保留空占位。
- 对找到有效下载源并保留下来的系统，补齐卡片左侧对应的发行版图标。

### DroidLinux 0.0.9 更新内容（11 条）

#### 第 1 条 · 动画补全（指定抽屉统一为莫奈配色展开动画）

- 补齐目前缺失的过渡动画，包括打开容器并进入终端、设置界面各子项切换、打开终端取色抽屉等。
- 莫奈取色已有动画，终端取色没有；为终端取色补齐与莫奈取色一致的动画，并用同样的展开动画。
- 只有「更多系统」展开、下载系统旁的版本展开、终端取色展开这三处统一为莫奈配色的展开动画；不把其他抽屉也统一成莫奈配色动画。
- 除上述外，所有会改变状态的地方都尽量补上动画，包括但不限于：打开容器、关闭容器；切换容器内工具栏与键盘；信息栏展开与关闭；大页面切换；设置内小页面切换；主题切换过渡等。

#### 第 2 条 · 抽屉样式与交互统一

- 终端取色抽屉和选项与莫奈取色抽屉外观不一致，统一为同一套样式。
- 「更多系统」展开、下载系统旁版本展开、终端取色展开三者，在布局和交互上全部统一为同一套展开与弹出抽屉交互；终端取色也应像莫奈取色一样作为弹出式、与界面相关联的抽屉呈现。
- 隔离抽屉内列表的嵌套滚动：滑到底后，不能继续带着外层页面滚动。

#### 第 3 条 · 悬浮窗修复

- 右上角「×」只关闭悬浮窗，不结束后台正在运行的系统会话；当前它会直接关闭系统，需要修正。
- 悬浮窗支持在四个角或边缘用手势拖动调整大小。
- 收缩到侧边的折叠条应更窄，不显示文字，只用一条线表示运行中状态。
- 悬浮窗内字号缩到几乎最小。

#### 第 4 条 · Fedora 启动修复

- 解决 Fedora 45 启动失败：
- WARNING: linker: Warning: ".../lib/arm64/libproot.so" has unsupported flags 0x8000081 (ignoring unsupported flags)
- proot error: '/bin/bash' not found (root = .../rootfs, cwd = /root, $PATH=(null))
- fatal error: see 'libproot.so --help'
- [会话已结束，退出码 1]

#### 第 5 条 · 下载系统页面与镜像站改造

- 卡片按钮位置对调：左边「下载最新版」，右边「版本选择」并带向下展开符号。
- 展开版本列表后每项显示该版本大小（MB）。
- 版本排序改为最新版在最上面、最老版在最下面，并核实实际读取到的顺序确实是从新到旧。
- 「更多」里的系统不设置镜像站。
- 读不到链接或版本的系统不能下载，并从列表中删除；只保留能读取到链接和版本的系统，其余系统可通过本地导入。
- 下载设置取消逐系统镜像站输入框，改成「镜像站」总开关：开启时默认使用镜像站，关闭时默认使用原版；没有镜像站的系统不受影响。
- 下方新增「编辑镜像站」按钮，点开后可编辑镜像站，主要针对下载主页推荐的几个系统；同时自行查找可用镜像站并填入默认值。

#### 第 6 条 · ADB Shell「当前状态自动读取」改为本机实测

- 不再用现有读取方式，也不能用 ADB 检测，因为未连接 ADB 时检测不出来。
- 改为在本机新建几十个子进程，等待一段时间后观察是否被杀，以此实际判断子进程限制状态。
- 如系统有对应的系统调用接口或 API，也查看并采用可行方案。

#### 第 7 条 · 终端改造

- 底部状态栏只保留：是否正在运行、容器名字、内存；不写帧率，原来帧率的位置改为内存。
- 右侧移除「悬浮」、设置、日志开关，改成向上的三角形展开符号。
- 点击向上展开时，下方功能栏或屏幕键盘自动隐藏；如果键盘处于悬浮状态，可以与展开面板共存。
- 隐藏后，底部状态栏向上扩大到原工具栏顶部附近的位置，面板内显示内存、CPU 占用率等详细运行信息，以及一个可滚动查看的小型实时日志框。
- 横屏固定分左右两半：信息栏直接放在左半边上半部分，不占下方工具栏；若打开屏幕键盘，或工具栏、键盘悬浮，则自动收成左侧一长条，显示当前运行系统和简要信息，下方同样保留展开入口；终端内容布局自动让出空间，不与信息栏重叠。
- 信息栏实时显示终端大小，也就是行列数或尺寸；展开与收纳时都显示；收纳状态不显示内存和 FPS，只保留运行系统、简要状态和终端大小等信息。
- 双指缩小可缩得更小，放大上限保持不变；每次缩放实时同步终端设置里的字号。
- 每次缩放后重新计算当前半边区域能容纳多少列 × 多少行，并实时显示该行列尺寸。
- 横屏下工具栏和键盘再缩小一点，并且两者的长宽或占用范围保持一致。
- 工具栏也支持悬浮，悬浮时是独立悬浮窗口，窗口内可实时切换「工具栏」或「电脑键盘」。
- 双指手势：必须有明显张开或捏合动作才触发缩放；双指上滑用于查看之前的内容；双指左滑或右滑切换终端，没有其他终端时不触发切换。
- 左右滑切换需在屏幕左右各划定一个固定像素范围的触发区，且只在屏幕上半部分或上 1/3 区域触发，避免误触。

#### 第 8 条 · 底部导航栏扩展为 5 个页面

- 在「容器」和「下载」之间新增「桌面」页面，导航顺序为：容器 → 桌面 → 下载 → …（共 5 项）。
- 打开「桌面」页面直接显示占位符，提示计划支持 Wayland 图形界面功能，暂时无法使用。

#### 第 9 条 · 包安装与 coreutils 安全校验修复

- 解决 Ubuntu 26.1 安装 fastfetch 时的 Security violation: Requested utility 'rm' does not match executable name: /usr/bin/coreutils 、 rm command for cleanup subprocess failed with exit status 1 ，导致 dpkg 解包失败及 fastfetch: command not found 。
- 同时解决启动 shell 时的同类错误：Security violation: Requested utility 'dircolors' does not match executable name: /usr/bin/coreutils 。
- 排查 debconf 无法初始化 Dialog、Readline 前端（缺少 Term/ReadLine.pm ）并回退 Teletype 的警告。
- 处理启动时的 linker 警告：libproot.so has unsupported flags DT_FLAGS_1 0x8000081 (ignoring unsupported flags) 。
- 目标：dpkg 与 apt 在调用 rm 等 coreutils 工具时正常执行，不再触发 proot 安全校验错误。

#### 第 10 条 · 界面布局调整

- 标题下方描述区域只预留两行小字描述的高度，按同字号两行计算。
- 所有界面的标题与描述整体向下沉，顶部多留空白，下沉幅度约等于 3 行描述小字的高度，包括终端与键盘、下载系统、容器、设置等所有界面。
- 页面大标题（如「下载系统」）不要加得太粗，但字号再大一点点。
- 左右边距稍微加大，距离屏幕左右边缘更远一些，多 10 像素也可以。

#### 第 11 条 · 「关于」页面大改版 + 自动更新收尾

- 左上块展示应用图标、应用名字、版本号、编译日期与大致时间、作者名字。
- 右半部分单独开一个圆角矩形区域，一分为二，中间留一点间隔。
- 下方介绍开源信息；实际用到的其他开源项目或组件也要加入，例如 aShellYou（Ashallu）等。
- 附上 GitHub 仓库链接 https://github.com/75164281/droidlinux/releases ，并提示：如果觉得好用，欢迎点一个 Star。
- 自动更新：检测 GitHub Releases，只要检测到比当前版本更新的版本，就能自动更新。
- 本项同时作为 0.0.9 的更新收尾；完成后整份规划改称「更新日志」。

### DroidLinux 0.0.8 完整更新内容（11 条）

**前置条件**

- 从 0.0.8 起，每个版本发布都必须完整下发源码，不能只提供预编译 .so ：
- 包含全部 Kotlin/Compose 源码；
- 包含全部 C/C++ 原生源码；
- 包含 proot、loader、shim、talloc 等原生组件的源码；
- 包含完整构建脚本与构建说明；
- 排除 local.properties 、 .cxx 、 .kotlin 、 build 等缓存及签名私钥；
- 验证源码包在干净环境下可重新编译。
- 不再发布带 debug 的 APK，改用正式签名的 release 包，文件名不带 debug。
- 继续使用现有签名，保证 0.0.8 release 可直接覆盖安装 0.0.7 且不丢数据。
- 版本号统一更新为 versionCode 8 、 versionName 0.0.8 ，并同步更新应用内版本标识、User-Agent、备份版本号及主题文件中的版本号。

#### 第 1 条 · 终端升级

- 默认终端字号调小，解决 fastfetch 等工具在当前字号下不兼容、显示拥挤的问题。
- 终端内容支持双指捏合缩放字号，并保存缩放结果。
- 工具栏不能被遮挡，始终位于可操作、可见区域内。
- 竖屏时：
- 原本位于顶部的「终端运行」状态区移到下方；
- 工具栏整体上抬，状态栏放在工具栏下面；
- 工具栏隐藏时，底部改为显示「显示键盘栏」按钮，其上方是刚移下来的状态栏。
- 横屏时：
- 竖屏时位于底部的运行状态栏，在横屏时改为放在左侧；
- 横屏电脑键盘默认悬浮，并进一步缩小；
- 键盘悬浮时，终端显示区域可以更大；
- 键盘未悬浮时固定在左侧，并以键盘所在位置为分界，终端内容只在右侧显示；
- 键盘固定在左侧时，左上角空出的区域用于承载竖屏标题栏的功能：返回、标题、状态、菜单等。
- 状态栏支持悬浮：
- 点击状态栏里的悬浮按钮后，状态栏也可以悬浮；
- 状态栏和电脑键盘共用统一的「悬浮」开关，打开后状态栏和键盘一起悬浮；
- 竖屏同样支持悬浮。
- 悬浮状态下，直接按住键盘内任意空白处即可拖动，删除专用拖动键和拖动手柄。
- 本项中的「悬浮」指键盘、工具栏、状态栏的悬浮布局，不包含第 9 条的后台终端悬浮窗。

#### 第 2 条 · 修复液态玻璃控件触摸问题

- 修复滑块不跟手、滑动跳值、误触和触摸状态错乱等 bug。
- 对照官方仓库重做触摸逻辑：
- 移植官方 DragGestureInspector 中的 inspectDragGestures 逻辑；
- 正确处理按下、拖动、取消、多指接管及已被消费事件；
- 重写 DampedDragAnimation.modifier 和 InteractiveHighlight.gestureModifier ；
- DSlider 改为官方方案：只由滑块负责拖动，轨道只负责点按定位；
- 去掉轨道上重复叠加的第二套拖动手势；
- 同步修复 DSwitch 、Dock 的触摸处理。
- 修复滑块放在纵向滚动页面中时，页面滚动被多余手势吞掉、或滚动手势被抢走后滑块仍按旧状态计算的问题。
- 统一优化液态玻璃按钮和滑块，确保竖屏、横屏下的位置和点击区域准确，不发生错位和遮挡。

#### 第 3 条 · 修复系统启动失败

- 修复 Fedora 45、Ubuntu 26.10 启动失败，并保证 Ubuntu 26.04 继续正常启动。
- 已定位到的直接原因：
- 当前启动流程固定使用 guest 内的 /usr/bin/env -i 作为入口；
- Ubuntu 26.10 的新版 uutils coreutils 带有多合一二进制安全校验，通过 /usr/bin/env 调用时实际可执行文件为 /usr/bin/coreutils ，名称不匹配而被拒绝，报错为 Security violation: Requested utility 'env' does not match executable name ；
- Fedora 45 报 proot error: '/usr/bin/env' not found 、 $PATH=(null) ，说明该版本 rootfs 的路径、符号链接结构或环境初始化方式与当前固定配置不匹配，不能固定套用同一套路径和参数。
- 修复方案：
- 取消对 guest 内 /usr/bin/env -i 的依赖；
- 改由应用为 proot 进程构造干净的环境变量，再直接执行 guest shell；
- 自动读取 rootfs 结构信息（如 /etc/os-release 、 /bin/sh 、 /usr/bin/sh 、 /usr/bin/env 、 /usr/bin/coreutils 、merged-usr 符号链接布局等），按不同发行版、不同版本自动选择合适配置；
- 自动检测并选择合适的 shell；
- 为 guest 正确设置 PATH 和初始环境，避免 $PATH=(null) ；
- 升级到最新可用版本的 proot 和 loader；
- 保留按发行版和版本调整参数的机制，同时允许自动检测 rootfs 并适配配置。
- 验收标准：Fedora 45、Ubuntu 26.10、Ubuntu 26.04 全部可正常启动进入交互式 shell。

#### 第 4 条 · 全局缩放与文字大小

- 设置 → 外观中增加「全局缩放」，可调百分比：
- 支持 75%、100%、125%、150% 等档位；
- 支持自定义百分比；
- 支持「自动适配」。
- 增加应用内文字大小三档：小、标准、大。
- 文字大小由应用自身控制，不调用、不跟随系统字体设置。
- 缩放和字号作用于全部页面、设置项、弹窗、底部导航栏及终端界面组件。

#### 第 5 条 · 下载系统重构

**系统列表**

- 下载主页直接展示的系统：
- 原有 7 个：Ubuntu、Debian、Fedora、Alpine、Arch Linux ARM、Kali Linux、Void Linux；
- 新增：Manjaro ARM、Deepin、openSUSE、Rocky Linux（openSUSE 的 Leap/Tumbleweed 在版本列表中体现）。
- 其余第一批发行版统一收进下载页面底部的「更多」：
- Devuan、Trisquel、Artix Linux（ARMtix）、Chimera Linux、Adelie Linux、ALT Linux、openKylin、Pardus、AlmaLinux、Oracle Linux、CentOS Stream、Amazon Linux 2023、RHEL UBI 9、openEuler、Gentoo、Slackware AArch64、Parrot OS 等。
- 第二批实验性系统也放入「更多」，并明确标记「实验性」：
- NixOS、OpenWrt、Azure Linux、Photon OS、OpenAnolis、Alibaba Cloud Linux、TencentOS Server、Raspberry Pi OS 64 位、Armbian、DietPi、postmarketOS、BusyBox 最小 rootfs 等。
- 「更多」里的系统不在主页实时获取版本信息：
- 不预加载、不在打开下载页时批量请求；
- 只有点开某个系统的下载页面后，才开始获取最新版本和版本列表；
- 获取成功后，才能下载。

**版本与目录**

- 下载完成后点「进入终端」的过渡界面最多显示约 3 秒。
- 应用内不保存任何系统版本号和大小信息：
- 去掉写死的版本列表；
- 去掉内置版本号和大小数据；
- 版本、大小、下载地址全部实时读取。
- 版本列表做成抽屉样式：
- 点击展开；
- 内部为纵向滚动容器；
- 能滚动列出大量版本，从最老到最新都有；
- 「更多」中提供下载所选版本的入口。
- 版本按钮与标识：
- 版本菜单不写死版本号；
- 选中的不是最新版时，按钮显示「下载 XX 版本」，不显示「下载最新版」；
- 只有选中最新版时才显示「下载最新版」；
- 「最新版本」标识实时跟随官方目录同步。
- 下载源适配方式：
- 官方目录解析：实时抓取版本目录、文件大小和 ARM64 rootfs 文件名；
- LXC 镜像索引解析：接入 Linux Containers 索引中的 ARM64 发行版及版本；
- OCI 镜像解析：读取 Docker Hub 等仓库的 ARM64 manifest、下载并合并镜像层，用于没有独立 rootfs 压缩包的发行版；
- 每个发行版独立配置版本规则、镜像站、默认 shell、包管理器和实验性标记。
- 无法获取 ARM64 文件或无法启动的版本，不显示为可下载。

**下载设置与下载行为**

- 设置中新增「下载设置」入口。
- 下载系统页面右上角新增设置按钮，打开同一个下载设置页面，两处为统一设置。
- 每个系统下载可单独配置和连接镜像站。
- 下载支持断点续传和断线自动重连，已下载部分保留并继续下载。
- 下载过程不设置固定超时时间上限，不会因下载时间长而自动中断。
- 支持开启「自动校验」，下载完成后校验文件完整性，如 SHA256 或官方校验值。
- 下载完成后先弹出确认界面，用户确认后再解压并导入容器；也可取消、重试或重新下载。

#### 第 6 条 · 配色、版本获取、莫奈取色统一交互

- 终端配色、软件版本获取、莫奈取色统一使用同一种控件样式。
- 不再占满整屏，也不直接弹出全屏弹窗；点击后在页面内展开一个小型滚动框。
- 该滚动框为纵向滚动容器，可向下滑动，并设置合理最大高度。
- 终端配色方案从弹窗改为页内展开的纵向滚动列表。
- 莫奈取色从铺开的大网格改为同样的小型纵向滚动框。
- 版本列表沿用同一种抽屉式滚动样式。

#### 第 7 条 · 全局动画与外观升级

**全局动画**

- 设置中的关于页、外观页、每个页面切换、每次进入终端、每个弹窗弹出都必须有动画。
- 同类操作统一动画类型：页面切换统一成一种动画，弹窗统一成一种动画。
- 动画必须精美，使用带加速度和物理感的非线性动画，不能只靠普通缓动曲线。
- 全局动画覆盖率达到 100%，包括页面切换、弹窗、进入终端、主题与渐变切换、抽屉展开收起、主页终端卡片高度变化、悬浮窗展开/收起/显示/关闭、侧边缩进与展开等。

**主题模式与主题选择**

- 主题模式（跟随系统、浅色、深色）做成圆角矩形内的分段式滑动选择器，类似底部 Dock 的滑动选择方式，但不使用液态玻璃效果。
- 滑块滑到某个选项时，下方文字实时跟随滑块边缘变色；停止滑动后不再继续计算。
- 主题一、主题二、自定义采用同样风格的选择设计。
- 自定义深色主题色和浅色主题色放在下方单独的框中设置。
- 导出主题、导入主题采用同一套设计。
- 背景中的自定义渐变壁纸、纯色主题同样采用这种设计。

**渐变与颜色**

- 渐变方向做成抽屉样式，包含：
- 上、下、左、右；
- 四个斜向；
- 共 8 个方向；
- 以及「动态渐变」。
- 动态渐变为全局持续缓慢运动的背景效果。
- 主题渐变默认使用动态渐变，并在界面背后动态渲染该背景。
- 渐变色标数量支持从少到多，即 2–8 个颜色节点。
- 每一个自定义颜色的地方都支持无级调节：
- HSV 大区域取色；
- 彩虹色相条；
- 原色和新色组成的双色块渐变条；
- 直接输入颜色代码，如 #RRGGBB 、 #AARRGGBB 。

**卡片透明、磨砂与性能**

- 卡片透明度和磨砂度默认关闭。
- 在卡片透明度和磨砂度滑块下方增加「纯色模式」，开启后关闭所有透明和磨砂计算。
- 透明度可以每 0.1 秒结算一次。
- 磨砂度按性能情况评估后，在 0.5 秒、1 秒、2 秒中选择刷新间隔。
- 开启透明度和磨砂度后不做实时计算，按上述间隔节流刷新。
- 磨砂效果继续按优化方案实现。
- 卡片透明度、磨砂度、跟随主题色、主题色秒变、显示帧率等滑块统一采用液态玻璃资源库中的滑块样式。

**界面边界与顶部基准**

- 底部导航栏与屏幕底部之间存在上、下两条边界，目前上方较短、下方较长：
- 将上方较短的边界统一为下方较长的边界；
- 即使只差一点也保持完全一致。
- 该边界只用于限制布局，完全不可见：
- 不显示任何线、分界线或遮罩边缘；
- 底部区域直接读取并延续下方壁纸内容，不出现“隐形分界”的割裂感。
- 顶部边界按「一个大标题 + 三行描述文字」作为固定计算基准：
- 由原来的两行改为三行；
- 无论实际显示多少内容，顶部边界都按三行来计算和保留空间。
- 所有页面，包括关于页、诊断日志等，都不得越过底部不可见边界。

#### 第 8 条 · ADB Shell 与子进程限制

- 设置中新增「ADB Shell」入口，点进去后页面标题直接叫「ADB Shell」。
- 页面顶部提供：
- 「连接无线调试」按钮；
- 「连接 Shizuku」按钮；
- 当前连接状态显示。
- 页面第一项：子进程设置
- 自动读取当前是否已停止限制子进程，并明确显示状态；
- 不自动判断 Android 版本，而是直接给出两套执行方案和说明：
- Android 14 以上：可在系统设置 → 开发者选项中调节；
- Android 13 及以下：可使用无线调试或 Shizuku，再配合本应用辅助调节；
- 应用内集成无线调试和 Shizuku 两种执行能力。
- 页面第二项：ADB 命令执行
- 用于执行其他 ADB 命令和系统命令；
- 页面下方提供临时终端，可直接输入、执行命令并查看输出，不影响主终端会话。
- 参考 DP-Hridayan/aShellYou 的实现：
- Shizuku 方案：通过 Shizuku API/Provider 绑定服务，使用 UserService/Binder 启动 shell 进程；
- 无线调试方案：内置 ADB 协议库，支持配对码或二维码配对、mDNS 发现、TLS/TCP 连接及 shell 流执行，不依赖外部 adb 可执行文件；
- 参考其实现思路和依赖选型，注意其 GPL-3.0 协议，不直接整包搬运其代码。

#### 第 9 条 · 后台运行与终端悬浮窗

**后台运行**

- 终端支持后台运行：
- 退出终端时不会直接结束会话；
- 支持同时在后台开启多个终端；
- 当前有一个终端页面时，后台的另一个终端可通过悬浮窗同时操作，实现两个终端同时使用。
- 主页终端卡片：
- 运行中的终端标记「运行中」；
- 运行中的终端卡片适当加高，标题字号不要过大；
- 卡片下方显示停止按钮和简易运行状态，包括占用内存 MB、CPU 占用率等；
- 未运行时卡片恢复普通高度；
- 运行与停止切换时，卡片高度变化带全局动画。

**终端悬浮窗**

- 为后台终端提供一个悬浮窗口：
- 顶部有固定按钮和关闭按钮；
- 内部支持快速输入内容；
- 适合查看运行进度和任务状态。
- 未固定时：
- 可以自由拖动；
- 拖动到屏幕侧边边缘时自动缩进、贴边收起。
- 固定后：
- 窗口位置固定，不随意拖动，也不自动缩进。
- 缩进后的侧边悬浮条：
- 双击可展开，并快速切换终端。
- 终端内容区内：
- 双指横向滑动一段距离可以切换终端；
- 优先切换正在运行的终端，也可以切换到未运行的终端；
- 没有多余终端时不触发切换；
- 该手势需与第 1 条的双指捏合缩放区分，避免冲突。
- 悬浮窗展开、收起、缩进、拖动反馈以及卡片高度变化均纳入全局动画覆盖范围。

#### 第 10 条 · 终端详细日志、统一导出、备份恢复与存储

- 终端设置增加「详细日志」开关：
- 开启后，诊断日志中的「运行日志」记录更完整、更详细；
- 关闭时恢复普通日志级别。
- 所有导出内容统一放到 Download/DroidLinux/ 下，并按用途分文件夹：
- log/ ：各类日志文件；
- terminal_history/ ：终端历史记录，用于导出终端记录时使用。
- 备份与恢复调整：
- 支持将单个容器完整导出为独立备份包，包含系统及容器内全部文件；
- 导出的单独容器可以随时重新导入、添加回来；
- 不局限于整批备份，可针对单个容器系统进行导出和恢复。
- 存储管理增强：
- 存储清理不仅可清理容器，也可清理日志等数据；
- 存储页面统一展示并管理容器、日志等占用。
- 复用设置中现有的「高级」区域，不新增第二个「高级」页面：
- 将不常用、进阶或默认隐藏的设置项整理进现有「高级」区；
- 让高级区不再只有很少几项、显得空荡。

#### 第 11 条 · 主题强调色与辅助色体系

- 每个主题现在可以分别设置强调色和辅助色。
- 两种颜色的风格可以相反，形成对比搭配。
- 在莫奈取色中直接预设好每一套主题的强调色和辅助色：
- 当前 32 种主题全部加上辅助色；
- 辅助色的深浅区分深色模式和浅色模式；
- 尽可能为每一种主题都找到与之对比、搭配协调的辅助色。
- 应用时的颜色分配：
- 大部分界面和所有主页面以强调色为主；
- 辅助色只用于小按钮、底部导航栏的局部点缀、小面积高亮等；
- 强调色负责整体风格，辅助色只做小比例点缀。
- 强调色饱和度分级：
- 全局饱和度不能所有地方都过高；
- 只在重要位置使用高饱和度；
- 边缘描线等已经降低饱和度的部分保持不变；
- 辅助色同样划分若干层级，避免所有位置都使用同一强度。

### DroidLinux 0.0.7 更新内容（小更新，5 条）

#### 第 1 条 · 导航栏

- 竖屏恢复原来的底部通栏横排；横屏时导航栏仍保持横排，并固定为 232dp 宽放在左下角，不再变成侧边竖排。

#### 第 2 条 · 隐形边界

- 底部只保留不可见的裁切边界，不再画出那条线，页面内容仍不会越过 Dock。

#### 第 3 条 · 磨砂回退

- 撤销 0.0.6 的噪点模拟磨砂和默认关闭，恢复真实的 Backdrop 磨砂，默认回到透明度 68%、磨砂度 18dp；0.0.6 留下的 1/0 默认值会自动迁移回来。

#### 第 4 条 · 液态玻璃按钮

- DButton 按官方 LiquidButton 移植，加入 vibrancy、blur(2dp)、lens(12/24dp)、跟随手指的交互高光和按压缩放位移；无 Backdrop 的弹窗内自动回退为纯色按钮。

#### 第 5 条 · 滑块与开关

- 修复了横竖屏切换后滑块仍按旧轨道宽度计算的问题；滑块现在严格贴齐轨道两端（0 贴左、1 贴右），点击位置与滑块中心对应；开关同样采用固定 64×28 轨道与 40×24 滑块，横屏竖屏位置一致。

### DroidLinux 0.0.6 更新内容（11 条）

#### 第 1 条 · 玻璃导航栏（Dock）适配与布局

- 修复横屏比例观感正常但点击、拖动无响应的 bug。
- 导航栏整体缩短，不拉那么长。
- 竖屏：底部横排并水平居中。
- 小屏横屏：仍在左侧，缩短并垂直居中。
- 大屏横屏：导航栏放到左下角。
- 保持现有比例观感。

#### 第 2 条 · 下载系统版本菜单与最新版同步

- 排查并修正 Ubuntu「最新版」异常，例如官方不存在的 27.04。
- 版本菜单不写死，改为实时读取官方版本信息。
- 「更多」弹窗底部新增下载按钮。
- 主卡片按钮跟随所选版本：最新版显示「下载最新版」，非最新版显示「下载 XX 版本」。
- 「最新版本」标识实时跟官方同步。

#### 第 3 条 · 莫奈取色与终端配色

- 莫奈取色继续扩充预设，越多越好。
- 终端设置里的终端配色不铺大网格、不做横向滑动；改为点开后弹出纵向滚动的列表供选择。

#### 第 4 条 · 电脑虚拟键盘重做

- 小屏幕回归原本的键盘样子；大屏或横屏时再使用现在的方形键帽。
- 修正键盘整体位置与真实电脑键盘的差异。
- 重做特殊键的调出方式。
- QWER 字母三排做出真实键盘的错位排列。
- 保留并微调现有方向键布局。

#### 第 5 条 · 主界面「新建」按钮位置

- 移到屏幕居中偏下的位置；若观感不好则保持现状。

#### 第 6 条 · 各页面顶部标题栏与 FPS

- 容器、下载、设置等每个页面都要有顶部标题栏和副标题。
- 统一标题栏与副标题的间距。
- 整理主界面 FPS 显示位置，避免与标题或其他元素冲突。

#### 第 7 条 · 底部边界与遮挡修复

- 底部栏位置画一条明确边界线，任何页面 UI 都不能越过或被底部栏遮挡。
- 覆盖关于页开源信息、诊断日志页日志面板以及所有页面。
- 所有可滚动内容都在边界线上方滚动，并留出底部余量。

#### 第 8 条 · 外观页控件重做

- 「跟随系统 / 浅色 / 深色」改为同一圆角矩形内的三段式控件，点哪段哪段高亮。
- 「主题一 / 主题二 / 自定义」同样改为分段控件。
- 自定义深色主题色、浅色主题色移到下方单独一个框。
- 「导出主题 / 导入主题」做成同款分段式按钮设计。
- 背景模式「纯色 / 主题渐变 / 自定义渐变 / 壁纸」同样改成分段样式。
- 自定义渐变支持设置方向，颜色支持从少到多多色标。

#### 第 9 条 · 卡片透明/磨砂默认与性能优化

- 卡片透明和磨砂默认关闭：默认不透明、无磨砂。
- 开启后的磨砂按优化方案实现：拖动滑块时轻量预览、松手后提交完整值；用半透明染色 + 顶部反光 + 细微纹理模拟磨砂，壁纸背景可预模糊；减少重组并避免屏幕外卡片渲染。

#### 第 10 条 · 设置控件改用液态玻璃库官方组件

- 卡片透明度滑块、磨砂度滑块、跟随主题色开关、主题色描边开关、显示帧率开关，改用 AndroidLiquidGlass 液态玻璃资源库里的官方滑块与开关实现。

#### 第 11 条 · 所有自定义颜色处改为真正的无级调色

- 每个可自定义颜色的地方都支持连续无级调节。
- 包括但不限于：
- 直接输入颜色代码（HEX）。
- 大块颜色区域拖动取色（类似 HSV 色板）。
- 带两个色块渐变条的滑块无级调亮度/饱和度/色相。
- 覆盖主题色、背景渐变颜色、卡片颜色、终端配色等所有自定义颜色入口，提高自定义程度。

### DroidLinux 0.0.5 更新内容（11 条）

前置准备：搭建无窗口 Android 模拟器 + 自动截图流程，编译后实际启动软件并截图检查界面和运行问题。

#### 第 1 条 · 容器启动问题

- Fedora 和 Ubuntu 安装后都进不了终端，容器启动失败，作为首要问题处理。

#### 第 2 条 · 暂时移除软件页

- 暂时禁用并移除「软件」页面内容，但保留底部 Dock 的「软件」标签栏，方便以后更新功能。

#### 第 3 条 · 删除多余界面风格

- 删除 Miuix 和 Material 两套界面风格及相关入口，只保留自研风格。

#### 第 4 条 · 配色折叠面板

- 莫奈取色的配色、终端自定义配色都改成网页里常见的展开收纳菜单 / 折叠面板样式，替换现在做错的展开收起交互。

#### 第 5 条 · 终端历史

- 终端历史支持设置为无限行。
- 支持导出历史记录。
- 支持清除历史记录，清除前必须二次确认。

#### 第 6 条 · 卡片外观与设置

- 保持现在的独立圆角卡片设计，不做整体相连、白线分隔。
- 卡片圆角改成更好看的连续曲率圆角矩形。
- 卡片（深色黑 / 浅色白）提高透明度、增加磨砂感。
- 外观设置中新增卡片设置：透明度、磨砂度、是否跟随主题色、自定义颜色。

#### 第 7 条 · 键盘系统大改

- 电脑虚拟键盘方向键留在主键区内部，只在原区域内微调位置、保持倒梯子关系，不拆到外面、不额外增加独立行。
- 竖屏和横屏统一按键比例与间距规则，只按屏幕整体缩放；修正竖屏按键过长/过扁、横向间距过大、纵向间距过小的问题。
- 电脑虚拟键盘和底部工具栏的按键文字都不能超出键帽边界；以最长文字按键为基准统一计算字号，并应用到全部按键（包括符号键、功能键、字母键）。
- 第 4 行功能栏增加强调色开关：启用后按键背景变为半透明、更淡、降低饱和度的强调色，文字颜色保持不变。
- 第 4 行可自定义，默认 7 键： 输入法 / 复制 / 粘贴 / 设置 / 隐藏 / 悬浮 / 键盘 。
- 第 3 行最右边原来的「粘贴」换成「回车」。
- 第 1 行： ESC / — HOME ↑ END PGUP
- 第 2 行： ⇤(TAB) CTRL ALT ← ↓ → PGDN
- 第 3 行： ^C ^D | ~ \ - 回车
- 不再区分横竖屏，任何方向都可以使用悬浮键盘。
- 移除终端设置里的「横屏/平板悬浮键盘」开关。
- 悬浮模式默认关闭，点第 4 行「悬浮」键开启，再点一下关闭。
- 「隐藏」键用于隐藏按键栏；「回车」发送 Enter。

#### 第 8 条 · 官方系统图标

- 下载系统页和主页面容器列表里，每个系统左上角换成对应的官方图标 / Logo，不再用首字母方块代替。

#### 第 9 条 · UI 层级大改版

- 整体重新设计主次层级，不能所有元素都同样显眼，重点内容突出、次要内容退后。
- 组件描边线不要统一用同一种亮主题色，至少降一档，用更暗淡的同色系描边，重点组件才用更强强调色。

#### 第 10 条 · 下载系统本地自定义导入

- 下载系统页支持从本地选择 rootfs 压缩包（ .tar / .tar.xz / .tar.gz ）导入并安装为容器；链接和发行版配置方式已存在，不重复做。

#### 第 11 条 · 底部 Dock 栏补齐官方滑块交互

- 我已对照 AndroidLiquidGlass 官方示例的 LiquidBottomTabs 源码，你说的滑块，就是选中块可以按住左右拖动、松手回弹吸附到对应标签的那套效果；当前实现只有点击缩放，确实没有把这套交互用上。
- 0.0.5 要按官方原版参数实现，不自行改数值：
- Dock 高度 64dp 、内边距 4dp ，滑块尺寸 56dp 、宽度为 1 / 标签数 ；
- pressedScale = 78f / 56f 、 initialScale = 1f 、 visibilityThreshold = 0.001f ；
- 拖动时，按水平位移除以单个标签宽度来换算索引，松手后四舍五入并吸附；
- 整条 Dock 使用 blur(8dp) 、 lens(24dp, 24dp) 、 vibrancy() ；
- 滑块使用 lens(10dp * progress, 14dp * progress, chromaticAberration = true) ，同时带高光、阴影和速度拉伸；
- 拖动时，整条面板根据偏移量做 4dp 的 EaseOut 位移，松手后用 spring(1f, 300f, 0.5f) 回弹；
- 选中图标按进度从 1f 放大到 1.2f 。
- 横屏或平板时，左侧竖排 Dock 也使用同一套交互，拖动方向改为纵向。


---

## English

### DroidLinux 0.3.4 Update Notes (7 items)

#### Item 1 · Simplified splash animation and logo replay

- On the first launch screen, show only a rounded-rectangle box in the icon's background color, removing the effect of zooming to fill the screen.
- Then the white terminal symbol plays through once with a faster, non-linear, smooth and elastic animation.
- Container info is preloaded in the background while the animation plays.
- The full animation also plays when tapping the Droid Linux icon badge at the top-left, tapping the Droid Linux icon/version area on the About page, and when entering and loading the About page.

#### Item 2 · Complete English localization and English typography

- Thoroughly check the English mode for untranslated text, mixed Chinese-English and awkward literal translations, and use American English consistently.
- Terminal log output is localized too, including numbers, units and similar expressions in logs.
- Finish translating the Monet color picker page, section headings and descriptions.
- Fix option text not being centered after switching to English, and misaligned category headings on the "Apps" page.
- Improve the translations of distro descriptions on the download page and add fuller descriptions.
- Keep future multilingual translation quality in mind.

#### Item 3 · Rework the container zoom-enter transition animation

- Optimize the container zoom-enter transition animation (total duration 500 ms).

#### Item 4 · Fix and recalibrate the keyboard layout

- Fix the upside-down L-shaped Enter key.
- Move the keyboard switch button to the far right.
- Correct the slash key position.
- Move the inverted-T arrow key cluster a bit further left.
- Re-adjust the spacing of the QWER/ASDF/ZXCV letter rows to standard keyboard proportions.
- Translate symbol keyboard symbol names into English, and localize key labels for other languages going forward.

#### Item 5 · Terminal and keyboard customization + selection copy/paste

- The function bar and other tappable keys are all customizable, not limited to the standard keyboard's existing keys.
- Any letter, digit or symbol can be customized; keys found on a computer keyboard as well as custom keys or input not on the standard keyboard are supported.
- Add and strengthen terminal selection copy/paste, improving the old interaction feel.
- Do not use Android's default selection style; use a self-designed terminal-style action menu instead.

#### Item 6 · Fix "Settings → Backup & Restore" opening lag

- Investigate the cause of the lag; if it is data loading, switch to loading asynchronously after the page has opened.

#### Item 7 · Unify all dialog styles and animations

- Unify the visual style and appear/disappear animation spec for dialogs across the app.
- Including but not limited to: the three-dot menu at the top-right of the terminal on the home screen, download settings edit dialogs, mirror site dialogs, terminal/keyboard key edit dialogs, and the custom color dialog in Appearance.

### DroidLinux 0.3.3 Update Notes (7 items)

#### Item 1 · Splash trigger and first-screen flash fix

- Right after entering the app, show only the background with the page kept blank — no flashing the existing container list first and then replaying the float-in animation.
- Wait until the large splash logo finishes its animation, shrinks and flies to the top-left corner to settle, and only then run the whole-page float-in animation where the title, intro and container list appear one after another.
- The large logo in the center of the splash must play the complete icon fall animation.

#### Item 2 · Splash logo animation refinement

- The background color starts as a small dot, bounces upward once, then flows out and spreads.
- A white inverted triangle and a white horizontal bar emerge in the center.
- Then it slowly gradient-dyes into blue-green.
- After being shown enlarged, it shrinks back to its original size while rotating 90° to the left (counter-clockwise), using non-linear easing.
- The green stripe falls with it, bounces slightly on landing and settles.
- The whole motion must be non-linear, smooth and elastic, after which it shrinks and flies to the top-left badge position.

#### Item 3 · Container "zoom enter" rework

- What is reworked is the "zoom enter" mode, not fullscreen fade in/out.
- On opening, use a constant-speed linear zoom animation: while zooming to fullscreen, the card info slowly fades out and the terminal background slowly fades in.
- The darkening/thickening of the card edge outline transitions in sync as well.
- All changes must be synchronized, silky and continuous; any stutter or wrong refresh counts as incorrect.
- On exit, also use a constant-speed linear animation: the terminal content and background slowly fade out, the card info slowly fades in, while scaling back to the card shape and restoring the outline gradient.

#### Item 4 · Stop-container in-card confirmation style

- The confirmation card keeps the same width and height as the original container card, switching with a cross-fade.
- The outer frame of the stop icon on the left matches the size of the distro icon frame on the card's left.
- Change the button label from "Confirm stop" to "Stop".
- The left icon stays red; the right stop button is not red, and instead uses the accent color or a more saturated accent color.
- After cancelling or confirming, cross-fade back to the original card info.

#### Item 5 · Landscape toolbar/keyboard ratio and keyboard layout

- In landscape, the toolbar/keyboard bar aspect ratio is unified with portrait.
- Change the arrow keys to an inverted-trapezoid layout: the up key centered above, with left, down and right keys in a row below.
- Extend the Enter key with an extra block to form an L shape.
- The adjacent slash key may be moved to the right to fit the layout.

#### Item 6 · Switch all systems to official sources; remove systems without official rootfs

- Whether Deepin or any other system, prefer and use only official rootfs / official mirror sources; any system without an official source is removed from the download page.
- Mirror sites apply only to systems that actually have a matching mirror configured; the rest connect directly to official sources, and all LXC systems no longer share one incomplete mirror by default.
- Deepin switches to the official `deepin-community/deepin-rootfs` ARM64 package, showing the official version (e.g. v1.7.0) instead of proot-distro.
- Verified official sources, kept: Alpine, Ubuntu, Fedora, Debian (official cloud generic arm64 tar.xz), openSUSE (official aarch64 rootfs), Arch Linux ARM, Void, Manjaro ARM, Deepin, Rocky Linux (official Container Base), CentOS Stream (official Container Base), Oracle Linux (official arm64 rootfs), AlmaLinux (official LXC/Incus images provided), ALT Linux (official rootfs-systemd), Gentoo (official stage3 arm64), openEuler (official docker rootfs), Kali (official NetHunter minimal arm64 rootfs), OpenWrt (official armsr armv8 rootfs).
- Excluded: Devuan (official only has ISO/live and board images, no official rootfs tar), Arch Linux (official only supports x86_64; ARM64 already has Arch Linux ARM, remove the duplicate), BusyBox (no official rootfs provided).
- Download resolution for kept systems all moves to official indexes / official addresses; LXC keeps only mirror sources officially provided or endorsed, no longer filling gaps with third-party indexes; no more "currently unavailable".

#### Item 7 · Fix float-in animation scope in the download system list

- The component float-in animation applies only to the first few items at the top of the list.
- The items after that load normally and stay fully opaque, no longer fading more the further you scroll down.

### DroidLinux 0.3.2 Update Notes (7 items)

#### Item 1 · Animation settings (Settings → Appearance)

- Page switching can be set to a simple switch or components floating in one after another across the whole page.
- Global animation speed is customizable.
- Add a "Container open animation" switch to toggle between zoom-style entry and fullscreen fade in/out.

#### Item 2 · Container enter/return animation

- Changed to a responsive, crisp system-style animation.
- Responds immediately on tap; the card background color smoothly transitions to the terminal background, then naturally scales up to fullscreen; total duration about 0.35–0.5 s, using spring or decelerate easing.
- Returning plays the reverse in order, at a speed comparable to entering, with content, info bar and toolbar quickly appearing one after another.

#### Item 3 · Icon redesign and "falling bar" animation

- The green underline becomes a vertical bar placed to the right of the blue `>` and vertically centered with it.
- The bar falls with a linear animation, bounces slightly on landing, and finally turns into the current green horizontal bar, restoring the existing icon.
- Plays once when entering the "About" page or each time the small icon in the top-left is tapped.

#### Item 4 · Widen the portrait terminal toolbar/keyboard

- Widen it so its left and right margins align with the info bar below.
- When the info bar is expanded, its top edge coincides with the toolbar's top edge.

#### Item 5 · Partial preview for terminal settings panel

- In landscape it occupies only the left half of the screen, with left/right spacing matching the info bar and toolbar.
- In portrait its left/right edges align with the info bar and toolbar, its top with the toolbar's top and its bottom with the info bar's bottom.
- Both stay scrollable containers for convenient previewing.

#### Item 6 · Stop container confirmation inside the card

- No dialog popup.
- The container card cross-fades into an exit-confirmation warning view; after confirming or cancelling it fades back to the original container info.

#### Item 7 · Global language setting

- Add a language option; currently only Chinese and American English, with the English text translated in American English.

### DroidLinux 0.3.0 Update Notes (11 items)

#### Item 1 · Settings page fixes

- On the Settings home page and all secondary pages ("Appearance", "Terminal & Keyboard", etc.), the back arrow's center aligns strictly with the center of the title text on the same row.
- Improve the effect and configuration of "Global scale".
- Move "Theme-colored outline" out of "Appearance" — no longer shown there — and put it in "Advanced" settings.

#### Item 2 · Terminal color scheme and font customization

- Terminal theme colors support customization, reusing the same UI as theme colors in Settings but independent from the system theme.
- Support importing your own font files, with format validation and fallback on load failure, ensuring proper character grid and wide-character alignment.
- Support customizing terminal colors, cursor color and other details.

#### Item 3 · Home screen card transition animation

- Entering the terminal: a fast-then-slow non-linear curve (Emphasized decelerate style).
- Exiting back to the home screen: a slow-then-fast non-linear curve (Emphasized accelerate style).
- Scale the overall duration up proportionally from the current one so the expansion and color-change process is easier to see.

#### Item 4 · Remove the material-icons-extended dependency

- Replace the 30 icons currently used with hand-drawn vector paths or vector drawables, and delete that dependency to reduce APK size.
- Keep the existing icon shapes and visual style.
- Do not enable R8, resource obfuscation or resource shrinking; leave all other build configuration unchanged.

#### Item 5 · Fix the reddish tint when the accent color is pure white (achromatic)

- Fix the color derivation: stop treating white as a 0° red and raising saturation to 0.30.
- Keep the principle of "same hue, different saturation per level"; when white is chosen, each level yields a different shade of gray/white with no red hue.

#### Item 6 · Silent install for the software download list

- Automatically identify each distro's package manager and package format (APT/.deb, DNF/.rpm, Pacman, Zypper, APK, etc.), and check whether the corresponding command exists in the container.
- Clearly show "Not supported by the current system" for unsupported software.
- Research and organize the mapping, which may be a built-in table or an online list.
- The target container for silent install may only be the currently running container.

#### Item 7 · Splash animation

- Show an app icon zoom-in animation on launch.
- The blue and green terminal graphics in the icon smoothly transition and morph into UI components through animation; the transition design is mine to make, and must be coherent and natural.

#### Item 8 · Official wallpaper library

- In "Settings → Background", the wallpaper library panel appears below only when the background mode slider is set to "Wallpaper", styled the same as the color picker, terminal color and download-page version selection panels.
- By default show two built-in official wallpapers (dark fluid ribbon, black-silver liquid surface) as horizontal small thumbnails that can be tapped to select.
- Use the textured one by default, with blur on by default at 11.
- Remove the "Tint" slider and replace it with a "Saturation" slider; opacity goes to a full 0–100 range.
- Saturation, blur and opacity all show their numeric values and can be tapped to customize.
- None of the three recompute in real time; once the value settles, compute and cache before applying to avoid frame drops.
- Change the default card opacity to 48%.

#### Item 9 · Diagnostic log improvements

- Each app launch counts as a new log session, saved separately per session.
- The "Export" dialog lets you choose which logs to export, with single selection or select-all; the "Clear" dialog lets you pick the current session, the selected sessions, or all.
- Below, add a collapsible drawer to read previous logs inside the app, styled the same as the Monet color picker, terminal color and download info drawers.
- In the blank area to the right of "Export"/"Clear", add "Log retention count", customizable or unlimited.
- The detailed runtime log in advanced mode refreshes in real time with more detailed content.

#### Item 10 · Cache container size usage on the home screen

- Do not compute each container's size usage in real time; use a cache.
- Recompute only when exiting a container or when software is downloaded.

#### Item 11 · Terminal copy/paste selection and history

- Enhance terminal text selection, copying and pasting.
- From this version on, record the complete content of every terminal session, stored separately per container.
- In the terminal, swipe down with two fingers to open a viewer for all history of that container.

### DroidLinux 0.2.3 Update Notes (3 items)

#### Item 1 · Portrait terminal info bar animation and arrows

- When expanding or collapsing the info bar in portrait, the toolbar or keyboard bar above fades out first, and then the info bar expands or collapses, chaining the two motions to remove the stutter.
- Fix the asymmetric arrow paths: the leftmost exit arrow and the right expand/collapse arrows become fully symmetric small line arrows; when rotated upward and leftward, they match in stroke width, length and angle, colored with the accent color.

#### Item 2 · Landscape layout fine-tuning

- The fixed landscape toolbar or keyboard bar shrinks further, staying at the bottom-left corner.
- After shrinking, the top info bar's left/right margins and width match the toolbar, with edges aligned.
- When the toolbar or keyboard bar is not floating, the expanded info bar has a clear bottom boundary and stops just above the toolbar's top edge, no longer extending to the bottom and overlapping it.
- When the toolbar or keyboard bar is floating, the info bar extends to the page's bottom margin.
- In landscape the info bar is expanded by default.
- The terminal display area on the right shifts a bit further left, but does not cross the left info bar's boundary.

#### Item 3 · Container card expand animation when entering the terminal

- The card, along with its rounded corners and theme-colored outline, scales up from its original position and spreads to all four screen edges; during the expansion the background color fades into the terminal background color, and once the outline fills the screen it fades away.
- Reproduce the look of a phone's app-open zoom transition from the home screen as closely as possible, reversing back when exiting.
- Applies to landscape as well.

### DroidLinux 0.2.2 Update Notes (3 items)

#### Item 1 · Terminal layout, switching and info bar

- Unify portrait proportions: when the fixed bottom toolbar switches to the keyboard bar, keep the overall size and aspect ratio consistent, matching the floating mode result without distortion.
- Continuous switching: switching between the toolbar and keyboard bar transitions in place, with no reset or jump; position and size stay continuous.
- Stable switch animation: the keyboard bar switch animation must not appear intermittently.
- Floating position never resets: in floating mode, no matter how the toolbar or keyboard bar is switched, the position never resets unless dragged manually.
- Portrait collapsed state: the bottom row keeps its current content, only the memory label is replaced with FPS; when expanded, that row stays in place, and content such as CPU/memory rings and the log appears above it.
- Landscape collapsed state: by default the top row shows the container name and FPS, with the same look as portrait collapsed state but in the opposite direction.
- Unify arrows: the leftmost exit arrow and the right expand/collapse arrow become the same small arrow style, with identical size and stroke width, colored with the accent color.
- Landscape expanded: expanded content appears below the top row; expanding does not automatically push away the toolbar, and the two may overlap.
- Landscape floating linkage: in landscape, when the toolbar or keyboard bar switches to floating mode, the left info bar automatically expands to fill the whole left half of the screen — same left/right width, full height — with an expansion animation.
- Expand/collapse animations: the info bar must animate on expand and collapse in both landscape and portrait.
- Shrink landscape toolbar area: the toolbar or keyboard bar fixed at bottom-left shrinks as a whole, staying at the bottom-left corner.
- Info bar alignment and extension: the top info bar's left/right margins align with the shrunken toolbar, and its height extends downward a little.

#### Item 2 · Touch pass-through when the terminal is open

- After opening the terminal, taps sometimes hit buttons on the underlying home screen, accidentally opening other terminals, etc.
- Solution: treat the terminal as an independent screen that intercepts all input and no longer responds to underlying buttons; do not create a new Activity — handle it as an independent layer covering the home screen.

#### Item 3 · Transition from home screen into the terminal

- When tapping a container card to enter the terminal, the card scales up from its original position with rounded corners, its edges spreading to all four screen edges, seamlessly transitioning into the fullscreen terminal; on exit it shrinks back into the card in reverse.
- Use a non-linear animation curve for a smooth, continuous feel.

### DroidLinux 0.2.1 Update Notes

- Fix the toolbar size error.

### DroidLinux 0.2.0 Update Notes (11 items)

#### Item 1 · Download systems, version selection and recommended pinning

- Redraw the distro icons on the download page, keeping the current style and preferring official logos, with lower-saturation, more harmonious main and background colors; keep icons that already look good, such as Fedora and Ubuntu.
- Fix the wrong Rocky Linux icon.
- Fix the Manjaro ARM logo's right half not displaying.
- Reuse the liquid glass button style of "Download latest" for the version-select expand button.
- After the version list expands, each minor version no longer repeats the distro icon; the left side becomes a color dot/block matching the icon's main color, for a cleaner look.
- Verify that every system's version list can be fully read from newest to oldest.
- Unify all MB capacities across the app to MiB (1024×1024 bytes), showing only a single letter "M" in the UI (e.g. 788 M) without "MB/MiB" style unit detail.
- Pin Fedora, Deepin and Ubuntu as recommended at the top.

#### Item 2 · Boundary scrolling for scrollable pickers

- For all expandable scrollable pickers/scroll containers (including Monet color picker, terminal/keyboard colors, etc.), once the inner list is scrolled to the top or bottom, further scrolling must not drag the outer page to scroll.

#### Item 3 · Floating window

- When opening a floating window, bind only to the container/terminal session currently running; other containers cannot be opened or switched to.
- The floating window can be resized from all four sides, but add upper and lower size limits so it cannot grow without bound.
- Shrink the terminal font size inside the floating window further.
- The bottom "quick command input" and "send" area takes too much space; shrink it.
- Shrink the fixed buttons at the top as well.
- Move the top "close" button to the far left.
- Add a "fullscreen" button at the top; tapping it returns to the fullscreen terminal style.
- Only while dragging, when the floating window touches the leftmost or rightmost screen edge and stays there for 3 seconds, does it collapse into the side floating area; touching the edge without dragging does not trigger it.
- After collapsing, a single tap expands it; no extra action needed.
- When multiple floating windows are running: tap once to expand the first, tap again to switch to the second, tap again to switch to the third … after the last one (or when there is no next), tap again to return to the first; only the current floating window is ever expanded and the rest stay collapsed.

#### Item 4 · Terminal layout, toolbar, keyboard bar and crash fixes

- In landscape, the top info bar and the bottom toolbar can coexist.
- In landscape default (non-floating) mode, shrink the bottom toolbar as a whole a little, with its left and right edges aligned with the top info bar.
- However, the 7 toolbar buttons must not shrink with it and must keep their original size; refer to the good-looking style in floating mode.
- In landscape, the top info bar is expanded by default; when expanded its height extends to almost touch the bottom toolbar, with left and right edges aligned with the toolbar.
- Change the terminal live log to display according to available height: show as many lines as fit.
- The simulated computer keyboard matches the toolbar's overall size, equal in both length and width.
- Switch between toolbar and computer keyboard seamlessly/continuously: tapping the keyboard shows it in the same place at the same size, with no size or position jump.
- No longer require the computer keyboard keys to be equal width and height squares; they may be taller, so the whole keyboard scales to match the toolbar scale and the overall length and width end up equal.
- In portrait mode, the expanded info bar's height aligns with the top line of the original toolbar.
- When the info bar is collapsed, the toolbar should automatically open instead of hiding.
- In both portrait and landscape, when the toolbar (or the toolbar switched to computer keyboard mode) is in floating state, the bottom area is expanded by default; expanding/collapsing must not affect the toolbar above or the computer keyboard mode switch area.
- Fix the crash when tapping to expand the bottom toolbar in portrait mode.
- Fix the crash in portrait mode when repeatedly expanding/collapsing the toolbar or switching to the keyboard bar; reproduction paths include but are not limited to: exiting the terminal and re-entering at will, switching landscape/portrait at will, tapping the keyboard-bar/toolbar switch button at will, expanding or collapsing the info bar; at the last step, a single tap on the info bar expand/collapse crashes immediately. Focus on investigating the layout and state update logic of info bar expand/collapse.
- Terminology unification:
  - Info bar: the bar showing running state that can be expanded/collapsed.
  - Toolbar: the bottom bar showing tool buttons, settings, hide, etc.; no longer called "keyboard bar".
  - After the toolbar switches to simulated computer keyboard mode, it may be called "keyboard bar".

#### Item 5 · App market

- Build an app market on the "Apps" page, offering a good number of apps by default and automatically matching installable apps across most distros/versions.
- Add "silent install": tapping reads the package and installs it in the background, not necessarily via terminal commands (exact mechanism to be confirmed later).
- Initially prioritize terminal-only software: compilers, terminal games, small tools, etc.; the GUI is not usable yet.
- If software with a GUI is listed, it must be clearly marked "No GUI in this version; cannot run".

#### Item 6 · Unify secondary-page back buttons and title bars

- Unify the back button on all secondary pages to the "<" less-than style used in Settings.
- Fix the misalignment of the "<" back button on secondary pages (Appearance, Terminal & Keyboard in Settings, etc.).
- Unify the centering and font weight of the title bar on all secondary pages.
- The back button when returning from the terminal to the main page is also unified to the same "<" style, aligned, with a consistent title bar weight.

#### Item 7 · Appearance card and color picker screens

- Remove "Solid color mode" from the appearance card.
- Remove "Frost" from the appearance card.
- Keep only the "Opacity" setting.
- On all color picker screens, the "Cancel" and "Use this color" buttons currently require scrolling to see; change this to:
  - Remove these two buttons and save the current color automatically when tapping outside the screen; or
  - Put the buttons in a prominent position and scale the UI so they stay within the card and are directly tappable.
- Handle large system font sizes on phones with dedicated adaptation.

#### Item 8 · Terminal style and history

- The terminal's existing 4 rows of color schemes/presets can be removed or freely added/removed.
- Add "Restore default", which resets to the default style when tapped.
- Add a few more Monet-style color schemes to terminal presets, bringing the total to around 10.
- Terminal history export supports choosing which container's terminal history to export.
- After a container restarts, previous history appears gone but can still be recalled with the up key; add a "two-finger swipe down on the terminal" gesture to recover the previous session's history.

#### Item 9 · Home page container info unified to two lines

- On the home page, each container's info line (such as "Fedora · 45 · DNF · 788 M" — system/version/package manager/size) is unified to two lines, avoiding Deepin being forced to wrap while others stay on one line.

#### Item 10 · Responsive navigation bar

- Only on phones in landscape does the home page move the navigation bar to the left side.
- Tablets, foldables and large-screen devices keep the bottom navigation bar even in landscape.
- The left navigation bar for phone landscape continues to use the liquid glass library, but without the slider/swipe indicator animation; keep only the selected state.

#### Item 11 · Terminal enter/exit animation

- When tapping a container to enter the terminal, the container card/border smoothly animates scaling up to fullscreen (like a phone app open animation).
- When exiting the terminal, it reverses and shrinks back to the original position.
- Optimize the animation with more pronounced non-linear easing, more continuous and graceful, and slightly slower than the current one.

### DroidLinux 0.1.2 Update Notes

- Fix containers such as Fedora failing to start, and automatically detect the container rootfs and repair it.

### DroidLinux 0.1.1 Update Notes

- Fix the issue where all container systems fail to start with error 139 (SIGSEGV).

### DroidLinux 0.1.0 Update Notes (11 items)

#### Item 1 · All distros fail to start (highest priority)

- Symptom: Ubuntu, Fedora, Alpine and all others exit immediately with `CANNOT LINK EXECUTABLE .../libproot.so: library "libtalloc.so" not found`.
- Cause: when `libproot.so` was rebuilt for 0.0.9, the original `DT_RUNPATH = $ORIGIN` was lost. When Android executes `libproot.so` directly from the app's native directory, it does not search that directory automatically, so `libtalloc.so` and `libandroid_shmem.so` cannot be found. Meanwhile, clearing `DT_FLAGS_1` only removed the warning and did not restore RUNPATH.
- Fix: rebuild or use `patchelf` to restore the `$ORIGIN` RUNPATH; for `DT_FLAGS_1`, remove only the unsupported `DF_1_ORIGIN` bit and keep `PIE | NOW`; add an automatic ELF/dependency check before packaging; on a real device, at least verify that Ubuntu, Fedora and Alpine can start and run commands.

#### Item 2 · About page layout alignment, top section redesign and back arrow style

- Unify the left/right boundaries, widths and horizontal padding of the lower sections so they align directly; keep only the necessary sections such as the GitHub repository.
- Change the top into two exactly equal rounded rectangles (same width, same height, with a gap in between), and make the overall height taller.
- Left side: a terminal icon centered on top, and two centered lines of text below — line one: "app name + version", line two: "build date/time + author".
- Right side: change to app/project introduction text; no more check-for-updates or GitHub buttons.
- The GitHub repository card below does not mention Releases; just say "If you find it useful, give it a Star."
- Remove auto-update: the About page no longer shows the check-for-updates/install-update entry and status, and the startup auto-check is removed as well.
- Back arrow: on all sub-pages (Settings, Appearance, Terminal & Keyboard, etc.), the left of the title becomes a two-stroke "<" symbol, vertically centered with the title.

#### Item 3 · Simplified subprocess setting test

- Remove the real subprocess probe; the subprocess settings page simply displays "Unable to test".
- On Android 14 and above only, check whether the system Developer options Intent can be opened.
- If it can be opened, provide a jump entry; if it cannot, or the version is below Android 14, do not show the test or the entry.
- The status area truthfully lists whether the system Developer options can be opened and whether testing is supported; anything unsupported is treated as unavailable.

#### Item 4 · Theme backup added to Backup & Restore

- Add "Theme backup" to Backup & Restore, supporting theme export and import.
- Reuse the existing logic, file format, prompts and compatibility of "Appearance → Theme file".
- Display it alongside container backup, restore and other entries.

#### Item 5 · Custom numeric input, slider-tab unification and slider overflow fix

- Options with "Custom" such as opacity, frost, global scale and text size, and terminal/keyboard font size, support manual entry of an exact value after selecting Custom (keeping the existing range and units).
- Terminal settings' history line count (Unlimited / 1000 / 2000 / 5000 / 10000 lines) drops the horizontally scrolling DChip and becomes the slider-tab style used in theme settings.
- The cursor style (block / bar / underline) in "Terminal & Keyboard" and other scattered options are also unified into slider tabs.
- Each option's text must sit at the exact horizontal and vertical center of its own segment, aligned with the slider center when selected.
- Fix the slider overflowing at the right end: the slider must stay inside the slider track's inner bounds, compute displacement from the content width with uniform padding, and neither end may overflow or be clipped.

#### Item 6 · Overflow fix: adapt to system status bar / bottom navigation bar

- Investigate the Edge-to-Edge, decorFitsSystemWindows and theme window attribute changes in 0.0.9, and recover the ignored system bar safe areas.
- Use `WindowInsets` / `WindowInsetsCompat` to read the status bar, bottom navigation bar (gesture bar / three-button bar) and IME occupied area.
- Keep the top clear of the status bar and cutout area, the bottom clear of the navigation bar, and handle left/right insets in landscape as well.
- Apply uniformly to the terminal, regular pages, dialogs, floating keyboard and floating panels so nothing overlaps the system bars.

#### Item 7 · Landscape terminal info bar and real resource usage

- Shrink the landscape terminal menu bar (toolbar/key bar) a bit more; it must not become larger than in 0.0.9.
- The landscape info bar is expanded by default; its expanded height must not exceed the toolbar area, and its left/right width must align strictly with the toolbar.
- The live log shows only 1 latest line in real time, with vertical scrolling to view history.
- The info panel adds a memory usage ring and a CPU usage ring, and shows font size, live terminal size (columns × rows), etc.
- Resource statistics aggregate memory and CPU over the container's child processes, refreshing every 1 second.
- The fixed toolbar and computer keyboard keep the same size.
- The top-left of the floating top bar becomes a button that directly toggles "Toolbar / Computer keyboard", instead of selecting via options.
- Keep lock on the right; remove the dock feature and its button.
- Put the size adjustment controls (- / percentage / +) in the center of the top bar.
- The top bar is not a scroll bar but a fixed bar; button style matches the toolbar/keyboard buttons below.
- On small devices in portrait/landscape, keycaps become wider horizontally rather than equal-width-and-height squares; only large screens or floating mode use square keycaps.
- In floating mode, top bar controls scale with the window size, and keyboard keys below scale proportionally in the same way; overall keyboard proportion is a bit smaller.
- When locked, do not show the text "Locked"; keep only the button state.
- Widen the landscape floating-mode info bar appropriately; show only system name, current state, terminal size, memory ring and CPU ring; do not show settings or log.

#### Item 8 · Landscape navigation bar moved to the left and title bar spacing compressed

- In landscape, move the navigation bar from the bottom to a vertical column on the left of the screen, leaving the large right area for content.
- Keep the existing design for the landscape top title bar, leaving only a small top gap — not two extra blank lines, and not flush against the top edge — to maximize content space.
- First check whether the liquid glass repository has a vertical navigation bar preset: use it if so; otherwise rotate the 5 icons 90° into a vertical column and map the horizontal swipe state, focusing on verifying the swipe interaction to avoid bugs.

#### Item 9 · Global scale cap, live custom values and slider responsiveness fix

- Cap global scale at 150%, remove 200%, and tighten the custom range cap to 150% accordingly.
- Make custom global scale apply live while dragging, without waiting for release.
- Investigate sliders such as opacity and frost not following the finger: re-check how the official `LiquidSlider` / `DampedDragAnimation` / drag gesture in the liquid glass repository are wired up, fix omissions or misuse, and make the slider follow the finger closely.

#### Item 10 · Re-layout terminal size immediately when font size changes

- After changing the font size, immediately recalculate columns and rows from the new character width/height and refresh character spacing, the terminal grid and existing output, without waiting for the next view size change.
- Match the behavior of an Ubuntu desktop terminal when the window/font is resized: columns, rows, cursor position and scrollback content update correctly in sync.
- Also refresh the live "columns × rows" in the status bar and the PTY window size.

#### Item 11 · Unify the version selection drawer UI on the download page

- Using the "Terminal settings → Color scheme" and "Appearance → Monet color picker" drawers as templates, unify the expand interaction and visuals of "Download system → Version select" (container, title bar, arrow, selected row, spacing, corner radius, animation, scroll isolation).
- Fix the UI mistakes copied over in 0.0.9: version row layout, MB text arrangement, latest/selected markers, inner/outer padding, corner radius and animation.
- When expanded, the highlight/tint applies to the whole system card, not just the small "Version select" button box; the same for the "More systems" card.
- For every system marked "currently unavailable", search official sites, mirror sites and Proot Distro rootfs sources for a usable arm64/minimal container image.
- Remove from the download page any system for which no usable download source can be found anywhere; do not keep it in Recommended or More systems.
- Move all systems in "More systems" that have a valid download link into "Recommended"; delete those without a link, leaving no empty placeholders.
- For systems that have a valid download source and are kept, add the corresponding distro icon on the left side of the card.

### DroidLinux 0.0.9 Update Notes (11 items)

#### Item 1 · Animation completion (designated drawers unified to the Monet color picker's expand animation)

- Fill in the currently missing transition animations, including opening a container and entering the terminal, switching between sub-items in Settings, and opening the terminal color picker drawer.
- The Monet color picker already has an animation but the terminal color picker does not; add the same animation to the terminal color picker and use the same expand animation.
- Only these three — expanding "More systems", the version list next to download systems, and the terminal color picker — are unified to the Monet color expand animation; do not unify other drawers to the Monet animation.
- Besides the above, add animations wherever state changes, including but not limited to: opening and closing containers; switching between the toolbar and keyboard inside a container; expanding and closing the info bar; switching top-level pages; switching sub-pages in Settings; theme switch transitions and more.

#### Item 2 · Drawer style and interaction unification

- The terminal color drawer and its options do not match the Monet color drawer in appearance; unify them to one style.
- The three — "More systems" expand, the version list next to download systems, and the terminal color picker — are unified in both layout and interaction into one expandable pop-up drawer interaction; the terminal color picker should also appear as a pop-up drawer tied to the interface, like the Monet color picker.
- Isolate nested scrolling inside drawers: once the inner list reaches its end, it must not drag the outer page to scroll.

#### Item 3 · Floating window fixes

- The "×" in the top-right corner should only close the floating window and not end the running system session in the background; currently it shuts the system down directly and must be fixed.
- The floating window supports resizing by dragging its four corners or edges.
- The docked side strip should be narrower, with no text — just a line indicating the running state.
- Shrink the font size inside the floating window to almost the minimum.

#### Item 4 · Fedora startup fix

- Fix Fedora 45 failing to start:
- WARNING: linker: Warning: ".../lib/arm64/libproot.so" has unsupported flags 0x8000081 (ignoring unsupported flags)
- proot error: '/bin/bash' not found (root = .../rootfs, cwd = /root, $PATH=(null))
- fatal error: see 'libproot.so --help'
- [session ended, exit code 1]

#### Item 5 · Download page and mirror site overhaul

- Swap the card button positions: "Download latest" on the left, "Version select" with a downward chevron on the right.
- After expanding the version list, each item shows that version's size (MB).
- Change version ordering so the newest is at the top and the oldest at the bottom, and verify the actually fetched order is indeed newest to oldest.
- Systems under "More" do not get mirror sites.
- Systems whose links or versions cannot be read cannot be downloaded and are removed from the list; keep only systems whose links and versions can be read — the rest can be added via local import.
- Replace the per-system mirror input boxes in Download settings with one master "Mirror" switch: on = use mirrors by default, off = use official sources by default; systems without a mirror are unaffected.
- Add an "Edit mirrors" button below; tapping it lets you edit mirror sites, mainly for the few systems recommended on the download home page; also find available mirrors on your own and fill them in as defaults.

#### Item 6 · ADB Shell "auto-read current status" changed to on-device testing

- Drop the existing reading method; ADB detection cannot be used either, because it cannot detect without an ADB connection.
- Instead, spawn a few dozen child processes locally, wait a while and see whether they get killed, judging the child-process limit state from the actual result.
- If the system offers a corresponding syscall interface or API, check it and adopt it where feasible.

#### Item 7 · Terminal overhaul

- The bottom status bar keeps only: running or not, container name, memory; no FPS — the former FPS slot now shows memory.
- Remove the "Float", settings and log toggles on the right; replace them with an upward-pointing triangle expand icon.
- Tapping the upward expand hides the bottom function bar or on-screen keyboard automatically; if the keyboard is floating, it can coexist with the expanded panel.
- After hiding, the bottom status bar expands upward to about where the toolbar top used to be; the panel shows detailed runtime info such as memory and CPU usage, plus a scrollable compact live log box.
- In landscape the screen is split into left and right halves: the info bar sits directly in the upper part of the left half without taking the bottom toolbar; if the on-screen keyboard is opened, or the toolbar or keyboard is floating, it collapses into a narrow strip on the left showing the currently running system and brief info, keeping the expand entry below; the terminal content layout makes room automatically and does not overlap the info bar.
- The info bar shows the real-time terminal size — columns × rows or dimensions — both expanded and collapsed; in the collapsed state it shows no memory or FPS, keeping only the running system, brief status and terminal size.
- Two-finger pinch-in can zoom out further; the maximum zoom stays unchanged; each zoom syncs the font size in terminal settings in real time.
- After each zoom, recompute how many columns × rows fit in the current half-screen area and show that size in real time.
- In landscape, make the toolbar and keyboard a little smaller, and keep their dimensions / footprint consistent.
- The toolbar also supports floating: when floating it is a standalone floating window that can switch in real time between "toolbar" and "PC keyboard".
- Two-finger gestures: zoom is only triggered by a clear spread or pinch; two-finger swipe up scrolls back to earlier content; two-finger swipe left or right switches terminals, and does nothing when there is no other terminal.
- Left/right swipe switching needs a trigger zone of a fixed pixel range at each screen edge, active only on the upper half or top 1/3 of the screen to avoid accidental triggers.

#### Item 8 · Bottom navigation expanded to 5 pages

- Add a "Desktop" page between "Containers" and "Downloads": Containers → Desktop → Downloads → … (5 items in total).
- Opening "Desktop" shows a placeholder noting that Wayland graphical interface support is planned and not yet available.

#### Item 9 · Package installation and coreutils security check fixes

- Fix the error when installing fastfetch on Ubuntu 26.1: Security violation: Requested utility 'rm' does not match executable name: /usr/bin/coreutils, and rm command for cleanup subprocess failed with exit status 1, which causes dpkg unpacking to fail and fastfetch: command not found.
- Also fix the same kind of error when starting the shell: Security violation: Requested utility 'dircolors' does not match executable name: /usr/bin/coreutils.
- Investigate the debconf warning that the Dialog and Readline frontends cannot be initialized (missing Term/ReadLine.pm) and it falls back to Teletype.
- Handle the startup linker warning: libproot.so has unsupported flags DT_FLAGS_1 0x8000081 (ignoring unsupported flags).
- Goal: let dpkg and apt run coreutils tools such as rm normally without triggering proot security-check errors.

#### Item 10 · UI layout adjustments

- Reserve only the height of two lines of description text under the title, computed for two lines at the same font size.
- Shift the title and description down on every page, leaving more top blank space — by about the height of 3 lines of description text — including Terminal & keyboard, Downloads, Containers, Settings and every other page.
- Do not make page titles (such as "Downloads") too bold, but increase the font size a little.
- Slightly increase the left/right margins, moving content farther from the screen edges — even 10 px more is fine.

#### Item 11 · "About" page redesign + auto update wrap-up

- Top-left block shows: app icon, app name, version number, build date and approximate time, author name.
- The right half gets its own rounded rectangle area, split into two with a small gap in between.
- Below, describe open-source info; also include other open-source projects or components actually used, such as aShellYou (Ashallu) etc.
- Add the GitHub repo link https://github.com/75164281/droidlinux/releases with a note: if you find it useful, a Star is welcome.
- Auto update: check GitHub Releases; whenever a version newer than the current one is detected, update automatically.
- This item also wraps up the 0.0.9 update; once done the whole plan is renamed to "Changelog".

### DroidLinux 0.0.8 Full Update Notes (11 items)

**Prerequisites**

- From 0.0.8 on, every release must ship full source code, not only prebuilt .so files:
- Include all Kotlin/Compose sources;
- Include all C/C++ native sources;
- Include the sources of native components such as proot, loader, shim and talloc;
- Include complete build scripts and build instructions;
- Exclude caches and signing private keys such as local.properties, .cxx, .kotlin and build;
- Verify that the source package can be rebuilt in a clean environment.
- Stop publishing debug APKs; use a properly signed release build whose filename contains no "debug".
- Keep using the existing signing key so the 0.0.8 release can be installed directly over 0.0.7 without data loss.
- Bump the version uniformly to versionCode 8, versionName 0.0.8, and sync the in-app version label, User-Agent, backup version number and the version number in theme files.

#### Item 1 · Terminal upgrade

- Reduce the default terminal font size to fix fastfetch and similar tools being incompatible and cramped at the current size.
- Terminal content supports two-finger pinch to zoom the font size, and the zoom level is saved.
- The toolbar must never be covered and must always stay in the operable, visible area.
- Portrait:
- Move the "terminal running" status area from the top to the bottom;
- Raise the toolbar overall, with the status bar below the toolbar;
- When the toolbar is hidden, show a "Show keyboard bar" button at the bottom instead, with the relocated status bar above it.
- Landscape:
- The running-status bar that sits at the bottom in portrait moves to the left in landscape;
- The landscape PC keyboard floats by default and is reduced in size further;
- When the keyboard floats, the terminal display area can be larger;
- When not floating, the keyboard is fixed on the left, and the terminal content shows only on the right side of the keyboard boundary;
- When the keyboard is fixed on the left, the freed top-left area carries the portrait header functions: back, title, status, menu, etc.
- The status bar supports floating:
- After tapping the float button in the status bar, the status bar can float too;
- The status bar and the PC keyboard share one unified "Float" switch; enabling it floats both together;
- Portrait also supports floating.
- While floating, press and hold any blank area inside the keyboard to drag; remove the dedicated drag key and drag handle.
- "Floating" in this item refers to the floating layout of the keyboard, toolbar and status bar, not the background terminal floating window in Item 9.

#### Item 2 · Fix liquid glass control touch issues

- Fix slider bugs: not following the finger, jumping values, accidental touches and broken touch states.
- Redo the touch logic against the official repository:
- Port the inspectDragGestures logic from the official DragGestureInspector;
- Correctly handle down, drag, cancel, multi-pointer takeover and already-consumed events;
- Rewrite DampedDragAnimation.modifier and InteractiveHighlight.gestureModifier;
- DSlider follows the official approach: only the thumb drags, the track only handles tap-to-position;
- Remove the second overlapping drag gesture on the track;
- Fix touch handling for DSwitch and the Dock as well.
- Fix the case where a slider inside a vertically scrollable page has page scrolling swallowed by extra gestures, or the slider keeps computing from old state after the scroll gesture is stolen.
- Optimize liquid glass buttons and sliders together so positions and touch areas are accurate in portrait and landscape, with no misalignment or occlusion.

#### Item 3 · Fix system startup failure

- Fix Fedora 45 and Ubuntu 26.10 failing to start, while keeping Ubuntu 26.04 booting normally.
- Direct causes located:
- The startup flow hard-codes /usr/bin/env -i inside the guest as the entry;
- Ubuntu 26.10's new uutils coreutils has a multi-call binary security check: when invoked via /usr/bin/env the real executable is /usr/bin/coreutils, the name does not match and it is rejected with "Security violation: Requested utility 'env' does not match executable name";
- Fedora 45 reports "proot error: '/usr/bin/env' not found" and "$PATH=(null)", meaning that rootfs's path, symlink structure or environment initialization doesn't match the current fixed configuration; the same paths and arguments cannot be hard-coded for every distro.
- Fix plan:
- Drop the dependency on /usr/bin/env -i inside the guest;
- Have the app construct a clean environment for the proot process, then execute the guest shell directly;
- Auto-read rootfs structure info (e.g. /etc/os-release, /bin/sh, /usr/bin/sh, /usr/bin/env, /usr/bin/coreutils, merged-usr symlink layout, etc.) and choose suitable configuration per distro and version;
- Auto-detect and choose a suitable shell;
- Set PATH and the initial environment properly for the guest to avoid $PATH=(null);
- Upgrade proot and loader to the latest available versions;
- Keep the mechanism of tuning parameters per distro and version, while allowing auto-detection of the rootfs to adapt the configuration.
- Acceptance criteria: Fedora 45, Ubuntu 26.10 and Ubuntu 26.04 all boot into an interactive shell.

#### Item 4 · Global scaling and text size

- Add "Global scale" in Settings → Appearance, adjustable in percent:
- Presets such as 75%, 100%, 125%, 150%;
- Custom percentage;
- "Auto fit".
- Add three in-app text sizes: Small, Standard, Large.
- Text size is controlled by the app itself; it does not call or follow system font settings.
- Scaling and font size apply to all pages, settings rows, dialogs, the bottom navigation bar and terminal UI components.

#### Item 5 · Download system rebuild

**System list**

- Distros shown directly on the download home page:
- Existing 7: Ubuntu, Debian, Fedora, Alpine, Arch Linux ARM, Kali Linux, Void Linux;
- New: Manjaro ARM, Deepin, openSUSE, Rocky Linux (openSUSE's Leap/Tumbleweed appear in the version list).
- The rest of the first batch are grouped under "More" at the bottom of the download page:
- Devuan, Trisquel, Artix Linux (ARMtix), Chimera Linux, Adelie Linux, ALT Linux, openKylin, Pardus, AlmaLinux, Oracle Linux, CentOS Stream, Amazon Linux 2023, RHEL UBI 9, openEuler, Gentoo, Slackware AArch64, Parrot OS, etc.
- The second batch of experimental systems also goes under "More", clearly marked "Experimental":
- NixOS, OpenWrt, Azure Linux, Photon OS, OpenAnolis, Alibaba Cloud Linux, TencentOS Server, Raspberry Pi OS 64-bit, Armbian, DietPi, postmarketOS, BusyBox minimal rootfs, etc.
- Systems under "More" do not fetch version info live on the home page:
- No preloading, no batch requests when opening the download page;
- Only after opening a system's download page does it start fetching the latest version and version list;
- Download is only available after the fetch succeeds.

**Versions and directory**

- The "Go to terminal" transition screen after download shows for at most about 3 seconds.
- The app stores no distro version numbers or sizes:
- Remove hard-coded version lists;
- Remove built-in version number and size data;
- Version, size and download URL are all read live.
- Version list as a drawer:
- Tap to expand;
- Vertical scrolling container inside;
- Scrolls through many versions, from oldest to newest;
- "More" provides the entry to download the selected version.
- Version button and badge:
- The version menu does not hard-code version numbers;
- When the selected version isn't the latest, the button shows "Download XX version", not "Download latest";
- "Download latest" only shows when the latest version is selected;
- The "Latest version" badge stays in sync with the official directory in real time.
- Download source adapters:
- Official directory parsing: fetch version directories, file sizes and ARM64 rootfs filenames live;
- LXC image index parsing: use ARM64 distros and versions from the Linux Containers index;
- OCI image parsing: read ARM64 manifests from registries such as Docker Hub, download and merge image layers — for distros without a standalone rootfs archive;
- Each distro has its own configuration: version rules, mirrors, default shell, package manager and experimental flag.
- Versions without an available ARM64 file or that cannot boot are not listed as downloadable.

**Download settings and behavior**

- Add a "Download settings" entry in Settings.
- Add a settings button at the top-right of the download page opening the same download settings page — one unified settings page for both.
- Each system's download can be configured with its own mirror.
- Downloads support resume and auto-reconnect after disconnection; downloaded parts are kept and resumed.
- Downloads have no fixed timeout limit and are not aborted just because they take long.
- Optionally enable "Auto verify" to check file integrity after download, such as SHA256 or the official checksum.
- After download, a confirmation screen appears first; extract and import into a container only after the user confirms; cancel, retry or re-download are also available.

#### Item 6 · Unified interaction for color schemes, version fetching and Monet palette

- Terminal color schemes, software version fetching and Monet palette all use the same control style.
- No longer full-screen, and no full-screen dialog; tapping expands a small scroll box inside the page.
- The scroll box is a vertical scrolling container that can scroll down, with a reasonable maximum height.
- Terminal color schemes change from a dialog to an in-page expanding vertical list.
- Monet palette changes from a spread-out big grid to the same small vertical scroll box.
- The version list uses the same drawer-style scroll design.

#### Item 7 · Global animations and appearance upgrade

**Global animations**

- The About page and Appearance page in Settings, every page transition, every entry into the terminal and every dialog must be animated.
- Same kind of operation uses one animation type: page transitions share one animation, dialogs share one animation.
- Animations must be refined, using nonlinear motion with acceleration and physical feel, not just ordinary easing curves.
- Global animation coverage reaches 100%, including page transitions, dialogs, entering the terminal, theme and gradient switching, drawer expand/collapse, home terminal card height changes, floating window expand/collapse/show/hide, side indent/expand, etc.

**Theme mode and theme selection**

- Theme mode (Follow system, Light, Dark) becomes a segmented sliding selector inside a rounded rectangle, similar to the bottom Dock's sliding selection, but without liquid glass.
- As the thumb slides to an option, the text below changes color in real time following the thumb edge; computation stops once sliding stops.
- Theme 1, Theme 2 and Custom use the same style of selection.
- Custom dark theme color and light theme color are set in a separate box below.
- Export theme and Import theme use the same design.
- Custom gradient wallpaper in Background and the solid color theme also use this design.

**Gradients and colors**

- Gradient direction as a drawer, including:
- Up, down, left, right;
- The four diagonals;
- 8 directions in total;
- Plus "Dynamic gradient".
- Dynamic gradient is a global background effect that moves continuously and slowly.
- Theme gradient uses dynamic gradient by default and renders that background behind the UI.
- The number of gradient stops supports from few to many, i.e. 2–8 color nodes.
- Every custom color place supports stepless adjustment:
- Large HSV pick area;
- Rainbow hue bar;
- A two-color gradient bar of the original and new color;
- Direct color code input, e.g. #RRGGBB, #AARRGGBB.

**Card transparency, frost and performance**

- Card transparency and frost are off by default.
- Add a "Solid mode" below the card transparency and frost sliders; when on, all transparency and frost computations are disabled.
- Transparency can settle every 0.1 seconds.
- The frost refresh interval is chosen among 0.5s, 1s and 2s after evaluating performance.
- With transparency and frost enabled, no real-time computation; refresh is throttled to the intervals above.
- Frost continues with the optimized approach.
- Card transparency, frost, follow-theme-color, theme-color instant change and show-FPS sliders all use the slider style from the liquid glass resource library.

**UI boundary and top baseline**

- Between the bottom navigation bar and the screen bottom there are two boundaries; currently the upper one is shorter and the lower one longer:
- Make the shorter upper boundary match the longer lower boundary;
- Match exactly even if the difference is only tiny.
- This boundary only constrains layout and is completely invisible:
- No line, divider or mask edge is shown;
- The bottom area directly reads and continues the wallpaper content below, so no "invisible seam" break.
- The top boundary uses "one large title + three lines of description text" as the fixed calculation baseline:
- Changed from two lines to three;
- Regardless of how much content is actually shown, the top boundary reserves space for three lines.
- All pages, including About and diagnostic logs, must not cross the invisible bottom boundary.

#### Item 8 · ADB Shell and child-process restriction

- Add an "ADB Shell" entry in Settings; the page title inside is literally "ADB Shell".
- The top of the page provides:
- "Connect wireless debugging" button;
- "Connect Shizuku" button;
- Current connection status display.
- First section: child process settings
- Auto-read whether the child-process restriction is currently disabled and show the status clearly;
- Do not auto-judge the Android version; instead give two execution paths and explanations:
- Android 14 and above: adjustable in system settings → Developer options;
- Android 13 and below: use wireless debugging or Shizuku together with this app's helper adjustment;
- The app integrates both wireless debugging and Shizuku execution capabilities.
- Second section: ADB command execution
- For running other ADB commands and system commands;
- A temporary terminal at the bottom of the page lets you type, execute and view output without affecting the main terminal session.
- Refer to the implementation of DP-Hridayan/aShellYou:
- Shizuku path: bind the service via Shizuku API/Provider, start shell processes with UserService/Binder;
- Wireless debugging path: built-in ADB protocol library supporting pairing code or QR pairing, mDNS discovery, TLS/TCP connection and shell stream execution, without depending on an external adb executable;
- Refer to its approach and dependency choices; note its GPL-3.0 license — do not copy its code wholesale.

#### Item 9 · Background running and terminal floating window

**Background running**

- Terminal supports background running:
- Exiting the terminal does not end the session immediately;
- Multiple terminals can run in the background at the same time;
- With one terminal page open, another background terminal can be operated at the same time via the floating window — two terminals in use at once.
- Home terminal card:
- Running terminals are marked "Running";
- A running terminal's card is slightly taller; title font not too large;
- Below the card show a stop button and simple running stats: memory in MB, CPU usage, etc.;
- Non-running cards return to normal height;
- Card height changes when toggling running/stopped use the global animation.

**Terminal floating window**

- Provide a floating window for background terminals:
- Top has a pin button and a close button;
- Supports quick input inside;
- Suited to watching progress and task status.
- When unpinned:
- Freely draggable;
- Dragging to a screen edge auto-indents and docks to the edge.
- When pinned:
- Position fixed; not draggable and does not auto-indent.
- The indented side handle:
- Double-tap to expand and quickly switch terminals.
- Inside the terminal content area:
- A two-finger horizontal swipe over a distance switches terminals;
- Prefers running terminals, but can also switch to non-running ones;
- No switching when there are no extra terminals;
- This gesture must be distinguished from the two-finger pinch zoom in Item 1 to avoid conflicts.
- Floating window expand, collapse, indent, drag feedback and card height changes all fall under global animation coverage.

#### Item 10 · Detailed terminal logs, unified export, backup/restore and storage

- Add a "Verbose logging" switch in terminal settings:
- When on, the "runtime log" in diagnostic logs is recorded more fully and in more detail;
- When off, revert to the normal log level.
- All exported content goes under Download/DroidLinux/, split into subfolders by purpose:
- log/: various log files;
- terminal_history/: terminal history, used when exporting terminal records.
- Backup and restore changes:
- Support exporting a single container as a standalone backup package including the system and all files inside the container;
- Exported single containers can be re-imported and added back at any time;
- Not limited to batch backup — export and restore can be done per container.
- Storage management enhancements:
- Storage cleanup can clear not only containers but also logs and other data;
- The Storage page shows and manages containers, logs and other usage together.
- Reuse the existing "Advanced" area in Settings without adding a second "Advanced" page:
- Organize infrequently used, advanced or hidden-by-default settings into the existing "Advanced" area;
- So the Advanced area no longer has very few entries and looks empty.

#### Item 11 · Theme accent and secondary color system

- Each theme can now set an accent color and a secondary color separately.
- The two colors can have contrasting styles, forming a complementary pairing.
- Accent and secondary colors are preset for each theme in the Monet palette:
- All current 32 themes get a secondary color;
- The secondary color's lightness differs for dark mode and light mode;
- Try to find a contrasting yet harmonious secondary color for every theme.
- Color allocation when applied:
- Most UI and all main pages use the accent color;
- The secondary color is only used for small buttons, local accents in the bottom navigation bar, small-area highlights, etc.;
- Accent drives the overall style; secondary is only a small-proportion accent.
- Accent saturation tiers:
- Global saturation must not be too high everywhere;
- Use high saturation only at important places;
- Parts already desaturated, such as edge outlines, stay unchanged;
- The secondary color is also divided into tiers, avoiding the same intensity everywhere.

### DroidLinux 0.0.7 Update Notes (Minor update, 5 items)

#### Item 1 · Navigation bar

- Portrait restores the original full-width horizontal bottom bar; in landscape the navigation bar stays horizontal, fixed at 232dp wide in the bottom-left corner, no longer turning into a vertical side bar.

#### Item 2 · Invisible boundary

- At the bottom only an invisible clipping boundary remains; the line is no longer drawn, and page content still does not cross the Dock.

#### Item 3 · Frost rollback

- Revert 0.0.6's noise-simulated frost and default-off; restore the real Backdrop blur, with defaults back to transparency 68% and frost 18dp; the 1/0 defaults left by 0.0.6 migrate back automatically.

#### Item 4 · Liquid glass button

- DButton is ported from the official LiquidButton, adding vibrancy, blur(2dp), lens(12/24dp), finger-following interactive highlight, and press scale/translation; inside dialogs without Backdrop it automatically falls back to a solid button.

#### Item 5 · Sliders and switches

- Fix the bug where sliders still used the old track width after switching between portrait and landscape; sliders now align exactly to both track ends (0 at left, 1 at right) and the tap position maps to the slider center; switches use a fixed 64×28 track and 40×24 knob, consistent in landscape and portrait.

### DroidLinux 0.0.6 Update Notes (11 items)

#### Item 1 · Glass navigation bar (Dock) adaptation and layout

- Fix the bug where clicks and drags do not respond in landscape even though the proportions look normal.
- Shorten the navigation bar overall; don't stretch it so long.
- Portrait: horizontal at the bottom, horizontally centered.
- Small-screen landscape: still on the left, shortened and vertically centered.
- Large-screen landscape: put the navigation bar in the bottom-left corner.
- Keep the current proportional look.

#### Item 2 · Download version menu synced with the latest release

- Investigate and fix the Ubuntu "latest" anomaly, e.g. 27.04 which does not exist officially.
- Do not hard-code the version menu; read official version info in real time.
- Add a download button at the bottom of the "More" dialog.
- The main card button follows the selected version: "Download latest" for the latest, "Download XX version" otherwise.
- The "Latest version" badge stays in sync with the official source in real time.

#### Item 3 · Monet palette and terminal color schemes

- Continue expanding Monet palette presets — as many as possible.
- Terminal color schemes in terminal settings: no big grid, no horizontal scroll; instead open a vertically scrolling list on tap.

#### Item 4 · PC virtual keyboard remake

- Small screens go back to the original keyboard look; large screens or landscape use the current square keycaps.
- Fix the difference between the keyboard's overall position and a real PC keyboard.
- Redo the way special keys are brought up.
- Make the three QWER letter rows staggered like a real keyboard.
- Keep and fine-tune the current arrow key layout.

#### Item 5 · "New" button position on the home screen

- Move it to a position slightly below the vertical center of the screen; keep as is if it doesn't look good.

#### Item 6 · Page header and FPS on every page

- Every page (Containers, Downloads, Settings, etc.) needs a top title bar and subtitle.
- Unify the spacing between title bar and subtitle.
- Tidy the FPS display position on the home screen so it doesn't clash with the title or other elements.

#### Item 7 · Bottom boundary and occlusion fix

- Draw an explicit boundary line at the bottom bar; no page UI may cross it or be covered by the bottom bar.
- Cover the About page open-source info, the diagnostic log page's log panel, and all pages.
- All scrollable content scrolls above the boundary and leaves bottom padding.

#### Item 8 · Appearance page controls remake

- "Follow system / Light / Dark" becomes a three-segment control inside one rounded rectangle; tapping a segment highlights it.
- "Theme 1 / Theme 2 / Custom" becomes a segmented control too.
- Move custom dark theme color and light theme color to a separate box below.
- "Export theme / Import theme" uses the same segmented button design.
- Background mode "Solid / Theme gradient / Custom gradient / Wallpaper" also becomes segmented.
- Custom gradient supports direction, and colors support a variable number of stops, from few to many.

#### Item 9 · Card transparency/frost defaults and performance optimization

- Card transparency and frost are off by default: opaque, no frost.
- When enabled, frost follows the optimized approach: light preview while dragging the slider, commit the full value on release; simulate frost with translucent tint + top highlight + subtle texture, and pre-blur the wallpaper; reduce recomposition and avoid rendering off-screen cards.

#### Item 10 · Settings controls use official liquid glass library components

- Card transparency slider, frost slider, follow-theme-color switch, theme-color outline switch and show-FPS switch now use the official slider and switch from the AndroidLiquidGlass liquid glass resource library.

#### Item 11 · True continuous color adjustment everywhere colors are customizable

- Every customizable color supports continuous stepless adjustment.
- Including but not limited to:
- Direct color code input (HEX).
- Drag-to-pick on a large color area (like an HSV palette).
- A slider with a two-color gradient bar for stepless brightness/saturation/hue.
- Covers all custom color entries: theme color, background gradient colors, card colors, terminal colors, etc., for more customization freedom.

### DroidLinux 0.0.5 Update Notes (11 items)

Prerequisites: Set up a headless Android emulator + an automated screenshot pipeline; after each build, actually launch the app and inspect the screenshots for UI and runtime issues.

#### Item 1 · Container startup failure

- Fedora and Ubuntu both fail to enter the terminal after installation; the container fails to start. Handled as the top-priority issue.

#### Item 2 · Temporarily remove the Software page

- Temporarily disable and remove the content of the "Software" page, while keeping the "Software" tab in the bottom Dock for future features.

#### Item 3 · Remove redundant UI styles

- Remove both the Miuix and Material UI styles and their entries; keep only the in-house style.

#### Item 4 · Collapsible color panels

- Change the Monet color schemes and terminal custom colors to the common web-style expandable/collapsible accordion pattern, replacing the current broken expand/collapse interaction.

#### Item 5 · Terminal history

- Terminal history can be set to unlimited lines.
- Support exporting history records.
- Support clearing history; a second confirmation is required before clearing.

#### Item 6 · Card appearance and settings

- Keep the current independent rounded-card design; do not merge cards together or separate them with white lines.
- Change card corners to a better-looking continuous-curvature rounded rectangle.
- Increase transparency and add a frosted feel to cards (dark black / light white).
- Add card settings in Appearance: transparency, frost level, whether to follow the theme color, custom color.

#### Item 7 · Major keyboard overhaul

- Arrow keys of the PC virtual keyboard stay inside the main key area; only fine-tune their position within the original area while keeping the inverted-trapezoid arrangement — do not move them out or add an extra standalone row.
- Unify key proportions and spacing rules for portrait and landscape, scaling only with the overall screen; fix the portrait issues of keys being too long/flat, horizontal spacing too large and vertical spacing too small.
- Key labels on both the PC virtual keyboard and the bottom toolbar must not overflow the keycap bounds; compute one font size based on the longest label and apply it to all keys (symbol, function and letter keys).
- Add an accent-color switch to the 4th function row: when enabled, key backgrounds become a translucent, lighter, less saturated accent color while text color stays unchanged.
- The 4th row is customizable; default 7 keys: Input method / Copy / Paste / Settings / Hide / Float / Keyboard.
- Replace the rightmost "Paste" on the 3rd row with "Enter".
- Row 1: ESC / — HOME ↑ END PGUP
- Row 2: ⇤(TAB) CTRL ALT ← ↓ → PGDN
- Row 3: ^C ^D | ~ \ - Enter
- No longer distinguish portrait and landscape; the floating keyboard works in any orientation.
- Remove the "Landscape/tablet floating keyboard" switch in terminal settings.
- Floating mode is off by default; tap "Float" on the 4th row to enable, tap again to disable.
- The "Hide" key hides the key bar; "Enter" sends Enter.

#### Item 8 · Official distro icons

- On the download page and the container list on the home page, replace the first-letter square with each distro's official icon / logo in the top-left corner.

#### Item 9 · Major UI hierarchy overhaul

- Redesign the overall primary/secondary hierarchy: elements must not all be equally prominent; highlight key content and push secondary content back.
- Do not use the same bright theme color for all component outlines; lower them by at least one level to a dimmer shade of the same hue, using a stronger accent only for key components.

#### Item 10 · Local custom rootfs import

- The download page supports picking a rootfs archive ( .tar / .tar.xz / .tar.gz ) locally to import and install as a container; the link and distro configuration methods already exist and are not duplicated.

#### Item 11 · Complete the official slider interaction for the bottom Dock

- I checked the LiquidBottomTabs source of the official AndroidLiquidGlass sample: the slider you mean is the selected block that can be pressed and dragged left/right, snapping back to the matching tab on release; the current implementation only has tap-scale and indeed does not use this interaction.
- 0.0.5 must implement it with the official original parameters, without changing values on our own:
- Dock height 64dp, padding 4dp; slider size 56dp, width 1 / number of tabs;
- pressedScale = 78f / 56f, initialScale = 1f, visibilityThreshold = 0.001f;
- During drag, convert the index by horizontal displacement divided by one tab's width; round and snap on release;
- The whole Dock uses blur(8dp), lens(24dp, 24dp), vibrancy();
- The slider uses lens(10dp * progress, 14dp * progress, chromaticAberration = true), with highlight, shadow and velocity stretch;
- While dragging, the whole panel shifts 4dp with EaseOut based on the offset; after release it springs back with spring(1f, 300f, 0.5f);
- The selected icon scales from 1f to 1.2f by progress.
- In landscape or on tablets, the left vertical Dock uses the same interaction with vertical dragging.
