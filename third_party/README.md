# 第三方源码（DroidLinux 0.0.8）

本目录收录应用内使用的 proot 相关源码，供审计与自行重新编译：

- `proot/`：proot 5.1.x 源码（含 `src/loader/loader.c` 加载器源码）。
- `libandroid-shmem/`：libandroid-shmem 源码（Android ashmem 兼容层）。
- `talloc/`：talloc 2.4.2 源码（Samba，LGPL-3.0-or-later；header 位于 `talloc/talloc.h`）。

预编译好的 arm64-v8a 动态库放在 `app/src/main/jniLibs/arm64-v8a/`：
`libproot.so`、`libproot_loader.so`、`libtalloc.so`、`libandroid_shmem.so`。
`tools/fetch-proot.sh` 记录从 Termux 仓库获取对应二进制的来源与版本。
