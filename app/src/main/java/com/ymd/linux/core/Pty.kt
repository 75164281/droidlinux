package com.ymd.linux.core

/**
 * 极薄的 JNI 封装：在伪终端(PTY)里启动进程。
 * 后端的 forkpty/execve 实现在 cpp/pty.c。
 * （C 代码里的函数名必须是 Java_com_ymd_linux_core_Pty_xxx，和这里的包名、类名一一对应）
 */
object Pty {
    init {
        // 加载 C 编译出来的 libpty.so
        System.loadLibrary("pty")
    }

    /**
     * 启动一个程序，并把它连到一个新的伪终端上。
     * @return master fd（>=0）；失败返回 -errno。
     * pidOut[0] 会被写入子进程 pid。
     */
    @JvmStatic
    external fun nativeSpawn(
        prog: String,
        argv: Array<String>,
        envp: Array<String>,
        cwd: String,
        rows: Int,
        cols: Int,
        pidOut: IntArray
    ): Int

    /** 告诉内核终端窗口现在是几行几列（终端程序据此排版） */
    @JvmStatic
    external fun nativeSetSize(fd: Int, rows: Int, cols: Int)

    /** 等待子进程结束，返回退出码 */
    @JvmStatic
    external fun nativeWaitPid(pid: Int): Int

    /** 从终端读输出字节；返回读到的字节数；<0 表示 -errno（通常意味着对端已关闭） */
    @JvmStatic
    external fun nativeRead(fd: Int, buf: ByteArray, off: Int, len: Int): Int

    /** 往终端写输入字节；返回写入的字节数；<0 表示 -errno */
    @JvmStatic
    external fun nativeWrite(fd: Int, buf: ByteArray, off: Int, len: Int): Int

    /** 关闭 master fd */
    @JvmStatic
    external fun nativeClose(fd: Int)
}