// 在 fork 前转换 JVM 字符串并准备全部堆数据，子进程只执行 POSIX 安全操作。
#define _DARWIN_C_SOURCE
#include <jni.h>
#include <errno.h>
#include <fcntl.h>
#include <limits.h>
#include <poll.h>
#include <pthread.h>
#include <signal.h>
#include <stdint.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <sys/ioctl.h>
#include <sys/wait.h>
#include <termios.h>
#include <time.h>
#include <unistd.h>
#include <util.h>

#define JFN(name) Java_com_promenar_infinity_desktop_nativebridge_MacPtyBridge_##name

static pthread_mutex_t spawnLock = PTHREAD_MUTEX_INITIALIZER;

static void fail(JNIEnv *env, const char *operation, int error) {
    if ((*env)->ExceptionCheck(env)) return;
    char message[256];
    snprintf(message, sizeof(message), "%s: %s", operation, strerror(error));
    jclass type = (*env)->FindClass(env, "java/io/IOException");
    if (type) (*env)->ThrowNew(env, type, message);
}

static char *copyUtf8(JNIEnv *env, jstring value) {
    if (!value) {
        fail(env, "PTY UTF-8 argument", EINVAL);
        return NULL;
    }
    jsize length = (*env)->GetStringLength(env, value);
    const jchar *units = (*env)->GetStringChars(env, value, NULL);
    if (!units) return NULL;
    char *result = malloc((size_t)length * 3 + 1);
    if (!result) {
        (*env)->ReleaseStringChars(env, value, units);
        fail(env, "PTY UTF-8 allocation", ENOMEM);
        return NULL;
    }
    unsigned char *out = (unsigned char *)result;
    for (jsize i = 0; i < length; i++) {
        uint32_t point = units[i];
        if (point >= 0xd800 && point <= 0xdbff && i + 1 < length &&
            units[i + 1] >= 0xdc00 && units[i + 1] <= 0xdfff) {
            point = 0x10000 + ((point - 0xd800) << 10) + (units[++i] - 0xdc00);
        } else if (point == 0 || (point >= 0xd800 && point <= 0xdfff)) {
            (*env)->ReleaseStringChars(env, value, units);
            free(result);
            fail(env, "PTY UTF-8 argument", EINVAL);
            return NULL;
        }
        if (point <= 0x7f) {
            *out++ = point;
        } else if (point <= 0x7ff) {
            *out++ = 0xc0 | (point >> 6);
            *out++ = 0x80 | (point & 63);
        } else if (point <= 0xffff) {
            *out++ = 0xe0 | (point >> 12);
            *out++ = 0x80 | ((point >> 6) & 63);
            *out++ = 0x80 | (point & 63);
        } else {
            *out++ = 0xf0 | (point >> 18);
            *out++ = 0x80 | ((point >> 12) & 63);
            *out++ = 0x80 | ((point >> 6) & 63);
            *out++ = 0x80 | (point & 63);
        }
    }
    *out = '\0';
    (*env)->ReleaseStringChars(env, value, units);
    return result;
}

static void freeVector(char **values) {
    if (!values) return;
    for (size_t i = 0; values[i]; i++) free(values[i]);
    free(values);
}

static char **copyVector(JNIEnv *env, jobjectArray array, int terminalEnv) {
    jsize length = (*env)->GetArrayLength(env, array);
    char **values = calloc((size_t)length + 3, sizeof(*values));
    if (!values) {
        fail(env, "PTY vector allocation", ENOMEM);
        return NULL;
    }
    size_t next = 0;
    for (jsize i = 0; i < length; i++) {
        jstring value = (*env)->GetObjectArrayElement(env, array, i);
        char *copy = copyUtf8(env, value);
        (*env)->DeleteLocalRef(env, value);
        if (!copy) {
            freeVector(values);
            return NULL;
        }
        if (terminalEnv && (!strncmp(copy, "TERM=", 5) || !strncmp(copy, "COLORTERM=", 10))) {
            free(copy);
        } else {
            values[next++] = copy;
        }
    }
    if (terminalEnv) {
        values[next] = strdup("TERM=xterm-256color");
        if (values[next]) values[++next] = strdup("COLORTERM=truecolor");
        if (!values[next]) {
            freeVector(values);
            fail(env, "PTY environment allocation", ENOMEM);
            return NULL;
        }
    }
    return values;
}

static char **executablePaths(const char *executable, char **variables) {
    const char *path = "/usr/bin:/bin:/usr/sbin:/sbin";
    for (size_t i = 0; variables[i]; i++) {
        if (!strncmp(variables[i], "PATH=", 5)) {
            path = variables[i] + 5;
            break;
        }
    }
    if (strchr(executable, '/')) {
        char **paths = calloc(2, sizeof(*paths));
        if (paths) paths[0] = strdup(executable);
        if (paths && !paths[0]) { free(paths); return NULL; }
        return paths;
    }
    size_t count = 1;
    for (const char *p = path; *p; p++) if (*p == ':') count++;
    char **paths = calloc(count + 1, sizeof(*paths));
    if (!paths) return NULL;
    size_t nameLength = strlen(executable);
    for (size_t i = 0; i < count; i++) {
        const char *end = strchr(path, ':');
        size_t prefix = end ? (size_t)(end - path) : strlen(path);
        paths[i] = malloc(prefix + nameLength + 2);
        if (!paths[i]) { freeVector(paths); return NULL; }
        memcpy(paths[i], path, prefix);
        if (prefix) paths[i][prefix++] = '/';
        memcpy(paths[i] + prefix, executable, nameLength + 1);
        if (end) path = end + 1;
    }
    return paths;
}

static void childFailure(int channel, int error) {
    ssize_t result;
    do { result = write(channel, &error, sizeof(error)); } while (result < 0 && errno == EINTR);
    _exit(127);
}

static pid_t waitChild(pid_t pid, int *status, int options) {
    pid_t result;
    do { result = waitpid(pid, status, options); } while (result < 0 && errno == EINTR);
    return result;
}

static void *reapWhenExited(void *argument) {
    (void)waitChild((pid_t)(intptr_t)argument, NULL, 0);
    return NULL;
}

static void signalGroup(pid_t pid, int signalNumber) {
    if (kill(-pid, signalNumber) < 0 && errno == ESRCH) (void)kill(pid, signalNumber);
}

static int64_t nowMs(void) {
    struct timespec timestamp;
    clock_gettime(CLOCK_MONOTONIC, &timestamp);
    return (int64_t)timestamp.tv_sec * 1000 + timestamp.tv_nsec / 1000000;
}

static void sleepMs(int milliseconds) {
    struct timespec delay = { .tv_nsec = milliseconds * 1000000L };
    while (nanosleep(&delay, &delay) < 0 && errno == EINTR) {}
}

static int groupGone(pid_t pgid) {
    return kill(-pgid, 0) < 0 && errno == ESRCH;
}

static jboolean terminateGroup(pid_t pgid, int force, int ownChild) {
    if (pgid <= 0 || pgid == getpgrp()) return JNI_FALSE;
    if (!force) {
        if (kill(-pgid, SIGTERM) < 0 && errno == ESRCH) return JNI_TRUE;
        int64_t deadline = nowMs() + 250;
        do {
            if (ownChild) (void)waitChild(pgid, NULL, WNOHANG);
            if (groupGone(pgid)) return JNI_TRUE;
            sleepMs(10);
        } while (nowMs() < deadline);
    }
    if (kill(-pgid, SIGKILL) < 0 && errno == ESRCH) return JNI_TRUE;
    sleepMs(50);
    if (ownChild) (void)waitChild(pgid, NULL, WNOHANG);
    return groupGone(pgid) ? JNI_TRUE : JNI_FALSE;
}

static int pollUntil(int fd, short events, int64_t deadline) {
    struct pollfd stream = { .fd = fd, .events = events };
    for (;;) {
        int64_t remaining = deadline - nowMs();
        int result = poll(&stream, 1, remaining > 0 ? (int)remaining : 0);
        if (result >= 0) return result ? stream.revents : 0;
        if (errno != EINTR) return -1;
        if (nowMs() >= deadline) return 0;
    }
}

static int cloexecPipe(int descriptors[2]) {
    if (pipe(descriptors) < 0) return -1;
    for (int i = 0; i < 2; i++) {
        if (descriptors[i] <= STDERR_FILENO) {
            int replacement = fcntl(descriptors[i], F_DUPFD_CLOEXEC, STDERR_FILENO + 1);
            if (replacement < 0) return -1;
            close(descriptors[i]);
            descriptors[i] = replacement;
        } else if (fcntl(descriptors[i], F_SETFD, FD_CLOEXEC) < 0) return -1;
    }
    return 0;
}

static jlongArray spawnProcess(JNIEnv *env, jobjectArray argv, jobjectArray envp, jstring cwd,
                              jint cols, jint rows, int terminal) {
    if (!argv || !envp || !cwd || (terminal && (cols < 1 || cols > USHRT_MAX || rows < 1 || rows > USHRT_MAX))) {
        fail(env, "命令启动参数", EINVAL);
        return NULL;
    }
    jsize handleCount = terminal ? 2 : 4;
    jlongArray result = (*env)->NewLongArray(env, handleCount);
    if (!result) return NULL;
    char **args = copyVector(env, argv, 0);
    char **variables = NULL;
    char **paths = NULL;
    char *directory = NULL;
    int channel[2] = {-1, -1};
    int streams[3][2] = {{-1, -1}, {-1, -1}, {-1, -1}};
    int master = -1;
    int error = 0;
    int locked = 0;
    if (!args || !args[0] || !args[0][0]) { error = EINVAL; goto done; }
    variables = copyVector(env, envp, terminal);
    if (!variables) goto done;
    directory = copyUtf8(env, cwd);
    if (!directory) goto done;
    paths = executablePaths(args[0], variables);
    if (!paths) { error = ENOMEM; goto done; }
    error = pthread_mutex_lock(&spawnLock);
    if (error) goto done;
    locked = 1;
    if (cloexecPipe(channel) < 0 || (!terminal &&
        (cloexecPipe(streams[0]) < 0 || cloexecPipe(streams[1]) < 0 || cloexecPipe(streams[2]) < 0))) {
        error = errno;
        goto done;
    }
    struct winsize size = { .ws_row = (unsigned short)rows, .ws_col = (unsigned short)cols };
    pid_t pid = terminal ? forkpty(&master, NULL, NULL, &size) : fork();
    if (pid == 0) {
        close(channel[0]);
        struct sigaction pipeAction = { .sa_handler = SIG_DFL };
        sigemptyset(&pipeAction.sa_mask);
        sigaction(SIGPIPE, &pipeAction, NULL);
        sigset_t signals;
        sigemptyset(&signals);
        sigprocmask(SIG_SETMASK, &signals, NULL);
        if (terminal) {
            // forkpty 通常已建立会话和前台进程组。
            if (getsid(0) != getpid() && setsid() < 0) childFailure(channel[1], errno);
        } else {
            if (setpgid(0, 0) < 0 || dup2(streams[0][0], STDIN_FILENO) < 0 ||
                dup2(streams[1][1], STDOUT_FILENO) < 0 || dup2(streams[2][1], STDERR_FILENO) < 0) {
                childFailure(channel[1], errno);
            }
            for (int i = 0; i < 3; i++) {
                close(streams[i][0]);
                close(streams[i][1]);
            }
        }
        if (chdir(directory) < 0) childFailure(channel[1], errno);
        int lastError = ENOENT;
        for (size_t i = 0; paths[i]; i++) {
            execve(paths[i], args, variables);
            int execError = errno;
            if (execError != ENOENT && execError != ENOTDIR && execError != EACCES) childFailure(channel[1], execError);
            if (execError == EACCES) lastError = EACCES;
        }
        childFailure(channel[1], lastError);
    }
    if (pid < 0) { error = errno; goto done; }
    close(channel[1]);
    channel[1] = -1;
    if (terminal) {
        if (fcntl(master, F_SETFD, FD_CLOEXEC) < 0 || fcntl(master, F_SETFL, O_NONBLOCK) < 0) error = errno;
    } else {
        close(streams[0][0]);
        close(streams[1][1]);
        close(streams[2][1]);
        streams[0][0] = streams[1][1] = streams[2][1] = -1;
    }
    pthread_mutex_unlock(&spawnLock);
    locked = 0;
    ssize_t received;
    if (!error) {
        do { received = read(channel[0], &error, sizeof(error)); } while (received < 0 && errno == EINTR);
        if (received < 0) error = errno;
        if (received > 0 && received != sizeof(error)) error = EIO;
    }
    if (error) {
        signalGroup(pid, SIGKILL);
        (void)waitChild(pid, NULL, 0);
        goto done;
    }
    jlong handles[] = { terminal ? master : streams[0][1], pid, streams[1][0], streams[2][0] };
    (*env)->SetLongArrayRegion(env, result, 0, handleCount, handles);
    if ((*env)->ExceptionCheck(env)) {
        signalGroup(pid, SIGKILL);
        (void)waitChild(pid, NULL, 0);
    } else {
        master = -1;
        streams[0][1] = streams[1][0] = streams[2][0] = -1;
    }

done:
    if (channel[0] >= 0) close(channel[0]);
    if (channel[1] >= 0) close(channel[1]);
    if (master >= 0) close(master);
    for (int i = 0; i < 3; i++) {
        if (streams[i][0] >= 0) close(streams[i][0]);
        if (streams[i][1] >= 0) close(streams[i][1]);
    }
    if (locked) pthread_mutex_unlock(&spawnLock);
    freeVector(paths);
    freeVector(args);
    freeVector(variables);
    free(directory);
    if (error) fail(env, "启动命令进程", error);
    return (error || (*env)->ExceptionCheck(env)) ? NULL : result;
}

JNIEXPORT jlongArray JNICALL JFN(spawn)(JNIEnv *env, jclass cls, jobjectArray argv,
                                       jobjectArray envp, jstring cwd, jint cols, jint rows) {
    return spawnProcess(env, argv, envp, cwd, cols, rows, 1);
}

JNIEXPORT jlongArray JNICALL JFN(spawnPipes)(JNIEnv *env, jclass cls, jobjectArray argv,
                                            jobjectArray envp, jstring cwd) {
    return spawnProcess(env, argv, envp, cwd, 0, 0, 0);
}

JNIEXPORT jobject JNICALL JFN(pipeDescriptor)(JNIEnv *env, jclass cls, jint fd) {
    jclass type = (*env)->FindClass(env, "java/io/FileDescriptor");
    if (!type) return NULL;
    jmethodID constructor = (*env)->GetMethodID(env, type, "<init>", "()V");
    if (!constructor) return NULL;
    jfieldID field = (*env)->GetFieldID(env, type, "fd", "I");
    if (!field) return NULL;
    jobject descriptor = (*env)->NewObject(env, type, constructor);
    if (descriptor) (*env)->SetIntField(env, descriptor, field, fd);
    return descriptor;
}

JNIEXPORT jint JNICALL JFN(read)(JNIEnv *env, jclass cls, jint fd, jbyteArray output, jint timeoutMs) {
    jsize length = (*env)->GetArrayLength(env, output);
    if (length == 0) return 0;
    int64_t deadline = nowMs() + (timeoutMs > 0 ? timeoutMs : 0);
    unsigned char buffer[8192];
    size_t capacity = length < (jsize)sizeof(buffer) ? (size_t)length : sizeof(buffer);
    for (;;) {
        int events = pollUntil(fd, POLLIN, deadline);
        if (!events) return 0;
        if (events < 0) { fail(env, "PTY poll", errno); return -1; }
        if (events & POLLNVAL) return -1;
        ssize_t count = read(fd, buffer, capacity);
        if (count > 0) {
            (*env)->SetByteArrayRegion(env, output, 0, (jsize)count, (jbyte *)buffer);
            return (jint)count;
        }
        if (!count || errno == EIO || errno == EBADF) return -1;
        if (errno != EINTR && errno != EAGAIN && errno != EWOULDBLOCK) {
            fail(env, "PTY read", errno);
            return -1;
        }
        if (events & (POLLHUP | POLLERR)) return -1;
        if (nowMs() >= deadline) return 0;
    }
}

JNIEXPORT jint JNICALL JFN(write)(JNIEnv *env, jclass cls, jint fd, jbyteArray data, jint offset, jint length) {
    jsize size = (*env)->GetArrayLength(env, data);
    if (offset < 0 || length < 0 || offset > size || length > size - offset) {
        fail(env, "PTY write range", EINVAL);
        return -1;
    }
    unsigned char buffer[8192];
    int written = 0;
    int64_t deadline = nowMs() + 1000;
    while (written < length) {
        int count = length - written;
        if (count > (int)sizeof(buffer)) count = sizeof(buffer);
        (*env)->GetByteArrayRegion(env, data, offset + written, count, (jbyte *)buffer);
        if ((*env)->ExceptionCheck(env)) return -1;
        int consumed = 0;
        while (consumed < count) {
            ssize_t result = write(fd, buffer + consumed, (size_t)(count - consumed));
            if (result > 0) {
                consumed += (int)result;
                written += (int)result;
                deadline = nowMs() + 1000;
            } else if (result == 0 || errno == EAGAIN || errno == EWOULDBLOCK) {
                int events = pollUntil(fd, POLLOUT, deadline);
                if (events <= 0 || events & (POLLHUP | POLLERR | POLLNVAL)) {
                    fail(env, "PTY write", events < 0 ? errno : (events == 0 ? ETIMEDOUT : EIO));
                    return -1;
                }
            } else if (errno != EINTR || nowMs() >= deadline) {
                fail(env, "PTY write", errno);
                return -1;
            }
        }
    }
    return written;
}

JNIEXPORT jboolean JNICALL JFN(resize)(JNIEnv *env, jclass cls, jint fd, jint cols, jint rows) {
    if (cols < 1 || cols > USHRT_MAX || rows < 1 || rows > USHRT_MAX) return JNI_FALSE;
    struct winsize size = { .ws_row = (unsigned short)rows, .ws_col = (unsigned short)cols };
    int result;
    do { result = ioctl(fd, TIOCSWINSZ, &size); } while (result < 0 && errno == EINTR);
    return result == 0 ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jint JNICALL JFN(pollExit)(JNIEnv *env, jclass cls, jint pid) {
    if (pid <= 0) { fail(env, "PTY 读取退出状态", EINVAL); return INT_MIN; }
    siginfo_t info = {0};
    int result;
    // 清理前保留组首进程身份，正常退出时也能回收留在组内的后代。
    do { result = waitid(P_PID, (id_t)pid, &info, WEXITED | WNOHANG | WNOWAIT); }
    while (result < 0 && errno == EINTR);
    if (result < 0) { fail(env, "PTY 读取退出状态", errno); return INT_MIN; }
    if (info.si_pid == pid) return info.si_code == CLD_EXITED ? info.si_status : 128 + info.si_status;
    return INT_MIN;
}

JNIEXPORT jboolean JNICALL JFN(terminate)(JNIEnv *env, jclass cls, jint pid, jboolean force) {
    if (pid <= 0) return JNI_FALSE;
    siginfo_t initial = {0};
    int result;
    do { result = waitid(P_PID, (id_t)pid, &initial, WEXITED | WNOHANG | WNOWAIT); }
    while (result < 0 && errno == EINTR);
    if (result < 0) {
        if (errno != ECHILD) fail(env, "PTY 回收进程", errno);
        return JNI_FALSE;
    }
    jboolean gone = terminateGroup(pid, force, 1);
    pid_t reaped = waitChild(pid, NULL, WNOHANG);
    if (reaped == 0) {
        // 回收超时仍由原生端等待子进程退出，调用线程可以报告未能确认清理。
        pthread_t waiter;
        int error = pthread_create(&waiter, NULL, reapWhenExited, (void *)(intptr_t)pid);
        if (error == 0) pthread_detach(waiter);
        else fail(env, "启动退出回收线程", error);
    } else if (reaped < 0 && errno != ECHILD) fail(env, "回收命令进程", errno);
    return gone || groupGone(pid) ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jboolean JNICALL JFN(terminateProcessGroup)(JNIEnv *env, jclass cls, jint pgid) {
    return terminateGroup(pgid, 0, 0);
}

JNIEXPORT void JNICALL JFN(closeFd)(JNIEnv *env, jclass cls, jint fd) {
    if (fd >= 0) (void)close(fd);
}
