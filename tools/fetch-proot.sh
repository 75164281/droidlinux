#!/usr/bin/env bash
# 重新获取 assets/proot 下的 proot 二进制及其依赖（仅在需要升级 proot 时用）。
# 来源：Termux 官方 apt 仓库 https://packages.termux.dev/apt/termux-main/pool/main/
set -euo pipefail

BASE="https://packages.termux.dev/apt/termux-main/pool/main"
OUT="$(cd "$(dirname "$0")/.." && pwd)/app/src/main/assets/proot"
TMP="$(mktemp -d)"
mkdir -p "$OUT/lib" "$TMP/x"

curl -fsSL -o "$TMP/proot.deb"   "$BASE/p/proot/proot_5.1.107.106_aarch64.deb"
curl -fsSL -o "$TMP/talloc.deb"  "$BASE/libt/libtalloc/libtalloc_2.6.0_aarch64.deb"
curl -fsSL -o "$TMP/shmem.deb"   "$BASE/liba/libandroid-shmem/libandroid-shmem_0.7_aarch64.deb"

for f in proot talloc shmem; do dpkg-deb -x "$TMP/$f.deb" "$TMP/x/$f"; done

cp "$TMP/x/proot/data/data/com.termux/files/usr/bin/proot"                "$OUT/proot"
cp "$TMP/x/proot/data/data/com.termux/files/usr/libexec/proot/loader"      "$OUT/loader"
cp "$TMP/x/proot/data/data/com.termux/files/usr/libexec/proot/loader32"    "$OUT/loader32"
cp "$TMP/x/talloc/data/data/com.termux/files/usr/lib/libtalloc.so.2.6.0"   "$OUT/lib/libtalloc.so.2"
cp "$TMP/x/shmem/data/data/com.termux/files/usr/lib/libandroid-shmem.so"   "$OUT/lib/libandroid-shmem.so"

# 写入 RUNPATH=$ORIGIN：Android 7+ 起 bionic linker 不再认应用的 LD_LIBRARY_PATH
patchelf --set-rpath '$ORIGIN' "$OUT/proot"

rm -rf "$TMP"
echo "done -> $OUT"
readelf -d "$OUT/proot" | grep -E 'NEEDED|RUNPATH'