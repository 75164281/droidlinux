# DroidLinux

**语言 / Language：** [简体中文](#简体中文) · [English](#english)

---

## 简体中文

DroidLinux 是一个能在 Android 手机或平板上跑 Linux 的开源小工具。不用给手机 root，就能用 proot 启动各种 ARM64 Linux 系统；已 root 的设备还可以试试实验性的 chroot 模式。

### 它能做什么

- **装各种 Linux**：Alpine、Debian、Ubuntu、Fedora、openSUSE、Rocky Linux、Manjaro ARM、Deepin、Kali、Arch Linux ARM、Void 等，下载时可以直接选版本。
- **下载省心**：支持断点续传、断线重连、镜像站、校验，下载完也能确认后再导入；本地已有 rootfs 也可以直接导入。
- **终端功能齐全**：内置终端和虚拟键盘，可以同时挂多个后台会话，支持悬浮窗终端、双指缩放、滑动切换终端、换配色和自定义按键。
- **界面好看也好调**：原生 Jetpack Compose 写的，有液态玻璃、莫奈配色、深浅主题、渐变背景、壁纸、全局缩放这些外观设置。
- **数据能带走**：设置、日志、终端历史都能导出；单个容器还能整个打包备份，之后随时导回来。
- **附带 ADB Shell**：可以看子进程限制状态、查无线调试 / Shizuku 状态，还能开个临时终端跑命令。

### 以后想做什么

以后想加一个「桌面」页面，让它在 Android 上也能跑 Wayland 图形环境和 Linux 桌面，目前先放了个占位提示。

项目地址：<https://github.com/75164281/droidlinux>  
觉得好用的话，欢迎点个 Star。

---

## English

DroidLinux is a small open-source tool that runs Linux on Android phones and tablets. No root required — it boots various ARM64 Linux systems with proot; on rooted devices you can also try the experimental chroot mode.

### What it can do

- **Install all kinds of Linux**: Alpine, Debian, Ubuntu, Fedora, openSUSE, Rocky Linux, Manjaro ARM, Deepin, Kali, Arch Linux ARM, Void and more — pick the version right when you download.
- **Hassle-free downloads**: resume, auto-reconnect, mirror sites and checksum verification; confirm before importing after download; you can also import an existing local rootfs directly.
- **Full-featured terminal**: built-in terminal and virtual keyboard, multiple background sessions at once, floating terminal window, two-finger zoom, swipe to switch terminals, color schemes and custom keys.
- **Good-looking and easy to tweak**: written in native Jetpack Compose, with liquid glass, Monet color palettes, light/dark themes, gradient backgrounds, wallpapers and global scaling.
- **Data you can take away**: settings, logs and terminal history can all be exported; each container can be packed into a full backup and restored later at any time.
- **Built-in ADB Shell**: check the child-process limit status, wireless debugging / Shizuku status, and open a temporary terminal to run commands.

### What's planned

We plan to add a "Desktop" page to run Wayland graphical environments and Linux desktops on Android; for now there is just a placeholder.

Project: <https://github.com/75164281/droidlinux>  
If you find it useful, a Star is welcome.
