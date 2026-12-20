"""使用合成 APK 验证独立 Voice 校验器，无需 Android SDK。"""

import hashlib
import json
import os
import runpy
import struct
import subprocess
import sys
import tempfile
import unittest
import zipfile
import zlib
from pathlib import Path
from unittest import mock

ROOT = Path(__file__).resolve().parents[2]
VERIFIER = ROOT / "scripts/verify-voice-apk.py"
PACKAGE = next(
    line.split("=", 1)[1].strip()
    for line in (ROOT / "native-ui/voice-brand.properties").read_text(encoding="utf-8").splitlines()
    if line.startswith("voice.applicationId=")
)
LLAMA = "lib/arm64-v8a/libinfinity_llama.so"
ANDROID_NS = "http://schemas.android.com/apk/res/android"
NONE = 0xFFFFFFFF
PAGE = 16384


def elf(align=PAGE, symbols=b"", machine=183):
    header = struct.pack(
        "<16sHHIQQQIHHHHHH",
        b"\x7fELF\x02\x01\x01" + b"\0" * 9,
        3, machine, 1, 0, 64, 0, 0, 64, 56, 1, 0, 0, 0,
    )
    size = 120 + len(symbols)
    segment = struct.pack("<IIQQQQQQ", 1, 5, 0, 0, 0, size, size, align)
    return header + segment + symbols


def dex_blob(*strings):
    """生成含字符串表、map_list 和校验值的最小 DEX，测试用字符串均为短 ASCII。"""
    strings = sorted(strings)
    data_off = 112 + 4 * len(strings)
    data = bytearray()
    offsets = []
    for value in strings:
        offsets.append(data_off + len(data))
        data.extend(bytes([len(value)]) + value.encode("ascii") + b"\0")
    data.extend(b"\0" * (-len(data) % 4))
    map_off = data_off + len(data)
    entries = [(0, 0, 1, 0)]
    if strings:
        entries.extend([(1, 0, len(strings), 112), (0x2002, 0, len(strings), data_off)])
    entries.append((0x1000, 0, 1, map_off))
    data.extend(struct.pack("<I", len(entries)))
    for entry in entries:
        data.extend(struct.pack("<HHII", *entry))
    header = struct.pack(
        "<20I", data_off + len(data), 112, 0x12345678, 0, 0, map_off,
        len(strings), 112 if strings else 0, *([0] * 10), len(data), data_off,
    )
    body = header + struct.pack(f"<{len(offsets)}I", *offsets) + data
    signature = hashlib.sha1(body).digest()
    checksum = struct.pack("<I", zlib.adler32(signature + body))
    return b"dex\n035\0" + checksum + signature + body


def chunk(kind, header, body):
    return struct.pack("<HHI", kind, 8 + len(header), 8 + len(header) + len(body)) + header + body


def axml(package=PACKAGE, permissions=(), utf8=True, raw_values=True):
    strings = [ANDROID_NS, "android", "manifest", "package", package, "name", "application"]
    strings.extend(value for pair in permissions for value in pair)
    strings = list(dict.fromkeys(strings))
    offsets = []
    pool = bytearray()
    for value in strings:
        offsets.append(len(pool))
        encoded = value.encode("utf-8" if utf8 else "utf-16le")
        units = len(value.encode("utf-16le")) // 2
        if utf8:
            def length(n):
                return bytes([n]) if n < 128 else bytes([0x80 | (n >> 8), n & 0xFF])
            pool.extend(length(units) + length(len(encoded)) + encoded + b"\0")
        else:
            pool.extend(struct.pack("<H", units) + encoded + b"\0\0")
    pool.extend(b"\0" * (-len(pool) % 4))
    string_pool = chunk(
        1, struct.pack("<IIIII", len(strings), 0, 0x100 if utf8 else 0,
                       28 + 4 * len(strings), 0),
        struct.pack(f"<{len(offsets)}I", *offsets) + pool,
    )

    def index(value):
        return NONE if value is None else strings.index(value)

    def node(kind, body):
        return chunk(kind, struct.pack("<II", 1, NONE), body)

    def start(name, attrs=()):
        attributes = b"".join(
            struct.pack("<IIIHBBI", index(ns), index(key), index(value) if raw_values else NONE,
                        8, 0, 3, index(value))
            for ns, key, value in attrs
        )
        return node(0x102, struct.pack("<IIHHHHHH", NONE, index(name), 20, 20,
                                       len(attrs), 0, 0, 0) + attributes)

    def end(name):
        return node(0x103, struct.pack("<II", NONE, index(name)))

    namespace = struct.pack("<II", index("android"), index(ANDROID_NS))
    body = string_pool + node(0x100, namespace)
    body += start("manifest", [(None, "package", package)])
    for tag, permission in permissions:
        body += start(tag, [(ANDROID_NS, "name", permission)]) + end(tag)
    body += start("application") + end("application") + end("manifest")
    body += node(0x101, namespace)
    return chunk(3, b"", body)


def add_library(apk, name, data, aligned=True, compression=zipfile.ZIP_STORED):
    info = zipfile.ZipInfo(name)
    info.compress_type = compression
    if aligned and compression == zipfile.ZIP_STORED:
        offset = apk.fp.tell() + 30 + len(name.encode("utf-8"))
        padding = -offset % PAGE
        if 0 < padding < 4:
            padding += PAGE
        if padding:
            # 使用合法 ZIP 扩展字段完成本地数据区填充。
            info.extra = struct.pack("<HH", 0xD935, padding - 4) + bytes(padding - 4)
    apk.writestr(info, data)


class VerifyVoiceApkTest(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.addCleanup(self.temp.cleanup)
        self.apk = Path(self.temp.name) / "voice.apk"

    def build(self, *, manifest=None, llama=None, aligned=True, extras=(),
              dex=None, compression=zipfile.ZIP_STORED):
        with zipfile.ZipFile(self.apk, "w", compression=zipfile.ZIP_DEFLATED) as apk:
            apk.writestr("AndroidManifest.xml", axml() if manifest is None else manifest)
            if llama is not False:
                add_library(apk, LLAMA, elf() if llama is None else llama,
                            aligned=aligned, compression=compression)
            apk.writestr("classes.dex", dex_blob() if dex is None else dex)
            apk.writestr("assets/model.txt", b"voice")
            apk.writestr("res/raw/sample", b"audio")
            for name, data in extras:
                if name.startswith("lib/"):
                    add_library(apk, name, data)
                else:
                    apk.writestr(name, data)

    def verify(self, *args, success=True):
        result = subprocess.run(
            [sys.executable, str(VERIFIER), str(self.apk), "--json", *args],
            capture_output=True, text=True,
        )
        self.assertEqual(result.returncode, 0 if success else 1, result.stderr + result.stdout)
        report = json.loads(result.stdout)
        self.assertEqual(report["ok"], success)
        self.assertEqual(bool(report["problems"]), not success)
        return report

    def rejects(self, *messages, args=()):
        report = self.verify(*args, success=False)
        for message in messages:
            self.assertIn(message, "\n".join(report["problems"]))
        return report

    def test_valid_apk_and_statistics(self):
        self.build()
        report = self.verify()
        self.assertEqual(report["package"], PACKAGE)
        self.assertEqual(report["sha256"], hashlib.sha256(self.apk.read_bytes()).hexdigest())
        self.assertEqual(report["size_bytes"], self.apk.stat().st_size)
        with zipfile.ZipFile(self.apk) as apk:
            self.assertEqual(sum(report["breakdown_bytes"].values()),
                             sum(item.compress_size for item in apk.infolist()))
        self.assertEqual(set(report["breakdown_bytes"]),
                         {"native_libs", "dex", "assets", "res", "other"})

    def test_utf16_manifest_and_long_utf8_string(self):
        for utf8 in (True, False):
            with self.subTest(utf8=utf8):
                expected = "com.example." + "a" * 150
                self.build(manifest=axml(expected, utf8=utf8))
                self.verify("--expected-package", expected)

    def test_allowed_permission_with_typed_string_only(self):
        allowed = "android.permission.RECORD_AUDIO"
        self.build(manifest=axml(permissions=[("uses-permission", allowed)], raw_values=False))
        self.assertEqual(self.verify()["permissions"], [allowed])

    def test_four_kib_elf_alignment(self):
        self.build(llama=elf(0x1000))
        self.rejects("PT_LOAD", "0x1000")

    def test_every_load_segment_must_be_aligned(self):
        data = bytearray(elf())
        struct.pack_into("<H", data, 56, 2)
        data.extend(struct.pack("<IIQQQQQQ", 1, 4, 0, 0, 0, 0, 0, 4096))
        self.build(llama=data)
        self.rejects("PT_LOAD", "0x1000")

    def test_stored_zip_alignment(self):
        self.build(aligned=False)
        self.rejects("ZIP", "16KB")

    def test_stored_so_outside_lib_must_also_be_aligned(self):
        self.build()
        with zipfile.ZipFile(self.apk, "a") as apk:
            add_library(apk, "assets/extra.so", elf(), aligned=False)
        self.rejects("assets/extra.so", "16KB")

    def test_deflated_library_needs_only_elf_alignment(self):
        self.build(compression=zipfile.ZIP_DEFLATED, aligned=False)
        self.verify()

    def test_bad_elf_and_missing_required_library(self):
        self.build(llama=b"not ELF")
        self.rejects("ELF")
        self.build(llama=False)
        self.rejects(LLAMA)

    def test_wrong_elf_machine_and_abi(self):
        self.build(llama=elf(machine=62), extras=[("lib/x86_64/libextra.so", elf(machine=62))])
        self.rejects("ELF", "x86_64")

    def test_mtmd_symbols(self):
        self.build(llama=elf(symbols=b"\0mtmd_init_from_file\0mtmd_support_vision\0clip_model_load\0"))
        self.rejects("mtmd_init_from_file", "mtmd_support_vision", "clip_model_load")

    def test_forbidden_libraries(self):
        names = ("libtermux.so", "libpython3.14.so", "libpystdlib.so", "libpysite.so",
                 "libffmpeg.so", "libffprobe.so", "libnxtailnet.so", "libnxproxy.so",
                 "libmtmd.so", "libclip-extra.so", "libinfinity_workspace_fs.so")
        self.build(extras=[(f"lib/arm64-v8a/{name}", elf()) for name in names])
        self.rejects(*names)

    def test_poi_in_secondary_dex_and_zip_entry(self):
        self.build(extras=[("classes2.dex", dex_blob("Lorg/apache/poi/Workbook;")),
                           ("org/apache/poi/Workbook.class", b"")])
        self.rejects("classes2.dex", "org/apache/poi/Workbook.class")

    def test_forbidden_permissions_and_sdk_specific_tags(self):
        names = ("android.permission.CAMERA", "android.permission.NEARBY_WIFI_DEVICES",
                 "android.permission.CHANGE_WIFI_MULTICAST_STATE",
                 "android.permission.MANAGE_EXTERNAL_STORAGE",
                 "android.permission.SCHEDULE_EXACT_ALARM", "com.termux.permission.RUN_COMMAND")
        tags = ("uses-permission", "uses-permission-sdk-23", "uses-permission-sdk-m")
        self.build(manifest=axml(permissions=[(tags[i % len(tags)], name) for i, name in enumerate(names)]))
        self.rejects(*names)

    def test_package_mismatch_and_debug_suffix(self):
        self.build(manifest=axml("com.example.deck"))
        self.rejects("com.example.deck", PACKAGE)
        self.build(manifest=axml(PACKAGE + ".debug"))
        self.rejects(PACKAGE + ".debug")
        self.verify("--allow-debug")

    def test_budget_override_applies_even_to_debug(self):
        self.build()
        self.rejects("MiB", args=("--max-mb", "0.001"))
        self.rejects("MiB", args=("--allow-debug", "--max-mb", "0.001"))
        self.assertEqual(self.verify()["max_mib"], 70.0)
        self.assertGreater(self.verify("--allow-debug")["max_mib"], 70.0)

    def test_invalid_zip_and_truncated_manifest(self):
        self.apk.write_bytes(b"not a ZIP")
        self.rejects("ZIP")
        self.build(manifest=axml()[:-1])
        self.rejects("AndroidManifest.xml")

    def test_corrupt_zip_payload(self):
        self.build()
        with zipfile.ZipFile(self.apk) as apk:
            offset = apk.getinfo(LLAMA).header_offset
        with self.apk.open("r+b") as file:
            file.seek(offset + 26)
            name_len, extra_len = struct.unpack("<HH", file.read(4))
            file.seek(offset + 30 + name_len + extra_len)
            file.write(b"\0")
        self.rejects(LLAMA, "CRC")

    def test_errors_accumulate(self):
        self.build(manifest=axml("bad.package", [("uses-permission", "android.permission.CAMERA")]),
                   llama=elf(0x1000, b"mtmd_init_from_file"), aligned=False,
                   dex=dex_blob("Lorg/apache/poi/Workbook;"))
        self.rejects("bad.package", "android.permission.CAMERA", "PT_LOAD",
                     "ZIP", "mtmd_init_from_file", "classes.dex")


class VoiceSigningHelpersTest(unittest.TestCase):
    """仅使用虚构签名材料与 mock，验证出包脚本的凭据传递边界。"""

    def setUp(self):
        self.script = runpy.run_path(str(ROOT / "scripts/release/build-voice-signed-local.py"))
        self.temp = tempfile.TemporaryDirectory()
        self.addCleanup(self.temp.cleanup)
        self.root = Path(self.temp.name).resolve()
        self.keystore = self.root / "fake.keystore"
        self.keystore.write_bytes(b"test fixture")
        self.fake_env = dict(zip(self.script["SIGNING_KEYS"], (str(self.keystore), "store", "alias", "key")))

    def test_existing_environment_and_child_scope(self):
        with mock.patch.dict(os.environ, self.fake_env, clear=True):
            self.assertEqual(self.script["signing_env"](()), self.fake_env)
            self.assertEqual(self.script["unsigned_env"](), {})

    def test_fallback_to_main_repository(self):
        secure = self.root / "secure_env"
        secure.mkdir()
        (secure / "promenar.keystore").write_bytes(b"test fixture")
        (secure / "secure.properties").write_text(
            "KEYSTORE_PASSWORD=store\nKEY_ALIAS=alias\nKEY_PASSWORD=key\n", encoding="utf-8",
        )
        with mock.patch.dict(os.environ, {}, clear=True):
            env = self.script["signing_env"]((self.root / "worktree", self.root))
        self.assertEqual(env["INFINITY_KEYSTORE_PATH"], str(secure / "promenar.keystore"))
        self.assertEqual(env["INFINITY_KEY_ALIAS"], "alias")

    def test_incomplete_signing_environment_fails_closed(self):
        with mock.patch.dict(os.environ, {"INFINITY_STORE_PASSWORD": "test-only"}, clear=True):
            with self.assertRaises(SystemExit) as error:
                self.script["signing_env"]((self.root,))
        self.assertNotIn("test-only", str(error.exception))

    def test_signing_build_suppresses_process_output(self):
        with mock.patch("subprocess.run", return_value=subprocess.CompletedProcess([], 1)) as run:
            with mock.patch("builtins.print"), self.assertRaises(SystemExit):
                self.script["build_android"](["gradlew-placeholder"], self.root, self.fake_env)
        run.assert_called_once_with(
            ["gradlew-placeholder", ":voice-android:assembleRelease"],
            cwd=self.root, env=self.fake_env, stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL,
        )


if __name__ == "__main__":
    unittest.main()
