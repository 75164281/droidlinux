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
 * 版本检索（0.0.8）：
 *  - 不保存版本号、大小，全部实时读取；
 *  - 新接入 LXC images 官方索引（19 个 arm64 发行版）、Manjaro ARM、Deepin；
 *  - 每个发行版可配置镜像站（替换源站根地址）；
 *  - 版本列表按从最老到最新排序；
 *  - 拿不到 arm64 或无法获取的版本不会出现在列表中。
 */
object Versions {

    private val hrefRe = Regex("href=\"([^\"]+)\"")
    private const val LXC_DEFAULT = "https://images.linuxcontainers.org"
    private const val UA = "DroidLinux/0.0.8 (Android)"

    @Volatile private var lxcIndexCache: String? = null
    @Volatile private var lxcIndexTime: Long = 0L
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

    /** 镜像站：如果该发行版配置了镜像前缀，则替换源站根地址（scheme://host[:port]） */
    fun mirrorUrl(id: String, url: String): String {
        val m = Settings.mirror(id).ifBlank { if (id == "lxc") "" else "" }
        if (m.isBlank()) return url
        return try {
            val src = URL(url)
            val mb = m.trimEnd('/')
            val base = URL(mb)
            if (url.startsWith(src.protocol + "://" + src.authority)) {
                base.protocol + "://" + base.authority + url.removePrefix(src.protocol + "://" + src.authority)
            } else url
        } catch (_: Exception) { url }
    }

    private fun lxcBase(id: String): String = Settings.mirror(id).ifBlank { Settings.mirror("lxc") }.ifBlank { LXC_DEFAULT }.trimEnd('/')

    private fun lxcName(d: Distro): String = when (d.id) {
        "rocky" -> "rockylinux"
        "opensuse" -> "opensuse"
        "archlinux" -> "archlinux"
        else -> d.id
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
        if (d.versions.isNotEmpty()) return d.versions.map { if (it.url.isNotBlank()) it.copy(url = mirrorUrl(d.id, it.url)) else it }
        if (d.url.isNotBlank()) return listOf(VersionOption("Latest", mirrorUrl(d.id, d.url)))
        return emptyList()
    }

    suspend fun resolveUrl(d: Distro, v: VersionOption): String = withContext(Dispatchers.IO) {
        if (v.url.isNotBlank()) return@withContext mirrorUrl(d.id, v.url)
        val resolved = try {
            when (d.resolver) {
                "ubuntu" -> ubuntuUrl(v.label)
                "fedora" -> fedoraUrl(v.label)
                "alpine" -> alpineUrl(v.label)
                "void" -> voidUrl()
                "lxc" -> lxcUrl(d, v.label)
                "manjaro" -> manjaroUrl(d)
                "deepin" -> deepinUrl(d)
                "static" -> d.url
                else -> null
            }
        } catch (e: Exception) {
            Logs.w("版本", "解析 ${d.name} ${v.label} 链接失败：${e.message}")
            null
        }
        resolved ?: throw IOException("${d.name} ${v.label} 暂时没有可用的 arm64 下载文件")
    }

    // ---------------- LXC images 官方索引 ----------------
    private fun lxcIndex(d: Distro): String {
        val cached = lxcIndexCache
        if (cached != null && System.currentTimeMillis() - lxcIndexTime < 10 * 60 * 1000L) return cached
        val text = get(lxcBase(d.id) + "/meta/1.0/index-user")
        lxcIndexCache = text
        lxcIndexTime = System.currentTimeMillis()
        return text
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
        // name -> version -> 最新 timestamp（优先 default 变体）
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
            val url = lxcUrl(d, ver, tv.first, tv.second) ?: continue
            out.add(VersionOption(ver, url, tv.second))
        }
        out.sortWith { a, b -> compareVersion(a.label, b.label) }
        return out
    }

    private fun lxcUrl(d: Distro, ver: String, ts: String? = null, variant: String? = null): String? {
        val name = lxcName(d)
        if (ts != null && variant != null) {
            val path = "/images/$name/$ver/arm64/$variant/$ts/"
            return lxcBase(d.id) + path + "rootfs.tar.xz"
        }
        val lines = lxcIndex(d).lineSequence()
        var bestTs = ""; var bestVariant = ""
        for (line in lines) {
            val p = line.trim().split(';')
            if (p.size < 6 || p[0] != name || p[2] != "arm64" || p[1] != ver) continue
            val ts = p[4]; val v = p[3]
            if (ts > bestTs || (ts == bestTs && v == "default" && bestVariant != "default")) {
                bestTs = ts; bestVariant = v
            }
        }
        if (bestTs.isEmpty()) return null
        return lxcBase(d.id) + "/images/$name/$ver/arm64/$bestVariant/$bestTs/rootfs.tar.xz"
    }

    // ---------------- Manjaro ARM ----------------
    private const val MANJARO_LATEST = "https://github.com/manjaro-arm/rootfs/releases/latest/download/Manjaro-ARM-aarch64-latest.tar.gz"

    private fun manjaroList(d: Distro): List<VersionOption> {
        val base = mirrorUrl(d.id, MANJARO_LATEST)
        var label = "Latest"
        try {
            val c = open(base, method = "HEAD", follow = false)
            c.connectTimeout = 12000
            val code = c.responseCode
            val loc = c.getHeaderField("Location") ?: ""
            c.disconnect()
            Regex("/download/([^/]+)/").find(loc)?.groupValues?.get(1)?.let { label = it }
            if (code !in 200..399) throw IOException("HTTP $code")
        } catch (e: Exception) {
            Logs.d("版本", "Manjaro 最新版本探测失败：${e.message}")
        }
        return listOf(VersionOption(label, base, "official ARM64 rootfs"))
    }

    private fun manjaroUrl(d: Distro): String = mirrorUrl(d.id, MANJARO_LATEST)

    // ---------------- Deepin ----------------
    private const val DEEPIN_URL = "https://github.com/termux/proot-distro/releases/download/v4.16.0/deepin-aarch64-pd-v4.16.0.tar.xz"

    private fun deepinList(d: Distro): List<VersionOption> =
        listOf(VersionOption("Beige · proot-distro v4.16.0", mirrorUrl(d.id, DEEPIN_URL), "arm64 rootfs"))

    private fun deepinUrl(d: Distro): String = mirrorUrl(d.id, DEEPIN_URL)

    // ---------------- Ubuntu ----------------
    private val UBUNTU_BASE = "https://cdimage.ubuntu.com/ubuntu-base/releases/"

    private fun ubuntuBase(d: Distro? = null): String = mirrorUrl(d?.id ?: "ubuntu", UBUNTU_BASE).trimEnd('/') + "/"

    private suspend fun ubuntuList(): List<VersionOption> {
        val base = ubuntuBase()
        val html = get(base)
        ubuntuIndexHtml = html
        val candidates = hrefs(html).mapNotNull { h ->
            Regex("^(\\d{2}\\.\\d{2})/$").find(h)?.groupValues?.get(1)
        }.filter { it >= "20.04" }.distinct().sorted()
        val valid = coroutineScope {
            candidates.map { v -> async { if (ubuntuUrl(v) != null) v else null } }.awaitAll().filterNotNull()
        }
        return valid.map { v -> VersionOption(v, ubuntuCache[v] ?: "", if (v.endsWith(".04")) "LTS" else "稳定版") }
    }

    private fun ubuntuUrl(ver: String): String? {
        val base = ubuntuBase()
        ubuntuCache[ver]?.let { return it }
        val dirs = mutableListOf<String>()
        val topPoints = if (ubuntuIndexHtml.isNotBlank()) {
            hrefs(ubuntuIndexHtml).mapNotNull { h ->
                Regex("^(${Regex.escape(ver)}\\.\\d+)/$").find(h)?.groupValues?.get(1)
            }.distinct().sortedDescending()
        } else emptyList()
        topPoints.firstOrNull()?.let { p ->
            dirs.add("$base$p/release/")
            dirs.add("$base$p/")
        }
        try {
            val html = get("$base$ver/")
            val subs = hrefs(html).mapNotNull { h ->
                Regex("^(${Regex.escape(ver)}\\.\\d+)/$").find(h)?.groupValues?.get(1)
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
                    ubuntuCache[ver] = u
                    return u
                }
            } catch (_: Exception) {
            }
        }
        return null
    }

    // ---------------- Fedora ----------------
    private val FEDORA_BASE = "https://dl.fedoraproject.org/pub/fedora/linux/releases/"

    private fun fedoraBase(): String = mirrorUrl("fedora", FEDORA_BASE).trimEnd('/') + "/"

    private fun fedoraList(): List<VersionOption> {
        val html = get(fedoraBase())
        val vers = hrefs(html).mapNotNull { h ->
            Regex("^(\\d+)/$").find(h)?.groupValues?.get(1)?.toIntOrNull()
        }.filter { it >= 40 }.distinct().sorted()
        return vers.map { v -> VersionOption(v.toString(), "", "Container Base") }
    }

    private fun fedoraUrl(ver: String): String? {
        val dir = "${fedoraBase()}$ver/Container/aarch64/images/"
        val files = hrefs(get(dir)).map { it.removePrefix("./") }
        val f = files.filter {
            it.startsWith("Fedora-Container-Base-Generic-") && !it.contains("Minimal") && it.endsWith(".aarch64.oci.tar.xz")
        }.maxOrNull() ?: return null
        return URL(URL(dir), f).toString()
    }

    // ---------------- Alpine ----------------
    private val ALPINE_BASE = "https://dl-cdn.alpinelinux.org/alpine/"

    private fun alpineBase(): String = mirrorUrl("alpine", ALPINE_BASE).trimEnd('/') + "/"

    private fun alpineList(): List<VersionOption> {
        val html = get(alpineBase())
        val vers = hrefs(html).mapNotNull { h ->
            Regex("^v(3\\.\\d+)/$").find(h)?.groupValues?.get(1)
        }.distinct().sortedWith(compareBy({ it.substringBefore('.').toIntOrNull() ?: 0 }, { it.substringAfter('.').toIntOrNull() ?: 0 }))
        return vers.map { v -> VersionOption(v, "", "稳定版") }
    }

    private fun alpineUrl(ver: String): String? {
        val dir = "${alpineBase()}v$ver/releases/aarch64/"
        val files = hrefs(get(dir)).map { it.removePrefix("./") }
        val f = files.filter { Regex("alpine-minirootfs-${Regex.escape(ver)}\\.[0-9.]+-aarch64\\.tar\\.gz").matches(it) }
            .sorted().lastOrNull() ?: return null
        return URL(URL(dir), f).toString()
    }

    // ---------------- Void ----------------
    private val VOID_BASE = "https://repo-default.voidlinux.org/live/current/"

    private fun voidBase(): String = mirrorUrl("void", VOID_BASE)

    private fun voidList(): List<VersionOption> {
        val u = voidUrl() ?: return emptyList()
        val name = u.substringAfterLast('/')
        return listOf(VersionOption(name.removePrefix("void-aarch64-ROOTFS-").removeSuffix(".tar.xz"), u, "ROOTFS"))
    }

    private fun voidUrl(): String? {
        val base = voidBase()
        val files = hrefs(get(base)).map { it.removePrefix("./") }
        val f = files.filter { Regex("void-aarch64-ROOTFS-[0-9]+\\.tar\\.xz").matches(it) }.maxOrNull() ?: return null
        return URL(URL(base), f).toString()
    }
}
