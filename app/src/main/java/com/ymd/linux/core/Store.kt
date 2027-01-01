package com.ymd.linux.core

import com.ymd.linux.appContext
import org.json.JSONObject
import java.io.File
import kotlin.random.Random

/**
 * 容器"档案"管理：每个容器在 filesDir/containers/<id>/ 下有自己的文件夹，
 * meta.json 记录名字、发行版、包管理器、默认 shell、创建时间；
 * rootfs/ 子目录里就是解压出来的 Linux 根文件系统。
 */
object Store {
    private val root: File
        get() = File(appContext.filesDir, "containers").apply { mkdirs() }

    fun list(): List<Container> {
        val dirs = root.listFiles() ?: return emptyList()
        val out = ArrayList<Container>()
        for (d in dirs) {
            val meta = File(d, "meta.json")
            if (!meta.exists()) continue
            try {
                val o = JSONObject(meta.readText())
                out.add(
                    Container(
                        id = o.getString("id"),
                        name = o.getString("name"),
                        distroId = o.getString("distroId"),
                        pkg = o.getString("pkg"),
                        shell = o.getString("shell"),
                        createdAt = o.getLong("createdAt")
                    )
                )
            } catch (_: Exception) {
                // 损坏的 meta.json 直接跳过，不让整个列表崩掉
            }
        }
        out.sortByDescending { it.createdAt }
        return out
    }

    fun byId(id: String): Container? = list().firstOrNull { it.id == id }

    /** 根据发行版新建一个容器目录和 meta.json（真正的 rootfs 由 RootfsInstaller 解压进去） */
    fun create(d: Distro, nameOverride: String? = null): Container {
        val id = "c" + java.lang.Long.toString(System.currentTimeMillis(), 36) +
            Random.nextInt(0x1000, 0xffff).toString(16)
        val c = Container(
            id = id,
            name = nameOverride?.takeIf { it.isNotBlank() } ?: (d.name + " " + d.version),
            distroId = d.id,
            pkg = d.pkg,
            shell = d.shell,
            createdAt = System.currentTimeMillis()
        )
        val dir = File(root, id).apply { mkdirs() }
        save(c, dir)
        return c
    }

    /** 重命名容器 */
    fun rename(c: Container, newName: String): Container? {
        val n = newName.trim()
        if (n.isEmpty()) return null
        val updated = c.copy(name = n)
        save(updated, File(root, c.id))
        return updated
    }

    private fun save(c: Container, dir: File) {
        dir.mkdirs()
        val o = JSONObject()
        o.put("id", c.id)
        o.put("name", c.name)
        o.put("distroId", c.distroId)
        o.put("pkg", c.pkg)
        o.put("shell", c.shell)
        o.put("createdAt", c.createdAt)
        File(dir, "meta.json").writeText(o.toString())
    }

    fun rootfs(c: Container): File = File(File(root, c.id), "rootfs")

    fun dir(c: Container): File = File(root, c.id)

    fun delete(c: Container) {
        try {
            File(root, c.id).deleteRecursively()
        } catch (_: Exception) {
        }
    }

    /** 递归统计目录占用的字节数（用于"存储"页面显示空间占用） */
    fun dirSize(f: File): Long {
        if (!f.exists()) return 0L
        if (f.isFile) return f.length()
        var total = 0L
        try {
            f.listFiles()?.forEach { total += dirSize(it) }
        } catch (_: Exception) {
        }
        return total
    }

    /** 把字节数变成 "123 MB" 这种人类可读的文本 */
    fun fmtSize(b: Long): String = when {
        b < 1024 -> "$b B"
        b < 1024 * 1024 -> String.format("%.1f KB", b / 1024.0)
        b < 1024L * 1024 * 1024 -> String.format("%.1f MB", b / 1048576.0)
        else -> String.format("%.2f GB", b / 1073741824.0)
    }
}