package com.ymd.linux.core

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.FileProvider
import com.ymd.linux.BuildConfig
import com.ymd.linux.MainActivity
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/**
 * 0.0.9 自动更新：
 *  - 读取 https://github.com/75164281/droidlinux/releases 的最新 release；
 *  - 发现比当前版本号更新的 tag 时自动下载 APK；
 *  - 下载完成发通知，并在「关于」页面提供一键安装（系统安装确认页仍由 Android 接管）。
 */
object Updater {
    const val RELEASE_URL = "https://github.com/75164281/droidlinux/releases"
    const val REPO_URL = "https://github.com/75164281/droidlinux"
    private const val API_URL = "https://api.github.com/repos/75164281/droidlinux/releases/latest"
    private const val UA = "DroidLinux-Updater/0.0.9 (Android)"

    data class Release(
        val tag: String,
        val version: String,
        val url: String,
        val notes: String,
        val publishedAt: String
    )

    sealed class UpdateState {
        data object Idle : UpdateState()
        data class Checking(val auto: Boolean = false) : UpdateState()
        data class UpToDate(val current: String) : UpdateState()
        data class Downloading(val release: Release, val progress: Int) : UpdateState()
        data class Ready(val release: Release, val file: String) : UpdateState()
        data class Failed(val message: String) : UpdateState()
    }

    var state: UpdateState by mutableStateOf(UpdateState.Idle)
        private set

    @Volatile private var busy = false
    private val main = Handler(Looper.getMainLooper())

    private fun publish(s: UpdateState) {
        main.post { state = s }
    }

    private fun versionParts(v: String): List<Int> =
        Regex("\\d+").findAll(v.removePrefix("v").removePrefix("V")).map { it.value.toIntOrNull() ?: 0 }.toList()

    fun isNewer(remote: String, current: String): Boolean {
        val a = versionParts(remote)
        val b = versionParts(current)
        for (i in 0 until maxOf(a.size, b.size)) {
            val x = a.getOrElse(i) { 0 }
            val y = b.getOrElse(i) { 0 }
            if (x != y) return x > y
        }
        return false
    }

    /** 手动或自动检查更新；auto=true 时发现新版本会直接自动下载 */
    fun check(ctx: Context, auto: Boolean = false) {
        if (busy) return
        busy = true
        val app = ctx.applicationContext
        publish(UpdateState.Checking(auto))
        Thread {
            try {
                val release = fetchLatest()
                if (release == null) {
                    publish(UpdateState.Failed("未找到可用的 Release"))
                    return@Thread
                }
                if (!isNewer(release.version, BuildConfig.VERSION_NAME)) {
                    publish(UpdateState.UpToDate(BuildConfig.VERSION_NAME))
                    return@Thread
                }
                if (release.url.isBlank()) {
                    publish(UpdateState.Failed("发现 ${release.tag}，但 Release 中没有 APK 附件"))
                    return@Thread
                }
                if (auto) {
                    downloadInternal(app, release)
                } else {
                    // 即使手动检查也直接开始自动更新
                    downloadInternal(app, release)
                }
            } catch (t: Throwable) {
                publish(UpdateState.Failed(t.message?.take(120) ?: "检查更新失败"))
            } finally {
                busy = false
            }
        }.start()
    }

    private fun fetchLatest(): Release? {
        val c = URL(API_URL).openConnection() as HttpURLConnection
        c.connectTimeout = 15000
        c.readTimeout = 20000
        c.instanceFollowRedirects = true
        c.setRequestProperty("User-Agent", UA)
        c.setRequestProperty("Accept", "application/vnd.github+json")
        try {
            if (c.responseCode != 200) error("GitHub API HTTP ${c.responseCode}")
            val text = c.inputStream.bufferedReader().use { it.readText() }
            val o = JSONObject(text)
            val tag = o.optString("tag_name").ifBlank { o.optString("name") }
            if (tag.isBlank()) return null
            val assets = o.optJSONArray("assets")
            var apkUrl = ""
            if (assets != null) {
                val candidates = ArrayList<Pair<String, String>>()
                for (i in 0 until assets.length()) {
                    val a = assets.getJSONObject(i)
                    val name = a.optString("name")
                    val url = a.optString("browser_download_url")
                    if (name.endsWith(".apk", ignoreCase = true) && url.startsWith("http")) candidates.add(name to url)
                }
                apkUrl = (candidates.firstOrNull { !it.first.contains("debug", true) && !it.first.endsWith("-debug.apk", true) }?.second)
                    ?: (candidates.firstOrNull { !it.first.contains("debug", true) }?.second)
                    ?: (candidates.firstOrNull()?.second ?: "")
            }
            if (apkUrl.isBlank()) {
                // release 正文里可能只挂了 releases 页面链接，不强行猜测下载地址
                return Release(tag, tag.removePrefix("v").removePrefix("V"), "", o.optString("body"), o.optString("published_at"))
            }
            return Release(
                tag = tag,
                version = tag.removePrefix("v").removePrefix("V"),
                url = apkUrl,
                notes = o.optString("body"),
                publishedAt = o.optString("published_at")
            )
        } finally {
            c.disconnect()
        }
    }

    private fun downloadInternal(ctx: Context, release: Release) {
        val dir = File(ctx.filesDir, "update").apply { mkdirs() }
        val safeTag = release.tag.replace(Regex("[^A-Za-z0-9._-]"), "_")
        val outFile = File(dir, "DroidLinux-$safeTag.apk")
        // 清理旧版本缓存包
        dir.listFiles()?.forEach { if (it != outFile && it.name.endsWith(".apk")) runCatching { it.delete() } }
        publish(UpdateState.Downloading(release, 0))
        var conn: HttpURLConnection? = null
        try {
            conn = URL(release.url).openConnection() as HttpURLConnection
            conn.connectTimeout = 20000
            conn.readTimeout = 60000
            conn.instanceFollowRedirects = true
            conn.setRequestProperty("User-Agent", UA)
            val code = conn.responseCode
            if (code !in 200..299) error("下载 APK 失败：HTTP $code")
            val total = conn.contentLengthLong
            val tmp = File(dir, outFile.name + ".part")
            var done = 0L
            conn.inputStream.use { input ->
                tmp.outputStream().use { out ->
                    val buf = ByteArray(64 * 1024)
                    var lastPct = -1
                    while (true) {
                        val n = input.read(buf)
                        if (n <= 0) break
                        out.write(buf, 0, n)
                        done += n
                        if (total > 0) {
                            val pct = ((done * 100) / total).toInt().coerceIn(0, 100)
                            if (pct != lastPct && pct % 2 == 0) {
                                lastPct = pct
                                publish(UpdateState.Downloading(release, pct))
                            }
                        }
                    }
                }
            }
            if (outFile.exists()) outFile.delete()
            if (!tmp.renameTo(outFile)) {
                tmp.copyTo(outFile, overwrite = true)
                tmp.delete()
            }
            if (outFile.length() < 1024 * 1024) error("下载的 APK 大小异常")
            publish(UpdateState.Ready(release, outFile.absolutePath))
            notifyReady(ctx, release, outFile)
        } catch (t: Throwable) {
            publish(UpdateState.Failed(t.message?.take(160) ?: "自动下载失败"))
        } finally {
            conn?.disconnect()
        }
    }

    private fun notifyReady(ctx: Context, release: Release, file: File) {
        try {
            if (Build.VERSION.SDK_INT >= 33 && ctx.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                Toast.makeText(ctx, "新版本 ${release.tag} 已下载，可在「关于」里安装", Toast.LENGTH_LONG).show()
                return
            }
            val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (Build.VERSION.SDK_INT >= 26) {
                nm.createNotificationChannel(NotificationChannel("updates", "应用更新", NotificationManager.IMPORTANCE_DEFAULT))
            }
            val intent = Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            val pi = PendingIntent.getActivity(ctx, 9527, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            val builder = if (Build.VERSION.SDK_INT >= 26) Notification.Builder(ctx, "updates") else @Suppress("DEPRECATION") Notification.Builder(ctx)
            val n = builder
                .setSmallIcon(android.R.drawable.stat_sys_download_done)
                .setContentTitle("DroidLinux ${release.tag} 已自动下载")
                .setContentText("打开「我的 → 设置 → 关于」即可安装更新")
                .setContentIntent(pi)
                .setAutoCancel(true)
                .build()
            nm.notify(9527, n)
        } catch (_: Throwable) {
        }
    }

    /** 发起系统安装器；Android 需要用户确认「允许安装未知应用」 */
    fun install(ctx: Context, file: File): Boolean {
        if (!file.exists()) {
            Toast.makeText(ctx, "更新包不存在，请重新检查更新", Toast.LENGTH_SHORT).show()
            return false
        }
        return try {
            if (Build.VERSION.SDK_INT >= 26 && !ctx.packageManager.canRequestPackageInstalls()) {
                Toast.makeText(ctx, "请允许 DroidLinux 安装未知应用，返回后再点安装", Toast.LENGTH_LONG).show()
                val i = Intent(android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + ctx.packageName))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                ctx.startActivity(i)
                return false
            }
            val uri = FileProvider.getUriForFile(ctx, ctx.packageName + ".fileprovider", file)
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            ctx.startActivity(intent)
            true
        } catch (t: Throwable) {
            Toast.makeText(ctx, "无法打开安装器：${t.message}", Toast.LENGTH_LONG).show()
            false
        }
    }
}
