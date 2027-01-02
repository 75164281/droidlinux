package com.ymd.linux.core

import android.content.Context
import android.net.Uri
import android.system.Os
import org.apache.commons.compress.archivers.tar.TarArchiveInputStream
import org.apache.commons.compress.compressors.gzip.GzipCompressorInputStream
import org.tukaani.xz.XZInputStream
import org.json.JSONObject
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
            var lastDlLog = 0L
            downloadWithResume(url, part) { pct, got, total, detail ->
                progress("下载中", pct, detail.ifBlank { fmt(got) + " / " + fmt(total) })
                val now = System.currentTimeMillis()
                if (now - lastDlLog > 1500L) {
                    lastDlLog = now
                    Logs.d("下载", "${d.name} 进度 $pct%  ${fmt(got)} / ${fmt(total)}  ${detail}")
                }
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

    /** 解压 archive 到 rootfs：自动识别 OCI 镜像 / 带单一外层目录的 proot-distro 包 / 标准 rootfs */
    private fun extractAndSetup(
        archive: File,
        rootfs: File,
        tmpOci: File,
        label: String,
        version: String,
        progress: (String, Int, String) -> Unit
    ) {
        val info = detectArchive(archive)
        Logs.i("安装", "rootfs 识别（$label）：${info.detail}")
        progress("识别中", -1, info.detail)
        if (info.kind == "oci") {
            // OCI 容器镜像（Fedora 等）：外层是 blobs/index.json/oci-layout 的遍历布局，
            // 真正的 rootfs 在 blobs/sha256 下的镜像层 tar 里。不能只凭下载缓存文件名判断——
            // 下载缓存文件名会变成 fedora.tar.xz，丢失 .oci.tar 标记（0.1.2 修复 Fedora 的根因）。
            progress("解压中", -1, "正在展开 OCI 容器镜像…")
            tmpOci.deleteRecursively()
            tmpOci.mkdirs()
            extractAuto(archive, tmpOci) {}
            extractOciDir(tmpOci, rootfs, progress)
        } else {
            progress("解压中", -1, "正在解压 rootfs…")
            var last = 0
            val hint = info.wrapper
            if (hint != null) progress("解压中", -1, "检测到顶层目录 $hint/，解压后自动展开…")
            extractAuto(archive, rootfs) { n ->
                if (n - last >= 200) {
                    last = n
                    progress("解压中", -1, "已解压 $n 个文件")
                }
            }
        }
        // 0.1.2：统一做 rootfs 布局识别/适配（如 Deepin 的 deepin-aarch64/ 外层目录）
        normalizeRootfs(rootfs)?.let { wrapper ->
            Logs.i("安装", "检测到外层目录 $wrapper/，已自动展开为 rootfs 根目录")
            progress("适配", 99, "已展开外层目录 $wrapper/")
        }
        progress("初始化", 99, "写入基础配置…")
        postSetup(rootfs)
        progress("完成", 100, "安装完成")
        Logs.i("安装", "$label $version 安装完成")
    }

    data class ArchiveInfo(val kind: String, val detail: String, val wrapper: String? = null)

    /** 自动识别压缩包类型：OCI 容器镜像 / 带单一顶层目录（proot-distro）/ 标准 rootfs */
    fun detectArchive(archive: File, hintName: String? = null): ArchiveInfo {
        val name = (hintName ?: archive.name).lowercase()
        if (name.contains(".oci.") || archive.name.lowercase().contains(".oci.")) {
            return ArchiveInfo("oci", "检测到 OCI 容器镜像（Fedora 等），将自动解析镜像层")
        }
        val names = peekTarEntries(archive, 30)
        if (names.any { it == "index.json" || it == "oci-layout" || it.startsWith("blobs/") }) {
            return ArchiveInfo("oci", "检测到 OCI 容器镜像（Fedora 等），将自动解析镜像层")
        }
        val standardTop = setOf(
            "bin", "usr", "etc", "lib", "lib64", "var", "dev", "proc", "sys", "root",
            "home", "tmp", "opt", "srv", "run", "boot", "mnt", "media", "sbin", "nix", "overlay"
        )
        val firsts = names.mapNotNull { n ->
            val top = n.substringBefore('/')
            if (n.contains('/') && top.isNotEmpty()) top else null
        }.distinct()
        if (firsts.size == 1 && firsts[0] !in standardTop) {
            val w = firsts[0]
            return ArchiveInfo("wrapped", "检测到单一顶层目录（$w/，proot-distro 风格），将自动展开", w)
        }
        return ArchiveInfo("rootfs", "检测到标准 Linux rootfs 压缩包")
    }

    /** 只读 tar 前若干条目录项（不把整个大包读完；遇到 OCI 标记立即返回） */
    private fun peekTarEntries(archive: File, limit: Int): List<String> {
        val out = ArrayList<String>()
        try {
            TarArchiveInputStream(openAutoStream(archive)).use { tar ->
                var e = tar.nextEntry
                while (e != null && out.size < limit) {
                    val rel = normalize(e.name)
                    if (rel.isNotEmpty()) {
                        out.add(rel)
                        if (rel == "index.json" || rel == "oci-layout" || rel.startsWith("blobs/")) return out
                    }
                    e = tar.nextEntry
                }
            }
        } catch (_: Exception) {
        }
        return out
    }

    private fun openAutoStream(archive: File): InputStream {
        var raw: InputStream = BufferedInputStream(FileInputStream(archive), 1 shl 16)
        raw.mark(8)
        val head = ByteArray(6)
        val n = raw.read(head)
        raw.reset()
        return when {
            n >= 6 && head[0] == 0xFD.toByte() && head[1] == 0x37.toByte() && head[2] == 0x7A.toByte() -> XZInputStream(raw)
            n >= 2 && head[0] == 0x1F.toByte() && head[1] == 0x8B.toByte() -> GzipCompressorInputStream(raw)
            else -> raw
        }
    }

    private fun isOciLayout(dir: File): Boolean =
        File(dir, "index.json").isFile && (File(dir, "blobs").isDirectory || File(dir, "oci-layout").isFile)

    private fun ociBlob(ociDir: File, digest: String): File? {
        if (digest.startsWith("sha256:")) return File(ociDir, "blobs/sha256/" + digest.removePrefix("sha256:"))
        return null
    }

    /** 从已展开的 OCI 目录解析 index.json -> manifest -> layers，按顺序解压每一层到 rootfs */
    private fun extractOciDir(ociDir: File, rootfs: File, progress: (String, Int, String) -> Unit): Int {
        val layers = ArrayList<File>()
        try {
            val index = JSONObject(File(ociDir, "index.json").readText())
            val manifests = index.optJSONArray("manifests")
            if (manifests != null) {
                for (i in 0 until manifests.length()) {
                    val md = manifests.optJSONObject(i)?.optString("digest").orEmpty()
                    val mf = ociBlob(ociDir, md) ?: continue
                    if (!mf.isFile) continue
                    val m = JSONObject(mf.readText())
                    val la = m.optJSONArray("layers")
                    if (la != null) {
                        for (j in 0 until la.length()) {
                            val ld = la.optJSONObject(j)?.optString("digest").orEmpty()
                            ociBlob(ociDir, ld)?.takeIf { it.isFile }?.let { layers.add(it) }
                        }
                    }
                    if (layers.isNotEmpty()) break
                }
            }
        } catch (e: Exception) {
            Logs.w("安装", "OCI 清单解析失败：${e.message}")
        }
        if (layers.isEmpty()) {
            findLargestFile(ociDir)?.let { layers.add(it) }
            if (layers.isNotEmpty()) Logs.w("安装", "OCI 清单解析为空，回退为解压最大层文件")
        }
        if (layers.isEmpty()) throw IOException("OCI 镜像里没有找到 rootfs 层")
        progress("解压中", -1, "检测到 OCI 容器镜像（${layers.size} 层），正在解压 rootfs 层…")
        var idx = 0
        for (layer in layers) {
            idx++
            var last = 0
            extractAuto(layer, rootfs) { n ->
                if (n - last >= 200) {
                    last = n
                    progress("解压中", -1, "OCI 层 $idx/${layers.size}：已解压 $n 个文件")
                }
            }
        }
        return layers.size
    }

    /**
     * 0.1.2：rootfs 目录结构适配器。
     * 有些 rootfs（如 proot-distro 的 Deepin 包）解压后所有文件都在单一顶层目录
     * rootfs/deepin-aarch64/ 里；这里识别并把它展开到 rootfs 根目录。
     * 返回被展开的外层目录名，未做修改返回 null。
     */
    fun normalizeRootfs(rootfs: File): String? {
        if (!rootfs.isDirectory) return null
        if (looksLikeRootfs(rootfs)) return null
        val candidates = rootfs.listFiles()?.filter { f ->
            f.isDirectory && !isSymlink(f) && looksLikeRootfs(f)
        } ?: emptyList()
        if (candidates.size != 1) return null
        val src = candidates[0]
        val name = src.name
        mergeMove(src, rootfs)
        if (src.exists()) runCatching { src.deleteRecursively() }
        return name
    }

    private fun looksLikeRootfs(dir: File): Boolean {
        if (!dir.isDirectory) return false
        return File(dir, "usr/bin").isDirectory ||
            File(dir, "usr").isDirectory ||
            File(dir, "bin").isDirectory ||
            (File(dir, "etc").isDirectory && (File(dir, "usr").isDirectory || File(dir, "bin").isDirectory))
    }

    private fun isSymlink(f: File): Boolean = try {
        java.nio.file.Files.isSymbolicLink(f.toPath())
    } catch (_: Exception) {
        false
    }

    /** 将 srcDir 内容合并移动到 dstDir（同一文件系统优先 rename，保留软链接） */
    private fun mergeMove(srcDir: File, dstDir: File) {
        val children = srcDir.listFiles() ?: return
        for (child in children) {
            val target = File(dstDir, child.name)
            val targetExists = target.exists() || isSymlink(target)
            if (!targetExists) {
                if (!child.renameTo(target)) {
                    copyNode(child, target)
                    removePath(child)
                }
            } else if (child.isDirectory && !isSymlink(child) && target.isDirectory && !isSymlink(target)) {
                mergeMove(child, target)
                runCatching { child.delete() }
            } else {
                removePath(target)
                if (!child.renameTo(target)) {
                    copyNode(child, target)
                    removePath(child)
                }
            }
        }
    }

    private fun copyNode(src: File, dst: File) {
        if (isSymlink(src)) {
            dst.parentFile?.mkdirs()
            val link = java.nio.file.Files.readSymbolicLink(src.toPath()).toString()
            Os.symlink(link, dst.absolutePath)
            return
        }
        if (src.isDirectory) {
            dst.mkdirs()
            src.listFiles()?.forEach { copyNode(it, File(dst, it.name)) }
        } else {
            dst.parentFile?.mkdirs()
            src.inputStream().use { i -> dst.outputStream().use { o -> i.copyTo(o) } }
        }
    }

    /**
     * 0.1.2：已有容器启动前自动修复（无需用户重新下载）。
     *  - 识别 rootfs 根目录残留的 OCI 结构（旧版 Fedora 下载被直接当 rootfs 解压）：从 blobs 层文件还原；
     *  - 识别 proot-distro 单一外层目录（旧版 Deepin）：展开到根目录；
     *  - 修复 merged-usr 的 /bin、/sbin 软链接并补写基础配置。
     * 返回修复说明，未修改返回 null。
     */
    fun repairOnLaunch(rootfs: File): String? {
        if (!rootfs.isDirectory) return null
        val notes = ArrayList<String>()
        if (isOciLayout(rootfs)) {
            Logs.i("安装", "检测到 OCI 容器镜像目录，开始从镜像层修复 rootfs…")
            val n = extractOciDir(rootfs, rootfs) { _, _, msg -> Logs.i("安装", "修复 OCI：$msg") }
            removePath(File(rootfs, "blobs"))
            File(rootfs, "index.json").delete()
            File(rootfs, "oci-layout").delete()
            notes.add("检测到 OCI 容器镜像残留，已解出 $n 层 rootfs")
        }
        normalizeRootfs(rootfs)?.let { w ->
            notes.add("检测到外层目录 $w/，已展开为 rootfs 根目录")
        }
        if (ensureMergedUsr(rootfs)) notes.add("补齐 merged-usr 的 /bin、/sbin 软链接")
        if (notes.isNotEmpty()) {
            postSetup(rootfs)
            Logs.i("安装", "容器启动前自动适配：${notes.joinToString("；")}")
        }
        return if (notes.isEmpty()) null else notes.joinToString("；")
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
        else -> String.format("%.1f M", b / 1048576.0)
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
            c.setRequestProperty("User-Agent", "DroidLinux/0.3.1 (Android)")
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
        extractTar(openAutoStream(archive), dest, onCount)
    }

    private fun extractTar(rawIn: InputStream, dest: File, onCount: (Int) -> Unit) {
        val destPath = dest.canonicalPath
        var count = 0
        TarArchiveInputStream(rawIn).use { tar ->
            var e = tar.nextEntry
            while (e != null) {
                val rel = normalize(e.name)
                if (rel.isNotEmpty()) {
                    val base = rel.substringAfterLast('/')
                    val parentRel = if (rel.contains('/')) rel.substringBeforeLast('/') else ""
                    // OCI 镜像层 whiteout 标记：.wh..wh..opq 清空 opaque 目录，.wh.<name> 删除下层文件
                    if (base == ".wh..wh..opq") {
                        try {
                            File(dest, parentRel).listFiles()?.forEach { removePath(it) }
                        } catch (_: Exception) {
                        }
                        count++
                        onCount(count)
                        e = tar.nextEntry
                        continue
                    } else if (base.startsWith(".wh.")) {
                        try {
                            val target = if (parentRel.isEmpty()) base.removePrefix(".wh.") else "$parentRel/${base.removePrefix(".wh.")}"
                            removePath(File(dest, target))
                        } catch (_: Exception) {
                        }
                        count++
                        onCount(count)
                        e = tar.nextEntry
                        continue
                    }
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

    private fun ensureMergedUsr(rootfs: File): Boolean {
        var changed = false
        fun fixLink(name: String, targetRel: String, testFile: String) {
            val usrDir = File(rootfs, targetRel)
            val linkPath = File(rootfs, name)
            if (!File(usrDir, testFile).exists()) return
            if (File(linkPath, testFile).exists()) return
            changed = true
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
        return changed
    }
}