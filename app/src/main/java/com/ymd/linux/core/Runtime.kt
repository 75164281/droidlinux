package com.ymd.linux.core

import android.content.Context
import java.io.File

/**
 * 启动参数（0.0.9）：
 *  - 不再依赖 guest 内的 /usr/bin/env 做环境清理（Ubuntu 26.10 的 uutils coreutils 会报
 *    "Requested utility 'env' does not match executable name"，Fedora 45 则直接找不到 env）；
 *  - 直接由应用准备干净的环境变量传给 proot，并按 rootfs 实际结构自适应寻找 shell；
 *  - 兼容 merged-usr（/bin -> /usr/bin）以及 /bin/sh、/usr/bin/sh、/bin/bash 等不同布局。
 */
object Runtime {

    fun sharedDir(ctx: Context): File =
        File(ctx.getExternalFilesDir(null) ?: ctx.filesDir, "shared").apply { mkdirs() }

    private val SHELL_CANDIDATES = listOf(
        "/bin/bash", "/usr/bin/bash",
        "/bin/sh", "/usr/bin/sh",
        "/bin/ash", "/usr/bin/ash",
        "/bin/zsh", "/usr/bin/zsh",
        "/bin/dash", "/usr/bin/dash",
        "/bin/busybox", "/usr/bin/busybox"
    )

    private val GUEST_PATH = "/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin"

    /**
     * 0.1.2：在 rootfs 内部手工解析 guest 路径与软链接。
     * 不能直接用 File.exists() 判断：Alpine 的 /bin/sh -> /bin/busybox 是 guest 绝对路径，
     * 在 Android 宿主上会被解析成宿主 /bin/busybox（不存在），导致误判并回退成 busybox。
     * 支持绝对/相对软链接、多级软链接、.. 归一化，并限制软链接跳转次数防止循环。
     * 返回 rootfs 内的规范 guest 路径（如 /bin/busybox），不存在返回 null。
     */
    fun resolveGuestCanonical(rootfs: File, path: String): String? {
        if (!path.startsWith("/")) return null
        val queue = ArrayDeque<String>()
        var start = 0
        for (i in path.indices) {
            if (path[i] == '/') {
                if (i > start) queue.addLast(path.substring(start, i))
                start = i + 1
            }
        }
        if (start < path.length) queue.addLast(path.substring(start))
        val out = ArrayList<String>()
        var links = 0
        while (queue.isNotEmpty()) {
            val comp = queue.removeFirst()
            if (comp == "." || comp.isEmpty()) continue
            if (comp == "..") {
                if (out.isNotEmpty()) out.removeAt(out.size - 1)
                continue
            }
            val guest = "/" + (out + comp).joinToString("/")
            val host = File(rootfs, guest.removePrefix("/"))
            val isSym = try {
                java.nio.file.Files.isSymbolicLink(host.toPath())
            } catch (_: Exception) {
                false
            }
            if (isSym) {
                if (++links > 40) return null
                val target = try {
                    java.nio.file.Files.readSymbolicLink(host.toPath()).toString()
                } catch (_: Exception) {
                    return null
                }
                val targetParts = target.split('/').filter { it.isNotEmpty() }
                if (target.startsWith("/")) out.clear()
                // 把链接目标插回队列头部；逐段处理以支持目标里的 ..、多级链接
                for (i in targetParts.indices.reversed()) queue.addFirst(targetParts[i])
            } else {
                if (!File(rootfs, (out + comp).joinToString("/")).exists()) return null
                out.add(comp)
            }
        }
        return "/" + out.joinToString("/")
    }

    /** guest 路径（含软链接）在 rootfs 内是否可解析为常规文件/可执行入口 */
    private fun guestFileExists(rootfs: File, path: String): Boolean {
        val canonical = resolveGuestCanonical(rootfs, path) ?: return false
        val f = File(rootfs, canonical.removePrefix("/"))
        return f.exists() && !f.isDirectory
    }

    /**
     * 返回 guest 中实际可访问的路径：优先原路径（含 /bin -> usr/bin 等真实软链接），
     * 否则回退到 merged-usr 对应的 /usr/bin 路径；都不存在返回 null。
     */
    fun resolveGuestPath(rootfs: File, path: String): String? {
        if (!path.startsWith("/")) return null
        if (guestFileExists(rootfs, path)) return path
        val alt = when {
            path.startsWith("/bin/") -> "usr" + path
            path.startsWith("/sbin/") -> "usr" + path
            path.startsWith("/usr/bin/") -> path.removePrefix("/usr")
            path.startsWith("/usr/sbin/") -> path.removePrefix("/usr")
            else -> null
        } ?: return null
        return if (guestFileExists(rootfs, alt)) alt else null
    }

    private fun existsInRootfs(rootfs: File, path: String): Boolean = resolveGuestPath(rootfs, path) != null

    /** 把 shell 路径展开成真正要执行的 argv 前缀：静态 BusyBox 需显式带上 applet 名 "sh" */
    fun shellArgv(rootfs: File, path: String): List<String> {
        val resolved = resolveGuestPath(rootfs, path) ?: path
        // 只有真正以 busybox 本体启动时才需要补 applet 名；/bin/sh -> /bin/busybox
        // 这类软链接的 argv[0] 已经是 sh，不能再拼一个 sh（否则会变成 sh sh -l）。
        val isBusyboxBinary = resolved.substringAfterLast('/') == "busybox"
        return if (isBusyboxBinary) listOf(resolved, "sh") else listOf(resolved)
    }

    /** 根据 rootfs 的实际结构选择可用的 shell，不写死发行版路径 */
    fun resolveShell(rootfs: File, preferred: String? = null): String {
        val list = ArrayList<String>()
        if (!preferred.isNullOrBlank()) list += preferred
        list += SHELL_CANDIDATES
        for (p in list) {
            if (!p.startsWith("/")) continue
            resolveGuestPath(rootfs, p)?.let { return it }
        }
        // BusyBox 特例：/bin/busybox 存在但 shell 链接缺失
        resolveGuestPath(rootfs, "/bin/busybox")?.let { return it }
        return preferred?.takeIf { it.startsWith("/") } ?: "/bin/sh"
    }

    fun defaultCommand(c: Container): List<String> {
        val rootfs = Store.rootfs(c)
        val shell = resolveShell(rootfs, c.shell)
        return shellArgv(rootfs, shell) + "-l"
    }

    /** 把命令里的 shell 修正为 rootfs 里真实存在的解释器 */
    fun adaptCommand(ctx: Context, c: Container, command: List<String>): List<String> {
        if (command.isEmpty()) return defaultCommand(c)
        val rootfs = Store.rootfs(c)
        val first = command[0]
        if (first.startsWith("/")) {
            // /bin/bash 不存在但 /usr/bin/bash 存在时改写成真实路径；Alpine /bin/sh 是
            // guest 绝对软链接，会由 resolveGuestCanonical 在 rootfs 内正确解析并保留原路径。
            resolveGuestPath(rootfs, first)?.let { actual ->
                return shellArgv(rootfs, actual) + command.drop(1)
            }
        }
        if (!first.startsWith("/")) {
            // 例如 "bash" / "sh" / "sh -c ..." 这样的裸命令：补全成可用解释器
            val found = SHELL_CANDIDATES.firstOrNull { it.endsWith("/" + first) && existsInRootfs(rootfs, it) }
            if (found != null) {
                val actual = resolveGuestPath(rootfs, found) ?: found
                return shellArgv(rootfs, actual) + command.drop(1)
            }
            return shellArgv(rootfs, resolveShell(rootfs, c.shell)) + command.drop(1)
        }
        // 指定程序不存在（例如旧容器 shell 路径变化）：回退到可用的 shell
        val shell = resolveShell(rootfs, c.shell)
        return if (command.size == 1 || command[0].startsWith("/bin") || command[0].startsWith("/usr/bin")) {
            shellArgv(rootfs, shell) + command.drop(1)
        } else command
    }

    fun prootArgv(ctx: Context, c: Container, command: List<String>): List<String> {
        val rootfs = Store.rootfs(c)
        val shared = sharedDir(ctx)
        val list = ArrayList<String>()
        list += Binaries.prootFile(ctx).absolutePath
        list += listOf(
            "--link2symlink",
            "--kill-on-exit",
            "--sysvipc",
            "-L",
            "-0",
            "-r", rootfs.absolutePath,
            "-w", "/root",
            "-b", "/dev",
            "-b", "/proc",
            "-b", "/sys",
            "-b", "/dev/urandom:/dev/random",
            "-b", "/proc/self/fd:/dev/fd",
            "-b", "/proc/self/fd/0:/dev/stdin",
            "-b", "/proc/self/fd/1:/dev/stdout",
            "-b", "/proc/self/fd/2:/dev/stderr",
            "-b", shared.absolutePath + ":/mnt/shared"
        )
        // 直接执行 guest 程序，不再调用 guest 里的 /usr/bin/env
        list += adaptCommand(ctx, c, command)
        return list
    }

    /** proot 进程所需环境：同时就是 guest 看到的干净环境（PROOT_* 不会影响普通程序） */
    fun hostEnv(ctx: Context, c: Container? = null): Array<String> {
        val f = ctx.filesDir
        val env = ArrayList<String>()
        env += "PATH=$GUEST_PATH"
        env += "HOME=/root"
        env += "TERM=xterm-256color"
        env += "LANG=C.UTF-8"
        env += "LC_ALL=C.UTF-8"
        env += "COLORTERM=truecolor"
        env += "PROOT_TMP_DIR=" + File(f, "tmp").apply { mkdirs() }.absolutePath
        env += "PROOT_LOADER=" + Binaries.loaderFile(ctx).absolutePath
        env += "PROOT_L2S_DIR=" + File(f, "l2s").apply { mkdirs() }.absolutePath + "/"
        env += "ANDROID_ROOT=/system"
        env += "ANDROID_DATA=/data"
        env += "ANDROID_ART_ROOT=/apex/com.android.art"
        env += "PROOT_NO_SECCOMP=" + if (Settings.state.prootNoSeccomp) "1" else "0"
        return env.toTypedArray()
    }

    /** 实验性 chroot 后端：直接 chroot 进 shell，由 shell 自己 export 环境，不依赖 /usr/bin/env */
    fun chrootLaunch(ctx: Context, c: Container): Pair<String, Array<String>> {
        val rootfs = Store.rootfs(c)
        val shell = resolveShell(rootfs, c.shell)
        val r = rootfs.absolutePath
        val s = sharedDir(ctx).absolutePath
        val script = buildString {
            append("R=").append(q(r)).append("; ")
            append("S=").append(q(s)).append("; ")
            append("mkdir -p \"\$R/dev\" \"\$R/proc\" \"\$R/sys\" \"\$R/dev/pts\" \"\$R/mnt/shared\" \"\$R/root\" 2>/dev/null; ")
            append("mount --bind /dev \"\$R/dev\" 2>/dev/null; ")
            append("mount -t proc proc \"\$R/proc\" 2>/dev/null; ")
            append("mount -t sysfs sysfs \"\$R/sys\" 2>/dev/null; ")
            append("mount --bind /dev/pts \"\$R/dev/pts\" 2>/dev/null; ")
            append("mount --bind \"\$S\" \"\$R/mnt/shared\" 2>/dev/null; ")
            append("chroot \"\$R\" ").append(q(shell)).append(" -c ")
            append(q("export HOME=/root TERM=xterm-256color LANG=C.UTF-8 LC_ALL=C.UTF-8 COLORTERM=truecolor PATH=$GUEST_PATH; exec " + shell + " -l"))
        }
        val outer = "su -c " + q(script)
        return "/system/bin/sh" to arrayOf("sh", "-c", outer)
    }

    fun installCommand(pkg: String, r: Recipe, shell: String): List<String> {
        val steps = ArrayList<String>()
        val p = r.packages[pkg]?.trim().orEmpty()
        if (p.isNotEmpty()) {
            val cmd = when (pkg) {
                "apt" -> "apt-get update && DEBIAN_FRONTEND=noninteractive apt-get install -y --no-install-recommends $p"
                "apk" -> "apk update && apk add --no-cache $p"
                "pacman" -> "pacman -Sy --noconfirm $p"
                "dnf" -> "dnf install -y $p"
                "zypper" -> "zypper --non-interactive install $p"
                "xbps" -> "xbps-install -Sy $p"
                "emerge" -> "emerge -av $p"
                "nix" -> "nix-env -iA $p"
                else -> ""
            }
            if (cmd.isNotEmpty()) steps += cmd
        }
        if (r.extra.isNotBlank()) steps += r.extra
        if (steps.isEmpty()) return emptyList()
        // 0.2.0 静默安装：执行完包管理命令就退出会话，不再 exec 交互式 shell
        val script = steps.joinToString(" && ") + "; code=\$?; echo; echo \"[静默安装结束] exit=\$code\"; exit \$code"
        return listOf(shell, "-c", script)
    }

    private fun q(s: String): String = "'" + s.replace("'", "'\\''") + "'"
}
