#!/usr/bin/env python3
"""构建 Android 31+ arm64 独立命令 deckjs。仅提供 JS 核心、输出和参数，不加载原生模块。"""

import argparse
import hashlib
import io
import json
import os
from pathlib import Path
import re
import subprocess
import tarfile
import tempfile
import urllib.request


VERSION = "2026-06-04"
URL = f"https://bellard.org/quickjs/quickjs-{VERSION}.tar.xz"
SHA256 = "b376e839b322978313d929fd20663b11ba58b75df5a46c126dd19ea2fa70ad2a"
NDK = "28.2.13676358"
BINARY = "libdeckjs.so"
SOURCES = ("quickjs.c", "dtoa.c", "libregexp.c", "libunicode.c", "cutils.c")
INPUTS = (*SOURCES, "quickjs.h", "quickjs-atom.h", "quickjs-opcode.h", "dtoa.h",
          "libregexp.h", "libregexp-opcode.h", "libunicode.h", "libunicode-table.h",
          "list.h", "cutils.h", "VERSION", "LICENSE")


# 使用同一归档的公开 C 接口。只读取明确传入的脚本，不向 JS 暴露系统调用或动态库加载入口。
CLI = r"""
#include "quickjs.h"
#include <errno.h>
#include <stdlib.h>
#include <string.h>

static void write_text(void *file, const char *buf, size_t size) {
    fwrite(buf, 1, size, file);
}

static JSValue output(JSContext *ctx, JSValueConst self, int argc, JSValueConst *argv) {
    for (int i = 0; i < argc; ++i) {
        if (i) putchar(' ');
        if (JS_IsString(argv[i])) {
            size_t n;
            const char *s = JS_ToCStringLen(ctx, &n, argv[i]);
            if (!s) return JS_EXCEPTION;
            fwrite(s, 1, n, stdout);
            JS_FreeCString(ctx, s);
        } else {
            JS_PrintValue(ctx, write_text, stdout, argv[i], NULL);
        }
    }
    putchar('\n');
    return JS_UNDEFINED;
}

static void rejection(JSContext *ctx, JSValueConst promise, JSValueConst reason,
                      JS_BOOL handled, void *opaque) {
    size_t *count = opaque;
    if (handled) --*count;
    else ++*count;
}

static int run(JSContext *ctx, const char *code, size_t len, const char *name,
               int argc, char **argv) {
    JSRuntime *rt = JS_GetRuntime(ctx);
    size_t unhandled = 0;
    JSValue global = JS_GetGlobalObject(ctx);
    JSValue args = JS_NewArray(ctx), console = JS_NewObject(ctx);
    int status = 1;
    if (JS_IsException(args) || JS_IsException(console)) goto error;
    for (int i = 0; i < argc; ++i) {
        JSValue arg = JS_NewString(ctx, argv[i]);
        if (JS_IsException(arg) || JS_SetPropertyUint32(ctx, args, i, arg) < 0) goto error;
    }
    JSValue print = JS_NewCFunction(ctx, output, "print", 1);
    if (JS_IsException(print) || JS_SetPropertyStr(ctx, global, "print", print) < 0) goto error;
    JSValue log = JS_NewCFunction(ctx, output, "log", 1);
    if (JS_IsException(log) || JS_SetPropertyStr(ctx, console, "log", log) < 0 ||
        JS_SetPropertyStr(ctx, global, "console", JS_DupValue(ctx, console)) < 0 ||
        JS_SetPropertyStr(ctx, global, "scriptArgs", JS_DupValue(ctx, args)) < 0) goto error;

    JS_SetHostPromiseRejectionTracker(rt, rejection, &unhandled);
    JSValue result = JS_Eval(ctx, code, len, name, JS_EVAL_TYPE_GLOBAL);
    if (JS_IsException(result)) goto error;
    JS_FreeValue(ctx, result);
    int jobs;
    do { jobs = JS_ExecutePendingJob(rt, NULL); } while (jobs > 0);
    if (jobs < 0) goto error;
    if (unhandled) fputs("存在未处理的 Promise 拒绝\n", stderr);
    else status = 0;
    goto done;
error: {
    JSValue err = JS_GetException(ctx);
    JS_PrintValue(ctx, write_text, stderr, err, NULL);
    fputc('\n', stderr);
    JS_FreeValue(ctx, err);
}
done:
    JS_SetHostPromiseRejectionTracker(rt, NULL, NULL);
    JS_FreeValue(ctx, console);
    JS_FreeValue(ctx, args);
    JS_FreeValue(ctx, global);
    return status;
}

/* 文件与管道统一按需扩容，为 JS_Eval 额外保留结尾的零字节。 */
static char *read_script(FILE *file, size_t *len) {
    size_t capacity = BUFSIZ;
    char *buf = malloc(capacity);
    if (!buf) return NULL;
    *len = 0;
    for (;;) {
        size_t count = fread(buf + *len, 1, capacity - *len - 1, file);
        *len += count;
        if (ferror(file)) { free(buf); return NULL; }
        if (feof(file)) { buf[*len] = 0; return buf; }
        if (*len + 1 == capacity) {
            if (capacity > SIZE_MAX / 2) {
                free(buf);
                errno = EOVERFLOW;
                return NULL;
            }
            capacity *= 2;
            char *next = realloc(buf, capacity);
            if (!next) { free(buf); return NULL; }
            buf = next;
        }
    }
}

int main(int argc, char **argv) {
    const char *name = argc > 1 ? argv[1] : "-";
    if (!strcmp(name, "--version")) { puts("deckjs (QuickJS " CONFIG_VERSION ")"); return 0; }
    if (!strcmp(name, "--license")) { fputs(DECK_LICENSE, stdout); return 0; }
    int expr = !strcmp(name, "-e");
    if (!strcmp(name, "--help") || (expr && argc < 3) ||
        (!expr && name[0] == '-' && name[1])) {
        fprintf(stderr, "deckjs [-e 代码 | 文件 | -] [参数...]\ndeckjs --version | --license\n");
        return !strcmp(name, "--help") ? 0 : 2;
    }
    char *buf = NULL;
    const char *code;
    size_t len;
    int start = 1;
    if (expr) {
        code = argv[2];
        len = strlen(code);
        name = "<eval>";
        start = 3;
    } else {
        FILE *file = !strcmp(name, "-") ? stdin : fopen(name, "rb");
        if (!file) { perror(name); return 1; }
        buf = read_script(file, &len);
        if (!buf) perror(name);
        if (file != stdin) fclose(file);
        if (!buf) return 1;
        code = buf;
    }
    JSRuntime *rt = JS_NewRuntime();
    if (!rt) { free(buf); return 1; }
    JSContext *ctx = JS_NewContext(rt);
    int status = 1;
    if (ctx) {
        status = run(ctx, code, len, name, argc - start, argv + start);
        JS_FreeContext(ctx);
    }
    JS_FreeRuntime(rt);
    free(buf);
    return status || fflush(stdout) || ferror(stdout);
}
"""


def download():
    with urllib.request.urlopen(URL, timeout=45) as response:
        return response.read()


def unpack(data, root):
    if hashlib.sha256(data).hexdigest() != SHA256:
        raise ValueError("官方归档摘要不匹配")
    remaining = set(INPUTS)
    with tarfile.open(fileobj=io.BytesIO(data), mode="r:xz") as bundle:
        for member in bundle:
            name = member.name.removeprefix(f"quickjs-{VERSION}/")
            if name not in remaining or member.name == name or not member.isfile():
                continue
            with bundle.extractfile(member) as source:
                (root / name).write_bytes(source.read())
            remaining.remove(name)
    if remaining or (root / "VERSION").read_text().strip() != VERSION:
        raise ValueError("源码版本不符或缺少必要文件")


def command(tools):
    return [str(tools / "clang"), "--target=aarch64-linux-android31", "-std=gnu11",
            "-D_GNU_SOURCE", f'-DCONFIG_VERSION="{VERSION}"', "-fwrapv", "-Oz",
            "-ffunction-sections", "-fdata-sections", "-fPIE", "-pie",
            "-Wl,--gc-sections", "-Wl,-z,max-page-size=16384", "-Wl,-z,now",
            "-Wl,-z,relro", "-s", "deckjs.c", *SOURCES, "-lm", "-o", BINARY]


def check_elf(report):
    loads = re.findall(r"^\s*LOAD\s+(.+)$", report, re.M)
    libs = set(re.findall(r"\(NEEDED\).*?\[([^\]]+)\]", report))
    if not (re.search(r"Type:\s+DYN\b", report) and re.search(r"Machine:\s+AArch64\b", report)
            and "interpreter: /system/bin/linker64]" in report
            and loads and all(int(row.split()[-1], 0) >= 16384 for row in loads)
            and "libc.so" in libs and libs <= {"libc.so", "libm.so", "libdl.so"}):
        raise ValueError("目标 ELF 的架构、解释器、依赖或 16 KiB 对齐不符合要求")


def publish(out, binary, license_data):
    if not license_data or license_data not in binary:
        raise ValueError("命令缺少许可声明")
    out.mkdir(parents=True)
    with (out / "LICENSE").open("xb") as dest:
        dest.write(license_data)
    with (out / BINARY).open("xb") as dest:
        dest.write(binary)
        os.fchmod(dest.fileno(), 0o755)


def main(argv=None):
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--out", required=True, type=Path, help="尚不存在的交付目录")
    args = parser.parse_args(argv)
    if args.out.exists() or args.out.is_symlink():
        raise FileExistsError("输出目录已存在")
    sdk = os.environ.get("ANDROID_HOME") or os.environ.get("ANDROID_SDK_ROOT")
    if not sdk:
        raise ValueError("请设置 ANDROID_HOME")
    ndk = Path(sdk).resolve() / "ndk" / NDK
    bins = list(ndk.glob("toolchains/llvm/prebuilt/*/bin/clang"))
    if len(bins) != 1:
        raise ValueError(f"需要 NDK {NDK} 的唯一 clang 工具链")
    tools = bins[0].parent
    with tempfile.TemporaryDirectory() as tmp:
        root = Path(tmp)
        unpack(download(), root)
        license_data = (root / "LICENSE").read_bytes()
        notices = sorted({line.strip()[2:] for name in INPUTS if name.endswith((".c", ".h"))
                          for line in (root / name).read_text().splitlines()
                          if line.strip().startswith("* Copyright ")})
        text = license_data.decode() + "\n" + "\n".join(notices) + "\n"
        (root / "deckjs.c").write_text("#define DECK_LICENSE " + json.dumps(text) + "\n" + CLI,
                                        encoding="utf-8")
        subprocess.run(command(tools), cwd=root, check=True)
        binary = (root / BINARY).read_bytes()
        report = subprocess.check_output([tools / "llvm-readelf", "-Whld", BINARY], cwd=root, text=True)
        check_elf(report)
    publish(args.out, binary, license_data)
    print(f"{hashlib.sha256(binary).hexdigest()}  {args.out / BINARY}")


if __name__ == "__main__":
    main()
