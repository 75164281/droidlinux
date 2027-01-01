package com.ymd.linux.core

import android.app.ActivityManager
import android.content.Context
import java.io.File

/**
 * 0.0.9 本机实测子进程限制 / phantom 进程限制。
 *
 * 不再读取 device_config / settings（未连接 ADB 时并不可靠），而是直接在本应用进程里
 * 新建几十个真实子进程，等待一段时间，观察它们是否被系统终止：
 *  - 如果同时存活数量明显少于创建数量，或存活过程中被系统杀掉，说明存在限制；
 *  - 如果全部存活，说明当前系统未对本应用施加子进程 / phantom 进程限制。
 * 同时记录系统公开 API 的信息（低内存设备、内存等级、pid_max）作为辅助参考。
 */
object SubprocessProbe {
    data class Result(
        val attempted: Int,
        val spawned: Int,
        val aliveEarly: Int,
        val aliveAfter: Int,
        val peakAlive: Int,
        val killedBySystem: Int,
        val limited: Boolean,
        val elapsedSec: Long,
        val summary: String,
        val detail: String
    )

    private fun countAlive(list: List<Process>): Int = list.count { runCatching { it.isAlive }.getOrDefault(false) }

    private fun cleanup(list: List<Process>) {
        for (p in list) runCatching { p.destroy() }
    }

    fun probe(ctx: Context, targetCount: Int = 40, waitMs: Long = 10_000L): Result {
        val start = System.currentTimeMillis()
        val procs = ArrayList<Process>()
        var spawnFailures = 0
        val sleepBin = File("/system/bin/sleep")
        for (i in 0 until targetCount) {
            try {
                val p = if (sleepBin.exists()) {
                    ProcessBuilder("/system/bin/sleep", "16").redirectErrorStream(true).start()
                } else {
                    ProcessBuilder("/system/bin/sh", "-c", "sleep 16").redirectErrorStream(true).start()
                }
                procs.add(p)
            } catch (_: Throwable) {
                spawnFailures++
                // 连续失败时不再硬撑，直接统计已创建的数量
                if (spawnFailures >= 4) break
            }
        }
        val spawned = procs.size
        Thread.sleep(900)
        val early = countAlive(procs)
        var peak = early
        val deadline = System.currentTimeMillis() + waitMs
        while (System.currentTimeMillis() < deadline) {
            Thread.sleep(500)
            val alive = countAlive(procs)
            if (alive > peak) peak = alive
            // 发现被系统杀掉后继续等待一小会儿确认，但不必死等满 10 秒
            if (alive < spawned && deadline - System.currentTimeMillis() > 2500) {
                Thread.sleep(2500)
                break
            }
        }
        val after = countAlive(procs)
        cleanup(procs)

        val am = ctx.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val lowRam = am?.isLowRamDevice ?: false
        val memClass = am?.memoryClass ?: 0
        val pidMax = runCatching { File("/proc/sys/kernel/pid_max").readText().trim() }.getOrNull().orEmpty()
        val elapsed = ((System.currentTimeMillis() - start) / 1000L).coerceAtLeast(1L)

        val killed = (spawned - after).coerceAtLeast(0)
        val limited = spawned < targetCount || after < spawned || early < spawned
        val summary = when {
            spawned == 0 -> "无法创建子进程：系统完全禁止本应用派生子进程"
            limited -> "检测到子进程/phantom 限制：创建 $spawned 个，最高同时存活 $peak 个，观察结束剩余 $after 个（被系统终止 $killed 个）"
            else -> "未检测到限制：连续创建 $spawned 个子进程，观察 ${elapsed} 秒后仍全部存活（$after/$spawned）"
        }
        val detail = buildString {
            append("创建尝试 $targetCount 个，成功 $spawned 个")
            if (spawnFailures > 0) append("，创建失败 $spawnFailures 次")
            append("\n存活变化：0.9s=$early · 峰值=$peak · ${elapsed}s=$after")
            append("\n系统 API：低内存设备=${if (lowRam) "是" else "否"}，应用内存等级=${memClass}MB")
            if (pidMax.isNotBlank()) append("，pid_max=$pidMax")
            append("\n（本结果来自本机真实子进程存活检测）")
        }
        return Result(targetCount, spawned, early, after, peak, killed, limited, elapsed, summary, detail)
    }
}
