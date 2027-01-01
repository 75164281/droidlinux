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
     * 返回 guest 中实际可访问的路径：优先原路径（含 /bin -> usr/bin 等真实软链接），
     * 否则回退到 merged-usr 对应的 /usr/bin 路径；都不存在返回 null。
     * 注意：不能只判断 alt 存在就继续使用原路径，否则 /bin 软链接缺失时
     * Fedora 仍会拿 /bin/bash 去启动 proot 而报 not found。
     */
    fun resolveGuestPath(rootfs: File, path: String): String? {
        if (!path.startsWith("/")) return null
        val direct = File(rootfs, path.removePrefix("/"))
        if (direct.exists()) return path
        val alt = when {
            path.startsWith("/bin/") -> "usr" + path
            path.startsWith("/sbin/") -> "usr" + path
            path.startsWith("/usr/bin/") -> path.removePrefix("/usr")
            path.startsWith("/usr/sbin/") -> path.removePrefix("/usr")
            else -> null
        } ?: return null
        return if (File(rootfs, alt.removePrefix("/")).exists()) alt else null
    }

    private fun existsInRootfs(rootfs: File, path: String): Boolean = resolveGuestPath(rootfs, path) != null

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

    fun defaultCommand(c: Container): List<String> = listOf(c.shell, "-l")

    /** 把命令里的 shell 修正为 rootfs 里真实存在的解释器 */
    fun adaptCommand(ctx: Context, c: Container, command: List<String>): List<String> {
        if (command.isEmpty()) return defaultCommand(c)
        val rootfs = Store.rootfs(c)
        val first = command[0]
        if (first.startsWith("/")) {
            // 关键修复：/bin/bash 不存在但 /usr/bin/bash 存在时，必须改写成真实路径
            resolveGuestPath(rootfs, first)?.let { actual ->
                return if (actual == first) command else listOf(actual) + command.drop(1)
            }
        }
        if (!first.startsWith("/")) {
            // 例如 "bash" / "sh" 这样的裸命令：补全成 rootfs 里真实存在的绝对路径
            val found = SHELL_CANDIDATES.firstOrNull { it.endsWith("/" + first) && existsInRootfs(rootfs, it) }
            if (found != null) {
                val actual = resolveGuestPath(rootfs, found) ?: found
                return listOf(actual) + command.drop(1)
            }
            return listOf(resolveShell(rootfs, c.shell)) + command.drop(1)
        }
        // 指定程序不存在（例如旧容器 shell 路径变化）：回退到可用的 shell
        val shell = resolveShell(rootfs, c.shell)
        return if (command.size == 1 || command[0].startsWith("/bin") || command[0].startsWith("/usr/bin")) {
            listOf(shell) + command.drop(1)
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
        if (steps.isEmpty()) return listOf(shell, "-l")
        val script = steps.joinToString(" && ") +
            "; echo; echo '[完成] 安装结束，已回到终端'; exec " + shell + " -l"
        return listOf(shell, "-c", script)
    }

    private fun q(s: String): String = "'" + s.replace("'", "'\\''") + "'"
}
