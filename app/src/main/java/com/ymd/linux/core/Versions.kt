package com.ymd.linux.core

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/**
 * 版本检索（0.1.0）：
 *  - 版本号实时读取，展开版本列表时再读取各版本大小（MiB，界面只显示 M）；
 *  - 版本列表统一按从最新到最老排序（最新在最上、最老在最下）；
 *  - 镜像站改为「总开关 + 完整镜像根地址」，不再逐系统显示输入框；
 *  - 镜像站失败时自动回退到官方源；GitHub 托管的 rootfs 自动尝试国内可访问的加速节点；
 *  - 拿不到 arm64 或无法获取的版本不会出现在列表中。
 */
object Versions {

    private val hrefRe = Regex("href=\"([^\"]+)\"")
    private const val LXC_DEFAULT = "https://sgp1mirror01.do.images.linuxcontainers.org"
    private const val UA = "DroidLinux/0.3.3 (Android)"

    private val lxcIndexCache = java.util.concurrent.ConcurrentHashMap<String, Pair<Long, String>>()
    private val ubuntuCache = java.util.concurrent.ConcurrentHashMap<String, String>()
    @Volatile private var ubuntuIndexHtml: String = ""

    private fun open(url: String, method: String = "GET", follow: Boolean = true, readTimeout: Int = 25000): HttpURLConnection {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 15000
        c.readTimeout = readTimeout
        c.instanceFollowRedirects = follow
        c.requestMethod = method
        c.setRequestProperty("User-Agent", UA)
        return c
    }

    private fun get(url: String): String {
        val c = open(url)
        try {
            if (c.responseCode != 200) throw IOException("HTTP ${c.responseCode}")
            return c.inputStream.bufferedReader().use { it.readText() }
        } finally {
            c.disconnect()
        }
    }

    private fun hrefs(html: String): List<String> =
        hrefRe.findAll(html).map { it.groupValues[1] }.toList()

    /** 当前生效的镜像站根地址（完整 URL，受镜像站总开关控制） */
    private fun mirrorBase(id: String): String {
        val m = Settings.activeMirror(id)
        if (m.isBlank()) return ""
        return if (m.startsWith("http://") || m.startsWith("https://")) m.trimEnd('/') + "/" else ""
    }

    /** 给某个发行版的官方根地址换成镜像站（支持完整路径，不再只换域名） */
    private fun baseOrMirror(id: String, official: String): String {
        val m = mirrorBase(id)
        return (m.ifBlank { official }).trimEnd('/') + "/"
    }

    /** 镜像优先、官方兜底的候选根地址列表 */
    private fun candidateBases(id: String, official: String): List<String> {
        val off = official.trimEnd('/') + "/"
        val mir = baseOrMirror(id, official)
        return listOf(mir, off).distinct()
    }

    /** 快速探测 URL 是否可访问（HEAD 优先，失败用 Range GET 回退） */
    private fun reachable(url: String, timeout: Int = 9000): Boolean {
        try {
            val c = open(url, method = "HEAD", readTimeout = timeout)
            try {
                val code = c.responseCode
                if (code in 200..399) return true
            } finally { c.disconnect() }
        } catch (_: Exception) {}
        try {
            val c = open(url, readTimeout = timeout)
            try {
                c.setRequestProperty("Range", "bytes=0-0")
                val code = c.responseCode
                if (code in 200..399) return true
            } finally { c.disconnect() }
        } catch (_: Exception) {}
        return false
    }

    /** GitHub 直链在国内经常不可达，附带几个公开加速节点作为候选 */
    private fun githubCandidates(url: String): List<String> =
        listOf(url, "https://gh-proxy.com/$url", "https://ghproxy.net/$url").distinct()

    private fun firstReachable(candidates: List<String>): String =
        candidates.firstOrNull { reachable(it) } ?: candidates.first()

    private inline fun <T> firstNonNull(candidates: List<String>, block: (String) -> T?): T? {
        for (c in candidates) {
            try {
                val r = block(c)
                if (r != null) return r
            } catch (_: Exception) {}
        }
        return null
    }

    /** 兼容旧调用：静态直链若配置了镜像根地址，则替换源站根地址（scheme://host[:port]） */
    fun mirrorUrl(id: String, url: String): String {
        if (id.substringBefore('@') == "archarm") {
            val base = mirrorBase(id)
            if (base.isNotBlank()) return base + url.substringAfterLast('/')
        }
        val m = mirrorBase(id).trimEnd('/')
        if (m.isBlank()) return url
        return try {
            val src = URL(url)
            val base = URL(m)
            val bp = base.path.trimEnd('/')
            base.protocol + "://" + base.authority + bp + src.path
        } catch (_: Exception) { url }
    }

    /** 只有当前系统自己配置了镜像站才走镜像，其它情况一律官方 LXC 源 */
    private fun lxcBase(d: Distro): String {
        val own = mirrorBase(d.id).trimEnd('/')
        return own.ifBlank { LXC_DEFAULT }
    }

    /** 读取一个版本的实际大小（字节）；支持 Content-Length 与 Range 回退 */
    private fun headSize(url: String): Long {
        try {
            val c = open(url, method = "HEAD", readTimeout = 12000)
            try {
                val code = c.responseCode
                val len = c.contentLengthLong
                if (code in 200..399 && len > 0) return len
            } finally { c.disconnect() }
        } catch (_: Exception) {}
        try {
            val c = open(url, readTimeout = 12000)
            try {
                c.setRequestProperty("Range", "bytes=0-0")
                val cr = c.getHeaderField("Content-Range") ?: ""
                val total = Regex("/([0-9]+)$").find(cr)?.groupValues?.get(1)?.toLongOrNull()
                val len = if (total != null && total > 0) total else c.contentLengthLong
                if (len > 0) return len
            } finally { c.disconnect() }
        } catch (_: Exception) {}
        return 0L
    }

    /** 并行读取版本列表里每个版本的大小（MiB），仅在展开版本列表/进入详情时调用 */
    suspend fun fillSizes(d: Distro, list: List<VersionOption>): List<VersionOption> = withContext(Dispatchers.IO) {
        if (list.isEmpty()) return@withContext list
        coroutineScope {
            list.map { v ->
                async {
                    if (v.sizeBytes > 0) v else {
                        val u = runCatching { resolveUrl(d, v) }.getOrNull().orEmpty()
                        val sz = if (u.isBlank()) 0L else runCatching { headSize(u) }.getOrDefault(0L)
                        v.copy(sizeBytes = sz)
                    }
                }
            }.awaitAll()
        }
    }

    private fun lxcName(d: Distro): String = when (d.id.substringBefore('@')) {
        "rocky" -> "rockylinux"
        "opensuse" -> "opensuse"
        "archlinux" -> "archlinux"
        else -> d.id.substringBefore('@')
    }

    suspend fun fetch(d: Distro): List<VersionOption> = withContext(Dispatchers.IO) {
        try {
            when (d.resolver) {
                "ubuntu" -> ubuntuList()
                "fedora" -> fedoraList()
                "alpine" -> alpineList()
                "void" -> voidList()
                "lxc" -> lxcList(d)
                "manjaro" -> manjaroList(d)
                "deepin" -> deepinList(d)
                "debian" -> debianList()
                "opensuse" -> opensuseList()
                "rocky" -> rockyList()
                "kali" -> kaliList()
                "oracle" -> oracleList()
                "centos" -> centosList()
                "alt" -> altList()
                "gentoo" -> gentooList()
                "openeuler" -> openeulerList()
                "openwrt" -> openwrtList()
                "static" -> staticList(d)
                "unavailable" -> emptyList()
                else -> emptyList()
            }
        } catch (e: Exception) {
            Logs.w("版本", "${d.name} 版本列表获取失败：${e.message}")
            if (d.resolver == "static") staticList(d) else emptyList()
        }
    }

    private fun staticList(d: Distro): List<VersionOption> {
        if (d.versions.isNotEmpty()) return d.versions
        if (d.url.isNotBlank()) return listOf(VersionOption("Latest", d.url))
        return emptyList()
    }

    suspend fun resolveUrl(d: Distro, v: VersionOption): String = withContext(Dispatchers.IO) {
        if (d.resolver == "static" && d.id.substringBefore('@') == "archarm" && d.url.isNotBlank()) {
            val candidates = listOf(mirrorUrl(d.id, d.url), d.url).distinct()
            return@withContext firstReachable(candidates)
        }
        if (v.url.isNotBlank()) return@withContext v.url
        val resolved = try {
            when (d.resolver) {
                "ubuntu" -> firstNonNull(candidateBases("ubuntu", UBUNTU_BASE)) { b -> ubuntuUrl(v.label, b) }
                "fedora" -> firstNonNull(candidateBases("fedora", FEDORA_BASE)) { b -> fedoraUrl(v.label, b) }
                "alpine" -> firstNonNull(candidateBases("alpine", ALPINE_BASE)) { b -> alpineUrl(v.label, b) }
                "void" -> firstNonNull(candidateBases("void", VOID_BASE)) { b -> voidUrl(b) }
                "lxc" -> resolveLxcUrl(d, v.label)
                "manjaro" -> firstReachable(manjaroCandidates(d))
                "deepin" -> firstReachable(deepinCandidates(d, v.label))
                "static" -> d.url
                else -> null
            }
        } catch (e: Exception) {
            Logs.w("版本", "解析 ${d.name} ${v.label} 链接失败：${e.message}")
            null
        }
        resolved ?: throw IOException("${d.name} ${v.label} 暂时没有可用的 arm64 下载文件")
    }

    // ---------------- LXC images 官方索引（AlmaLinux 官方推荐 Incus/LXC 镜像） ----------------
    private fun lxcBases(d: Distro): List<String> =
        (listOf(lxcBase(d), LXC_DEFAULT)).filter { it.isNotBlank() }.map { it.trimEnd('/') }.distinct()

    private fun lxcIndex(d: Distro): String {
        var lastErr: Exception? = null
        for (base in lxcBases(d)) {
            val cached = lxcIndexCache[base]
            if (cached != null && System.currentTimeMillis() - cached.first < 10 * 60 * 1000L) return cached.second
            try {
                val text = get("$base/meta/1.0/index-user")
                if (text.isNotBlank()) {
                    lxcIndexCache[base] = System.currentTimeMillis() to text
                    return text
                }
            } catch (e: Exception) {
                lastErr = e
                Logs.w("版本", "LXC 索引 $base 不可用：${e.message}")
            }
        }
        throw lastErr ?: IOException("LXC 索引不可用")
    }

    /** 版本排序：数字段按数值比较，edge/tumbleweed/current/unstable/snapshot 视作最新 */
    private fun versionKey(v: String): List<Int> {
        val special = mapOf("edge" to 9999, "tumbleweed" to 9998, "current" to 9997, "unstable" to 9996, "snapshot" to 9995, "Sisyphus" to 9994)
        special[v]?.let { return listOf(it) }
        val nums = Regex("\\d+").findAll(v).map { it.value.toIntOrNull() ?: 0 }.toList()
        return if (nums.isEmpty()) listOf(0) else nums
    }

    private fun compareVersion(a: String, b: String): Int {
        val ka = versionKey(a); val kb = versionKey(b)
        for (i in 0 until maxOf(ka.size, kb.size)) {
            val x = ka.getOrElse(i) { 0 }; val y = kb.getOrElse(i) { 0 }
            if (x != y) return x.compareTo(y)
        }
        return a.compareTo(b)
    }

    private fun lxcList(d: Distro): List<VersionOption> {
        val name = lxcName(d)
        val lines = lxcIndex(d).lineSequence()
        val versions = LinkedHashMap<String, Pair<String, String>>() // ver -> (timestamp, variant)
        for (line in lines) {
            val p = line.trim().split(';')
            if (p.size < 6) continue
            if (p[0] != name || p[2] != "arm64") continue
            val ver = p[1]; val variant = p[3]; val ts = p[4]
            val cur = versions[ver]
            if (cur == null || ts > cur.first || (ts == cur.first && variant == "default" && cur.second != "default")) {
                if (variant == "default" || cur == null || cur.second != "default") versions[ver] = ts to variant
            }
        }
        val out = ArrayList<VersionOption>()
        for ((ver, tv) in versions) {
            out.add(VersionOption(ver, "", tv.second))
        }
        out.sortWith { a, b -> compareVersion(b.label, a.label) }
        return out
    }

    /** LXC 图片：索引与文件可能存在同步时间差，逐个尝试可用镜像与官方源 */
    private fun resolveLxcUrl(d: Distro, ver: String): String? {
        val name = lxcName(d)
        val index = lxcIndex(d)
        val entries = ArrayList<Pair<String, String>>() // timestamp to variant
        for (line in index.lineSequence()) {
            val p = line.trim().split(';')
            if (p.size < 6 || p[0] != name || p[2] != "arm64" || p[1] != ver) continue
            entries.add(p[4] to p[3])
        }
        if (entries.isEmpty()) return null
        entries.sortWith { a, b ->
            if (a.first != b.first) b.first.compareTo(a.first)
            else if (a.second == "default" && b.second != "default") -1
            else if (b.second == "default" && a.second != "default") 1
            else b.second.compareTo(a.second)
        }
        val bases = lxcBases(d)
        for ((ts, variant) in entries.take(8)) {
            for (base in bases) {
                val u = "$base/images/$name/$ver/arm64/$variant/$ts/rootfs.tar.xz"
                if (reachable(u, 6000)) return u
            }
        }
        return null
    }

    // ---------------- Manjaro ARM ----------------
    private const val MANJARO_LATEST = "https://github.com/manjaro-arm/rootfs/releases/latest/download/Manjaro-ARM-aarch64-latest.tar.gz"

    private fun manjaroCandidates(d: Distro): List<String> {
        val base = mirrorUrl(d.id, MANJARO_LATEST)
        return (listOf(base) + githubCandidates(MANJARO_LATEST)).distinct()
    }

    private fun manjaroList(d: Distro): List<VersionOption> {
        val candidates = manjaroCandidates(d)
        var label = "Latest"
        for (base in candidates) {
            try {
                val c = open(base, method = "HEAD", follow = false)
                val code = c.responseCode
                val loc = c.getHeaderField("Location") ?: ""
                c.disconnect()
                if (code in 200..399) {
                    (Regex("/tag/([^/?#]+)").find(loc) ?: Regex("/download/([^/]+)/").find(loc))?.groupValues?.get(1)?.let { label = it }
                    break
                }
            } catch (e: Exception) {
                Logs.d("版本", "Manjaro 最新版本探测失败：${e.message}")
            }
        }
        return listOf(VersionOption(label, "", "official ARM64 rootfs"))
    }

    // ---------------- Deepin（官方 deepin-community/deepin-rootfs） ----------------
    private const val DEEPIN_REPO = "https://github.com/deepin-community/deepin-rootfs"

    private fun deepinList(d: Distro): List<VersionOption> {
        var tag = "v1.7.0"
        try {
            val c = open("$DEEPIN_REPO/releases/latest", method = "HEAD", follow = false)
            try {
                val loc = c.getHeaderField("Location") ?: ""
                Regex("/tag/([^/?#]+)").find(loc)?.groupValues?.get(1)?.let { if (it.isNotBlank()) tag = it }
            } finally { c.disconnect() }
        } catch (e: Exception) {
            Logs.d("版本", "Deepin 最新版本探测失败，使用内置官方版本：${e.message}")
        }
        return listOf(VersionOption(tag, "", "官方 rootfs"))
    }

    private fun deepinCandidates(d: Distro, tag: String): List<String> {
        val url = "$DEEPIN_REPO/releases/download/$tag/deepin-docker-rootfs-arm64.tar.gz"
        return (listOf(mirrorUrl(d.id, url)) + githubCandidates(url)).distinct()
    }

    // ---------------- Ubuntu ----------------
    private val UBUNTU_BASE = "https://cdimage.ubuntu.com/ubuntu-base/releases/"

    private fun ubuntuBase(d: Distro? = null): String = baseOrMirror(d?.id ?: "ubuntu", UBUNTU_BASE)

    private suspend fun ubuntuList(): List<VersionOption> {
        var lastErr: Exception? = null
        for (base in candidateBases("ubuntu", UBUNTU_BASE)) {
            try {
                val html = get(base)
                ubuntuIndexHtml = html
                val candidates = hrefs(html).mapNotNull { h ->
                    Regex("^(\\d{2}\\.\\d{2})/?$").find(h)?.groupValues?.get(1)
                }.filter { it >= "20.04" }.distinct().sortedDescending()
                val valid = coroutineScope {
                    candidates.map { v -> async { if (ubuntuUrl(v, base) != null) v else null } }.awaitAll().filterNotNull()
                }
                if (valid.isNotEmpty()) {
                    return valid.map { v -> VersionOption(v, ubuntuCache["$base|$v"] ?: "", if (v.endsWith(".04")) "LTS" else "稳定版") }
                }
            } catch (e: Exception) {
                lastErr = e
                Logs.w("版本", "Ubuntu 源 $base 不可用：${e.message}")
            }
        }
        throw lastErr ?: IOException("Ubuntu 源不可用")
    }

    private fun ubuntuUrl(ver: String, base: String = ubuntuBase()): String? {
        val cacheKey = "$base|$ver"
        ubuntuCache[cacheKey]?.let { return it }
        val dirs = mutableListOf<String>()
        val topPoints = if (ubuntuIndexHtml.isNotBlank()) {
            hrefs(ubuntuIndexHtml).mapNotNull { h ->
                Regex("^(${Regex.escape(ver)}\\.\\d+)/?$").find(h)?.groupValues?.get(1)
            }.distinct().sortedDescending()
        } else emptyList()
        topPoints.firstOrNull()?.let { p ->
            dirs.add("$base$p/release/")
            dirs.add("$base$p/")
        }
        try {
            val html = get("$base$ver/")
            val subs = hrefs(html).mapNotNull { h ->
                Regex("^(${Regex.escape(ver)}\\.\\d+)/?$").find(h)?.groupValues?.get(1)
            }.sortedDescending()
            subs.firstOrNull()?.let { dirs.add("$base$it/") }
        } catch (_: Exception) {
        }
        dirs.add("$base$ver/")
        dirs.add("$base$ver/release/")
        for (dir in dirs) {
            try {
                val files = hrefs(get(dir)).map { it.removePrefix("./") }
                val f = files.filter { Regex("ubuntu-base-[0-9.]+-base-arm64\\.tar\\.gz").matches(it) }.maxOrNull()
                if (f != null) {
                    val u = URL(URL(dir), f).toString()
                    ubuntuCache[cacheKey] = u
                    return u
                }
            } catch (_: Exception) {
            }
        }
        return null
    }

    // ---------------- Fedora ----------------
    private val FEDORA_BASE = "https://dl.fedoraproject.org/pub/fedora/linux/releases/"

    private fun fedoraList(): List<VersionOption> {
        var lastErr: Exception? = null
        for (base in candidateBases("fedora", FEDORA_BASE)) {
            try {
                val html = get(base)
                val vers = hrefs(html).mapNotNull { h ->
                    Regex("^(\\d+)/?$").find(h)?.groupValues?.get(1)?.toIntOrNull()
                }.filter { it >= 40 }.distinct().sortedDescending()
                if (vers.isNotEmpty()) return vers.map { v -> VersionOption(v.toString(), "", "Container Base") }
            } catch (e: Exception) {
                lastErr = e
                Logs.w("版本", "Fedora 源 $base 不可用：${e.message}")
            }
        }
        throw lastErr ?: IOException("Fedora 源不可用")
    }

    private fun fedoraUrl(ver: String, base: String = baseOrMirror("fedora", FEDORA_BASE)): String? {
        val dir = "${base.trimEnd('/')}/$ver/Container/aarch64/images/"
        val files = hrefs(get(dir)).map { it.removePrefix("./") }
        val f = files.filter {
            it.startsWith("Fedora-Container-Base-Generic-") && !it.contains("Minimal") && it.endsWith(".aarch64.oci.tar.xz")
        }.maxOrNull() ?: return null
        return URL(URL(dir), f).toString()
    }

    // ---------------- Alpine ----------------
    private val ALPINE_BASE = "https://dl-cdn.alpinelinux.org/alpine/"

    private fun alpineList(): List<VersionOption> {
        var lastErr: Exception? = null
        for (base in candidateBases("alpine", ALPINE_BASE)) {
            try {
                val html = get(base)
                val vers = hrefs(html).mapNotNull { h ->
                    Regex("^v(3\\.\\d+)/?$").find(h)?.groupValues?.get(1)
                }.distinct().sortedWith(compareByDescending<String> { it.substringBefore('.').toIntOrNull() ?: 0 }.thenByDescending { it.substringAfter('.').toIntOrNull() ?: 0 })
                if (vers.isNotEmpty()) return vers.map { v -> VersionOption(v, "", "稳定版") }
            } catch (e: Exception) {
                lastErr = e
                Logs.w("版本", "Alpine 源 $base 不可用：${e.message}")
            }
        }
        throw lastErr ?: IOException("Alpine 源不可用")
    }

    private fun alpineUrl(ver: String, base: String = baseOrMirror("alpine", ALPINE_BASE)): String? {
        val dir = "${base.trimEnd('/')}/v$ver/releases/aarch64/"
        val files = hrefs(get(dir)).map { it.removePrefix("./") }
        val f = files.filter { Regex("alpine-minirootfs-${Regex.escape(ver)}\\.[0-9.]+-aarch64\\.tar\\.gz").matches(it) }
            .sorted().lastOrNull() ?: return null
        return URL(URL(dir), f).toString()
    }

    // ---------------- Void ----------------
    private val VOID_BASE = "https://repo-default.voidlinux.org/live/current/"

    private fun voidList(): List<VersionOption> {
        val u = firstNonNull(candidateBases("void", VOID_BASE)) { b -> voidUrl(b) } ?: return emptyList()
        val name = u.substringAfterLast('/')
        return listOf(VersionOption(name.removePrefix("void-aarch64-ROOTFS-").removeSuffix(".tar.xz"), u, "ROOTFS"))
    }

    private fun voidUrl(base: String = baseOrMirror("void", VOID_BASE)): String? {
        val b = base.trimEnd('/') + "/"
        val files = hrefs(get(b)).map { it.removePrefix("./") }
        val f = files.filter { Regex("void-aarch64-ROOTFS-[0-9]+\\.tar\\.xz").matches(it) }.maxOrNull() ?: return null
        return URL(URL(b), f).toString()
    }

    // ================= 0.3.3 第 6 条：全部改为官方 ARM64 rootfs（官方没有的系统已从下载列表移除） =================

    // ---------------- Debian 官方 Cloud 镜像 ----------------
    private const val DEBIAN_CLOUD = "https://cdimage.debian.org/images/cloud/"
    private val DEBIAN_RELEASES = listOf(
        "13" to "trixie",
        "12" to "bookworm",
        "11" to "bullseye"
    )

    private fun debianList(): List<VersionOption> {
        val base = baseOrMirror("debian", DEBIAN_CLOUD)
        return DEBIAN_RELEASES.map { (num, code) ->
            VersionOption(
                "$num（$code）",
                "${base.trimEnd('/')}/$code/latest/debian-$num-generic-arm64.tar.xz",
                "官方 Cloud rootfs"
            )
        }
    }

    // ---------------- openSUSE 官方 ports aarch64 ----------------
    private const val OPENSUSE_APPLIANCES = "https://download.opensuse.org/ports/aarch64/tumbleweed/appliances/"

    private fun opensuseList(): List<VersionOption> {
        val base = baseOrMirror("opensuse", OPENSUSE_APPLIANCES)
        var label = "Tumbleweed"
        runCatching {
            val files = hrefs(get(base)).map { it.removePrefix("./") }
            val dated = files.firstOrNull {
                Regex("opensuse-tumbleweed-image\\.aarch64-\\d+\\.\\d+\\.\\d+-lxc-Snapshot\\d+\\.tar\\.xz").matches(it)
            }
            dated?.let {
                Regex("Snapshot(\\d+)").find(it)?.groupValues?.get(1)?.let { d -> label = "Tumbleweed（Snapshot$d）" }
            }
        }
        val url = base.trimEnd('/') + "/opensuse-tumbleweed-image.aarch64-lxc.tar.xz"
        return listOf(VersionOption(label, url, "官方 aarch64 LXC rootfs"))
    }

    // ---------------- Rocky Linux 官方 Container Base ----------------
    private const val ROCKY_BASE = "https://download.rockylinux.org/pub/rocky/"

    private fun rockyList(): List<VersionOption> {
        val base = baseOrMirror("rocky", ROCKY_BASE)
        return listOf(
            "9（最新）" to "9",
            "8（最新）" to "8"
        ).map { (label, major) ->
            VersionOption(
                label,
                "${base.trimEnd('/')}/$major/images/aarch64/Rocky-$major-Container-Base.latest.aarch64.tar.xz",
                "官方 Container Base"
            )
        }
    }

    // ---------------- CentOS Stream 官方 Container Base ----------------
    private const val CENTOS_CLOUD = "https://cloud.centos.org/centos/"

    private fun centosList(): List<VersionOption> {
        val dir = baseOrMirror("centos", CENTOS_CLOUD).trimEnd('/') + "/9-stream/aarch64/images/"
        return try {
            val files = hrefs(get(dir)).map { it.removePrefix("./") }
            val f = files.filter {
                Regex("CentOS-Stream-Container-Base-9-\\d{8}\\.\\d+\\.aarch64\\.tar\\.xz").matches(it)
            }.maxOrNull()
            if (f != null) {
                val stamp = Regex("9-(\\d{8}\\.\\d+)\\.aarch64").find(f)?.groupValues?.get(1)
                listOf(VersionOption("9 Stream" + (stamp?.let { "（$it）" } ?: ""), URL(URL(dir), f).toString(), "官方 Container Base"))
            } else {
                listOf(
                    VersionOption(
                        "9 Stream",
                        "${dir}CentOS-Stream-Container-Base-9-latest.aarch64.tar.xz",
                        "官方 Container Base"
                    )
                )
            }
        } catch (e: Exception) {
            Logs.w("版本", "CentOS Stream 官方列表获取失败：${e.message}")
            emptyList()
        }
    }

    // ---------------- Oracle Linux 官方 container-images rootfs ----------------
    private const val ORACLE_BASE = "https://raw.githubusercontent.com/oracle/container-images/dist-arm64v8/"
    private val ORACLE_BRANCHES = listOf(
        "10-slim" to "10（slim）",
        "10" to "10（标准）",
        "9-slim" to "9（slim）",
        "9" to "9（标准）",
        "8-slim" to "8（slim）"
    )

    private fun oracleList(): List<VersionOption> =
        ORACLE_BRANCHES.map { (branch, label) ->
            VersionOption(
                label,
                "$ORACLE_BASE$branch/oraclelinux-$branch-arm64v8-rootfs.tar.xz",
                "官方 Container rootfs"
            )
        }

    // ---------------- ALT Linux 官方 p11 cloud rootfs ----------------
    private const val ALT_BASE = "https://ftp.altlinux.org/pub/distributions/ALTLinux/p11/images/cloud/aarch64/"

    private fun altList(): List<VersionOption> {
        val base = baseOrMirror("alt", ALT_BASE)
        return listOf(
            "p11（systemd）" to "systemd",
            "p11（minimal）" to "minimal"
        ).map { (label, variant) ->
            VersionOption(
                label,
                "${base.trimEnd('/')}/alt-p11-rootfs-$variant-aarch64.tar.xz",
                "官方 arm64 rootfs"
            )
        }
    }

    // ---------------- Kali 官方 NetHunter rootfs ----------------
    private const val KALI_ROOTFS = "https://kali.download/nethunter-images/current/rootfs/"

    private fun kaliList(): List<VersionOption> {
        val base = baseOrMirror("kali", KALI_ROOTFS)
        return listOf(
            "Minimal" to "minimal",
            "Nano" to "nano",
            "Full" to "full"
        ).map { (label, variant) ->
            VersionOption(
                label,
                "${base.trimEnd('/')}/kali-nethunter-rootfs-$variant-arm64.tar.xz",
                "官方 NetHunter rootfs"
            )
        }
    }

    // ---------------- openEuler 官方 docker rootfs ----------------
    private const val OPENEULER_BASE = "https://dl-cdn.openeuler.openatom.cn/"
    private val OPENEULER_VERSIONS = listOf(
        "26.09", "25.09", "25.03", "24.09", "24.03-LTS-SP5", "24.03-LTS-SP1"
    )

    private fun openeulerList(): List<VersionOption> {
        val base = baseOrMirror("openeuler", OPENEULER_BASE)
        return OPENEULER_VERSIONS.map { v ->
            VersionOption(
                v,
                "${base.trimEnd('/')}/openEuler-$v/docker_img/aarch64/openEuler-docker.aarch64.tar.xz",
                "官方 docker rootfs"
            )
        }
    }

    // ---------------- Gentoo 官方 arm64 stage3（OpenRC） ----------------
    private const val GENTOO_DIR = "https://distfiles.gentoo.org/releases/arm64/autobuilds/current-stage3-arm64-openrc/"

    private fun gentooList(): List<VersionOption> {
        val base = baseOrMirror("gentoo", GENTOO_DIR)
        try {
            val files = hrefs(get(base)).map { it.removePrefix("./") }
            val f = files.filter { Regex("stage3-arm64-openrc-\\d+T\\d+Z\\.tar\\.xz").matches(it) }.maxOrNull()
                ?: return emptyList()
            val stamp = Regex("(\\d{8})T").find(f)?.groupValues?.get(1) ?: "latest"
            return listOf(VersionOption("stage3 $stamp", URL(URL(base), f).toString(), "官方 arm64 stage3（OpenRC）"))
        } catch (e: Exception) {
            Logs.w("版本", "Gentoo 官方 stage3 列表获取失败：${e.message}")
            return emptyList()
        }
    }

    // ---------------- OpenWrt 官方 armsr/armv8 rootfs ----------------
    private const val OPENWRT_BASE = "https://downloads.openwrt.org/releases/"

    private suspend fun openwrtList(): List<VersionOption> = coroutineScope {
        val base = baseOrMirror("openwrt", OPENWRT_BASE)
        val html = get(base)
        val versions = hrefs(html).mapNotNull { h ->
            Regex("^(\\d+\\.\\d+\\.\\d+)/?$").find(h)?.groupValues?.get(1)
        }.distinct().sortedWith { a, b -> compareVersion(b, a) }.take(6)
        val options = versions.map { v ->
            VersionOption(
                v,
                "${base.trimEnd('/')}/$v/targets/armsr/armv8/openwrt-$v-armsr-armv8-rootfs.tar.gz",
                "官方 armsr/armv8 rootfs"
            )
        }
        options.map { opt ->
            async { if (reachable(opt.url, 7000)) opt else null }
        }.awaitAll().filterNotNull()
    }
}
