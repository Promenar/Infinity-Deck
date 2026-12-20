"""发行 APK 制品验证器的回归测试。"""

from __future__ import annotations

import importlib.util
import io
from pathlib import Path
import struct
import subprocess
import tempfile
import unittest
from unittest import mock
import zipfile


SCRIPT_PATH = Path(__file__).resolve().parents[1] / "verify-release-apk.py"
SPEC = importlib.util.spec_from_file_location("verify_release_apk", SCRIPT_PATH)
assert SPEC is not None and SPEC.loader is not None
verify_release_apk = importlib.util.module_from_spec(SPEC)
SPEC.loader.exec_module(verify_release_apk)


class ApkFixtureTestCase(unittest.TestCase):
    def make_apk(self, entries: dict[str, bytes] | list[str]) -> Path:
        temporary_directory = tempfile.TemporaryDirectory()
        self.addCleanup(temporary_directory.cleanup)
        apk = Path(temporary_directory.name) / "fixture.apk"
        with zipfile.ZipFile(apk, "w") as archive:
            if isinstance(entries, dict):
                for entry, content in entries.items():
                    archive.writestr(entry, content)
            else:
                for entry in entries:
                    archive.writestr(entry, b"fixture")
        return apk


class LocalInferenceArtifactVerificationTest(ApkFixtureTestCase):
    def test_rejects_local_inference_native_libraries_and_gguf_assets(self) -> None:
        forbidden_entries = (
            "lib/arm64-v8a/libinfinity_llama.so",
            "lib/x86_64/libllama.so",
            "lib/armeabi-v7a/libllama_android.so",
            "lib/arm64-v8a/libggml.so",
            "lib/x86/libggml-base.so",
            "assets/models/demo.GGUF",
        )

        for forbidden_entry in forbidden_entries:
            with self.subTest(entry=forbidden_entry):
                apk = self.make_apk(["AndroidManifest.xml", forbidden_entry])
                with self.assertRaisesRegex(
                    verify_release_apk.VerificationError,
                    "本地推理制品",
                ):
                    verify_release_apk.verify_local_inference_artifacts(apk, "play")

    def test_allows_ordinary_multi_abi_libraries_and_llama_text(self) -> None:
        apk = self.make_apk(
            [
                "lib/arm64-v8a/libcrypto.so",
                "lib/armeabi-v7a/libcrypto.so",
                "lib/x86/libcrypto.so",
                "lib/x86_64/libcrypto.so",
                "assets/docs/llama-release-notes.txt",
                "assets/model-catalog.json",
            ]
        )

        verify_release_apk.verify_local_inference_artifacts(apk, "play")

    def test_sideload_requires_a_bridge_for_each_packaged_64_bit_abi_and_rejects_gguf(self) -> None:
        entries = [
            "lib/arm64-v8a/libinfinity_llama.so",
            "lib/x86_64/libinfinity_workspace_fs.so",
            "lib/armeabi-v7a/libinfinity_workspace_fs.so",
            "lib/x86/libinfinity_workspace_fs.so",
        ]
        with self.assertRaisesRegex(verify_release_apk.VerificationError, "缺少本地推理制品"):
            verify_release_apk.verify_local_inference_artifacts(self.make_apk(entries), "sideload")
        entries.append("lib/x86_64/libinfinity_llama.so")
        verify_release_apk.verify_local_inference_artifacts(self.make_apk(entries), "sideload")
        with self.assertRaisesRegex(verify_release_apk.VerificationError, "禁用的本地推理制品"):
            verify_release_apk.verify_local_inference_artifacts(self.make_apk(entries + ["assets/model.gguf"]), "sideload")

    def test_sideload_rejects_a_32_bit_inference_bridge(self) -> None:
        entries = ["lib/arm64-v8a/libinfinity_llama.so", "lib/armeabi-v7a/libinfinity_llama.so"]
        with self.assertRaisesRegex(verify_release_apk.VerificationError, "禁用的本地推理制品"):
            verify_release_apk.verify_local_inference_artifacts(self.make_apk(entries), "sideload")

    def test_sherpa_only_exempts_the_verified_upstream_build_path(self) -> None:
        entry = "lib/arm64-v8a/libsherpa-onnx-jni.so"
        self.assertEqual([], verify_release_apk.scan_stream(io.BytesIO(b"/home/runner/work/"), entry))
        self.assertEqual([(entry, "Linux 用户绝对路径")],
                         verify_release_apk.scan_stream(io.BytesIO(b"/home/developer/source/"), entry))

    def test_recording_requires_complete_artifacts_and_fixed_model_bytes(self) -> None:
        native = [f"lib/arm64-v8a/{name}" for name in (
            "libonnxruntime.so", "libsherpa-onnx-jni.so", "libsherpa-onnx-c-api.so", "libsherpa-onnx-cxx-api.so",
        )]
        with self.assertRaisesRegex(verify_release_apk.VerificationError, "缺少离线听写制品"):
            verify_release_apk.verify_recording_artifacts(self.make_apk(native))
        with self.assertRaisesRegex(verify_release_apk.VerificationError, "缺少离线听写制品.*silero_vad"):
            verify_release_apk.verify_recording_artifacts(self.make_apk(native + ["assets/asr/bpe.vocab"]))

    def test_recording_asset_digests_and_excludes_downloaded_model(self) -> None:
        assets = Path(__file__).resolve().parents[2] / "native-ui/core-recording/src/androidMain/assets/asr"
        entries = {f"assets/asr/{name}": (assets / name).read_bytes() for name in ("bpe.vocab", "silero_vad.onnx")}
        entries.update({f"lib/arm64-v8a/{name}": b"fixture" for name in (
            "libonnxruntime.so", "libsherpa-onnx-jni.so", "libsherpa-onnx-c-api.so", "libsherpa-onnx-cxx-api.so",
        )})
        verify_release_apk.verify_recording_artifacts(self.make_apk(entries))
        for name in ("encoder.int8.onnx", "decoder.onnx", "joiner.int8.onnx", "tokens.txt"):
            with self.subTest(name=name), self.assertRaisesRegex(verify_release_apk.VerificationError, "包含听写模型权重"):
                verify_release_apk.verify_recording_artifacts(self.make_apk(entries | {f"assets/asr/{name}": b"fixture"}))
        for name in ("bpe.vocab", "silero_vad.onnx"):
            with self.subTest(name=name), self.assertRaisesRegex(verify_release_apk.VerificationError, f"模型摘要不符.*{name}"):
                verify_release_apk.verify_recording_artifacts(self.make_apk(entries | {f"assets/asr/{name}": b"invalid"}))

    def test_x_asr_joiner_is_subject_to_the_full_sensitive_scan(self) -> None:
        entry = "assets/asr/joiner.int8.onnx"
        self.assertEqual([(entry, "私网或 CGNAT 测试地址")],
                         verify_release_apk.scan_stream(io.BytesIO(b"10.13.31.434"), entry))


class ZipAndSizeVerificationTest(ApkFixtureTestCase):
    def test_rejects_corrupt_zip(self) -> None:
        temporary_directory = tempfile.TemporaryDirectory()
        self.addCleanup(temporary_directory.cleanup)
        apk = Path(temporary_directory.name) / "broken.apk"
        apk.write_bytes(b"not-a-zip")

        with self.assertRaisesRegex(verify_release_apk.VerificationError, "有效 ZIP"):
            verify_release_apk.verify_zip(apk)

    def test_rejects_structurally_valid_zip_with_bad_crc_entry(self) -> None:
        apk = self.make_apk({"classes.dex": b"fixture-payload"})
        raw = apk.read_bytes()
        self.assertIn(b"fixture-payload", raw)
        apk.write_bytes(raw.replace(b"fixture-payload", b"fixture-payloaD", 1))

        with self.assertRaisesRegex(verify_release_apk.VerificationError, "ZIP 条目损坏"):
            verify_release_apk.verify_zip(apk)

    def test_rejects_empty_and_oversized_apk(self) -> None:
        temporary_directory = tempfile.TemporaryDirectory()
        self.addCleanup(temporary_directory.cleanup)
        apk = Path(temporary_directory.name) / "fixture.apk"
        apk.write_bytes(b"")
        with self.assertRaisesRegex(verify_release_apk.VerificationError, "大小不合规"):
            verify_release_apk.verify_file_size(apk, 4)

        apk.write_bytes(b"12345")
        with self.assertRaisesRegex(verify_release_apk.VerificationError, "大小不合规"):
            verify_release_apk.verify_file_size(apk, 4)

    def test_rejects_zip_bomb_layout_before_decompression(self) -> None:
        suspicious = mock.Mock(
            filename="assets/payload.bin",
            file_size=verify_release_apk.MAX_ZIP_ENTRY_UNCOMPRESSED_BYTES + 1,
            compress_size=1,
            is_dir=mock.Mock(return_value=False),
        )
        with self.assertRaisesRegex(verify_release_apk.VerificationError, "解压规模"):
            verify_release_apk.verify_zip_entries([suspicious])


class BadgingVerificationTest(unittest.TestCase):
    def test_accepts_exact_package_identity(self) -> None:
        output = "package: name='com.promenar.infinity' versionCode='2' versionName='0.2-beta'\n"
        self.assertEqual(
            verify_release_apk.parse_badging(output),
            {
                "name": "com.promenar.infinity",
                "versionCode": "2",
                "versionName": "0.2-beta",
            },
        )

    def test_ignores_android_16_badging_metadata_field_suffixes(self) -> None:
        output = (
            "package: name='com.promenar.infinity' versionCode='2' "
            "versionName='0.2-beta' platformBuildVersionName='16' "
            "platformBuildVersionCode='36' compileSdkVersion='36' "
            "compileSdkVersionCodename='16'\n"
        )

        self.assertEqual(
            verify_release_apk.parse_badging(output),
            {
                "name": "com.promenar.infinity",
                "versionCode": "2",
                "versionName": "0.2-beta",
            },
        )

    def test_rejects_missing_or_duplicate_badging_fields(self) -> None:
        malformed = (
            "package: name='com.promenar.infinity' "
            "versionCode='2' versionCode='3' versionName='0.2-beta'\n"
        )
        with self.assertRaisesRegex(verify_release_apk.VerificationError, "badging"):
            verify_release_apk.parse_badging(malformed)

        with self.assertRaisesRegex(verify_release_apk.VerificationError, "badging"):
            verify_release_apk.parse_badging("application-label:'Infinity Deck'\n")

        duplicated_package_lines = (
            "package: name='com.promenar.infinity' versionCode='2' "
            "versionName='0.2-beta'\n"
            "package: name='com.promenar.infinity' versionCode='2' "
            "versionName='0.2-beta'\n"
        )
        with self.assertRaisesRegex(verify_release_apk.VerificationError, "badging"):
            verify_release_apk.parse_badging(duplicated_package_lines)

    @mock.patch.object(verify_release_apk, "find_android_tool", return_value=Path("/sdk/aapt"))
    @mock.patch.object(verify_release_apk, "run_tool", return_value="garbled")
    def test_badging_output_drift_fails_closed(self, _run: mock.Mock, _find: mock.Mock) -> None:
        with self.assertRaisesRegex(verify_release_apk.VerificationError, "badging"):
            verify_release_apk.verify_badging(Path("app.apk"), "pkg", "2", "beta")

    @mock.patch.object(verify_release_apk, "find_android_tool", return_value=Path("/sdk/aapt"))
    @mock.patch.object(
        verify_release_apk,
        "run_tool",
        return_value="package: name='pkg' versionCode='3' versionName='beta'\n",
    )
    def test_rejects_wrong_version_identity(self, _run: mock.Mock, _find: mock.Mock) -> None:
        with self.assertRaisesRegex(verify_release_apk.VerificationError, "版本不匹配"):
            verify_release_apk.verify_badging(Path("app.apk"), "pkg", "2", "beta")


class SignatureVerificationTest(unittest.TestCase):
    DIGEST = "ab" * 32

    def test_normalizes_colon_delimited_uppercase_fingerprint(self) -> None:
        delimited = ":".join(self.DIGEST.upper()[i : i + 2] for i in range(0, 64, 2))
        self.assertEqual(verify_release_apk.normalize_digest(delimited), self.DIGEST)

    def test_rejects_invalid_expected_fingerprint_before_invoking_tool(self) -> None:
        with mock.patch.object(verify_release_apk, "run_tool") as run:
            with self.assertRaisesRegex(verify_release_apk.VerificationError, "预期签名"):
                verify_release_apk.verify_signature(Path("app.apk"), "not-a-digest")
            run.assert_not_called()

    @mock.patch.object(verify_release_apk, "find_android_tool", return_value=Path("/sdk/apksigner"))
    @mock.patch.object(verify_release_apk, "run_tool")
    def test_accepts_build_tools_37_signature_output(
        self,
        run: mock.Mock,
        _find: mock.Mock,
    ) -> None:
        run.return_value = (
            "Verifies\n"
            "Number of signers: 1\n"
            f"V2 Signer: certificate SHA-256 digest: {self.DIGEST}\n"
        )

        verify_release_apk.verify_signature(Path("app.apk"), self.DIGEST)

    @mock.patch.object(verify_release_apk, "find_android_tool", return_value=Path("/sdk/apksigner"))
    @mock.patch.object(verify_release_apk, "run_tool")
    def test_rejects_build_tools_37_output_without_declared_signer_count(
        self,
        run: mock.Mock,
        _find: mock.Mock,
    ) -> None:
        run.return_value = f"V2 Signer: certificate SHA-256 digest: {self.DIGEST}\n"

        with self.assertRaisesRegex(verify_release_apk.VerificationError, "单一 signer"):
            verify_release_apk.verify_signature(Path("app.apk"), self.DIGEST)

    @mock.patch.object(verify_release_apk, "find_android_tool", return_value=Path("/sdk/apksigner"))
    @mock.patch.object(verify_release_apk, "run_tool")
    def test_rejects_wrong_certificate_and_multiple_signers(
        self,
        run: mock.Mock,
        _find: mock.Mock,
    ) -> None:
        run.return_value = f"Signer #1 certificate SHA-256 digest: {'cd' * 32}\n"
        with self.assertRaisesRegex(verify_release_apk.VerificationError, "不一致"):
            verify_release_apk.verify_signature(Path("app.apk"), self.DIGEST)

        run.return_value = (
            f"Signer #1 certificate SHA-256 digest: {self.DIGEST}\n"
            f"Signer #2 certificate SHA-256 digest: {'cd' * 32}\n"
        )
        with self.assertRaisesRegex(verify_release_apk.VerificationError, "单一 signer"):
            verify_release_apk.verify_signature(Path("app.apk"), self.DIGEST)

    @mock.patch.object(verify_release_apk, "find_android_tool", return_value=Path("/sdk/apksigner"))
    @mock.patch.object(verify_release_apk, "run_tool", return_value="Verified")
    def test_rejects_apksigner_output_without_certificate_digest(
        self,
        _run: mock.Mock,
        _find: mock.Mock,
    ) -> None:
        with self.assertRaisesRegex(verify_release_apk.VerificationError, "未返回签名证书"):
            verify_release_apk.verify_signature(Path("app.apk"), self.DIGEST)

    @mock.patch.object(verify_release_apk.subprocess, "run")
    def test_tool_failure_is_redacted_and_fails_closed(self, run: mock.Mock) -> None:
        run.return_value = subprocess.CompletedProcess(["tool"], 7, stdout="secret output")
        with self.assertRaisesRegex(verify_release_apk.VerificationError, "退出码 7") as raised:
            verify_release_apk.run_tool(["/sdk/tool", "argument"])
        self.assertNotIn("secret output", str(raised.exception))


class SensitiveContentVerificationTest(ApkFixtureTestCase):
    def test_rejects_each_sensitive_fixture_without_embedding_real_secrets(self) -> None:
        fixtures = {
            "Authorization Bearer": b"Authorization: Bearer token_fixture_0123456789",
            "private key": (
                b"-----BEGIN PRIVATE KEY-----\n"
                + b"A" * 96
                + b"\n-----END PRIVATE KEY-----"
            ),
            "encrypted private key": (
                b"-----BEGIN ENCRYPTED PRIVATE KEY-----\n"
                + b"B" * 96
                + b"\n-----END ENCRYPTED PRIVATE KEY-----"
            ),
            "OpenAI-style key": b"sk-fixture_0123456789_ABCDEFGH",
            "Google-style key": b"AIza" + b"F" * 35,
            "prompt fixture": b"INFINITY_PROMPT_FIXTURE=fixture-user-prompt",
            "response fixture": b"INFINITY_RESPONSE_FIXTURE=fixture-model-response",
            "WebDAV password": b"WEBDAV_PASSWORD_FIXTURE=fixture-password",
            "WebDAV plaintext password": b'webdav_password="fixture-password-0123"',
            "WebDAV URL": b"INFINITY_WEBDAV_TEST_URL=https://example.invalid/webdav-test",
            "absolute path": b"/Users/fixture-user/Projects/Infinity Deck",
            "secure env": b"config/secure_env/release.properties",
        }
        for label, value in fixtures.items():
            with self.subTest(label=label):
                apk = self.make_apk({"classes.dex": value})
                with self.assertRaisesRegex(verify_release_apk.VerificationError, "敏感信息"):
                    verify_release_apk.scan_sensitive_content(apk)

    def test_detects_sensitive_value_crossing_read_chunks(self) -> None:
        marker = b"Authorization: Bearer token_fixture_0123456789"
        prefix = b"x" * 13
        findings = verify_release_apk.scan_stream(
            io.BytesIO(prefix + marker),
            "classes.dex",
            chunk_bytes=17,
        )
        self.assertTrue(any(label == "Authorization Bearer 凭证" for _, label in findings))

    def test_does_not_create_artificial_match_across_zip_entries(self) -> None:
        apk = self.make_apk(
            {
                "assets/part-a.txt": b"Authorization: Bearer ",
                "assets/part-b.txt": b"token_fixture_0123456789",
            }
        )
        verify_release_apk.scan_sensitive_content(apk)

    def test_allows_ordinary_library_names_and_non_secret_ui_words(self) -> None:
        apk = self.make_apk(
            {
                "lib/arm64-v8a/libcrypto.so": b"Bearer token help and prompt response UI labels",
                "assets/providers.json": (
                    b'{"provider":"openai","endpointConfigured":false,'
                    b'"pemParserHeader":"-----BEGIN PRIVATE KEY-----"}'
                ),
            }
        )
        verify_release_apk.scan_sensitive_content(apk)

    def test_allows_linux_session_guest_path_but_rejects_other_home_paths(self) -> None:
        verify_release_apk.scan_sensitive_content(
            self.make_apk({"classes.dex": b"/home/session/canvas/a.html /workspace/a"})
        )
        with self.assertRaises(verify_release_apk.VerificationError):
            verify_release_apk.scan_sensitive_content(
                self.make_apk({"classes.dex": b"/home/session/a /home/fixture-user/src"})
            )


class PackagedPythonUpstreamContentTest(ApkFixtureTestCase):
    """官方 CPython 包自带构建机路径与地址常量；豁免只覆盖这些上游值与对应条目。"""

    upstream = {
        "lib/arm64-v8a/libpystdlib.so": (
            b"ipaddress 10.0.0.0/8 100.64.0.0/10 172.16.0.0/12 192.168.0.1 "
            b"/Users/runner/work/cpython /home/runner/work/cpython "
            b"venv/scripts/common/Activate.ps1 C:\\Users\\"
        ),
        "lib/x86_64/libpyext__zstd.so": b"/home/runner/work/zstd/lib",
        "lib/x86_64/libpython3.14.so": b"/Users/runner/work/cpython",
        "lib/arm64-v8a/libssl_python.so": b"/home/runner/openssl",
        "lib/arm64-v8a/libpysite.so": b"urllib3 url.py https://username:password@host.com:80/path",
    }

    def test_allows_upstream_build_paths_and_stdlib_address_constants(self) -> None:
        verify_release_apk.scan_sensitive_content(self.make_apk(self.upstream))

    def test_still_rejects_local_paths_credentials_and_out_of_scope_entries(self) -> None:
        cases = {
            "本机用户路径": {"lib/arm64-v8a/libpystdlib.so": b"/Users/fixture-user/Projects"},
            "凭据": {"lib/arm64-v8a/libpystdlib.so": b"sk-fixture_0123456789_ABCDEFGH"},
            "扩展中的私网地址": {"lib/arm64-v8a/libpyext__socket.so": b"192.168.0.1"},
            "扩展中的 Windows 路径": {"lib/arm64-v8a/libpyext__socket.so": b"C:\\Users\\"},
            "自编译启动器": {"lib/arm64-v8a/libnxpython.so": b"/home/runner/work"},
            "应用代码": {"classes.dex": b"/home/runner/work"},
            "伪装文件名": {"assets/libpystdlib.so": b"192.168.0.1"},
            "站点包中的真实口令 URL": {"lib/arm64-v8a/libpysite.so": b"https://deploy:s3cretValue@example.com/"},
            "站点包中的私网地址": {"lib/arm64-v8a/libpysite.so": b"192.168.0.1"},
            "站点包中的构建机路径": {"lib/arm64-v8a/libpysite.so": b"/home/runner/work"},
        }
        for label, entries in cases.items():
            with self.subTest(label=label):
                with self.assertRaisesRegex(verify_release_apk.VerificationError, "敏感信息"):
                    verify_release_apk.scan_sensitive_content(self.make_apk(entries))

    def test_upstream_allowance_does_not_hide_local_path_in_same_entry(self) -> None:
        entries = {"lib/x86_64/libpython3.14.so": b"/home/runner/work /home/fixture-user/src"}
        with self.assertRaisesRegex(verify_release_apk.VerificationError, "Linux 用户绝对路径"):
            verify_release_apk.scan_sensitive_content(self.make_apk(entries))


def packaged_zip(entries: dict[str, bytes]) -> bytes:
    buffer = io.BytesIO()
    with zipfile.ZipFile(buffer, "w", zipfile.ZIP_STORED) as archive:
        for name, content in entries.items():
            archive.writestr(name, content)
    return buffer.getvalue()


def pyc(magic: bytes = b"\x2b\x0e\r\n", flags: int = 0b01) -> bytes:
    return magic + flags.to_bytes(4, "little") + b"\x00" * 8 + b"code"


class PackagedPythonBytecodeTest(ApkFixtureTestCase):
    def python_entries(self, abi: str = "arm64-v8a", **overrides: bytes) -> dict[str, bytes]:
        stdlib = {name: pyc() for name in verify_release_apk.PYTHON_BYTECODE_MODULES["libpystdlib.so"]}
        site = {name: pyc() for name in verify_release_apk.PYTHON_BYTECODE_MODULES["libpysite.so"]}
        site["dulwich/repo.py"] = b"source"
        for name, content in overrides.items():
            target = site if name.startswith("site:") else stdlib
            target[name.split(":", 1)[1]] = content
        return {
            f"lib/{abi}/libpystdlib.so": packaged_zip(stdlib),
            f"lib/{abi}/libpysite.so": packaged_zip(site),
        }

    def test_accepts_unchecked_hash_bytecode_for_key_modules(self) -> None:
        verify_release_apk.verify_packaged_python_bytecode(self.make_apk(self.python_entries()))

    def test_rejects_python_zips_without_bytecode(self) -> None:
        entries = {
            "lib/arm64-v8a/libpystdlib.so": packaged_zip({"os.py": b"source"}),
            "lib/arm64-v8a/libpysite.so": packaged_zip({"infinity_git.py": b"source"}),
        }
        with self.assertRaisesRegex(verify_release_apk.VerificationError, "缺少 os.pyc"):
            verify_release_apk.verify_packaged_python_bytecode(self.make_apk(entries))

    def test_rejects_checked_or_timestamp_pyc_and_mixed_magic(self) -> None:
        cases = {
            "不核对源码": self.python_entries(**{"std:os.pyc": pyc(flags=0b11)}),
            "不核对源码 ": self.python_entries(**{"site:infinity_git.pyc": pyc(flags=0)}),
            "magic 不一致": self.python_entries(**{"site:dulwich/repo.pyc": pyc(magic=b"\x00\x0e\r\n")}),
        }
        for message, entries in cases.items():
            with self.subTest(message=message):
                with self.assertRaisesRegex(verify_release_apk.VerificationError, message.strip()):
                    verify_release_apk.verify_packaged_python_bytecode(self.make_apk(entries))

    def test_rejects_missing_python_or_half_packaged_abi(self) -> None:
        with self.assertRaisesRegex(verify_release_apk.VerificationError, "未包含打包 Python"):
            verify_release_apk.verify_packaged_python_bytecode(self.make_apk(["AndroidManifest.xml"]))
        entries = self.python_entries()
        del entries["lib/arm64-v8a/libpysite.so"]
        with self.assertRaisesRegex(verify_release_apk.VerificationError, "arm64-v8a 缺少 libpysite.so"):
            verify_release_apk.verify_packaged_python_bytecode(self.make_apk(entries))


def elf(machine: int) -> bytes:
    return b"\x7fELF\x02\x01\x01" + b"\x00" * 9 + (2).to_bytes(2, "little") + machine.to_bytes(2, "little") + b"payload"


class ProxyBinaryTest(ApkFixtureTestCase):
    def test_requires_matching_elf_for_every_packaged_abi(self) -> None:
        entries = {
            "lib/arm64-v8a/libpystdlib.so": b"zip",
            "lib/x86_64/libpysite.so": b"zip",
            "lib/arm64-v8a/libnxproxy.so": elf(183),
            "lib/x86_64/libnxproxy.so": elf(62),
        }
        verify_release_apk.verify_proxy_binary(self.make_apk(entries))
        with self.assertRaisesRegex(verify_release_apk.VerificationError, "x86_64 缺少 libnxproxy.so"):
            verify_release_apk.verify_proxy_binary(self.make_apk({k: v for k, v in entries.items() if v != elf(62)}))
        entries["lib/x86_64/libnxproxy.so"] = elf(183)
        with self.assertRaisesRegex(verify_release_apk.VerificationError, "架构与 ABI 不符"):
            verify_release_apk.verify_proxy_binary(self.make_apk(entries))


    def test_proxy_allowances_are_scoped_to_packaged_binary(self) -> None:
        content = b"100.64.0.0/10 Chrome/10.0.649.0"
        verify_release_apk.scan_sensitive_content(self.make_apk({"lib/arm64-v8a/libnxproxy.so": content}))
        with self.assertRaisesRegex(verify_release_apk.VerificationError, "私网或 CGNAT"):
            verify_release_apk.scan_sensitive_content(self.make_apk({"assets/other": content}))
        with self.assertRaisesRegex(verify_release_apk.VerificationError, "疑似 OpenAI"):
            verify_release_apk.scan_sensitive_content(self.make_apk({
                "lib/arm64-v8a/libnxproxy.so": content + b" sk-" + b"SyntheticFixture" * 2,
            }))

    def test_dex_accepts_only_the_fixed_proxy_bypass_setting(self) -> None:
        content = verify_release_apk.APP_PROXY_BYPASS_SETTING
        verify_release_apk.scan_sensitive_content(self.make_apk({"classes2.dex": content}))
        with self.assertRaisesRegex(verify_release_apk.VerificationError, "私网或 CGNAT"):
            verify_release_apk.scan_sensitive_content(self.make_apk({"classes2.dex": content + b" 10.0.0.0"}))


class TailnetBinaryTest(ApkFixtureTestCase):
    """内置 Tailscale（Go 程序）：每个打包 Python 的 ABI 都须带对应架构的 libnxtailnet.so；豁免只覆盖其中的上游常量。"""

    def test_accepts_matching_binary_for_each_python_abi(self) -> None:
        entries = {
            "lib/arm64-v8a/libpystdlib.so": b"zip",
            "lib/arm64-v8a/libnxtailnet.so": elf(183),
            "lib/x86_64/libpysite.so": b"zip",
            "lib/x86_64/libnxtailnet.so": elf(62),
        }
        verify_release_apk.verify_tailnet_binary(self.make_apk(entries))

    def test_rejects_missing_wrong_architecture_or_non_elf_binary(self) -> None:
        cases = {
            "未包含 libnxtailnet.so": {"lib/arm64-v8a/libpystdlib.so": b"zip"},
            "x86_64 缺少 libnxtailnet.so": {
                "lib/arm64-v8a/libpystdlib.so": b"zip",
                "lib/arm64-v8a/libnxtailnet.so": elf(183),
                "lib/x86_64/libpystdlib.so": b"zip",
            },
            "架构与 ABI 不符": {"lib/arm64-v8a/libnxtailnet.so": elf(62)},
            "不是 ELF": {"lib/arm64-v8a/libnxtailnet.so": b"#!/bin/sh\necho fake tailnet"},
            "未知 ABI": {"lib/armeabi-v7a/libnxtailnet.so": elf(40)},
        }
        for message, entries in cases.items():
            with self.subTest(message=message):
                expected = "架构与 ABI 不符" if message == "未知 ABI" else message
                with self.assertRaisesRegex(verify_release_apk.VerificationError, expected):
                    verify_release_apk.verify_tailnet_binary(self.make_apk(entries))

    def test_allows_go_symbol_runs_and_reserved_ranges_only_in_tailnet_binary(self) -> None:
        content = (
            b"sk-configip-forwarding-offavailable-versionunknown "
            b"sk-configip-forwarding-offavailable-versionDiacriticalAcute "
            b"10.0.0.0 100.64.0.0 172.16.0.0 192.168.0.0 "
            b"100.115.92.0 100.100.100.100 10.076.76.10 10.276.76.10"
        )
        verify_release_apk.scan_sensitive_content(self.make_apk({"lib/arm64-v8a/libnxtailnet.so": content}))
        cases = {
            "真实密钥形态": {"lib/arm64-v8a/libnxtailnet.so": b"sk-proj-AbCdEf0123456789xyzQ"},
            "其它私网地址": {"lib/arm64-v8a/libnxtailnet.so": b"192.168.1.20"},
            "其它 CGNAT 地址": {"lib/arm64-v8a/libnxtailnet.so": b"100.64.12.7"},
            "口令 URL": {"lib/arm64-v8a/libnxtailnet.so": b"https://deploy:s3cretValue@example.com/"},
            "构建机路径": {"lib/arm64-v8a/libnxtailnet.so": b"/Users/fixture-user/go/pkg/mod"},
            "其它条目": {"lib/arm64-v8a/libother.so": b"sk-configip-forwarding-offavailable"},
            "伪装文件名": {"assets/libnxtailnet.so": b"100.64.0.0"},
        }
        for label, entries in cases.items():
            with self.subTest(label=label):
                with self.assertRaisesRegex(verify_release_apk.VerificationError, "敏感信息"):
                    verify_release_apk.scan_sensitive_content(self.make_apk(entries))


    def test_allows_only_lab_tailnet_subnet_in_app_dex(self) -> None:
        content = b"\x0c100.101.7.12\x00\x0b100.101.7.5\x00"
        verify_release_apk.scan_sensitive_content(self.make_apk({"classes.dex": content, "classes2.dex": content}))
        cases = {
            "其它 CGNAT 地址": {"classes.dex": b"100.101.8.12"},
            "私网地址": {"classes2.dex": b"192.168.1.20"},
            "非 dex 条目": {"assets/lab.json": b"100.101.7.12"},
            "伪装 dex": {"assets/classes.dex": b"100.101.7.12"},
        }
        for label, entries in cases.items():
            with self.subTest(label=label):
                with self.assertRaisesRegex(verify_release_apk.VerificationError, "敏感信息"):
                    verify_release_apk.scan_sensitive_content(self.make_apk(entries))

    def test_allows_only_unbound_remote_home_sentinel_in_app_dex(self) -> None:
        content = b"NOT LIKE '/home/.infinity-unbound-remote/%'\x00/home/.infinity-unbound-remote/"
        verify_release_apk.scan_sensitive_content(self.make_apk({"classes.dex": content, "classes2.dex": content}))
        cases = {
            "其它用户目录": {"classes.dex": b"/home/alice/project/"},
            "runner 构建目录": {"classes2.dex": b"/home/runner/work/"},
            "非 dex 条目": {"assets/sync.json": b"/home/.infinity-unbound-remote/"},
            "伪装 dex": {"assets/classes.dex": b"/home/.infinity-unbound-remote/"},
        }
        for label, entries in cases.items():
            with self.subTest(label=label):
                with self.assertRaisesRegex(verify_release_apk.VerificationError, "敏感信息"):
                    verify_release_apk.scan_sensitive_content(self.make_apk(entries))

    @staticmethod
    def _build_minimal_dex(
        *,
        type_ids_size: int = 13_490,
        type_lists: list[list[int]] | None = None,
        code_payload: bytes = b"\x00" * 16,
        string_payload: bytes = b"\x05hello\x00",
        pad_last_odd_type_list: bool = True,
        corrupt_padding: bool = False,
        corrupt_file_size: bool = False,
    ) -> bytes:
        """构造最小合法 DEX（含 CODE_ITEM / TYPE_LIST / STRING_DATA_ITEM / MAP_LIST）用于结构扫描回归测试。"""
        type_lists = type_lists if type_lists is not None else [[0x31DE, 0x2E30, 0x2E30, 0x2E30, 0x2E30]]
        data_off = verify_release_apk.DEX_HEADER_SIZE
        # CODE_ITEM 4 字节对齐
        code_off = data_off
        code_bytes = code_payload + b"\x00" * ((-len(code_payload)) % 4)
        type_list_off = code_off + len(code_bytes)
        type_list_chunks: list[bytes] = []
        for idx, entries in enumerate(type_lists):
            chunk = struct.pack("<I", len(entries)) + struct.pack(f"<{len(entries)}H", *entries)
            if len(entries) & 1:
                if idx + 1 < len(type_lists) or pad_last_odd_type_list:
                    chunk += b"\x01\x00" if corrupt_padding else b"\x00\x00"
            type_list_chunks.append(chunk)
        type_list_bytes = b"".join(type_list_chunks)
        string_data_off = type_list_off + len(type_list_bytes)
        string_pad = b"\x00" * ((-(string_data_off + len(string_payload))) % 4)
        map_off = string_data_off + len(string_payload) + len(string_pad)
        map_entries = [
            (verify_release_apk.DEX_TYPE_HEADER_ITEM, 0, 1, 0),
            (0x2001, 0, 1, code_off),
            (verify_release_apk.DEX_TYPE_TYPE_LIST, 0, len(type_lists), type_list_off),
            (0x2002, 0, 1, string_data_off),
            (verify_release_apk.DEX_TYPE_MAP_LIST, 0, 1, map_off),
        ]
        map_bytes = struct.pack("<I", len(map_entries)) + b"".join(
            struct.pack("<HHII", *entry) for entry in map_entries
        )
        total_size = map_off + len(map_bytes)
        data_size = total_size - data_off
        header = bytearray(verify_release_apk.DEX_HEADER_SIZE)
        header[:8] = b"dex\n039\x00"
        struct.pack_into(
            "<20I",
            header,
            32,
            total_size + (4 if corrupt_file_size else 0),
            verify_release_apk.DEX_HEADER_SIZE,
            verify_release_apk.DEX_ENDIAN_CONSTANT,
            0,
            0,
            map_off,
            1,
            0,
            type_ids_size,
            0,
            0,
            0,
            0,
            0,
            0,
            0,
            0,
            0,
            data_size,
            data_off,
        )
        return bytes(header) + code_bytes + type_list_bytes + string_payload + string_pad + map_bytes

    def test_skips_validated_dex_type_list_index_table_without_weakening_payload_scan(self) -> None:
        # 4 个连续 type_idx=0x2e30 紧跟 0x31de 在二进制中恰好拼出 ASCII "10.0.0.0"
        coincidental_indices = [0x31DE, 0x2E30, 0x2E30, 0x2E30, 0x2E30]
        clean_dex = self._build_minimal_dex(type_lists=[coincidental_indices])
        self.assertIn(b"10.0.0.0", clean_dex)
        verify_release_apk.scan_sensitive_content(self.make_apk({"classes2.dex": clean_dex}))

        # 末尾奇数项不带尾随对齐填充的合法 TYPE_LIST 同样通过
        unpadded_last_dex = self._build_minimal_dex(
            type_lists=[coincidental_indices],
            pad_last_odd_type_list=False,
        )
        verify_release_apk.scan_sensitive_content(self.make_apk({"classes2.dex": unpadded_last_dex}))

        # 字符串段、代码段（如 byte[] 载荷）、越界索引、非法填充、头部大小篡改或伪装路径均须 fail-closed 拦截
        reject_cases = {
            "字符串段内真实私网地址": {
                "classes2.dex": self._build_minimal_dex(
                    type_lists=[coincidental_indices],
                    string_payload=b"\x0810.0.0.0\x00",
                )
            },
            "代码段内原始字节数组地址": {
                "classes2.dex": self._build_minimal_dex(
                    type_lists=[coincidental_indices],
                    code_payload=b"100.101.8.12\x00\x00\x00\x00",
                )
            },
            "TYPE_LIST 类型索引越界 fail-closed": {
                "classes2.dex": self._build_minimal_dex(
                    type_ids_size=1000,
                    type_lists=[coincidental_indices],
                )
            },
            "TYPE_LIST 对齐填充非零 fail-closed": {
                "classes2.dex": self._build_minimal_dex(
                    type_lists=[coincidental_indices],
                    corrupt_padding=True,
                )
            },
            "DEX file_size 失配 fail-closed": {
                "classes2.dex": self._build_minimal_dex(
                    type_lists=[coincidental_indices],
                    corrupt_file_size=True,
                )
            },
            "非应用 dex 路径伪装": {"assets/classes2.dex": clean_dex},
        }
        for label, entries in reject_cases.items():
            with self.subTest(label=label):
                with self.assertRaisesRegex(verify_release_apk.VerificationError, "敏感信息"):
                    verify_release_apk.scan_sensitive_content(self.make_apk(entries))


class PackagedFfmpegTest(ApkFixtureTestCase):
    """内置精简 FFmpeg/ffprobe：含 arm64-v8a 打包 Python 时必须带齐 8 个 AArch64 ELF 共享库。"""

    def full_ffmpeg_entries(self) -> dict[str, bytes]:
        entries = {"lib/arm64-v8a/libpystdlib.so": b"zip"}
        for lib in verify_release_apk.PACKAGED_FFMPEG_LIBRARIES:
            entries[f"lib/arm64-v8a/{lib}"] = elf(183)
        return entries

    def test_accepts_complete_arm64_ffmpeg_set_and_skips_x86_only_apk(self) -> None:
        verify_release_apk.verify_packaged_ffmpeg(self.make_apk(self.full_ffmpeg_entries()))
        verify_release_apk.verify_packaged_ffmpeg(self.make_apk({"lib/x86_64/libpystdlib.so": b"zip"}))

    def test_rejects_missing_non_elf_or_wrong_arch_ffmpeg_library(self) -> None:
        missing_one = self.full_ffmpeg_entries()
        del missing_one["lib/arm64-v8a/libnxffprobe.so"]
        with self.assertRaisesRegex(verify_release_apk.VerificationError, "arm64-v8a 缺少 libnxffprobe.so"):
            verify_release_apk.verify_packaged_ffmpeg(self.make_apk(missing_one))

        wrong_arch = self.full_ffmpeg_entries() | {"lib/arm64-v8a/libnxffmpeg.so": elf(62)}
        with self.assertRaisesRegex(verify_release_apk.VerificationError, "架构不是 arm64-v8a"):
            verify_release_apk.verify_packaged_ffmpeg(self.make_apk(wrong_arch))

        non_elf = self.full_ffmpeg_entries() | {"lib/arm64-v8a/libavcodec_nxff.so": b"#!/bin/sh"}
        with self.assertRaisesRegex(verify_release_apk.VerificationError, "不是 ELF"):
            verify_release_apk.verify_packaged_ffmpeg(self.make_apk(non_elf))


class PackagedHostToolsTest(ApkFixtureTestCase):
    library_names = (
        "libnxgit.so", "libnxgit-remote-https.so", "libnxgitssh.so", "libnxrg.so",
        "libnxfd.so", "libnxjq.so", "libnxsqlite3.so", "libnxzstd.so",
        "libnxbsdtar.so", "libnxrsync.so", "libnxtoolshim.so",
    )
    prefix = "lib/arm64-v8a/"

    def make_tools_apk(self, entries: dict[str, bytes], compression=zipfile.ZIP_DEFLATED) -> Path:
        apk = self.make_apk({})
        with zipfile.ZipFile(apk, "w", compression) as archive:
            for name, data in entries.items():
                archive.writestr(name, data)
        return apk

    @staticmethod
    def executable(machine=183, align=16384, flags=5, entry=64, shim=True) -> bytes:
        ident = b"\x7fELF\x02\x01\x01" + bytes(9)
        interpreter = b"/system/bin/linker64\0" if not shim else b""
        phnum = 1 if shim else 2
        interp_offset = 64 + 56 * phnum
        size = interp_offset + len(interpreter)
        header = struct.pack("<16sHHIQQQIHHHHHH", ident, 3, machine, 1, entry, 64, 0, 0, 64, 56, phnum, 0, 0, 0)
        load = struct.pack("<IIQQQQQQ", 1, flags, 0, 0, 0, size, size, align)
        interp = struct.pack("<IIQQQQQQ", 3, 4, interp_offset, 0, 0, len(interpreter), 0, 1) if not shim else b""
        return header + load + interp + interpreter

    def tools(self) -> dict[str, bytes]:
        return {self.prefix + lib: self.executable(shim=lib == "libnxtoolshim.so") for lib in self.library_names}

    def test_complete_sideload_and_empty_play(self) -> None:
        verify_release_apk.verify_packaged_host_tools(self.make_tools_apk(self.tools()), "sideload")
        verify_release_apk.verify_packaged_host_tools(
            self.make_apk({"lib/arm64-v8a/libnxffmpeg.so": b"existing"}), "play"
        )
        verify_release_apk.verify_packaged_host_tools(
            self.make_apk({"lib/x86_64/libpystdlib.so": b"x86"}), "sideload"
        )

    def test_rejects_every_new_tool_on_play(self) -> None:
        for lib in self.library_names:
            for prefix in (self.prefix, "lib/x86_64/", "assets/tools/"):
                with self.subTest(lib=lib, prefix=prefix):
                    apk = self.make_apk({prefix + lib: self.executable()})
                    with self.assertRaisesRegex(verify_release_apk.VerificationError, "play"):
                        verify_release_apk.verify_packaged_host_tools(apk, "play")

    def test_rejects_missing_wrong_arch_unaligned_wx_and_misplaced_tools(self) -> None:
        filename = self.prefix + "libnxtoolshim.so"
        entries = self.tools()
        missing = {name: data for name, data in entries.items() if name != filename}
        cases = (
            (missing, "缺少 libnxtoolshim"),
            (entries | {filename: self.executable(machine=62)}, "架构"),
            (entries | {filename: self.executable(align=4096)}, "16 KiB"),
            (entries | {filename: self.executable(align=24000)}, "16 KiB"),
            (entries | {filename: self.executable(flags=7)}, r"W\+X"),
            (entries | {filename: self.executable(entry=0)}, "入口"),
            (entries | {filename: self.executable(shim=False)}, "解释器"),
            (entries | {self.prefix + "libnxgit.so": self.executable()}, "缺少 Android ELF 解释器"),
            (entries | {filename: b"\x7fELF"}, "ELF64"),
            (entries | {"lib/x86_64/libnxgit.so": self.executable()}, "路径"),
        )
        for contents, message in cases:
            with self.subTest(message=message):
                with self.assertRaisesRegex(verify_release_apk.VerificationError, message):
                    verify_release_apk.verify_packaged_host_tools(self.make_tools_apk(contents), "sideload")
        with self.assertRaisesRegex(verify_release_apk.VerificationError, "压缩"):
            verify_release_apk.verify_packaged_host_tools(self.make_apk(entries), "sideload")


class ChecksumVerificationTest(ApkFixtureTestCase):
    def test_writes_standard_checksum_with_apk_basename(self) -> None:
        apk = self.make_apk({"AndroidManifest.xml": b"manifest"})
        output = apk.with_name("infinity.apk.sha256")
        digest = verify_release_apk.write_checksum(apk, output)

        self.assertEqual(digest, verify_release_apk.sha256_file(apk))
        self.assertEqual(output.read_text(encoding="utf-8"), f"{digest}  {apk.name}\n")


if __name__ == "__main__":
    unittest.main()
