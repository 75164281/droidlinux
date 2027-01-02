package com.ymd.linux.core

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** 全局设置（0.0.9）。 */
data class AppSettings(
    // ---------- 外观 ----------
    val themeMode: Int = 2,                    // 0 跟随系统 / 1 浅色 / 2 深色（0.3.1 默认深色）
    val themeId: Int = 0,                      // 0 主题一 / 1 主题二 / 2 自定义
    val theme1Dark: Int = 0xFF9CC48A.toInt(),
    val theme1Light: Int = 0xFFE0457B.toInt(),
    val theme2Dark: Int = 0xFF3FD9A4.toInt(),
    val theme2Light: Int = 0xFFE3949C.toInt(),
    val customDark: Int = 0xFF3FD9A4.toInt(),
    val customLight: Int = 0xFFE3949C.toInt(),
    // 每个主题的辅助色（与强调色互为对比色；深/浅模式分别一套）
    val theme1SecDark: Int = 0xFFB58AD8.toInt(),
    val theme1SecLight: Int = 0xFF45B99A.toInt(),
    val theme2SecDark: Int = 0xFFFF6FA8.toInt(),
    val theme2SecLight: Int = 0xFF9C7AE0.toInt(),
    val customSecDark: Int = 0xFFFF6FA8.toInt(),
    val customSecLight: Int = 0xFF9C7AE0.toInt(),
    val themeExtra: String = "",

    val uiScale: Float = 1f,                   // 全局缩放 0.75 / 1 / 1.25 / 1.5
    val uiScaleAuto: Boolean = false,          // 自动适配屏幕
    val textSize: Int = 1,                     // 0 小 / 1 标准 / 2 大（不跟随系统字体）
    val strokeEnabled: Boolean = true,
    val bgMode: Int = 3,                       // 0 纯色 / 1 主题渐变 / 2 自定义渐变 / 3 壁纸（0.3.0 默认官方壁纸）
    val bgColor1: Int = 0,
    val bgColor2: Int = 0,
    val bgStops: String = "",
    val bgGradDir: Int = 8,                    // 0..7 八个方向，8 动态渐变
    val bgWallpaper: String = "official:2",
    val bgWallpaperDim: Float = 0.35f,          // 0.3.0 起废弃，仅保留备份兼容
    val bgWallpaperBlur: Int = 11,
    val bgWallpaperAlpha: Float = 0.48f,
    val bgWallpaperSat: Float = 2f,             // 0.3.1 默认 200%% 饱和度
    val showFps: Boolean = false,
    // ---------- 0.3.2 动画与语言 ----------
    val pageAnimStyle: Int = 0,                // 0 整页组件依次浮动 / 1 简单切换
    val containerOpenStyle: Int = 0,           // 0 放大式进入 / 1 全屏淡入淡出
    val animSpeed: Float = 1f,                 // 全局动画速度倍率 0.5..2.0（越大越快）
    val language: String = "zh",               // zh 中文 / en 美式英语

    // ---------- 卡片外观 ----------
    val pureColorMode: Boolean = true,         // 纯色模式：关闭透明和磨砂计算
    val cardAlpha: Float = 1f,                 // 0.3.1 默认 100%% 纯色
    val cardBlur: Float = 0f,                  // 默认不磨砂
    val cardFollowTheme: Boolean = true,
    val cardColor: Int = 0,

    // ---------- 终端 ----------
    val termFontSize: Float = 11f,
    val termCursor: Int = 0,
    val termScrollback: Int = -1,
    val termPalette: String = "theme",
    val termCustomBg: Int = 0xFF050807.toInt(),
    val termCustomFg: Int = 0xFFE8F0EA.toInt(),
    val termCustomCursor: Int = 0xFF3FD9A4.toInt(),
    val termFontPath: String = "",             // 0.3.0 自定义终端字体文件路径
    val keepScreenOn: Boolean = true,
    val longPressCopy: Boolean = true,
    val showStatusInfo: Boolean = true,
    val detailLog: Boolean = false,            // 详细运行日志
    val logRetention: Int = 20,                // 0.3.0 日志保留次数，0 = 无限

    // ---------- 按键栏 ----------
    val keybarRows: String = KeybarConfig.defaultEncoded(),
    val keybarHidden: Boolean = false,
    val keyStroke: Boolean = true,
    val keybarAccent: Boolean = true,

    // ---------- 下载 ----------
    val useMirror: Boolean = true,             // 镜像站总开关：开=默认用镜像站，关=默认用原版
    val downloadMirrors: String = "",          // JSON: {"distroId":"https://mirror.example"}
    val autoVerify: Boolean = true,            // 下载完成后自动校验
    val confirmImport: Boolean = true,         // 校验后再确认导入

    // ---------- 容器与高级 ----------
    val prootNoSeccomp: Boolean = false,
    val chrootExperimental: Boolean = false
)

object Settings {
    private const val NAME = "droidlinux_settings"
    private lateinit var prefs: SharedPreferences

    var state by mutableStateOf(AppSettings())
        private set

    fun init(ctx: Context) {
        prefs = ctx.getSharedPreferences(NAME, Context.MODE_PRIVATE)
        val d = AppSettings()
        val legacyAccent = prefs.getInt("darkAccent", -1)
        val legacyCustom = prefs.getInt("customColor", 0)
        val legacyCustomDark = when (legacyAccent) {
            0 -> 0xFF3FD9A4.toInt(); 1 -> 0xFFB4E33D.toInt(); 2 -> 0xFF9CC48A.toInt()
            else -> if (legacyCustom != 0) legacyCustom else d.customDark
        }
        val legacyCustomLight = if (legacyCustom != 0) legacyCustom else d.customLight
        val hasNewTheme = prefs.contains("theme1Dark")

        val migrated = prefs.getBoolean("v005Migrated", false)
        var storedKeybar = prefs.getString("keybarRows", null)
        if (!migrated) {
            if (storedKeybar == KeybarConfig.encode(KeybarConfig.OLD_DEFAULT_ROWS)) storedKeybar = null
            prefs.edit().putBoolean("v005Migrated", true).apply()
        }
        val storedScrollback = if (migrated) prefs.getInt("termScrollback", d.termScrollback) else -1

        // 0.0.9：旧的 0.0.7 默认 0.68/18 迁移成关闭透明+磨砂的默认状态
        // 0.3.0：默认切到官方壁纸（模糊 11）+ 卡片透明度 48%%；只迁移未记录过的新版本标记
        val migrated300 = prefs.getBoolean("v300Migrated", false)
        if (!migrated300) {
            val ed = prefs.edit()
            // 0.3.0 默认背景改为「壁纸」模式 + 官方黑银液态壁纸，默认模糊 11；只迁移这一次
            if (prefs.getString("bgWallpaper", "").isNullOrBlank()) ed.putString("bgWallpaper", d.bgWallpaper)
            ed.putInt("bgMode", 3)
            if (prefs.getInt("bgWallpaperBlur", 0) == 0) ed.putInt("bgWallpaperBlur", d.bgWallpaperBlur)
            val oldAlpha = prefs.getFloat("cardAlpha", 1f)
            if (!prefs.contains("cardAlpha") || kotlin.math.abs(oldAlpha - 1f) < 0.01f) ed.putFloat("cardAlpha", d.cardAlpha)
            ed.putBoolean("v300Migrated", true).apply()
        }
        // 0.3.1：默认外观改为深色 + 黑银液态壁纸（饱和 200%% / 模糊 11 / 透明 48%%）+ 卡片 100%% 纯色
        val migrated301 = prefs.getBoolean("v301Migrated", false)
        if (!migrated301) {
            prefs.edit()
                .putInt("themeMode", 2)
                .putString("bgWallpaper", "official:2")
                .putInt("bgMode", 3)
                .putFloat("bgWallpaperSat", 2f)
                .putInt("bgWallpaperBlur", 11)
                .putFloat("bgWallpaperAlpha", 0.48f)
                .putFloat("cardAlpha", 1f)
                .putBoolean("pureColorMode", true)
                .putBoolean("v301Migrated", true)
                .apply()
        }
        val migrated8 = prefs.getBoolean("v008Migrated", false)
        val rawAlpha = prefs.getFloat("cardAlpha", d.cardAlpha)
        val rawBlur = prefs.getFloat("cardBlur", d.cardBlur)
        val isOld = !migrated8 && kotlin.math.abs(rawAlpha - 0.68f) < 0.01f && kotlin.math.abs(rawBlur - 18f) < 0.1f
        val storedAlpha = if (isOld) d.cardAlpha else rawAlpha
        val storedBlur = if (isOld) d.cardBlur else rawBlur
        if (!migrated8) prefs.edit().putBoolean("v008Migrated", true).putFloat("cardAlpha", storedAlpha).putFloat("cardBlur", storedBlur).apply()

        state = AppSettings(
            themeMode = prefs.getInt("themeMode", d.themeMode),
            themeId = prefs.getInt("themeId", if (legacyCustom != 0 && !hasNewTheme) 2 else d.themeId),
            theme1Dark = prefs.getInt("theme1Dark", d.theme1Dark),
            theme1Light = prefs.getInt("theme1Light", d.theme1Light),
            theme2Dark = prefs.getInt("theme2Dark", d.theme2Dark),
            theme2Light = prefs.getInt("theme2Light", d.theme2Light),
            customDark = prefs.getInt("customDark", legacyCustomDark),
            customLight = prefs.getInt("customLight", legacyCustomLight),
            theme1SecDark = prefs.getInt("theme1SecDark", d.theme1SecDark),
            theme1SecLight = prefs.getInt("theme1SecLight", d.theme1SecLight),
            theme2SecDark = prefs.getInt("theme2SecDark", d.theme2SecDark),
            theme2SecLight = prefs.getInt("theme2SecLight", d.theme2SecLight),
            customSecDark = prefs.getInt("customSecDark", d.customSecDark),
            customSecLight = prefs.getInt("customSecLight", d.customSecLight),
            themeExtra = prefs.getString("themeExtra", d.themeExtra) ?: d.themeExtra,
            uiScale = prefs.getFloat("uiScale", d.uiScale).coerceIn(0.6f, 1.5f),
            uiScaleAuto = prefs.getBoolean("uiScaleAuto", d.uiScaleAuto),
            textSize = prefs.getInt("textSize", d.textSize).coerceIn(0, 2),
            strokeEnabled = prefs.getBoolean("strokeEnabled", d.strokeEnabled),
            bgMode = prefs.getInt("bgMode", d.bgMode),
            bgColor1 = prefs.getInt("bgColor1", d.bgColor1),
            bgColor2 = prefs.getInt("bgColor2", d.bgColor2),
            bgStops = prefs.getString("bgStops", d.bgStops) ?: d.bgStops,
            bgGradDir = prefs.getInt("bgGradDir", d.bgGradDir).coerceIn(0, 8),
            bgWallpaper = prefs.getString("bgWallpaper", d.bgWallpaper) ?: d.bgWallpaper,
            bgWallpaperDim = prefs.getFloat("bgWallpaperDim", d.bgWallpaperDim),
            bgWallpaperBlur = prefs.getInt("bgWallpaperBlur", d.bgWallpaperBlur),
            bgWallpaperAlpha = prefs.getFloat("bgWallpaperAlpha", d.bgWallpaperAlpha),
            bgWallpaperSat = prefs.getFloat("bgWallpaperSat", d.bgWallpaperSat),
            showFps = prefs.getBoolean("showFps", d.showFps),
            pageAnimStyle = prefs.getInt("pageAnimStyle", d.pageAnimStyle).coerceIn(0, 1),
            containerOpenStyle = prefs.getInt("containerOpenStyle", d.containerOpenStyle).coerceIn(0, 1),
            animSpeed = prefs.getFloat("animSpeed", d.animSpeed).coerceIn(0.5f, 2f),
            language = prefs.getString("language", d.language) ?: d.language,
            pureColorMode = prefs.getBoolean("pureColorMode", d.pureColorMode),
            cardAlpha = storedAlpha.coerceIn(0.15f, 1f),
            cardBlur = storedBlur.coerceIn(0f, 40f),
            cardFollowTheme = prefs.getBoolean("cardFollowTheme", d.cardFollowTheme),
            cardColor = prefs.getInt("cardColor", d.cardColor),
            termFontSize = prefs.getFloat("termFontSize", d.termFontSize).coerceIn(4f, 24f),
            termCursor = prefs.getInt("termCursor", d.termCursor),
            termScrollback = storedScrollback,
            termPalette = prefs.getString("termPalette", d.termPalette) ?: d.termPalette,
            termCustomBg = prefs.getInt("termCustomBg", d.termCustomBg),
            termCustomFg = prefs.getInt("termCustomFg", d.termCustomFg),
            termCustomCursor = prefs.getInt("termCustomCursor", d.termCustomCursor),
            termFontPath = prefs.getString("termFontPath", d.termFontPath) ?: d.termFontPath,
            keepScreenOn = prefs.getBoolean("keepScreenOn", d.keepScreenOn),
            longPressCopy = prefs.getBoolean("longPressCopy", d.longPressCopy),
            showStatusInfo = prefs.getBoolean("showStatusInfo", d.showStatusInfo),
            detailLog = prefs.getBoolean("detailLog", d.detailLog),
            logRetention = prefs.getInt("logRetention", d.logRetention),
            keybarRows = storedKeybar ?: d.keybarRows,
            keybarHidden = prefs.getBoolean("keybarHidden", d.keybarHidden),
            keyStroke = prefs.getBoolean("keyStroke", d.keyStroke),
            keybarAccent = prefs.getBoolean("keybarAccent", d.keybarAccent),
            useMirror = prefs.getBoolean("useMirror", d.useMirror),
            downloadMirrors = prefs.getString("downloadMirrors", d.downloadMirrors) ?: d.downloadMirrors,
            autoVerify = prefs.getBoolean("autoVerify", d.autoVerify),
            confirmImport = prefs.getBoolean("confirmImport", d.confirmImport),
            prootNoSeccomp = prefs.getBoolean("prootNoSeccomp", d.prootNoSeccomp),
            chrootExperimental = prefs.getBoolean("chrootExperimental", d.chrootExperimental)
        )
    }

    fun update(transform: (AppSettings) -> AppSettings) {
        val next = transform(state)
        if (next == state) return
        state = next
        if (!::prefs.isInitialized) return
        try {
            prefs.edit()
                .putInt("themeMode", next.themeMode).putInt("themeId", next.themeId)
                .putInt("theme1Dark", next.theme1Dark).putInt("theme1Light", next.theme1Light)
                .putInt("theme2Dark", next.theme2Dark).putInt("theme2Light", next.theme2Light)
                .putInt("customDark", next.customDark).putInt("customLight", next.customLight)
                .putInt("theme1SecDark", next.theme1SecDark).putInt("theme1SecLight", next.theme1SecLight)
                .putInt("theme2SecDark", next.theme2SecDark).putInt("theme2SecLight", next.theme2SecLight)
                .putInt("customSecDark", next.customSecDark).putInt("customSecLight", next.customSecLight)
                .putString("themeExtra", next.themeExtra)
                .putFloat("uiScale", next.uiScale).putBoolean("uiScaleAuto", next.uiScaleAuto).putInt("textSize", next.textSize)
                .putBoolean("strokeEnabled", next.strokeEnabled)
                .putInt("bgMode", next.bgMode).putInt("bgColor1", next.bgColor1).putInt("bgColor2", next.bgColor2)
                .putString("bgStops", next.bgStops).putInt("bgGradDir", next.bgGradDir)
                .putString("bgWallpaper", next.bgWallpaper).putFloat("bgWallpaperDim", next.bgWallpaperDim)
                .putInt("bgWallpaperBlur", next.bgWallpaperBlur).putFloat("bgWallpaperAlpha", next.bgWallpaperAlpha)
                .putFloat("bgWallpaperSat", next.bgWallpaperSat)
                .putBoolean("showFps", next.showFps)
                .putInt("pageAnimStyle", next.pageAnimStyle).putInt("containerOpenStyle", next.containerOpenStyle)
                .putFloat("animSpeed", next.animSpeed).putString("language", next.language)
                .putBoolean("pureColorMode", next.pureColorMode)
                .putFloat("cardAlpha", next.cardAlpha).putFloat("cardBlur", next.cardBlur)
                .putBoolean("cardFollowTheme", next.cardFollowTheme).putInt("cardColor", next.cardColor)
                .putFloat("termFontSize", next.termFontSize).putInt("termCursor", next.termCursor).putInt("termScrollback", next.termScrollback)
                .putString("termPalette", next.termPalette).putInt("termCustomBg", next.termCustomBg)
                .putInt("termCustomFg", next.termCustomFg).putInt("termCustomCursor", next.termCustomCursor)
                .putString("termFontPath", next.termFontPath)
                .putBoolean("keepScreenOn", next.keepScreenOn).putBoolean("longPressCopy", next.longPressCopy)
                .putBoolean("showStatusInfo", next.showStatusInfo).putBoolean("detailLog", next.detailLog)
                .putInt("logRetention", next.logRetention)
                .putString("keybarRows", next.keybarRows).putBoolean("keybarHidden", next.keybarHidden)
                .putBoolean("keyStroke", next.keyStroke).putBoolean("keybarAccent", next.keybarAccent)
                .putBoolean("useMirror", next.useMirror)
                .putString("downloadMirrors", next.downloadMirrors)
                .putBoolean("autoVerify", next.autoVerify).putBoolean("confirmImport", next.confirmImport)
                .putBoolean("prootNoSeccomp", next.prootNoSeccomp).putBoolean("chrootExperimental", next.chrootExperimental)
                .apply()
        } catch (_: Throwable) {
        }
    }

    fun putMirror(id: String, mirror: String) {
        update { cur ->
            val o = runCatching { org.json.JSONObject(cur.downloadMirrors.ifBlank { "{}" }) }.getOrElse { org.json.JSONObject() }
            if (mirror.isBlank()) o.remove(id) else o.put(id, mirror.trim().trimEnd('/'))
            cur.copy(downloadMirrors = o.toString())
        }
    }

    /** 用户自定义的镜像站；未自定义时返回内置默认值（空白字符串表示官方源） */
    fun mirror(id: String): String = runCatching {
        val raw = org.json.JSONObject(state.downloadMirrors.ifBlank { "{}" }).optString(id, "").trim().trimEnd('/')
        raw.ifBlank { MirrorDefaults.mirrorFor(id) }
    }.getOrDefault("")

    /** 当前生效的镜像站（受总开关控制） */
    fun activeMirror(id: String): String = if (!state.useMirror) "" else mirror(id)
}

/** 0.1.0：内置可用的公开镜像站默认值（可在「下载设置 → 编辑镜像站」修改，失败自动回退官方源） */
object MirrorDefaults {
    private const val LXC_MIRROR = "https://mirrors.tuna.tsinghua.edu.cn/lxc-images/"
    val mirrors: Map<String, String> = linkedMapOf(
        "ubuntu" to "https://mirrors.aliyun.com/ubuntu-cdimage/ubuntu-base/releases/",
        "fedora" to "https://mirrors.aliyun.com/fedora/releases/",
        "alpine" to "https://mirrors.aliyun.com/alpine/",
        "archarm" to "https://mirrors.aliyun.com/archlinuxarm/os/",
        "lxc" to LXC_MIRROR,
        "debian" to LXC_MIRROR,
        "opensuse" to LXC_MIRROR,
        "rocky" to LXC_MIRROR,
        "kali" to LXC_MIRROR,
        "almalinux" to LXC_MIRROR,
        "oracle" to LXC_MIRROR,
        "centos" to LXC_MIRROR,
        "devuan" to LXC_MIRROR,
        "alt" to LXC_MIRROR,
        "gentoo" to LXC_MIRROR,
        "openeuler" to LXC_MIRROR,
        "archlinux" to LXC_MIRROR,
        "openwrt" to LXC_MIRROR,
        "busybox" to LXC_MIRROR
    )
    fun mirrorFor(id: String): String = mirrors[id].orEmpty()
}
