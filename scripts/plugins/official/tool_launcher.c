// 启动器和实际程序均来自系统安装的只读原生库目录。用户参数作为独立参数传递。
#include <limits.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <unistd.h>
#include "driver.h"

static int launch(int argc, char **argv) {
    char path[PATH_MAX];
    ssize_t n = readlink("/proc/self/exe", path, sizeof(path));
    if (n <= 0 || n >= (ssize_t)sizeof(path)) return 1;
    path[n] = 0;
    char *tail = strrchr(path, '/');
    const char *libs = getenv("INFINITY_PLUGIN_developer_LIB");
    if (!tail || !libs || libs[0] != '/') return 1;
    size_t space = sizeof(path) - (tail - path);
    int length = snprintf(tail, space, "/libdeckpriv_%s.so", BACKEND);
    if (length < 0 || (size_t)length >= space) return 1;
    // 只有带附加模块的版本需要为 Node 解包，查版本保持快速路径。
    const char *data = getenv("INFINITY_PLUGIN_developer_DATA");
    char modules[PATH_MAX];
    int count = snprintf(modules, sizeof modules, "%s/node_modules.whl", data ? data : "");
    int bundled = data && count > 0 && count < (int)sizeof modules && access(modules, R_OK) == 0;
    if (strcmp(TOOL, "node") == 0 && (!bundled ||
        (argc == 2 && (!strcmp(argv[1], "-v") || !strcmp(argv[1], "--version"))))) {
        if (setenv("LD_LIBRARY_PATH", libs, 1)) return 1;
        execv(path, argv);
        return 1;
    }
    const char *host = getenv("INFINITY_PYEXT_DIR");
    const char *py = getenv("INFINITY_PYTHON");
    if (!host || !py || host[0] != '/' || py[0] != '/') return 1;
    char *search = NULL;
    if (asprintf(&search, "%s/libpystdlib.so:%s/libpysite.so", host, host) < 0) return 1;
    const char *keys[] = {"PYTHONPATH", "PYTHONHOME"};
    for (size_t i = 0; i < 2; ++i) {
        char saved[64];
        snprintf(saved, sizeof(saved), "DECK_SAVED_%s", keys[i]);
        const char *old = getenv(keys[i]);
        if (old && setenv(saved, old, 1)) return 1;
    }
    if (setenv("PYTHONPATH", search, 1) || setenv("PYTHONHOME", host, 1) ||
        setenv("LD_LIBRARY_PATH", host, 1)) return 1;
    char **cmd = calloc((size_t)argc + 7, sizeof(char *));
    if (!cmd) return 1;
    cmd[0] = (char *)py;
    cmd[1] = "-BPs";
    cmd[2] = "-c";
    cmd[3] = DRIVER;
    cmd[4] = TOOL;
    cmd[5] = path;
    for (int i = 1; i < argc; i++) cmd[i + 5] = argv[i];
    execv(py, cmd);
    return 1;
}

int main(int argc, char **argv) {
    launch(argc, argv);
    fprintf(stderr, "%s：无法启动插件，请检查安装和启用状态。\n", TOOL);
    return 126;
}
