package com.ymd.linux.core

import android.content.Context
import androidx.compose.runtime.mutableStateListOf
import com.ymd.linux.term.TerminalSession
import kotlin.concurrent.thread

/**
 * 0.2.0 软件市场静默安装器：
 * 在后台用独立 PTY 会话执行包管理命令（不打开终端页面、不打断当前前台终端），
 * 命令执行完自动退出并记录日志；同一容器 + 软件同时只会有一个安装任务。
 */
object SilentInstaller {
    enum class State { RUNNING, SUCCESS, FAILED }

    data class Task(
        val key: String,
        val recipeId: String,
        val recipeName: String,
        val containerId: String,
        val containerName: String,
        val state: State = State.RUNNING,
        val detail: String = "正在后台读取软件包并安装…",
        val log: String = ""
    )

    val tasks = mutableStateListOf<Task>()
    private val running = HashMap<String, TerminalSession>()
    private val lock = Any()

    fun taskFor(containerId: String, recipeId: String): Task? =
        tasks.firstOrNull { it.containerId == containerId && it.recipeId == recipeId }

    fun supports(container: Container, recipe: Recipe): Boolean =
        !recipe.gui && (recipe.extra.isNotBlank() || !recipe.packages[container.pkg].isNullOrBlank())

    fun install(ctx: Context, container: Container, recipe: Recipe) {
        if (recipe.gui) return
        val key = "${container.id}::${recipe.id}"
        synchronized(lock) {
            if (running.containsKey(key)) return
            tasks.removeAll { it.key == key }
            tasks.add(0, Task(key, recipe.id, recipe.name, container.id, container.name))
        }
        val command = if (recipe.extra.isNotBlank() && recipe.packages[container.pkg].isNullOrBlank()) {
            listOf(container.shell.ifBlank { "/bin/sh" }, "-c", recipe.extra + "; exit $?")
        } else {
            Runtime.installCommand(container.pkg, recipe, container.shell.ifBlank { "/bin/sh" })
        }
        if (command.isEmpty()) {
            finish(key, State.FAILED, "当前容器的包管理器（${container.pkg}）没有这个软件的安装配方")
            return
        }
        Logs.d("软件市场", "静默安装开始：${recipe.name} → ${container.name}（${container.pkg}），命令：${command.joinToString(" ")}")
        val session = TerminalSession(
            ctx = ctx.applicationContext,
            container = container,
            command = command,
            useChroot = false
        )
        synchronized(lock) { running[key] = session }
        session.startAsync()
        thread(name = "silent-install-${recipe.id}", isDaemon = true) {
            try {
                val start = System.currentTimeMillis()
                while (session.state == TerminalSession.State.STARTING ||
                    session.state == TerminalSession.State.RUNNING
                ) {
                    if (System.currentTimeMillis() - start > 10 * 60 * 1000L) {
                        session.terminate()
                        finish(key, State.FAILED, "安装超时（10 分钟），已中止")
                        return@thread
                    }
                    updateDetail(key, if (session.state == TerminalSession.State.STARTING) "正在启动容器环境…" else "正在下载并安装 ${recipe.name}…", session.emulator.allText())
                    Thread.sleep(500)
                }
                val text = session.emulator.allText()
                // 安装结束后容器内容有变化，重算占用缓存
                Store.recalcSizeAsync(container.id)
                if (session.exitCode == 0) {
                    Logs.i("软件市场", "静默安装完成：${recipe.name} → ${container.name}")
                    finish(key, State.SUCCESS, "安装完成", text)
                } else {
                    Logs.w("软件市场", "静默安装失败：${recipe.name} → ${container.name}，退出码 ${session.exitCode}")
                    Logs.d("软件市场", "安装输出尾部：${text.takeLast(500).replace("\n", " | ")}")
                    finish(key, State.FAILED, "安装失败（退出码 ${session.exitCode}）", text)
                }
            } catch (e: Throwable) {
                Logs.e("软件市场", "静默安装异常：${e.message}")
                finish(key, State.FAILED, e.message ?: "安装异常")
            } finally {
                synchronized(lock) { running.remove(key) }
            }
        }
    }

    fun dismiss(key: String) {
        tasks.removeAll { it.key == key }
    }

    private fun updateDetail(key: String, detail: String, log: String) {
        val i = tasks.indexOfFirst { it.key == key && it.state == State.RUNNING }
        if (i >= 0) tasks[i] = tasks[i].copy(detail = detail, log = log.takeLast(4000))
    }

    private fun finish(key: String, state: State, detail: String, log: String? = null) {
        val i = tasks.indexOfFirst { it.key == key }
        if (i >= 0) tasks[i] = tasks[i].copy(state = state, detail = detail, log = (log ?: tasks[i].log).takeLast(4000))
    }
}
