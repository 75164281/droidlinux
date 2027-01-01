package com.ymd.linux.core

import android.content.Context
import java.io.File

/**
 * proot 相关二进制的定位（v0.0.4，targetSdk 37 改造）。
 *
 * Android 10+（targetSdk 29+）禁止执行应用可写数据目录里的文件，所以 proot 不能
 * 再释放到 filesDir 里执行，改成打包进 jniLibs，由系统解压到只读的 nativeLibraryDir：
 *   nativeLibraryDir/libproot.so          （原 proot，已 patchelf 改依赖名）
 *   nativeLibraryDir/libtalloc.so         （原 libtalloc.so.2）
 *   nativeLibraryDir/libandroid_shmem.so  （原 libandroid-shmem.so）
 *   nativeLibraryDir/libproot_loader.so   （原 loader，proot 作为数据读取）
 * 其余可写的临时目录、链接目录仍放在 filesDir。
 */
object Binaries {
    @Volatile
    private var ready = false

    @Synchronized
    fun ensure(ctx: Context) {
        if (ready) return
        val base = ctx.filesDir
        File(base, "tmp").mkdirs()
        File(base, "l2s").mkdirs()
        File(base, "files").mkdirs()
        ready = true
    }

    fun nativeDir(ctx: Context): File = File(ctx.applicationInfo.nativeLibraryDir)

    fun prootFile(ctx: Context): File = File(nativeDir(ctx), "libproot.so")

    fun loaderFile(ctx: Context): File = File(nativeDir(ctx), "libproot_loader.so")
}
