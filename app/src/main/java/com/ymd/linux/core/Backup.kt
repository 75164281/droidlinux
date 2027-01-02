package com.ymd.linux.core

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import org.apache.commons.compress.archivers.tar.TarArchiveEntry
import org.apache.commons.compress.archivers.tar.TarArchiveInputStream
import org.apache.commons.compress.archivers.tar.TarArchiveOutputStream
import org.apache.commons.compress.compressors.gzip.GzipCompressorInputStream
import org.apache.commons.compress.compressors.gzip.GzipCompressorOutputStream
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.random.Random

/** 统一导出：全部写入手机 Download/DroidLinux/<子目录>/ 下 */
object Exports {
    const val ROOT = "DroidLinux"

    fun saveToDownloads(
        ctx: Context,
        subdir: String,
        filename: String,
        mime: String,
        write: (OutputStream) -> Unit
    ): String {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val rel = Environment.DIRECTORY_DOWNLOADS + "/" + ROOT + "/" + subdir
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, filename)
                put(MediaStore.Downloads.MIME_TYPE, mime)
                put(MediaStore.Downloads.RELATIVE_PATH, rel)
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val resolver = ctx.contentResolver
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                ?: throw IllegalStateException("无法创建下载文件")
            try {
                resolver.openOutputStream(uri)?.use { out -> write(out) }
                    ?: throw IllegalStateException("无法写入下载文件")
                val done = ContentValues().apply { put(MediaStore.Downloads.IS_PENDING, 0) }
                resolver.update(uri, done, null, null)
            } catch (t: Throwable) {
                runCatching { resolver.delete(uri, null, null) }
                throw t
            }
        } else {
            @Suppress("DEPRECATION")
            val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "$ROOT/$subdir").apply { mkdirs() }
            FileOutputStream(File(dir, filename)).use { write(it) }
        }
        return filename
    }

    fun exportDir(ctx: Context): File =
        File(ctx.getExternalFilesDir(null) ?: ctx.filesDir, "exports").apply { mkdirs() }
}

/**
 * 备份与导出（0.0.9）：
 *  - 设置备份 JSON 导出到 Download/DroidLinux/backup/；
 *  - 单个容器完整导出为 tar.gz（settings/meta + rootfs 全部文件），可随时通过 SAF 导入恢复为新容器；
 *  - 诊断日志导出到 Download/DroidLinux/log/；
 *  - 终端历史导出到 Download/DroidLinux/terminal_history/。
 */
object Backup {

    private fun stamp(): String = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())

    private fun settingsJson(s: AppSettings): JSONObject = JSONObject().apply {
        put("themeMode", s.themeMode); put("themeId", s.themeId)
        put("theme1Dark", s.theme1Dark); put("theme1Light", s.theme1Light)
        put("theme2Dark", s.theme2Dark); put("theme2Light", s.theme2Light)
        put("customDark", s.customDark); put("customLight", s.customLight)
        put("theme1SecDark", s.theme1SecDark); put("theme1SecLight", s.theme1SecLight)
        put("theme2SecDark", s.theme2SecDark); put("theme2SecLight", s.theme2SecLight)
        put("customSecDark", s.customSecDark); put("customSecLight", s.customSecLight)
        put("themeExtra", s.themeExtra)
        put("uiScale", s.uiScale.toDouble()); put("uiScaleAuto", s.uiScaleAuto); put("textSize", s.textSize)
        put("strokeEnabled", s.strokeEnabled)
        put("bgMode", s.bgMode); put("bgColor1", s.bgColor1); put("bgColor2", s.bgColor2)
        put("bgStops", s.bgStops); put("bgGradDir", s.bgGradDir)
        put("bgWallpaper", s.bgWallpaper); put("bgWallpaperDim", s.bgWallpaperDim.toDouble())
        put("bgWallpaperBlur", s.bgWallpaperBlur); put("bgWallpaperAlpha", s.bgWallpaperAlpha.toDouble())
        put("showFps", s.showFps)
        put("pureColorMode", s.pureColorMode)
        put("cardAlpha", s.cardAlpha.toDouble()); put("cardBlur", s.cardBlur.toDouble())
        put("cardFollowTheme", s.cardFollowTheme); put("cardColor", s.cardColor)
        put("termFontSize", s.termFontSize.toDouble()); put("termCursor", s.termCursor)
        put("termScrollback", s.termScrollback); put("termPalette", s.termPalette)
        put("termCustomBg", s.termCustomBg); put("termCustomFg", s.termCustomFg); put("termCustomCursor", s.termCustomCursor)
        put("keepScreenOn", s.keepScreenOn); put("longPressCopy", s.longPressCopy)
        put("showStatusInfo", s.showStatusInfo); put("detailLog", s.detailLog)
        put("keybarRows", s.keybarRows); put("keybarHidden", s.keybarHidden)
        put("keyStroke", s.keyStroke); put("keybarAccent", s.keybarAccent)
        put("downloadMirrors", s.downloadMirrors); put("autoVerify", s.autoVerify); put("confirmImport", s.confirmImport)
        put("prootNoSeccomp", s.prootNoSeccomp); put("chrootExperimental", s.chrootExperimental)
    }

    /** 导出设置备份到 Download/DroidLinux/backup/，返回文件名 */
    fun export(ctx: Context): String {
        val root = JSONObject()
        root.put("app", "DroidLinux")
        root.put("version", "0.3.1")
        root.put("exportedAt", System.currentTimeMillis())
        root.put("settings", settingsJson(Settings.state))
        val arr = JSONArray()
        for (c in Store.list()) {
            arr.put(JSONObject().apply {
                put("name", c.name); put("distroId", c.distroId); put("pkg", c.pkg)
                put("shell", c.shell); put("createdAt", c.createdAt)
            })
        }
        root.put("containers", arr)
        val name = "DroidLinux-settings-${stamp()}.json"
        Exports.saveToDownloads(ctx, "backup", name, "application/json") { out ->
            out.write(root.toString(2).toByteArray(Charsets.UTF_8))
        }
        Logs.i("备份", "已导出设置备份：Download/DroidLinux/backup/$name")
        return name
    }

    /** 导入设置 JSON（旧版设置备份兼容） */
    fun import(ctx: Context, uri: Uri): String {
        val text = ctx.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            ?: return "无法读取所选文件"
        return try {
            val root = JSONObject(text)
            val st = root.optJSONObject("settings")
            if (st != null) {
                Settings.update { cur ->
                    cur.copy(
                        themeMode = st.optInt("themeMode", cur.themeMode),
                        themeId = st.optInt("themeId", cur.themeId),
                        theme1Dark = st.optInt("theme1Dark", cur.theme1Dark),
                        theme1Light = st.optInt("theme1Light", cur.theme1Light),
                        theme2Dark = st.optInt("theme2Dark", cur.theme2Dark),
                        theme2Light = st.optInt("theme2Light", cur.theme2Light),
                        customDark = st.optInt("customDark", cur.customDark),
                        customLight = st.optInt("customLight", cur.customLight),
                        theme1SecDark = st.optInt("theme1SecDark", cur.theme1SecDark),
                        theme1SecLight = st.optInt("theme1SecLight", cur.theme1SecLight),
                        theme2SecDark = st.optInt("theme2SecDark", cur.theme2SecDark),
                        theme2SecLight = st.optInt("theme2SecLight", cur.theme2SecLight),
                        customSecDark = st.optInt("customSecDark", cur.customSecDark),
                        customSecLight = st.optInt("customSecLight", cur.customSecLight),
                        themeExtra = st.optString("themeExtra", cur.themeExtra),
                        uiScale = st.optDouble("uiScale", cur.uiScale.toDouble()).toFloat(),
                        uiScaleAuto = st.optBoolean("uiScaleAuto", cur.uiScaleAuto),
                        textSize = st.optInt("textSize", cur.textSize),
                        strokeEnabled = st.optBoolean("strokeEnabled", cur.strokeEnabled),
                        bgMode = st.optInt("bgMode", cur.bgMode),
                        bgColor1 = st.optInt("bgColor1", cur.bgColor1),
                        bgColor2 = st.optInt("bgColor2", cur.bgColor2),
                        bgStops = st.optString("bgStops", cur.bgStops),
                        bgGradDir = st.optInt("bgGradDir", cur.bgGradDir),
                        bgWallpaper = st.optString("bgWallpaper", cur.bgWallpaper),
                        bgWallpaperDim = st.optDouble("bgWallpaperDim", cur.bgWallpaperDim.toDouble()).toFloat(),
                        bgWallpaperBlur = st.optInt("bgWallpaperBlur", cur.bgWallpaperBlur),
                        bgWallpaperAlpha = st.optDouble("bgWallpaperAlpha", cur.bgWallpaperAlpha.toDouble()).toFloat(),
                        showFps = st.optBoolean("showFps", cur.showFps),
                        pureColorMode = st.optBoolean("pureColorMode", cur.pureColorMode),
                        cardAlpha = st.optDouble("cardAlpha", cur.cardAlpha.toDouble()).toFloat(),
                        cardBlur = st.optDouble("cardBlur", cur.cardBlur.toDouble()).toFloat(),
                        cardFollowTheme = st.optBoolean("cardFollowTheme", cur.cardFollowTheme),
                        cardColor = st.optInt("cardColor", cur.cardColor),
                        termFontSize = st.optDouble("termFontSize", cur.termFontSize.toDouble()).toFloat(),
                        termCursor = st.optInt("termCursor", cur.termCursor),
                        termScrollback = st.optInt("termScrollback", cur.termScrollback),
                        termPalette = st.optString("termPalette", cur.termPalette),
                        termCustomBg = st.optInt("termCustomBg", cur.termCustomBg),
                        termCustomFg = st.optInt("termCustomFg", cur.termCustomFg),
                        termCustomCursor = st.optInt("termCustomCursor", cur.termCustomCursor),
                        keepScreenOn = st.optBoolean("keepScreenOn", cur.keepScreenOn),
                        longPressCopy = st.optBoolean("longPressCopy", cur.longPressCopy),
                        showStatusInfo = st.optBoolean("showStatusInfo", cur.showStatusInfo),
                        detailLog = st.optBoolean("detailLog", cur.detailLog),
                        keybarRows = st.optString("keybarRows", cur.keybarRows),
                        keybarHidden = st.optBoolean("keybarHidden", cur.keybarHidden),
                        keyStroke = st.optBoolean("keyStroke", cur.keyStroke),
                        keybarAccent = st.optBoolean("keybarAccent", cur.keybarAccent),
                        downloadMirrors = st.optString("downloadMirrors", cur.downloadMirrors),
                        autoVerify = st.optBoolean("autoVerify", cur.autoVerify),
                        confirmImport = st.optBoolean("confirmImport", cur.confirmImport),
                        prootNoSeccomp = st.optBoolean("prootNoSeccomp", cur.prootNoSeccomp),
                        chrootExperimental = st.optBoolean("chrootExperimental", cur.chrootExperimental)
                    )
                }
            }
            val n = root.optJSONArray("containers")?.length() ?: 0
            Logs.i("备份", "已恢复设置（备份记录 $n 个容器）")
            "已恢复设置（备份记录 $n 个容器）"
        } catch (e: Exception) {
            Logs.e("备份", "导入失败：${e.message}")
            "导入失败：备份文件格式不正确"
        }
    }

    /** 导出单个容器（含 meta.json 与 rootfs 全部文件）到 Download/DroidLinux/backup/，返回文件名 */
    fun exportContainer(ctx: Context, c: Container): String {
        val dir = Store.dir(c)
        val name = "DroidLinux-container-${c.name.replace(Regex("[^A-Za-z0-9\\u4e00-\\u9fa5_-]"), "_")}-${stamp()}.tar.gz"
        Exports.saveToDownloads(ctx, "backup", name, "application/gzip") { out ->
            GzipCompressorOutputStream(out).use { gz ->
                TarArchiveOutputStream(gz).use { tar ->
                    tar.setLongFileMode(TarArchiveOutputStream.LONGFILE_POSIX)
                    fun addFile(f: File, entryName: String) {
                        val entry = try {
                            TarArchiveEntry(f, entryName)
                        } catch (_: Throwable) {
                            TarArchiveEntry(entryName)
                        }
                        tar.putArchiveEntry(entry)
                        if (f.isFile && !java.nio.file.Files.isSymbolicLink(f.toPath())) {
                            f.inputStream().use { it.copyTo(tar) }
                        }
                        tar.closeArchiveEntry()
                    }
                    // 先 meta.json，再 rootfs 递归
                    val meta = File(dir, "meta.json")
                    if (meta.exists()) addFile(meta, "meta.json")
                    val rootfs = File(dir, "rootfs")
                    if (rootfs.exists()) {
                        rootfs.walkTopDown().forEach { f ->
                            val rel = f.relativeTo(dir).path.replace('\\', '/')
                            if (rel.isNotEmpty() && rel != "rootfs") addFile(f, if (rel == "rootfs") "rootfs/" else rel)
                        }
                    }
                }
            }
        }
        Logs.i("备份", "已导出容器 ${c.name}：Download/DroidLinux/backup/$name")
        return name
    }

    /** 从 tar.gz 备份恢复单个容器为新容器（含全部 rootfs 文件） */
    fun importContainer(ctx: Context, uri: Uri): String {
        val newId = "c" + java.lang.Long.toString(System.currentTimeMillis(), 36) + Random.nextInt(0x1000, 0xffff).toString(16)
        val containers = File(ctx.filesDir, "containers").apply { mkdirs() }
        val target = File(containers, newId).apply { mkdirs() }
        var metaText: String? = null
        try {
            ctx.contentResolver.openInputStream(uri)?.use { input ->
                GzipCompressorInputStream(input).use { gz ->
                    TarArchiveInputStream(gz).use { tar ->
                        var entry: TarArchiveEntry? = tar.nextTarEntry
                        while (entry != null) {
                            val e = entry
                            val n = e.name.trimStart('.', '/')
                            if (n.isNotEmpty()) {
                                if (n == "meta.json") {
                                    metaText = tar.readBytes().toString(Charsets.UTF_8)
                                } else {
                                    val out = File(target, n)
                                    val canon = out.canonicalFile
                                    if (!canon.path.startsWith(target.canonicalPath + File.separator) && canon != target.canonicalFile) {
                                        throw SecurityException("非法路径：$n")
                                    }
                                    if (e.isDirectory) {
                                        out.mkdirs()
                                    } else if (e.isSymbolicLink) {
                                        out.parentFile?.mkdirs()
                                        runCatching { out.delete() }
                                        runCatching { java.nio.file.Files.createSymbolicLink(out.toPath(), File(e.linkName).toPath()) }
                                    } else if (e.isFile) {
                                        out.parentFile?.mkdirs()
                                        FileOutputStream(out).use { tar.copyTo(it) }
                                        if (e.mode > 0) runCatching { out.setExecutable((e.mode and 0b001001001) != 0) }
                                    }
                                }
                            }
                            entry = tar.nextTarEntry
                        }
                    }
                }
            } ?: return "无法读取所选备份文件"
            val old = if (metaText != null) JSONObject(metaText!!) else JSONObject()
            val name = old.optString("name", "恢复的容器").ifBlank { "恢复的容器" } + " (恢复)"
            val meta = JSONObject().apply {
                put("id", newId)
                put("name", name)
                put("distroId", old.optString("distroId", "debian"))
                put("pkg", old.optString("pkg", "apt"))
                put("shell", old.optString("shell", "/bin/bash"))
                put("createdAt", System.currentTimeMillis())
            }
            File(target, "meta.json").writeText(meta.toString())
            Logs.i("备份", "已从容器备份恢复：$name")
            return "已恢复容器：$name"
        } catch (e: Exception) {
            runCatching { target.deleteRecursively() }
            Logs.e("备份", "容器恢复失败：${e.message}")
            return "恢复失败：${e.message ?: "备份文件格式不正确"}"
        }
    }

    /** 诊断日志导出到 Download/DroidLinux/log/，返回文件名 */
    fun exportLogs(ctx: Context, ids: List<Long>? = null): String {
        val name = "DroidLinux-log-${stamp()}.txt"
        val sel = ids ?: Logs.sessions(ctx).map { it.id }
        Exports.saveToDownloads(ctx, "log", name, "text/plain") { out ->
            out.write(Logs.dumpSelected(ctx, sel).toByteArray(Charsets.UTF_8))
        }
        Logs.i("日志", "已导出诊断日志：Download/DroidLinux/log/$name")
        return name
    }

    /** 0.2.0：导出指定容器的终端历史到 Download/DroidLinux/terminal_history/，返回文件名 */
    fun exportTerminalHistory(ctx: Context, containerId: String? = null, containerName: String? = null): String {
        val safe = (containerName ?: "").replace(Regex("[^A-Za-z0-9._-]"), "_").trim('_').take(32)
        val name = "DroidLinux-terminal-history" + (if (safe.isNotEmpty()) "-$safe" else "") + "-${stamp()}.txt"
        val text = com.ymd.linux.term.TerminalHistory.textFor(containerId)
        Exports.saveToDownloads(ctx, "terminal_history", name, "text/plain") { out ->
            out.write(text.toByteArray(Charsets.UTF_8))
        }
        Logs.i("日志", "已导出终端历史：Download/DroidLinux/terminal_history/$name")
        return name
    }
}
