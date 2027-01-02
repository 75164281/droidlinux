package com.ymd.linux.core

import org.json.JSONObject

/**
 * 主题文件（JSON）的导出 / 导入。
 *
 * 兼容策略（重点）：
 *  1. 向前兼容（新版本读老文件）：缺字段一律用当前值兜底，不要求文件里有全部字段；
 *     同时认几种老写法：themes.theme1.{dark,light}、直接平铺的 theme1Dark、以及只有
 *     darkColor/lightColor 的单色老主题。
 *  2. 向后兼容（老版本读新文件的能力）：用 schema 版本号 + minReader；
 *     遇到比自己新的 schema 也不直接拒绝，而是尽量读取认识的字段；
 *     认不出的字段（顶层未知键、themes 下未来新增的主题槽位等）原样存进
 *     AppSettings.themeExtra，下次导出时再还回去，避免新版本数据被老版本吃掉。
 */
object ThemeFile {
    const val SCHEMA = 2
    const val FORMAT = "droidlinux-theme"

    /** 把当前设置里的主题相关数据导出成 JSON 文本 */
    fun exportJson(s: AppSettings = Settings.state): String {
        val root = JSONObject()
        root.put("format", FORMAT)
        root.put("schema", SCHEMA)
        root.put("minReader", 1)
        root.put("app", "DroidLinux")
        root.put("appVersion", "0.3.2")

        val themes = JSONObject()
        themes.put("theme1", slot(s.theme1Dark, s.theme1Light, s.theme1SecDark, s.theme1SecLight, "主题一"))
        themes.put("theme2", slot(s.theme2Dark, s.theme2Light, s.theme2SecDark, s.theme2SecLight, "主题二"))
        themes.put("custom", slot(s.customDark, s.customLight, s.customSecDark, s.customSecLight, "自定义"))
        root.put("themes", themes)
        root.put("active", when (s.themeId) { 1 -> "theme2"; 2 -> "custom"; else -> "theme1" })

        val appearance = JSONObject()
        appearance.put("themeMode", s.themeMode)
        appearance.put("strokeEnabled", s.strokeEnabled)
        appearance.put("bgMode", s.bgMode)
        appearance.put("bgColor1", s.bgColor1)
        appearance.put("bgColor2", s.bgColor2)
        appearance.put("bgStops", s.bgStops)
        appearance.put("bgGradDir", s.bgGradDir)
        appearance.put("bgWallpaper", s.bgWallpaper)
        appearance.put("bgWallpaperDim", s.bgWallpaperDim.toDouble())
        appearance.put("bgWallpaperBlur", s.bgWallpaperBlur)
        appearance.put("bgWallpaperAlpha", s.bgWallpaperAlpha.toDouble())
        appearance.put("cardAlpha", s.cardAlpha.toDouble())
        appearance.put("cardBlur", s.cardBlur.toDouble())
        appearance.put("cardFollowTheme", s.cardFollowTheme)
        appearance.put("cardColor", s.cardColor)
        root.put("appearance", appearance)

        // 把以前导入时保留的未知字段还回去（只补 root 里没有的键，不覆盖自己写的）
        try {
            if (s.themeExtra.isNotBlank()) {
                val extra = JSONObject(s.themeExtra)
                val keys = extra.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    if (!root.has(k)) root.put(k, extra.get(k))
                }
            }
        } catch (_: Throwable) {
        }
        return root.toString(2)
    }

    private fun slot(dark: Int, light: Int, secDark: Int, secLight: Int, name: String): JSONObject {
        val o = JSONObject()
        o.put("name", name)
        o.put("dark", hex(dark))
        o.put("light", hex(light))
        o.put("secDark", hex(secDark))
        o.put("secLight", hex(secLight))
        return o
    }

    private fun hex(c: Int): String = "#" + Integer.toHexString(c).padStart(8, '0').uppercase()

    /** 导入主题文件，返回给用户看的提示；失败抛出异常由界面捕获 */
    fun importJson(text: String): String {
        val root = JSONObject(text)
        val schema = root.optInt("schema", root.optInt("version", 0))
        val cur = Settings.state

        var t1d = cur.theme1Dark
        var t1l = cur.theme1Light
        var t2d = cur.theme2Dark
        var t2l = cur.theme2Light
        var cd = cur.customDark
        var cl = cur.customLight
        var t1sd = cur.theme1SecDark
        var t1sl = cur.theme1SecLight
        var t2sd = cur.theme2SecDark
        var t2sl = cur.theme2SecLight
        var csd = cur.customSecDark
        var csl = cur.customSecLight
        var active = cur.themeId

        // themes 对象（当前格式）
        val themes = root.optJSONObject("themes")
        if (themes != null) {
            themes.optJSONObject("theme1")?.let {
                t1d = parseColor(it.opt("dark"), t1d); t1l = parseColor(it.opt("light"), t1l)
                t1sd = parseColor(it.opt("secDark"), t1sd); t1sl = parseColor(it.opt("secLight"), t1sl)
            }
            themes.optJSONObject("theme2")?.let {
                t2d = parseColor(it.opt("dark"), t2d); t2l = parseColor(it.opt("light"), t2l)
                t2sd = parseColor(it.opt("secDark"), t2sd); t2sl = parseColor(it.opt("secLight"), t2sl)
            }
            themes.optJSONObject("custom")?.let {
                cd = parseColor(it.opt("dark"), cd); cl = parseColor(it.opt("light"), cl)
                csd = parseColor(it.opt("secDark"), csd); csl = parseColor(it.opt("secLight"), csl)
            }
        }
        // 老格式：直接平铺在根上
        t1d = parseColor(root.opt("theme1Dark"), t1d)
        t1l = parseColor(root.opt("theme1Light"), t1l)
        t2d = parseColor(root.opt("theme2Dark"), t2d)
        t2l = parseColor(root.opt("theme2Light"), t2l)
        cd = parseColor(root.opt("customDark"), cd)
        cl = parseColor(root.opt("customLight"), cl)
        t1sd = parseColor(root.opt("theme1SecDark"), t1sd)
        t1sl = parseColor(root.opt("theme1SecLight"), t1sl)
        t2sd = parseColor(root.opt("theme2SecDark"), t2sd)
        t2sl = parseColor(root.opt("theme2SecLight"), t2sl)
        csd = parseColor(root.opt("customSecDark"), csd)
        csl = parseColor(root.opt("customSecLight"), csl)
        // 更老的格式：只有一个 darkColor / lightColor
        val oldDark = parseColor(root.opt("darkColor"), 0)
        val oldLight = parseColor(root.opt("lightColor"), 0)
        if (oldDark != 0) {
            cd = oldDark
            active = 2
        }
        if (oldLight != 0) {
            cl = oldLight
            active = 2
        }

        val activeVal = root.opt("active")
        when (activeVal) {
            is String -> active = when (activeVal.lowercase()) {
                "theme2", "2", "二" -> 1
                "custom", "自定义" -> 2
                "theme1", "1", "一" -> 0
                else -> active
            }
            is Number -> active = activeVal.toInt().coerceIn(0, 2)
        }
        if (root.has("active") && activeVal == null) active = cur.themeId

        val appearance = root.optJSONObject("appearance")
        val themeMode = appearance?.optInt("themeMode", cur.themeMode) ?: cur.themeMode
        val stroke = appearance?.optBoolean("strokeEnabled", cur.strokeEnabled) ?: cur.strokeEnabled
        val bgMode = appearance?.optInt("bgMode", cur.bgMode) ?: cur.bgMode
        val bg1 = appearance?.optInt("bgColor1", cur.bgColor1) ?: cur.bgColor1
        val bg2 = appearance?.optInt("bgColor2", cur.bgColor2) ?: cur.bgColor2
        val bgStops = appearance?.optString("bgStops", cur.bgStops) ?: cur.bgStops
        val bgGradDir = appearance?.optInt("bgGradDir", cur.bgGradDir) ?: cur.bgGradDir
        val bgWall = appearance?.optString("bgWallpaper", cur.bgWallpaper) ?: cur.bgWallpaper
        val bgDim = (appearance?.optDouble("bgWallpaperDim", cur.bgWallpaperDim.toDouble()) ?: cur.bgWallpaperDim.toDouble()).toFloat()
        val bgBlur = appearance?.optInt("bgWallpaperBlur", cur.bgWallpaperBlur) ?: cur.bgWallpaperBlur
        val bgAlpha = (appearance?.optDouble("bgWallpaperAlpha", cur.bgWallpaperAlpha.toDouble()) ?: cur.bgWallpaperAlpha.toDouble()).toFloat()
        val cardAlpha = (appearance?.optDouble("cardAlpha", cur.cardAlpha.toDouble()) ?: cur.cardAlpha.toDouble()).toFloat()
        val cardBlur = (appearance?.optDouble("cardBlur", cur.cardBlur.toDouble()) ?: cur.cardBlur.toDouble()).toFloat()
        val cardFollow = appearance?.optBoolean("cardFollowTheme", cur.cardFollowTheme) ?: cur.cardFollowTheme
        val cardColor = appearance?.optInt("cardColor", cur.cardColor) ?: cur.cardColor

        // 收集未来版本可能新增的未知字段，保存起来供下次导出
        val extra = JSONObject()
        val knownTop = setOf("format", "schema", "version", "minReader", "app", "appVersion", "themes", "active", "appearance",
            "theme1Dark", "theme1Light", "theme2Dark", "theme2Light", "customDark", "customLight",
            "theme1SecDark", "theme1SecLight", "theme2SecDark", "theme2SecLight", "customSecDark", "customSecLight",
            "darkColor", "lightColor")
        val keys = root.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            if (k !in knownTop) extra.put(k, root.get(k))
        }
        if (themes != null) {
            val knownSlots = setOf("theme1", "theme2", "custom")
            val tk = themes.keys()
            val extraThemes = JSONObject()
            while (tk.hasNext()) {
                val k = tk.next()
                if (k !in knownSlots) extraThemes.put(k, themes.get(k))
            }
            if (extraThemes.length() > 0) extra.put("themesExtra", extraThemes)
        }

        Settings.update {
            it.copy(
                themeMode = themeMode.coerceIn(0, 2),
                themeId = active.coerceIn(0, 2),
                theme1Dark = t1d, theme1Light = t1l,
                theme2Dark = t2d, theme2Light = t2l,
                customDark = cd, customLight = cl,
                theme1SecDark = t1sd, theme1SecLight = t1sl,
                theme2SecDark = t2sd, theme2SecLight = t2sl,
                customSecDark = csd, customSecLight = csl,
                strokeEnabled = stroke,
                bgMode = bgMode.coerceIn(0, 3),
                bgColor1 = bg1, bgColor2 = bg2,
                bgStops = bgStops, bgGradDir = bgGradDir.coerceIn(0, 8),
                bgWallpaper = bgWall,
                bgWallpaperDim = bgDim.coerceIn(0f, 1f),
                bgWallpaperBlur = bgBlur.coerceIn(0, 40),
                bgWallpaperAlpha = bgAlpha.coerceIn(0.2f, 1f),
                cardAlpha = cardAlpha.coerceIn(0.15f, 1f),
                cardBlur = cardBlur.coerceIn(0f, 40f),
                cardFollowTheme = cardFollow,
                cardColor = cardColor,
                themeExtra = if (extra.length() > 0) extra.toString() else it.themeExtra
            )
        }
        val newer = if (schema > SCHEMA) "（文件版本 $schema 比当前 $SCHEMA 新，已按兼容模式读取）" else ""
        return "主题已导入$newer"
    }

    /** 解析颜色：支持 "#AARRGGBB"、"#RRGGBB" 和 32 位整型；失败返回 def */
    private fun parseColor(v: Any?, def: Int): Int {
        if (v == null || v == JSONObject.NULL) return def
        if (v is Number) return v.toInt()
        val str = v.toString().trim().removePrefix("#")
        return try {
            when (str.length) {
                6 -> (0xFF000000L or str.toLong(16)).toInt()
                8 -> java.lang.Long.parseLong(str, 16).toInt()
                else -> def
            }
        } catch (_: Throwable) {
            def
        }
    }
}