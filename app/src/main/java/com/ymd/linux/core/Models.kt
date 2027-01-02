package com.ymd.linux.core

import android.content.Context
import android.graphics.Color
import org.json.JSONArray
import org.json.JSONObject

/**
 * 数据模型 + 内置目录（catalog.json / software.json）的读取。
 */

/** 某个发行版下的一个可选版本（静态版本自带 url；动态版本 url 为空，安装前再解析） */
data class VersionOption(
    val label: String,
    val url: String = "",
    val note: String = "",
    val sizeBytes: Long = 0L
) {
    val sizeMb: Int get() = if (sizeBytes > 0) ((sizeBytes + 1024L * 1024L - 1) / (1024L * 1024L)).toInt() else 0
    val sizeText: String get() = if (sizeBytes > 0) "${sizeMb} M" else ""
}

/** 一个可下载的 Linux 发行版（来自 assets/catalog.json） */
data class Distro(
    val id: String,
    val name: String,
    val version: String,
    val desc: String,
    val url: String,
    val sizeMb: Int,
    val pkg: String,       // 包管理器类型：apt / apk / pacman / dnf / xbps
    val shell: String,     // 默认 shell
    val color: Int,        // 卡片上的品牌色
    val recommended: Boolean = false,   // 是否进「推荐」区
    val resolver: String = "static",    // 版本来源：static / ubuntu / fedora / alpine / void
    val versions: List<VersionOption> = emptyList(), // 静态版本列表
    val more: Boolean = false,          // true 收进「更多」
    val experimental: Boolean = false   // 实验性标记
)

/** "安装软件"里的一个软件配方 */
data class Recipe(
    val id: String,
    val name: String,
    val desc: String,
    val packages: Map<String, String>,
    val extra: String,
    val category: String = "工具",
    val gui: Boolean = false
)

/** 一个已经创建好的容器 */
data class Container(
    val id: String,
    val name: String,
    val distroId: String,
    val pkg: String,
    val shell: String,
    val createdAt: Long
)

object Catalog {
    fun distros(ctx: Context): List<Distro> {
        val text = ctx.assets.open("catalog.json").bufferedReader().use { it.readText() }
        val arr = JSONArray(text)
        val out = ArrayList<Distro>(arr.length())
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            val vers = ArrayList<VersionOption>()
            val va = o.optJSONArray("versions")
            if (va != null) {
                for (j in 0 until va.length()) {
                    val vo = va.getJSONObject(j)
                    vers.add(VersionOption(vo.getString("label"), vo.optString("url"), vo.optString("note")))
                }
            }
            out.add(
                Distro(
                    id = o.getString("id"),
                    name = o.getString("name"),
                    version = o.optString("version"),
                    desc = o.optString("desc"),
                    url = o.optString("url"),
                    sizeMb = o.optInt("sizeMb", 0),
                    pkg = o.optString("pkg", "apt"),
                    shell = o.optString("shell", "/bin/bash"),
                    color = try {
                        Color.parseColor(o.optString("color", "#3FD9A4"))
                    } catch (e: Exception) {
                        0xFF3FD9A4.toInt()
                    },
                    recommended = o.optBoolean("recommended", false),
                    resolver = o.optString("resolver", "static"),
                    versions = vers,
                    more = o.optBoolean("more", false),
                    experimental = o.optBoolean("experimental", false)
                )
            )
        }
        return out
    }

    fun recipes(ctx: Context): List<Recipe> {
        val text = ctx.assets.open("software.json").bufferedReader().use { it.readText() }
        val arr = JSONArray(text)
        val out = ArrayList<Recipe>(arr.length())
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            val pk = HashMap<String, String>()
            val po = o.optJSONObject("packages")
            if (po != null) {
                val keys = po.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    pk[k] = po.optString(k)
                }
            }
            out.add(Recipe(o.getString("id"), o.getString("name"), o.optString("desc"), pk, o.optString("extra"), o.optString("category", "工具"), o.optBoolean("gui", false)))
        }
        return out
    }
}