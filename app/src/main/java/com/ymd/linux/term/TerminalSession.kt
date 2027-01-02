package com.ymd.linux.term

import android.content.Context
import android.system.Os
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.ymd.linux.core.Binaries
import com.ymd.linux.core.Container
import com.ymd.linux.core.Logs
import com.ymd.linux.core.Pty
import com.ymd.linux.core.RootfsInstaller
import com.ymd.linux.core.Runtime
import com.ymd.linux.core.Settings
import com.ymd.linux.core.Store
import kotlin.concurrent.thread

/**
 * 一次终端会话：负责启动 proot/chroot 进程、用后台线程不停读 PTY 输出、把用户输入写进 PTY。
 * 界面层只需要持有它，并观察 [emulator] 的 revision 来重绘。
 */
class TerminalSession(
    val ctx: Context,
    val container: Container,
    val command: List<String>,
    val useChroot: Boolean = false,
    rows: Int = 30,
    cols: Int = 80
) {
    enum class State { STARTING, RUNNING, EXITED }

    /** 终端模拟器（屏幕内容都在它里面） */
    val emulator = TerminalEmulator(rows, cols).apply { maxHistory = Settings.state.termScrollback }

    /** 会话状态：界面顶栏的"运行中/已退出"小圆点读它 */
    var state by mutableStateOf(State.STARTING)
        private set

    /** 进程退出码（还没退出时是 -1） */
    var exitCode by mutableIntStateOf(-1)
        private set

    @Volatile
    private var masterFd: Int = -1

    @Volatile
    private var pid: Int = -1

    @Volatile
    private var closed = false

    private val writeLock = Any()
    private val startTime = System.currentTimeMillis()

    @Volatile private var lastCpuTicks: Long = 0
    @Volatile private var lastCpuTime: Long = 0
    @Volatile private var lastCpuPct: Float = 0f

    /** 当前 proot 进程 pid（未启动时为 -1） */
    fun pid(): Int = pid

    /**
     * 采样：汇总该容器根进程及其全部子进程（/proc 后代树）的内存与 CPU。
     * 每个 Linux 容器对应 proot 根进程及其一个或多个子进程，UI 每 1 秒调用一次。
     */
    fun sampleStats(): Pair<Int, Float> {
        val rootPid = pid
        if (rootPid <= 0) return 0 to 0f
        var memKb = 0L
        var totalTicks = 0L
        try {
            val procDir = java.io.File("/proc")
            val children = HashMap<Int, MutableList<Int>>()
            val files = procDir.listFiles() ?: emptyArray()
            for (f in files) {
                val name = f.name
                if (name.isEmpty() || name.any { !it.isDigit() }) continue
                val p = name.toIntOrNull() ?: continue
                val statText = runCatching { java.io.File(f, "stat").readText() }.getOrNull() ?: continue
                val end = statText.lastIndexOf(')')
                if (end < 0) continue
                val fields = statText.substring(end + 2).split(" ")
                val ppid = fields.getOrNull(1)?.toIntOrNull() ?: continue
                if (ppid > 0) children.getOrPut(ppid) { ArrayList() }.add(p)
            }
            val target = HashSet<Int>()
            val queue = ArrayDeque<Int>()
            queue.add(rootPid)
            while (queue.isNotEmpty()) {
                val cur = queue.removeFirst()
                if (!target.add(cur)) continue
                children[cur]?.forEach { queue.add(it) }
            }
            for (p in target) {
                val statm = runCatching { java.io.File("/proc/$p/statm").readText().trim().split(" ") }.getOrNull()
                val rssPages = statm?.getOrNull(1)?.toLongOrNull() ?: 0L
                memKb += rssPages * 4L // 页大小 4KB
                val statText = runCatching { java.io.File("/proc/$p/stat").readText() }.getOrNull() ?: continue
                val end = statText.lastIndexOf(')')
                if (end < 0) continue
                val fields = statText.substring(end + 2).split(" ")
                val utime = fields.getOrNull(11)?.toLongOrNull() ?: 0L
                val stime = fields.getOrNull(12)?.toLongOrNull() ?: 0L
                totalTicks += utime + stime
            }
        } catch (_: Throwable) {}
        val now = System.currentTimeMillis()
        var cpu = lastCpuPct
        if (lastCpuTime > 0 && now > lastCpuTime && totalTicks >= lastCpuTicks) {
            val hz = 100f
            val usedMs = (totalTicks - lastCpuTicks) / hz * 1000f
            cpu = (usedMs / (now - lastCpuTime) * 100f).coerceIn(0f, 100f)
        }
        lastCpuTicks = totalTicks
        lastCpuTime = now
        lastCpuPct = cpu
        return (memKb / 1024L).toInt() to cpu
    }

    /** 已运行多少秒（顶栏实时状态用） */
    fun uptimeSec(): Long = (System.currentTimeMillis() - startTime) / 1000

    /** 在后台线程启动（避免阻塞界面） */
    fun startAsync() {
        thread(name = "pty-start-${container.id}", isDaemon = true) {
            try {
                startBlocking()
            } catch (t: Throwable) {
                Logs.e("终端", "启动异常：${t.javaClass.simpleName}: ${t.message}")
                appendPlain("启动失败：${t.message}\r\n")
                state = State.EXITED
            }
        }
    }

    private fun startBlocking() {
        Binaries.ensure(ctx)
        emulator.maxHistory = Settings.state.termScrollback

        // 0.1.2：启动前自动识别并修复 rootfs 布局（OCI 容器镜像残留、proot-distro 外层目录、merged-usr 链接）
        try {
            val fixed = RootfsInstaller.repairOnLaunch(Store.rootfs(container))
            if (fixed != null) {
                Logs.i("终端", "已自动适配 ${container.name} 的 rootfs：$fixed")
                appendPlain("[系统] 已自动修复 rootfs 布局：$fixed\r\n")
            }
        } catch (e: Exception) {
            Logs.w("终端", "rootfs 自动适配失败：${e.javaClass.simpleName}: ${e.message}")
        }

        val prog: String
        val argv: Array<String>
        val envp: Array<String>
        if (useChroot) {
            val (p, a) = Runtime.chrootLaunch(ctx, container)
            prog = p
            argv = a
            envp = Runtime.hostEnv(ctx, container)
        } else {
            val args = Runtime.prootArgv(ctx, container, command)
            prog = args[0]
            argv = args.toTypedArray()
            envp = Runtime.hostEnv(ctx, container)
        }

        Logs.i("终端", "启动 ${container.name}（${if (useChroot) "chroot" else "proot"}）cmd=${command.joinToString(" ")}")
        Logs.d("终端", "rootfs=${Store.rootfs(container)} prog=$prog argv=${argv.joinToString(" ")} env=${envp.joinToString(" ")}")
        val pidOut = IntArray(1)
        val fd = Pty.nativeSpawn(
            prog, argv, envp,
            ctx.filesDir.absolutePath,
            emulator.rows, emulator.cols, pidOut
        )
        if (fd < 0) {
            val msg = "无法启动容器（错误码 ${-fd}），请查看诊断日志。\r\n"
            Logs.e("终端", "nativeSpawn 失败：${-fd}")
            appendPlain(msg)
            state = State.EXITED
            exitCode = -fd
            return
        }
        masterFd = fd
        pid = pidOut[0]
        state = State.RUNNING
        // 程序向终端"提问"（例如光标位置查询）时，模拟器通过这个回调把回答写回去
        emulator.respond = { s -> write(s) }

        // 读线程：PTY 有输出就读取并喂给模拟器
        thread(name = "pty-read-${container.id}", isDaemon = true) {
            val buf = ByteArray(8192)
            try {
                while (!closed) {
                    val n = Pty.nativeRead(fd, buf, 0, buf.size)
                    if (n > 0) {
                        emulator.feed(buf, n)
                        if (Settings.state.detailLog) {
                            val txt = String(buf, 0, n, Charsets.UTF_8).replace("\u001b", "<ESC>")
                            Logs.d("终端IO", "OUT ${txt.take(600)}")
                        }
                    } else if (n < 0) {
                        val err = -n
                        // EINTR(4) 被信号打断：继续读；EAGAIN(11) 也继续；其他错误视为对端关闭
                        if (err == 4 || err == 11) continue
                        break
                    } else {
                        break
                    }
                }
            } catch (t: Throwable) {
                Logs.w("终端", "读取线程结束：${t.message}")
            }
            // 等待子进程退出码（进程可能还没完全退出，waitpid 会阻塞到它退出）
            var code = -1
            try {
                code = Pty.nativeWaitPid(pid)
            } catch (_: Throwable) {
            }
            try {
                Pty.nativeClose(fd)
            } catch (_: Throwable) {
            }
            masterFd = -1
            exitCode = code
            state = State.EXITED
            Logs.i("终端", "会话结束 ${container.name} 退出码=$code")
            // 0.3.0：会话退出后重算该容器占用（缓存，不实时）+ 记录完整终端历史
            Store.recalcSizeAsync(container.id)
            TerminalHistory.saveSession(container.id, emulator.allText())
            appendPlain("\r\n\u001b[2m[会话已结束，退出码 $code]\u001b[0m\r\n")
        }
    }

    /** 把一段纯文本当终端输出显示（用于错误提示） */
    private fun appendPlain(text: String) {
        emulator.feed(text.toByteArray(Charsets.UTF_8), text.toByteArray(Charsets.UTF_8).size)
    }

    /** 用户输入：写进 PTY（UTF-8 编码） */
    fun write(text: String) {
        if (text.isEmpty()) return
        Logs.d("终端IO", "IN ${text.replace("\r", "<CR>").replace("\n", "<LF>").take(200)}")
        emulator.onUserInput()
        val fd = masterFd
        if (fd < 0) return
        val bytes = text.toByteArray(Charsets.UTF_8)
        synchronized(writeLock) {
            var off = 0
            try {
                while (off < bytes.size) {
                    val n = Pty.nativeWrite(fd, bytes, off, bytes.size - off)
                    if (n <= 0) {
                        if (n == -4) continue // EINTR 重试
                        break
                    }
                    off += n
                }
            } catch (_: Throwable) {
            }
        }
    }

    /** 窗口大小变了：同步告诉模拟器和内核 */
    fun resize(rows: Int, cols: Int) {
        emulator.resize(rows, cols)
        val fd = masterFd
        if (fd >= 0) {
            try {
                Pty.nativeSetSize(fd, rows, cols)
            } catch (_: Throwable) {
            }
        }
    }

    /** 强制结束会话（关闭按钮 / 页面销毁时调用） */
    fun terminate() {
        if (closed) return
        closed = true
        val fd = masterFd
        val p = pid
        if (p > 0) {
            try {
                Os.kill(p, 15) // SIGTERM：请 proot 结束（它会顺带清理容器内的子进程）
            } catch (_: Throwable) {
            }
        }
        if (fd >= 0) {
            try {
                Pty.nativeClose(fd)
            } catch (_: Throwable) {
            }
        }
        masterFd = -1
    }
}