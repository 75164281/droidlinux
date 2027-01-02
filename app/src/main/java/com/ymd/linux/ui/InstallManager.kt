package com.ymd.linux.ui

import android.content.Context
import android.net.Uri
import androidx.compose.runtime.mutableStateListOf
import com.ymd.linux.core.Container
import com.ymd.linux.core.Distro
import com.ymd.linux.core.Logs
import com.ymd.linux.core.RootfsInstaller
import com.ymd.linux.core.Store
import kotlin.concurrent.thread

/**
 * 安装任务管理器（单例）：
 * 下载并解压一个发行版可能要几分钟，任务放在全局的后台线程里跑，
 * 这样用户切到别的页面再回来，进度条还在、也不会重复安装。
 */
object InstallManager {

    data class Task(
        val distro: Distro,
        val container: Container,
        val stage: String = "准备中",
        val progress: Int = 0,
        val detail: String = "",
        val running: Boolean = true,
        val error: String? = null,
        val awaitingConfirm: Boolean = false,
        val resolvedUrl: String = ""
    )

    /** Compose 可观察列表：界面读它就会自动刷新 */
    val tasks = mutableStateListOf<Task>()

    private val confirmWaiters = java.util.concurrent.ConcurrentHashMap<String, java.util.concurrent.CompletableFuture<Boolean>>()

    fun confirmTask(t: Task) { confirmWaiters[t.container.id]?.complete(true) }
    fun cancelConfirm(t: Task) { confirmWaiters[t.container.id]?.complete(false) }

    fun taskFor(distroId: String): Task? = tasks.firstOrNull { it.distro.id == distroId }

    /** 开始安装某个发行版（如果这个发行版已经在装/装好了就直接返回旧任务） */
    fun install(ctx: Context, d: Distro): Task {
        taskFor(d.id)?.let { existing ->
            if (existing.running || existing.error == null) return existing
            // 上次失败了：移除旧任务重新来
            tasks.remove(existing)
        }
        val container = Store.create(d)
        val task = Task(distro = d, container = container, stage = "准备中", progress = 0, detail = "创建容器目录…")
        tasks.add(task)
        val appCtx = ctx.applicationContext
        thread(name = "install-${d.id}", isDaemon = true) {
            try {
                RootfsInstaller.install(appCtx, d, Store.rootfs(container), progress = { stage, pct, detail ->
                    update(task) { it.copy(stage = stage, progress = pct.coerceIn(0, 100), detail = detail) }
                }, downloadUrl = d.url, confirm = {
                    update(task) { it.copy(stage = "等待确认", progress = 100, detail = "下载与校验完成，确认后开始导入", awaitingConfirm = true) }
                    val fut = java.util.concurrent.CompletableFuture<Boolean>()
                    confirmWaiters[container.id] = fut
                    try { fut.get() } finally { confirmWaiters.remove(container.id) }
                })
                Store.recalcSizeAsync(container.id)
                update(task) { it.copy(stage = "完成", progress = 100, detail = "安装完成，可以进入终端了", running = false, error = null, awaitingConfirm = false) }
            } catch (e: RootfsInstaller.CancelledException) {
                Logs.i("安装", "${d.name} 已取消导入")
                update(task) { it.copy(stage = "已取消", progress = 0, detail = "已取消导入", running = false, error = "已取消", awaitingConfirm = false) }
            } catch (e: Exception) {
                Logs.e("安装", "${d.name} 安装失败：${e.message}")
                update(task) {
                    it.copy(
                        stage = "失败", progress = 0, detail = e.message ?: "未知错误",
                        running = false, error = e.message ?: "未知错误", awaitingConfirm = false
                    )
                }
            }
        }
        return task
    }


    /** 从本地文件选择器导入 rootfs 并创建容器（第 10 条） */
    fun installLocal(
        ctx: Context,
        uri: Uri,
        displayName: String,
        version: String,
        pkg: String,
        shell: String,
        color: Int
    ): Task {
        val nm = displayName.trim().ifEmpty { "Local Linux" }
        val d = Distro(
            id = "local-" + System.currentTimeMillis().toString(36),
            name = nm,
            version = version.trim().ifEmpty { "local" },
            desc = "本地 rootfs 导入",
            url = uri.toString(),
            sizeMb = 0,
            pkg = pkg,
            shell = shell,
            color = color
        )
        val container = Store.create(d)
        val task = Task(distro = d, container = container, stage = "准备中", progress = 0, detail = "创建容器目录…")
        tasks.add(task)
        val appCtx = ctx.applicationContext
        thread(name = "install-local-${d.id}", isDaemon = true) {
            try {
                RootfsInstaller.installFromUri(appCtx, uri, nm, Store.rootfs(container)) { stage, pct, detail ->
                    update(task) { it.copy(stage = stage, progress = pct.coerceIn(0, 100), detail = detail) }
                }
                Store.recalcSizeAsync(container.id)
                update(task) { it.copy(stage = "完成", progress = 100, detail = "安装完成，可以进入终端了", running = false, error = null) }
            } catch (e: Exception) {
                Logs.e("安装", "${d.name} 本地导入失败：${e.message}")
                update(task) {
                    it.copy(
                        stage = "失败", progress = 0, detail = e.message ?: "未知错误",
                        running = false, error = e.message ?: "未知错误"
                    )
                }
            }
        }
        return task
    }

    fun cancelAwaiting(t: Task) { cancelConfirm(t) }

    /** 取消/删除某个任务（如果还在下载中，就标记失败并删除半成品容器） */
    fun dismiss(ctx: Context, t: Task) {
        if (t.running) return
        tasks.remove(t)
        if (t.error != null) {
            Store.delete(t.container)
        }
    }

    private fun update(key: Task, transform: (Task) -> Task) {
        val i = tasks.indexOfFirst { it.container.id == key.container.id }
        if (i >= 0) {
            tasks[i] = transform(tasks[i])
        }
    }
}