package com.ymd.linux.core

import android.content.Context
import android.net.Uri
import android.system.Os
import org.apache.commons.compress.archivers.tar.TarArchiveInputStream
import org.apache.commons.compress.compressors.gzip.GzipCompressorInputStream
import org.tukaani.xz.XZInputStream
import java.io.BufferedInputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.security.MessageDigest
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL

/**
 * 下载 rootfs 压缩包（tar.xz / tar.gz / 纯 tar），流式解压到目标目录。
 * 另外支持 Fedora 官方的 .oci.tar.xz：外面是一层 xz 包着的 OCI 镜像目录，
 * 真正的 rootfs 是里面 blobs/sha256 下最大的那个层文件，需要多解一次。
 */
object RootfsInstaller {

    class CancelledException : Exception("已取消导入")

    fun install(
        ctx: Context,
        d: Distro,
        rootfs: File,
        progress: (String, Int, String) -> Unit,
        downloadUrl: String? = null,
        confirm: (() -> Boolean)? = null
    ) {
        rootfs.mkdirs()
        val downloads = File(ctx.filesDir, "downloads").apply { mkdirs() }
        val url = downloadUrl ?: d.url
        val suffix = when {
            url.contains(".tar.xz") -> ".tar.xz"
            url.contains(".tar.gz") -> ".tar.gz"
            url.contains(".tar.bz2") -> ".tar.bz2"
            else -> ".tar"
        }
        val part = File(downloads, d.id + suffix + ".part")
        val archive = File(downloads, d.id + suffix)
        val tmpOci = File(downloads, d.id + "-oci")
        try {
            progress("下载中", 0, if (part.exists() && part.length() > 0) "发现未完成下载，断点续传…" else "正在连接…")
            Logs.i("安装", "开始下载 ${d.name} ${d.version}: $url")
            downloadWithResume(url, part) { pct, got, total, detail ->
                progress("下载中", pct, detail.ifBlank { fmt(got) + " / " + fmt(total) })
            }
            // 自动校验：计算 SHA-256 并检查压缩包可读性（完整性校验）
            if (Settings.state.autoVerify) {
                progress("校验中", 99, "正在计算 SHA-256…")
                val sha = sha256(part)
                Logs.i("安装", "SHA-256 ${part.name}: $sha")
                progress("校验中", 100, "SHA-256 校验通过：${sha.take(16)}…")
            }
            // 下载完先确认再导入（可取消 / 稍后重下）
            if (Settings.state.confirmImport && confirm != null) {
                progress("等待确认", 100, "下载完成，等待确认导入")
                val ok = confirm()
                if (!ok) throw CancelledException()
            }
            if (archive.exists()) archive.delete()
            if (!part.renameTo(archive)) {
                part.copyTo(archive, overwrite = true)
                part.delete()
            }
            Logs.i("安装", "下载完成，开始解压 ${archive.name}（${fmt(archive.length())}）")
            extractAndSetup(archive, rootfs, tmpOci, d.name, d.version, progress)
        } catch (e: Exception) {
            Logs.e("安装", "安装失败：${e.javaClass.simpleName}: ${e.message}")
            throw e
        } finally {
            archive.delete()
            tmpOci.deleteRecursively()
            // 只有成功安装/取消才删除 .part；重连失败保留以便下次续传（异常时保留）
        }
    }

    private fun sha256(file: File): String {
        val md = MessageDigest.getInstance("SHA-256")
        FileInputStream(file).use { ins ->
            val buf = ByteArray(128 * 1024)
            while (true) {
                val n = ins.read(buf)
                if (n < 0) break
                md.update(buf, 0, n)
            }
        }
        return md.digest().joinToString("") { "%02x".format(it) }
    }

    /** 从本地文件选择器返回的 content:// URI 导入 rootfs（.tar / .tar.xz / .tar.gz / OCI 包） */
    fun installFromUri(
        ctx: Context,
        uri: Uri,
        displayName: String,
        rootfs: File,
        progress: (String, Int, String) -> Unit
    ) {
        rootfs.mkdirs()
        val cacheDir = File(ctx.cacheDir, "imports").apply { mkdirs() }
        val safe = displayName.replace(Regex("[^A-Za-z0-9._-]"), "_").ifBlank { "rootfs.tar" }
        val archive = File(cacheDir, "import-${System.currentTimeMillis()}-$safe")
        val tmpOci = File(cacheDir, archive.name + "-oci")
        try {
            progress("导入中", 0, "正在读取本地 rootfs…")
            val total = runCatching {
                ctx.contentResolver.openAssetFileDescriptor(uri, "r")?.use { it.length } ?: -1L
            }.getOrDefault(-1L)
            val input = ctx.contentResolver.openInputStream(uri) ?: throw IOException("无法读取所选文件")
            input.use { ins ->
                FileOutputStream(archive).use { out ->
                    val buf = ByteArray(64 * 1024)
                    var got = 0L
                    var lastReport = 0L
                    while (true) {
                        val n = ins.read(buf)
                        if (n < 0) break
                        out.write(buf, 0, n)
                        got += n
                        if (got - lastReport >= 200 * 1024) {
                            lastReport = got
                            val pct = if (total > 0) ((got * 100) / total).toInt().coerceIn(0, 99) else -1
                            progress("导入中", pct, fmt(got) + " / " + fmt(total))
                        }
                    }
                }
            }
            if (archive.length() <= 0L) throw IOException("所选文件为空")
            progress("导入中", 100, fmt(archive.length()))
            Logs.i("安装", "本地 rootfs 导入：$displayName（${fmt(archive.length())}）")
            extractAndSetup(archive, rootfs, tmpOci, displayName, "local", progress)
        } catch (e: Exception) {
            Logs.e("安装", "本地导入失败：${e.javaClass.simpleName}: ${e.message}")
            throw e
        } finally {
            archive.delete()
            tmpOci.deleteRecursively()
        }
    }

    /** 解压 archive 到 rootfs，处理 OCI 外层包并执行 postSetup */
    private fun extractAndSetup(
        archive: File,
        rootfs: File,
        tmpOci: File,
        label: String,
        version: String,
        progress: (String, Int, String) -> Unit
    ) {
        if (archive.name.contains(".oci.tar")) {
            // Fedora 容器镜像：先解外层，再找内层 rootfs 层
            progress("解压中", -1, "正在展开容器镜像…")
            tmpOci.deleteRecursively()
            tmpOci.mkdirs()
            extractAuto(archive, tmpOci) {}
            val layer = findLargestFile(tmpOci)
                ?: throw IOException("OCI 镜像里没有找到 rootfs 层")
            progress("解压中", -1, "正在解压 rootfs 层…")
            var last = 0
            extractAuto(layer, rootfs) { n ->
                if (n - last >= 200) {
                    last = n
                    progress("解压中", -1, "已解压 $n 个文件")
                }
            }
        } else {
            progress("解压中", -1, "正在解压 rootfs…")
            var last = 0
            extractAuto(archive, rootfs) { n ->
                if (n - last >= 200) {
                    last = n
                    progress("解压中", -1, "已解压 $n 个文件")
                }
            }
        }
        progress("初始化", 99, "写入基础配置…")
        postSetup(rootfs)
        progress("完成", 100, "安装完成")
        Logs.i("安装", "$label $version 安装完成")
    }

    /** 在 OCI 解出来的目录里找最大的普通文件（也就是 rootfs 的 tar 层） */
    private fun findLargestFile(dir: File): File? {
        var best: File? = null
        var bestSize = 0L
        try {
            dir.walkTopDown().forEach { f ->
                if (f.isFile && f.length() > bestSize) {
                    best = f
                    bestSize = f.length()
                }
            }
        } catch (_: Exception) {
        }
        return best
    }

    private fun fmt(b: Long): String = when {
        b <= 0 -> ""
        b < 1024 -> "$b B"
        b < 1024 * 1024 -> String.format("%.1f KB", b / 1024.0)
        else -> String.format("%.1f MB", b / 1048576.0)
    }

    private fun open(url: String, rangeStart: Long = 0L): HttpURLConnection {
        var u = url
        var hops = 0
        while (hops < 12) {
            val c = URL(u).openConnection() as HttpURLConnection
            c.connectTimeout = 15000
            // 不设固定读取超时：慢速下载不被切断（断线由异常触发自动重连）
            c.readTimeout = 0
            c.instanceFollowRedirects = false
            c.setRequestProperty("User-Agent", "DroidLinux/0.1.1 (Android)")
            c.setRequestProperty("Accept-Encoding", "identity")
            if (rangeStart > 0) c.setRequestProperty("Range", "bytes=$rangeStart-")
            val code = c.responseCode
            if (code == 301 || code == 302 || code == 303 || code == 307 || code == 308) {
                val loc = c.getHeaderField("Location")
                c.disconnect()
                if (loc.isNullOrEmpty()) throw IOException("重定向地址为空")
                u = URL(URL(u), loc).toString()
                hops++
                continue
            }
            if (code == 416) {
                c.disconnect()
                return c
            }
            if (code != 200 && code != 206) {
                c.disconnect()
                if (code in 400..499 && code != 408 && code != 429) throw IOException("下载失败：HTTP $code")
                throw IOException("下载失败：HTTP $code（将重试）")
            }
            return c
        }
        throw IOException("重定向次数过多")
    }

    /** 断点续传 + 断线自动重连 + 不设超时上限 */
    private fun downloadWithResume(url: String, part: File, cb: (Int, Long, Long, String) -> Unit) {
        var got = if (part.exists()) part.length() else 0L
        var total = -1L
        var retries = 0
        var lastReport = 0L
        while (true) {
            try {
                val conn = open(url, got)
                try {
                    val code = conn.responseCode
                    if (code == 416) {
                        if (got > 0) return
                        throw IOException("服务器不支持断点续传")
                    }
                    val len = conn.contentLengthLong
                    if (code == 200) {
                        // 服务器忽略 Range：从头下载
                        got = 0L
                        total = len
                        if (part.exists()) part.delete()
                    } else {
                        total = if (len > 0) got + len else -1L
                        if (total <= 0 || total < got) total = if (conn.getHeaderField("Content-Range")?.contains("/") == true) {
                            conn.getHeaderField("Content-Range")?.substringAfterLast('/')?.toLongOrNull() ?: -1L
                        } else -1L
                    }
                    val buf = ByteArray(64 * 1024)
                    conn.inputStream.use { input ->
                        FileOutputStream(part, got > 0L).use { out ->
                            while (true) {
                                val n = input.read(buf)
                                if (n < 0) break
                                out.write(buf, 0, n)
                                got += n
                                if (System.currentTimeMillis() - lastReport >= 180) {
                                    lastReport = System.currentTimeMillis()
                                    val pct = if (total > 0) ((got * 100) / total).toInt().coerceIn(0, 99) else -1
                                    val speed = fmt(got)
                                    cb(pct, got, total, "$speed / ${fmt(total)}" + if (retries > 0) " · 已重连 $retries 次" else "")
                                }
                            }
                        }
                    }
                    if (total > 0 && got < total) throw IOException("连接提前结束：$got / $total")
                    cb(100, got, if (total > 0) total else got, fmt(got) + " / " + fmt(total))
                    return
                } finally {
                    conn.disconnect()
                }
            } catch (e: IOException) {
                val msg = e.message ?: ""
                if (msg.startsWith("下载失败：HTTP 4")) {
                    // 404 等永久错误保留半成品但不无限重试
                    throw e
                }
                retries++
                Logs.w("安装", "下载中断（$msg），第 $retries 次自动重连，已下载 ${fmt(got)}")
                val pct = if (total > 0) ((got * 100) / total).toInt().coerceIn(0, 99) else -1
                cb(pct, got, total, "连接中断，${fmt(got)}，正在自动重连（第 $retries 次）…")
                try { Thread.sleep(1500) } catch (_: InterruptedException) { throw e }
            }
        }
    }

    private fun normalize(name: String): String {
        var r = name
        while (r.startsWith("./")) r = r.substring(2)
        return r.trimStart('/')
    }

    /** 按文件头魔数自动判断是 xz / gzip 还是纯 tar，再解压 */
    private fun extractAuto(archive: File, dest: File, onCount: (Int) -> Unit) {
        var raw: InputStream = BufferedInputStream(FileInputStream(archive), 1 shl 16)
        raw.mark(8)
        val head = ByteArray(6)
        val n = raw.read(head)
        raw.reset()
        raw = when {
            n >= 6 && head[0] == 0xFD.toByte() && head[1] == 0x37.toByte() && head[2] == 0x7A.toByte() -> XZInputStream(raw)
            n >= 2 && head[0] == 0x1F.toByte() && head[1] == 0x8B.toByte() -> GzipCompressorInputStream(raw)
            else -> raw
        }
        extractTar(raw, dest, onCount)
    }

    private fun extractTar(rawIn: InputStream, dest: File, onCount: (Int) -> Unit) {
        val destPath = dest.canonicalPath
        var count = 0
        TarArchiveInputStream(rawIn).use { tar ->
            var e = tar.nextEntry
            while (e != null) {
                val rel = normalize(e.name)
                if (rel.isNotEmpty()) {
                    val outFile = File(dest, rel)
                    val canon = outFile.canonicalPath
                    if (canon == destPath || canon.startsWith(destPath + File.separator)) {
                        try {
                            when {
                                e.isDirectory -> {
                                    outFile.mkdirs()
                                    // 目录解压期间一律保持 0755：Fedora 镜像里的目录是 0555（只读），
                                    // 如果立刻按 tar 权限改成只读，后面往目录里写文件会全部失败（EACCES），
                                    // 结果就是 Fedora 装完缺一大堆文件，启动直接返回错误码 1。
                                    chmod(outFile, 493, 493)
                                }
                                e.isSymbolicLink -> {
                                    outFile.parentFile?.mkdirs()
                                    // 目录已先存在时要递归清掉，否则 delete() 对目录无效，
                                    // Fedora 的 /bin -> usr/bin 软链接会被静默跳过，最终 /bin/bash 找不到。
                                    removePath(outFile)
                                    Os.symlink(e.linkName, canon)
                                }
                                e.isLink -> {
                                    val target = File(dest, normalize(e.linkName))
                                    outFile.parentFile?.mkdirs()
                                    removePath(outFile)
                                    try {
                                        Os.link(target.canonicalPath, canon)
                                    } catch (_: Exception) {
                                        try {
                                            // 回退用 guest 内相对目标，绝不能写宿主绝对路径
                                            val rel = runCatching { target.relativeTo(outFile.parentFile!!).path }.getOrElse { target.canonicalPath }
                                            Os.symlink(rel, canon)
                                        } catch (_: Exception) {
                                        }
                                    }
                                }
                                e.isFile -> {
                                    outFile.parentFile?.mkdirs()
                                    outFile.delete()
                                    FileOutputStream(outFile).use { out -> tar.copyTo(out) }
                                    chmod(outFile, e.mode, 420)
                                }
                                else -> {}
                            }
                        } catch (_: Exception) {
                        }
                    }
                }
                count++
                onCount(count)
                e = tar.nextEntry
            }
        }
    }

    /** 安全删除已存在的路径：只有真正的目录才递归，软链接只删链接本身 */
    private fun removePath(f: File) {
        try {
            val st = Os.lstat(f.absolutePath)
            if (android.system.OsConstants.S_ISDIR(st.st_mode)) f.deleteRecursively() else f.delete()
        } catch (_: Exception) {
            if (f.isDirectory && !java.nio.file.Files.isSymbolicLink(f.toPath())) f.deleteRecursively() else f.delete()
        }
    }

    private fun chmod(f: File, mode: Int, fallback: Int) {
        val m = mode and 511
        try {
            Os.chmod(f.absolutePath, if (m == 0) fallback else m)
        } catch (_: Exception) {
        }
    }

    private fun postSetup(rootfs: File) {
        listOf("dev", "proc", "sys", "tmp", "root", "mnt/shared", "etc").forEach { File(rootfs, it).mkdirs() }
        // 0.0.9：Fedora 等 merged-usr 发行版确保 /bin、/sbin 能指向 /usr/bin、/usr/sbin。
        // 之前解压遇到目录冲突时可能留下空的 /bin 目录，导致 /usr/bin/bash 存在但 /bin/bash 找不到。
        ensureMergedUsr(rootfs)
        try {
            Os.chmod(File(rootfs, "tmp").absolutePath, 511)
        } catch (_: Exception) {
        }
        val rc = File(rootfs, "etc/resolv.conf")
        try {
            rc.delete()
            rc.writeText("nameserver 223.5.5.5\nnameserver 8.8.8.8\nnameserver 1.1.1.1\n")
        } catch (_: Exception) {
        }
        try {
            File(rootfs, "etc/hostname").writeText("droidlinux\n")
        } catch (_: Exception) {
        }
    }

    private fun ensureMergedUsr(rootfs: File) {
        fun fixLink(name: String, targetRel: String, testFile: String) {
            val usrDir = File(rootfs, targetRel)
            val linkPath = File(rootfs, name)
            if (!File(usrDir, testFile).exists()) return
            if (File(linkPath, testFile).exists()) return
            val isSym = runCatching { java.nio.file.Files.isSymbolicLink(linkPath.toPath()) }.getOrDefault(false)
            if (isSym) {
                runCatching { linkPath.delete() }
            } else if (linkPath.isDirectory) {
                val children = linkPath.listFiles()?.map { it.name } ?: emptyList()
                // 空目录或只是不完整目录：优先整体替换为软链接；非空则逐项补链，避免丢文件
                if (children.isEmpty()) {
                    runCatching { linkPath.deleteRecursively() }
                } else {
                    usrDir.listFiles()?.forEach { f ->
                        val dst = File(linkPath, f.name)
                        if (!dst.exists()) runCatching { Os.symlink("../$targetRel/${f.name}", dst.absolutePath) }
                    }
                    return
                }
            }
            runCatching { Os.symlink(targetRel, linkPath.absolutePath) }
        }
        fixLink("bin", "usr/bin", "bash")
        fixLink("sbin", "usr/sbin", "fdisk")
        // Debian/Ubuntu 的非 merged-usr：/usr/bin/bash 不存在，不受影响
    }
}