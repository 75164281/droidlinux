#include <jni.h>
#include <pty.h>
#include <unistd.h>
#include <sys/ioctl.h>
#include <sys/wait.h>
#include <termios.h>
#include <stdlib.h>
#include <string.h>
#include <errno.h>

static char **toCharArray(JNIEnv *env, jobjectArray arr) {
    if (arr == NULL) return NULL;
    jsize n = (*env)->GetArrayLength(env, arr);
    char **res = (char **) calloc((size_t) n + 1, sizeof(char *));
    if (res == NULL) return NULL;
    for (jsize i = 0; i < n; i++) {
        jstring s = (jstring) (*env)->GetObjectArrayElement(env, arr, i);
        const char *c = (*env)->GetStringUTFChars(env, s, NULL);
        res[i] = strdup(c);
        (*env)->ReleaseStringUTFChars(env, s, c);
        (*env)->DeleteLocalRef(env, s);
    }
    res[n] = NULL;
    return res;
}

/*
 * 在伪终端(PTY)里启动一个进程。
 * 成功返回 master fd（>=0），失败返回 -errno。
 * pidOut[0] 回填子进程 pid。
 */
JNIEXPORT jint JNICALL
Java_com_ymd_linux_core_Pty_nativeSpawn(JNIEnv *env, jclass cls,
                                              jstring jprog, jobjectArray jargv,
                                              jobjectArray jenvp, jstring jcwd,
                                              jint rows, jint cols, jintArray jpidOut) {
    const char *prog = (*env)->GetStringUTFChars(env, jprog, NULL);
    const char *cwd = (*env)->GetStringUTFChars(env, jcwd, NULL);
    char **argv = toCharArray(env, jargv);
    char **envp = toCharArray(env, jenvp);

    struct winsize ws;
    memset(&ws, 0, sizeof(ws));
    ws.ws_row = (unsigned short) rows;
    ws.ws_col = (unsigned short) cols;
    ws.ws_xpixel = 0;
    ws.ws_ypixel = 0;

    int master = -1;
    pid_t pid = forkpty(&master, NULL, NULL, &ws);
    if (pid < 0) {
        int e = errno;
        (*env)->ReleaseStringUTFChars(env, jprog, prog);
        (*env)->ReleaseStringUTFChars(env, jcwd, cwd);
        return -e;
    }
    if (pid == 0) {
        /* 子进程：只做 async-signal-safe 的事然后 execve */
        if (cwd != NULL && cwd[0] != '\0') {
            (void) chdir(cwd);
        }
        if (argv != NULL && envp != NULL) {
            execve(prog, argv, envp);
        }
        _exit(127);
    }

    (*env)->ReleaseStringUTFChars(env, jprog, prog);
    (*env)->ReleaseStringUTFChars(env, jcwd, cwd);

    jint pidv = (jint) pid;
    (*env)->SetIntArrayRegion(env, jpidOut, 0, 1, &pidv);
    return master;
}

JNIEXPORT void JNICALL
Java_com_ymd_linux_core_Pty_nativeSetSize(JNIEnv *env, jclass cls, jint fd, jint rows, jint cols) {
    struct winsize ws;
    memset(&ws, 0, sizeof(ws));
    ws.ws_row = (unsigned short) rows;
    ws.ws_col = (unsigned short) cols;
    ioctl(fd, TIOCSWINSZ, &ws);
}

JNIEXPORT jint JNICALL
Java_com_ymd_linux_core_Pty_nativeWaitPid(JNIEnv *env, jclass cls, jint pid) {
    int status = 0;
    if (waitpid((pid_t) pid, &status, 0) < 0) return -1;
    if (WIFEXITED(status)) return WEXITSTATUS(status);
    if (WIFSIGNALED(status)) return 128 + WTERMSIG(status);
    return -1;
}

/** read(fd, buf[off..off+len))；返回读到的字节数，<0 为 -errno */
JNIEXPORT jint JNICALL
Java_com_ymd_linux_core_Pty_nativeRead(JNIEnv *env, jclass cls, jint fd, jbyteArray jbuf, jint off, jint len) {
    jbyte *buf = (*env)->GetByteArrayElements(env, jbuf, NULL);
    if (buf == NULL) return -12; /* -ENOMEM */
    ssize_t n = read(fd, buf + off, (size_t) len);
    int err = errno;
    (*env)->ReleaseByteArrayElements(env, jbuf, buf, 0);
    if (n < 0) return -err;
    return (jint) n;
}

/** write(fd, buf, len)；返回写入字节数，<0 为 -errno */
JNIEXPORT jint JNICALL
Java_com_ymd_linux_core_Pty_nativeWrite(JNIEnv *env, jclass cls, jint fd, jbyteArray jbuf, jint off, jint len) {
    jbyte *buf = (*env)->GetByteArrayElements(env, jbuf, NULL);
    if (buf == NULL) return -12;
    ssize_t n = write(fd, buf + off, (size_t) len);
    int err = errno;
    (*env)->ReleaseByteArrayElements(env, jbuf, buf, JNI_ABORT);
    if (n < 0) return -err;
    return (jint) n;
}

JNIEXPORT void JNICALL
Java_com_ymd_linux_core_Pty_nativeClose(JNIEnv *env, jclass cls, jint fd) {
    if (fd >= 0) close(fd);
}
