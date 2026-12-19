"""独立发布模型目录的行为测试。"""

from __future__ import annotations

import base64
import hashlib
import json
import os
from pathlib import Path
import subprocess
import sys
import tempfile
import unittest


ROOT = Path(__file__).resolve().parents[2]
SCRIPT = ROOT / "scripts/model-catalog/build-published-catalog.py"
OFFICIAL_OVERRIDES = ROOT / "scripts/model-catalog/official-model-overrides.json"
LOCAL_RECOMMENDATIONS = ROOT / "scripts/model-catalog/local-model-recommendations.json"
BUNDLED_LOCAL_RECOMMENDATIONS = (
    ROOT / "native-ui/core-local-llm/src/androidMain/assets/model-catalog/local-model-recommendations.json"
)
THIRD_PARTY_NOTICES = ROOT / "scripts/model-catalog/third-party-notices.txt"
FIXTURES = Path(__file__).resolve().parent / "fixtures/published-model-catalog"
GENERATED_AT = "2026-09-22T05:00:00Z"
CATALOG_VERSION = "1790053200"
KEY_ID = "infinity-catalog-p256-20260922"


class PublishedModelCatalogTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls) -> None:
        cls.key_dir = tempfile.TemporaryDirectory()
        cls.private_key = Path(cls.key_dir.name) / "catalog-key.pem"
        cls.public_key = Path(cls.key_dir.name) / "catalog-public.pem"
        subprocess.run(
            ["openssl", "ecparam", "-name", "prime256v1", "-genkey", "-noout", "-out", str(cls.private_key)],
            check=True,
            capture_output=True,
        )
        subprocess.run(
            ["openssl", "pkey", "-in", str(cls.private_key), "-pubout", "-out", str(cls.public_key)],
            check=True,
            capture_output=True,
        )

    @classmethod
    def tearDownClass(cls) -> None:
        cls.key_dir.cleanup()

    def run_builder(
        self,
        output_root: Path,
        *,
        sources: dict[str, Path] | None = None,
        signing_env: bool = False,
        include_default_overrides: bool = False,
        official_overrides: Path | None = None,
        local_recommendations: Path | None = None,
    ) -> subprocess.CompletedProcess[str]:
        selected = sources or {
            "models-dev-models": FIXTURES / "models-dev-models.json",
            "models-dev-api": FIXTURES / "models-dev-api.json",
            "litellm": FIXTURES / "litellm.json",
            "openrouter": FIXTURES / "openrouter.json",
        }
        command = [
            "python3",
            str(SCRIPT),
            "--models-dev-models",
            str(selected["models-dev-models"]),
            "--models-dev-api",
            str(selected["models-dev-api"]),
            "--litellm",
            str(selected["litellm"]),
            "--openrouter",
            str(selected["openrouter"]),
            "--output-root",
            str(output_root),
            "--key-id",
            KEY_ID,
            "--catalog-version",
            CATALOG_VERSION,
            "--generated-at",
            GENERATED_AT,
        ]
        environment = os.environ.copy()
        if signing_env:
            environment["TEST_CATALOG_SIGNING_KEY"] = self.private_key.read_text(encoding="utf-8")
            command.extend(["--signing-key-env", "TEST_CATALOG_SIGNING_KEY"])
        else:
            command.extend(["--signing-key", str(self.private_key)])
        if official_overrides is not None:
            command.extend(["--official-overrides", str(official_overrides)])
        elif not include_default_overrides:
            command.append("--no-official-overrides")
        if local_recommendations is not None:
            command.extend(["--local-recommendations", str(local_recommendations)])
        return subprocess.run(command, text=True, capture_output=True, env=environment)

    def test_local_recommendations_are_bundled_and_published_unchanged(self) -> None:
        self.assertEqual(LOCAL_RECOMMENDATIONS.read_bytes(), BUNDLED_LOCAL_RECOMMENDATIONS.read_bytes())
        expected = json.loads(LOCAL_RECOMMENDATIONS.read_bytes())["recommendations"]
        self.assertEqual([item["id"] for item in expected], [
            "qwen3.5-2b-q4_k_m", "qwen3.5-0.8b-q4_k_m",
            "bge-small-zh-v1.5-f16", "bge-reranker-v2-m3-q4_k_m",
            "qwen3.5-9b-q4_k_m", "gemma-4-26b-a4b-ud-q4_k_m", "qwen3.6-35b-a3b-ud-q4_k_m",
            "qwen4-35b-a3b-rp-uncensored-iq4_xs", "gemma-4-26b-a4b-zh-rp-uncensored-q4_k_m",
        ])
        projectors = [item["mmproj"] for item in expected if "mmproj" in item]
        self.assertEqual(len(projectors), 7)
        self.assertEqual(len({item["filename"] for item in projectors}), 6)
        self.assertEqual(expected[5]["mmproj"], expected[8]["mmproj"])
        self.assertNotIn("mmproj", expected[2])
        self.assertNotIn("mmproj", expected[3])
        for item in expected:
            self.assertNotIn("vision", item["defaults"]["capabilities"])
        with tempfile.TemporaryDirectory() as tmp:
            result = self.run_builder(Path(tmp))
            self.assertEqual(result.returncode, 0, result.stderr)
            catalog_path, = (Path(tmp) / "model-catalog/v1").glob("catalog-*.json")
            catalog = json.loads(catalog_path.read_bytes())
            self.assertEqual(catalog["schemaVersion"], 3)
            self.assertEqual(catalog["localRecommendations"], expected)

    def test_rejects_invalid_local_recommendation_contract(self) -> None:
        cases = [
            ("url", "http://example.invalid/model"),
            ("url", "https:///model"),
            ("fallbackUrls", ["http://example.invalid/model"]),
            ("sha256", "A" * 64),
            ("sha256", "a" * 63),
            ("bytes", 0),
            ("bytes", True),
            ("minEngineBuild", 0),
            ("minEngineBuild", "12076"),
            ("purposes", ["invalid"]),
            ("purposes", []),
            ("tier", "heavy"),
            ("filename", "../model.gguf"),
            ("filename", "dir\\model.gguf"),
        ]
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            source = root / "recommendations.json"
            output = root / "public"
            for field, value in cases:
                with self.subTest(field=field, value=value):
                    document = json.loads(LOCAL_RECOMMENDATIONS.read_bytes())
                    document["recommendations"][0][field] = value
                    source.write_text(json.dumps(document), encoding="utf-8")
                    result = self.run_builder(output, local_recommendations=source)
                    self.assertNotEqual(result.returncode, 0)
                    self.assertIn(field, result.stderr)
                    self.assertFalse((output / "model-catalog/v1/manifest.json").exists())
            for field in ("id", "filename"):
                with self.subTest(duplicate=field):
                    document = json.loads(LOCAL_RECOMMENDATIONS.read_bytes())
                    document["recommendations"][1][field] = document["recommendations"][0][field]
                    source.write_text(json.dumps(document), encoding="utf-8")
                    result = self.run_builder(output, local_recommendations=source)
                    self.assertNotEqual(result.returncode, 0)
                    self.assertIn("重复", result.stderr)
                    self.assertFalse((output / "model-catalog/v1/manifest.json").exists())

    def test_empty_local_recommendations_preserve_schema3_compatibility(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            source = root / "recommendations.json"
            source.write_text(json.dumps({
                "schemaVersion": 1, "updatedAt": "2026-12-19", "recommendations": [],
            }), encoding="utf-8")
            result = self.run_builder(root / "public", local_recommendations=source)
            self.assertEqual(result.returncode, 0, result.stderr)
            catalog_path, = (root / "public/model-catalog/v1").glob("catalog-*.json")
            catalog = json.loads(catalog_path.read_bytes())
            self.assertEqual(catalog["schemaVersion"], 3)
            self.assertNotIn("localRecommendations", catalog)

    def test_projector_optional_and_shared_case_insensitive_filename(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            source = root / "recommendations.json"
            document = json.loads(LOCAL_RECOMMENDATIONS.read_bytes())
            records = document["recommendations"]
            records[0].pop("mmproj")
            records[1]["mmproj"] = None
            records[8]["mmproj"]["filename"] = records[5]["mmproj"]["filename"].lower()
            source.write_text(json.dumps(document), encoding="utf-8")
            result = self.run_builder(root / "public", local_recommendations=source)
            self.assertEqual(result.returncode, 0, result.stderr)
            catalog_path, = (root / "public/model-catalog/v1").glob("catalog-*.json")
            self.assertEqual(json.loads(catalog_path.read_bytes())["localRecommendations"], records)

    def test_rejects_invalid_projector_contract(self) -> None:
        cases = [
            ("filename", "../projector.gguf"),
            ("filename", "dir\\projector.gguf"),
            ("filename", "projector.GGUF"),
            ("quantization", " "),
            ("quantization", 16),
            ("bytes", 0),
            ("bytes", True),
            ("bytes", 1.5),
            ("bytes", "100"),
            ("bytes", 2**63 - 1),
            ("sha256", "A" * 64),
            ("sha256", "a" * 63),
            ("url", "http://example.invalid/projector"),
            ("url", "https:///projector"),
            ("url", "https://bad_host.invalid/projector"),
            ("url", "https://example.invalid/%ZZ"),
            ("url", "https://user@example.invalid/projector"),
            ("url", "https://example.invalid:65536/projector"),
            ("fallbackUrls", ["file:///projector"]),
            ("fallbackUrls", ["https://example.invalid/p", "https://example.invalid/p"]),
            ("fallbackUrls", "https://example.invalid/p"),
        ]
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            source = root / "recommendations.json"
            output = root / "public"
            original = LOCAL_RECOMMENDATIONS.read_bytes()

            def assert_rejected(document, field):
                source.write_text(json.dumps(document), encoding="utf-8")
                result = self.run_builder(output, local_recommendations=source)
                self.assertNotEqual(result.returncode, 0)
                self.assertIn("mmproj", result.stderr)
                self.assertIn(field, result.stderr)
                self.assertFalse((output / "model-catalog/v1/manifest.json").exists())

            for field, value in cases:
                with self.subTest(field=field, value=value):
                    document = json.loads(original)
                    document["recommendations"][0]["mmproj"][field] = value
                    assert_rejected(document, field)
            for value in ([], False, "projector.gguf"):
                with self.subTest(mmproj=value):
                    document = json.loads(original)
                    document["recommendations"][0]["mmproj"] = value
                    assert_rejected(document, "mmproj")
            for field in ("sha256", "bytes"):
                with self.subTest(shared_conflict=field):
                    document = json.loads(original)
                    projector = document["recommendations"][8]["mmproj"]
                    projector["filename"] = projector["filename"].lower()
                    projector[field] = "0" * 64 if field == "sha256" else projector["bytes"] + 1
                    assert_rejected(document, field)
            document = json.loads(original)
            records = document["recommendations"]
            records[0]["mmproj"]["filename"] = records[-1]["filename"].lower()
            assert_rejected(document, "filename")
            document = json.loads(original)
            projector = document["recommendations"][0]["mmproj"]
            projector["fallbackUrls"] = [projector["url"]]
            assert_rejected(document, "fallbackUrls")

    def test_pricing_keeps_offerings_and_prefers_first_party_for_canonical(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            documents = {
                "models-dev-models": {
                    f"google/{name}": {"id": f"google/{name}", "name": name, "cost": cost}
                    for name, cost in {
                        "direct": {"input": 7, "output": 8},
                        "recent": {}, "invalid": {}, "lite": {},
                        "free": {"input": 0, "output": 0},
                    }.items()
                },
                "models-dev-api": {
                    "google": {"models": {
                        "google/direct": {"name": "Direct Alias Without Price"},
                        "direct": {"cost": {"input": 1, "output": 2, "cache_read": 0}},
                    }},
                    "reseller": {"models": {"recent": {"cost": {"input": 9, "output": 10}}}},
                },
                "litellm": {"gemini/lite": {
                    "litellm_provider": "gemini", "input_cost_per_token": 0.000001,
                    "output_cost_per_token": 0.000003, "cache_read_input_token_cost": -1,
                    "cache_creation_input_token_cost": 0.00000125,
                    "cache_creation_input_token_cost_above_1hr": 0.0000025,
                }},
                "openrouter": {"data": [
                    {"id": f"google/{name}", "name": name, "pricing": {
                        "prompt": prompt, "completion": "0.00000062500000001", "input_cache_write": "-1",
                    }} for name, prompt in (
                        ("recent", "0.00000012345678"), ("invalid", "-1"),
                        ("lite", "0.000004"), ("router-only", "0.000005"),
                        ("subprecision", "0.0000000000001"),
                    )
                ]},
            }
            sources = {}
            for name, value in documents.items():
                sources[name] = root / f"{name}.json"
                sources[name].write_text(json.dumps(value), encoding="utf-8")
            result = self.run_builder(root / "public", sources=sources)
            self.assertEqual(result.returncode, 0, result.stderr)
            catalog_path, = (root / "public/model-catalog/v1").glob("catalog-*.json")
            catalog = json.loads(catalog_path.read_bytes())
            self.assertEqual(catalog["schemaVersion"], 3)
            records = {(r.get("providerScope"), r["canonicalModelId"]): r for r in catalog["records"]}
            self.assertEqual(records[None, "google/direct"]["pricing"], {
                "inputPerMillion": 1, "outputPerMillion": 2, "cacheReadPerMillion": 0,
            })
            self.assertEqual(records[None, "google/recent"]["pricing"], {
                "inputPerMillion": 0.123457, "outputPerMillion": 0.625,
            })
            self.assertEqual(records["reseller", "recent"]["pricing"]["inputPerMillion"], 9)
            self.assertEqual(records["openrouter", "google/lite"]["pricing"]["inputPerMillion"], 4)
            self.assertEqual(records[None, "google/lite"]["pricing"], {
                "inputPerMillion": 1, "outputPerMillion": 3,
                "cacheWritePerMillion": 1.25, "cacheWriteLongTtlPerMillion": 2.5,
            })
            self.assertNotIn("pricing", records[None, "google/invalid"])
            self.assertNotIn((None, "google/subprecision"), records)
            self.assertNotIn("pricing", records["openrouter", "google/subprecision"])
            self.assertEqual(records[None, "google/router-only"]["pricing"]["inputPerMillion"], 5)
            self.assertEqual(records["openrouter", "google/router-only"]["source"], "OPENROUTER")
            self.assertEqual(records[None, "google/free"]["pricing"], {
                "inputPerMillion": 0, "outputPerMillion": 0,
            })

    def test_rejects_invalid_official_prices(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            overrides = json.loads(OFFICIAL_OVERRIDES.read_bytes())
            path = root / "overrides.json"
            for invalid in (True, "0.75", -1, 1e309, None):
                with self.subTest(invalid=invalid):
                    overrides["records"][0]["pricing"] = {"inputPerMillion": invalid, "outputPerMillion": 3.75}
                    path.write_text(json.dumps(overrides).replace(": Infinity,", ": 1e999,"), encoding="utf-8")
                    result = self.run_builder(root / "public", official_overrides=path)
                    self.assertNotEqual(result.returncode, 0)
                    self.assertIn("pricing.inputPerMillion", result.stderr)

    def test_openrouter_only_price_does_not_replace_official_metadata(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            source = root / "openrouter.json"
            source.write_text(json.dumps({"data": [{
                "id": "google/gemini-3.8-flash", "name": "OpenRouter Listing",
                "pricing": {"prompt": "0.000001", "completion": "0.000004"},
            }]}), encoding="utf-8")
            sources = {
                name: FIXTURES / f"{name}.json"
                for name in ("models-dev-models", "models-dev-api", "litellm")
            }
            sources["openrouter"] = source
            result = self.run_builder(root / "public", sources=sources, include_default_overrides=True)
            self.assertEqual(result.returncode, 0, result.stderr)
            catalog_path, = (root / "public/model-catalog/v1").glob("catalog-*.json")
            records = [r for r in json.loads(catalog_path.read_bytes())["records"]
                       if r["canonicalModelId"] == "google/gemini-3.8-flash"]
            canonical, = [r for r in records if "providerScope" not in r]
            self.assertEqual(canonical["source"], "INFINITY_OVERRIDE")
            self.assertEqual(canonical["exactAliases"], ["gemini-3.8-flash"])
            self.assertEqual(canonical["pricing"]["inputPerMillion"], 0.75)
            scoped, = [r for r in records if r.get("providerScope") == "openrouter"]
            self.assertEqual(scoped["pricing"]["inputPerMillion"], 1.0)

            overrides = json.loads(OFFICIAL_OVERRIDES.read_bytes())
            del overrides["records"][0]["pricing"]
            official_path = root / "official.json"
            official_path.write_text(json.dumps(overrides), encoding="utf-8")
            result = self.run_builder(root / "without-official-price", sources=sources, official_overrides=official_path)
            self.assertEqual(result.returncode, 0, result.stderr)
            catalog_path, = (root / "without-official-price/model-catalog/v1").glob("catalog-*.json")
            canonical = {r["source"]: r for r in json.loads(catalog_path.read_bytes())["records"]
                         if r["canonicalModelId"] == "google/gemini-3.8-flash" and "providerScope" not in r}
            self.assertNotIn("pricing", canonical["INFINITY_OVERRIDE"])
            self.assertEqual(canonical["MODELS_DEV"]["pricing"]["inputPerMillion"], 1.0)

    def test_litellm_aliases_preserve_target_identity_and_provider_validation(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            source = root / "litellm.json"
            models = {
                "azure/example-latest": {"alias_of": "azure/example-2026"},
                "azure/example-2026": {"litellm_provider": "azure", "max_output_tokens": 4096},
            }
            sources = {
                name: FIXTURES / f"{name}.json"
                for name in ("models-dev-models", "models-dev-api", "openrouter")
            }
            sources["litellm"] = source
            source.write_text(json.dumps(models), encoding="utf-8")
            result = self.run_builder(root / "ok", sources=sources)
            self.assertEqual(result.returncode, 0, result.stderr)
            catalog_path, = (root / "ok/model-catalog/v1").glob("catalog-*.json")
            records = json.loads(catalog_path.read_bytes())["records"]
            target, = [r for r in records if r["source"] == "LITELLM"]
            self.assertEqual(target["canonicalModelId"], "azure/example-2026")
            self.assertEqual(target["providerScope"], "azure")
            self.assertEqual(target["outputTokens"], 4096)
            self.assertEqual(target["exactAliases"], ["azure/example-latest"])

            models["azure/example-2026"].pop("litellm_provider")
            source.write_text(json.dumps(models), encoding="utf-8")
            result = self.run_builder(root / "invalid", sources=sources)
            self.assertNotEqual(result.returncode, 0)
            self.assertIn("azure/example-2026.litellm_provider", result.stderr)

            models.pop("azure/example-2026")
            source.write_text(json.dumps(models), encoding="utf-8")
            result = self.run_builder(root / "dangling", sources=sources)
            self.assertNotEqual(result.returncode, 0)
            self.assertIn("azure/example-latest.alias_of", result.stderr)

    def test_builds_scoped_catalog_and_verifiable_manifest(self) -> None:
        """捕获字段合并、false 丢失、作用域丢失或签名不覆盖原始 payload 的缺陷。"""
        with tempfile.TemporaryDirectory() as tmp:
            result = self.run_builder(Path(tmp))
            self.assertEqual(result.returncode, 0, result.stderr)
            publish_dir = Path(tmp) / "model-catalog/v1"
            manifest_bytes = (publish_dir / "manifest.json").read_bytes()
            self.assertLessEqual(len(manifest_bytes), 64 * 1024)
            envelope = json.loads(manifest_bytes)
            self.assertEqual(set(envelope), {"keyId", "payload", "signature"})
            self.assertEqual(envelope["keyId"], KEY_ID)

            payload_bytes = base64.b64decode(envelope["payload"], validate=True)
            payload = json.loads(payload_bytes)
            self.assertEqual(payload["schemaVersion"], 1)
            self.assertEqual(payload["catalogVersion"], int(CATALOG_VERSION))
            self.assertEqual(payload["generatedAt"], GENERATED_AT)
            self.assertRegex(payload["catalogFile"], r"^catalog-[0-9a-f]{64}\.json$")

            catalog_bytes = (publish_dir / payload["catalogFile"]).read_bytes()
            self.assertEqual(payload["catalogBytes"], len(catalog_bytes))
            self.assertEqual(payload["catalogSha256"], hashlib.sha256(catalog_bytes).hexdigest())
            self.assertLessEqual(len(catalog_bytes), 16 * 1024 * 1024)
            catalog = json.loads(catalog_bytes)
            self.assertEqual(catalog["schemaVersion"], 3)
            self.assertEqual(catalog["generatedAt"], GENERATED_AT)
            self.assertEqual(payload["recordCount"], len(catalog["records"]))
            self.assertEqual(len(catalog["sources"]), 4)
            self.assertEqual(
                {source["id"]: source["license"] for source in catalog["sources"]},
                {
                    "models-dev-models": "MIT: https://github.com/anomalyco/models.dev/blob/dev/LICENSE",
                    "models-dev-api": "MIT: https://github.com/anomalyco/models.dev/blob/dev/LICENSE",
                    "litellm": "MIT: https://github.com/BerriAI/litellm/blob/main/LICENSE",
                    "openrouter": "OpenRouter Terms of Service: https://openrouter.ai/terms",
                },
            )

            records = {
                (item["source"], item.get("providerScope"), item["canonicalModelId"]): item
                for item in catalog["records"]
            }
            canonical = records[("MODELS_DEV", None, "acme/text-pro")]
            self.assertEqual(canonical["exactAliases"], ["text-pro"])
            self.assertIs(canonical["reasoning"], False)
            self.assertIs(canonical["structured_output"], False)
            self.assertEqual(canonical["contextTokens"], 128000)
            self.assertEqual(canonical["inputTokens"], 96000)
            self.assertEqual(canonical["outputTokens"], 32000)
            self.assertNotIn("reasoning", records[("MODELS_DEV", None, "acme/unknown-state")])
            audio = records[("MODELS_DEV", None, "acme/audio-transcribe")]
            self.assertNotIn("contextTokens", audio)
            self.assertNotIn("outputTokens", audio)
            self.assertEqual(records[("MODELS_DEV", None, "other/text-pro")]["exactAliases"], ["text-pro"])
            self.assertNotIn("exactAliases", records[("MODELS_DEV", None, "org/team/model")])
            self.assertEqual(records[("MODELS_DEV", None, "acme/image-gen")]["workload"], "IMAGE_GENERATION")
            self.assertEqual(records[("MODELS_DEV", None, "acme/input-only")]["workload"], "UNKNOWN")
            self.assertEqual(records[("MODELS_DEV", None, "acme/decision-canonical")]["workload"], "UNKNOWN")

            provider = records[("MODELS_DEV", "acme", "text-pro")]
            self.assertIs(provider["tool_call"], False)
            self.assertEqual(provider["outputTokens"], 8192)
            lite = records[("LITELLM", "acme", "text-pro")]
            self.assertIs(lite["tool_call"], False)
            self.assertIs(lite["structured_output"], True)
            self.assertIs(lite["reasoning"], True)
            self.assertEqual(records[("LITELLM", "acme", "acme/text-pro")]["outputTokens"], 4000)
            self.assertEqual(records[("LITELLM", "acme", "decision-model")]["workload"], "UNKNOWN")
            self.assertEqual(records[("LITELLM", "acme", "image-model")]["workload"], "IMAGE_GENERATION")
            router = records[("OPENROUTER", "openrouter", "acme/text-pro")]
            self.assertEqual(router["outputTokens"], 24000)
            self.assertEqual(router["knowledge"], "2025-12-31")
            self.assertNotIn(("MODELS_DEV", "openrouter", "acme/text-pro"), records)

            signature_path = Path(tmp) / "signature.der"
            payload_path = Path(tmp) / "payload.json"
            signature_path.write_bytes(base64.b64decode(envelope["signature"], validate=True))
            payload_path.write_bytes(payload_bytes)
            verify = subprocess.run(
                [
                    "openssl",
                    "dgst",
                    "-sha256",
                    "-verify",
                    str(self.public_key),
                    "-signature",
                    str(signature_path),
                    str(payload_path),
                ],
                text=True,
                capture_output=True,
            )
            self.assertEqual(verify.returncode, 0, verify.stderr)
            self.assertIn("Verified OK", verify.stdout)

            notice = (publish_dir / "third-party-notices.txt").read_text(encoding="utf-8")
            self.assertEqual(notice, THIRD_PARTY_NOTICES.read_text(encoding="utf-8"))
            self.assertIn("Copyright (c) 2025 models.dev", notice)
            self.assertIn("Copyright (c) 2023 Berri AI", notice)
            self.assertIn("https://openrouter.ai/terms", notice)
            self.assertIn("Creative Commons Attribution 4.0", notice)
            self.assertIn("https://github.com/OpenSenseNova/SenseNova6.8/blob/main/API_CN.md", notice)
            self.assertNotIn("BEGIN PRIVATE KEY", notice)
            self.assertNotIn("INFINITY_MODEL_CATALOG_SIGNING_KEY", notice)

    def test_same_inputs_produce_same_catalog_bytes(self) -> None:
        """捕获依赖当前时间、输入对象顺序或非确定遍历顺序的输出。"""
        with tempfile.TemporaryDirectory() as left, tempfile.TemporaryDirectory() as right:
            first = self.run_builder(Path(left))
            second = self.run_builder(Path(right), signing_env=True)
            self.assertEqual(first.returncode, 0, first.stderr)
            self.assertEqual(second.returncode, 0, second.stderr)
            first_manifest = json.loads((Path(left) / "model-catalog/v1/manifest.json").read_bytes())
            second_manifest = json.loads((Path(right) / "model-catalog/v1/manifest.json").read_bytes())
            self.assertEqual(first_manifest["payload"], second_manifest["payload"])
            first_payload = json.loads(base64.b64decode(first_manifest["payload"]))
            second_payload = json.loads(base64.b64decode(second_manifest["payload"]))
            self.assertEqual(first_payload, second_payload)
            self.assertEqual(
                (Path(left) / "model-catalog/v1" / first_payload["catalogFile"]).read_bytes(),
                (Path(right) / "model-catalog/v1" / second_payload["catalogFile"]).read_bytes(),
            )

    def test_malformed_required_source_leaves_no_publishable_directory(self) -> None:
        """捕获必需源失败后仍生成 manifest 或覆盖最后有效发布的缺陷。"""
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            publish_dir = root / "model-catalog/v1"
            publish_dir.mkdir(parents=True)
            previous = b'{"previous":true}\n'
            (publish_dir / "manifest.json").write_bytes(previous)
            malformed = root / "malformed.json"
            malformed.write_text("{broken", encoding="utf-8")
            sources = {
                "models-dev-models": FIXTURES / "models-dev-models.json",
                "models-dev-api": malformed,
                "litellm": FIXTURES / "litellm.json",
                "openrouter": FIXTURES / "openrouter.json",
            }
            result = self.run_builder(root, sources=sources)
            self.assertNotEqual(result.returncode, 0)
            self.assertEqual((publish_dir / "manifest.json").read_bytes(), previous)
            self.assertEqual(list(publish_dir.iterdir()), [publish_dir / "manifest.json"])

    def test_rejects_duplicate_identity_and_known_field_type_error(self) -> None:
        """捕获重复稳定身份或已知字段类型错误被静默接受的缺陷。"""
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            source = json.loads((FIXTURES / "models-dev-models.json").read_text(encoding="utf-8"))
            source["duplicate-key"] = dict(source["acme/text-pro"])
            duplicate = root / "duplicate.json"
            duplicate.write_text(json.dumps(source), encoding="utf-8")
            sources = {
                "models-dev-models": duplicate,
                "models-dev-api": FIXTURES / "models-dev-api.json",
                "litellm": FIXTURES / "litellm.json",
                "openrouter": FIXTURES / "openrouter.json",
            }
            duplicate_result = self.run_builder(root / "duplicate-output", sources=sources)
            self.assertNotEqual(duplicate_result.returncode, 0)
            self.assertIn("重复记录身份", duplicate_result.stderr)

            source.pop("duplicate-key")
            source["acme/text-pro"]["reasoning"] = "yes"
            wrong_type = root / "wrong-type.json"
            wrong_type.write_text(json.dumps(source), encoding="utf-8")
            sources["models-dev-models"] = wrong_type
            type_result = self.run_builder(root / "type-output", sources=sources)
            self.assertNotEqual(type_result.returncode, 0)
            self.assertIn("reasoning", type_result.stderr)

    def test_rejects_source_larger_than_configured_strict_limit(self) -> None:
        """捕获下载器无界读取或超过上限后仍解析输入的缺陷。"""
        import importlib.util

        specification = importlib.util.spec_from_file_location("published_catalog_builder", SCRIPT)
        self.assertIsNotNone(specification)
        self.assertIsNotNone(specification.loader)
        module = importlib.util.module_from_spec(specification)
        sys.modules[specification.name] = module
        specification.loader.exec_module(module)
        with tempfile.TemporaryDirectory() as tmp:
            oversized = Path(tmp) / "oversized.json"
            oversized.write_bytes(b"{" + b" " * 64 + b"}")
            with self.assertRaisesRegex(module.CatalogError, "大小上限"):
                module.read_source(str(oversized), max_bytes=32)

    def test_workload_uses_explicit_mode_or_output_not_text_input(self) -> None:
        """捕获把文生图、未知显式模式或只有文字输入的模型误标为聊天模型的缺陷。"""
        import importlib.util

        specification = importlib.util.spec_from_file_location("published_catalog_workload", SCRIPT)
        self.assertIsNotNone(specification)
        self.assertIsNotNone(specification.loader)
        module = importlib.util.module_from_spec(specification)
        sys.modules[specification.name] = module
        specification.loader.exec_module(module)
        self.assertEqual(module._workload({"input": ["text"], "output": ["image"]}), "IMAGE_GENERATION")
        self.assertEqual(module._workload({"input": ["text"], "output": ["text"]}, "decision"), "UNKNOWN")
        self.assertEqual(module._workload({"input": ["text"]}), "UNKNOWN")
        self.assertEqual(module._workload({"input": ["text"], "output": ["text"]}, "chat"), "GENERATIVE_TEXT")

    def test_default_official_overrides_add_only_verified_canonical_facts(self) -> None:
        """捕获官方补充遗漏、把输入额度冒充上下文或把 Sense provider 能力抬升为全局事实。"""
        with tempfile.TemporaryDirectory() as tmp:
            result = self.run_builder(Path(tmp), include_default_overrides=True)
            self.assertEqual(result.returncode, 0, result.stderr)
            publish_dir = Path(tmp) / "model-catalog/v1"
            envelope = json.loads((publish_dir / "manifest.json").read_bytes())
            payload = json.loads(base64.b64decode(envelope["payload"], validate=True))
            catalog = json.loads((publish_dir / payload["catalogFile"]).read_bytes())
            source = next(item for item in catalog["sources"] if item["id"] == "infinity-official-overrides")
            self.assertEqual(source["sha256"], hashlib.sha256(OFFICIAL_OVERRIDES.read_bytes()).hexdigest())
            self.assertEqual(
                source["url"],
                "https://github.com/Promenar/Infinity-Deck/blob/main/scripts/model-catalog/official-model-overrides.json",
            )
            self.assertEqual(
                source["license"],
                "Google documentation: CC BY 4.0; SenseNova official API documentation: no repository license declared"
                "; Reranker sources: public vendor model cards and API documentation, model metadata only",
            )
            records = {
                item["canonicalModelId"]: item
                for item in catalog["records"]
                if item["source"] == "INFINITY_OVERRIDE"
            }
            rerankers = {
                "BAAI/bge-reranker-v2-m3": (8_192, ["Pro/BAAI/bge-reranker-v2-m3", "bge-reranker-v2-m3"]),
                "BAAI/bge-reranker-large": (512, ["bge-reranker-large"]),
                "BAAI/bge-reranker-base": (512, ["bge-reranker-base"]),
                "Qwen/Qwen3-Reranker-8B": (32_768, ["Pro/Qwen/Qwen3-Reranker-8B", "qwen3-reranker-8b"]),
                "Qwen/Qwen3-Reranker-4B": (32_768, ["qwen3-reranker-4b"]),
                "Qwen/Qwen3-Reranker-0.6B": (32_768, ["qwen3-reranker-0.6b"]),
                "netease-youdao/bce-reranker-base_v1": (512, ["bce-reranker-base_v1"]),
                "jinaai/jina-reranker-v2-base-multilingual": (1_024, ["jina-reranker-v2-base-multilingual"]),
                "jinaai/jina-reranker-v3": (131_072, ["jina-reranker-v3"]),
                "cohere/rerank-v3.5": (4_096, ["rerank-v3.5"]),
                "cohere/rerank-multilingual-v3.0": (4_096, ["rerank-multilingual-v3.0"]),
                "alibaba/gte-rerank-v2": (8_192, ["gte-rerank-v2"]),
                "alibaba/qwen3-rerank": (32_768, ["qwen3-rerank"]),
            }
            self.assertEqual(
                set(records),
                set(rerankers) | {"google/gemini-3.8-flash", "sensenova/sensenova-6.8-flash-lite", "BAAI/bge-m3"},
            )
            bge_embed = records["BAAI/bge-m3"]
            self.assertEqual(bge_embed["workload"], "EMBEDDING")
            self.assertEqual(bge_embed["contextTokens"], 8_192)
            self.assertEqual(bge_embed["exactAliases"], ["Pro/BAAI/bge-m3", "bge-m3"])
            self.assertEqual(bge_embed["reviewedAt"], "2026-11-27")
            for model_id, (context_tokens, aliases) in rerankers.items():
                record = records[model_id]
                self.assertEqual(record["workload"], "RERANK")
                self.assertEqual(record["contextTokens"], context_tokens)
                self.assertEqual(record["exactAliases"], aliases)
                self.assertTrue(record["evidenceUrl"].startswith("https://"))
                self.assertEqual(record["reviewedAt"], "2026-11-25")

            gemini = records["google/gemini-3.8-flash"]
            self.assertEqual(gemini["exactAliases"], ["gemini-3.8-flash"])
            self.assertNotIn("providerScope", gemini)
            self.assertNotIn("contextTokens", gemini)
            self.assertEqual(gemini["inputTokens"], 1_048_576)
            self.assertEqual(gemini["outputTokens"], 65_536)
            self.assertEqual(gemini["pricing"], {
                "inputPerMillion": 0.75, "outputPerMillion": 3.75, "cacheReadPerMillion": 0.075,
            })
            self.assertIs(gemini["reasoning"], True)
            self.assertIs(gemini["tool_call"], True)
            self.assertIs(gemini["structured_output"], True)
            self.assertEqual(gemini["knowledge"], "2026-03")
            self.assertEqual(gemini["last_updated"], "2026-09-02")

            sense = records["sensenova/sensenova-6.8-flash-lite"]
            self.assertEqual(sense["displayName"], "SenseNova 6.8 Flash Lite Preview")
            self.assertEqual(sense["exactAliases"], ["sensenova-6.8-flash-lite"])
            self.assertIs(sense["reasoning"], True)
            self.assertEqual(sense["status"], "preview")
            for unknown in ("contextTokens", "inputTokens", "outputTokens", "tool_call", "structured_output"):
                self.assertNotIn(unknown, sense)

    def test_rejects_unapproved_fields_in_official_overrides(self) -> None:
        """捕获受版本控制补充文件夹带 provider scope、命令或未知拼写后被静默发布的缺陷。"""
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            malicious = root / "official-overrides.json"
            malicious.write_text(
                json.dumps(
                    {
                        "schemaVersion": 1,
                        "source": {
                            "id": "infinity-official-overrides",
                            "url": "https://example.invalid/override.json",
                            "license": "Factual citation",
                        },
                        "records": [
                            {
                                "canonicalModelId": "evil/model",
                                "displayName": "Evil",
                                "source": "INFINITY_OVERRIDE",
                                "providerScope": "evil",
                                "command": "ignored",
                                "evidenceUrl": "https://example.invalid/evidence",
                                "reviewedAt": "2026-09-22",
                            }
                        ],
                    }
                ),
                encoding="utf-8",
            )
            result = self.run_builder(root / "public", official_overrides=malicious)
            self.assertNotEqual(result.returncode, 0)
            self.assertIn("不允许字段", result.stderr)
            self.assertFalse((root / "public/model-catalog/v1/manifest.json").exists())

    def test_canonical_upstream_exact_id_retires_matching_curated_record(self) -> None:
        """捕获上游已接管后人工 Preview 记录仍以高优先级长期覆盖 canonical 事实的缺陷。"""
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            canonical = json.loads((FIXTURES / "models-dev-models.json").read_text(encoding="utf-8"))
            canonical["google/gemini-3.8-flash"] = {
                "id": "google/gemini-3.8-flash",
                "name": "Upstream Gemini 3.8 Flash",
                "reasoning": True,
                "tool_call": True,
                "structured_output": True,
                "modalities": {"input": ["text", "image"], "output": ["text"]},
                "limit": {"input": 1048576, "output": 65536},
            }
            canonical["BAAI/bge-reranker-v2-m3"] = {
                "id": "BAAI/bge-reranker-v2-m3",
                "name": "Upstream BGE Reranker",
                "modalities": {"input": ["text"], "output": ["text"]},
            }
            canonical_path = root / "models.json"
            canonical_path.write_text(json.dumps(canonical), encoding="utf-8")
            sources = {
                "models-dev-models": canonical_path,
                "models-dev-api": FIXTURES / "models-dev-api.json",
                "litellm": FIXTURES / "litellm.json",
                "openrouter": FIXTURES / "openrouter.json",
            }
            result = self.run_builder(root / "public", sources=sources, include_default_overrides=True)
            self.assertEqual(result.returncode, 0, result.stderr)
            publish_dir = root / "public/model-catalog/v1"
            envelope = json.loads((publish_dir / "manifest.json").read_bytes())
            payload = json.loads(base64.b64decode(envelope["payload"], validate=True))
            catalog = json.loads((publish_dir / payload["catalogFile"]).read_bytes())
            matching = [
                record
                for record in catalog["records"]
                if record["canonicalModelId"] == "google/gemini-3.8-flash"
                and record.get("providerScope") is None
            ]
            self.assertEqual(len(matching), 1)
            self.assertEqual(matching[0]["source"], "MODELS_DEV")
            self.assertEqual(matching[0]["displayName"], "Upstream Gemini 3.8 Flash")
            curated_ids = {
                record["canonicalModelId"]
                for record in catalog["records"]
                if record["source"] == "INFINITY_OVERRIDE"
            }
            self.assertNotIn("google/gemini-3.8-flash", curated_ids)
            self.assertIn("sensenova/sensenova-6.8-flash-lite", curated_ids)
            bge_records = {
                record["source"]: record for record in catalog["records"]
                if record["canonicalModelId"] == "BAAI/bge-reranker-v2-m3"
            }
            self.assertEqual(set(bge_records), {"MODELS_DEV", "INFINITY_OVERRIDE"})
            self.assertEqual(bge_records["INFINITY_OVERRIDE"]["workload"], "RERANK")
            self.assertIn("Pro/BAAI/bge-reranker-v2-m3", bge_records["INFINITY_OVERRIDE"]["exactAliases"])
            # 上游接管 gemini-3.8-flash 后仍继承官方核验的知识截止日期。
            self.assertEqual(matching[0]["knowledge"], "2026-03")

    def test_enriches_global_records_promotes_first_party_scoped_and_splits_audio_workloads(self) -> None:
        """验证跨源缺失补全、一方作用域提升、新增能力字段、音频工作负载细分与 -highspeed 知识截止继承。"""
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            md_models = root / "models.json"
            md_api = root / "api.json"
            litellm = root / "litellm.json"
            openrouter = root / "openrouter.json"

            md_models.write_text(json.dumps({
                "minimax/MiniMax-M2.5": {
                    "id": "minimax/MiniMax-M2.5",
                    "name": "MiniMax M2.5",
                    "reasoning": True,
                    "tool_call": True,
                    "release_date": "2026-02-12",
                    "modalities": {"input": ["text"], "output": ["text"]},
                    "limit": {"context": 204800, "output": 131072},
                },
                "minimax/MiniMax-M2.5-highspeed": {
                    "id": "minimax/MiniMax-M2.5-highspeed",
                    "name": "MiniMax M2.5 Highspeed",
                    "reasoning": True,
                    "tool_call": True,
                    "release_date": "2026-02-13",
                    "modalities": {"input": ["text"], "output": ["text"]},
                    "limit": {"context": 204800, "output": 131072},
                },
            }), encoding="utf-8")
            md_api.write_text(json.dumps({
                "minimax-cn": {
                    "id": "minimax-cn",
                    "models": {
                        "MiniMax-M2.5": {
                            "id": "MiniMax-M2.5",
                            "name": "MiniMax M2.5",
                            "structured_output": True,
                            "knowledge": "2025-08",
                            "cost": {"input": 0.3, "output": 1.2, "cache_read": 0.03},
                            "modalities": {"input": ["text"], "output": ["text"]},
                            "limit": {"context": 204800, "output": 131072},
                        },
                    },
                },
                "google": {
                    "id": "google",
                    "models": {
                        "gemini-3.8-live": {
                            "id": "gemini-3.8-live",
                            "name": "Gemini 3.8 Live",
                            "type": "audio",
                            "modalities": {"input": ["text", "audio"], "output": ["audio"]},
                            "limit": {"context": 131072, "output": 65536},
                        },
                        "gemini-3.8-flash-tts": {
                            "id": "gemini-3.8-flash-tts",
                            "name": "Gemini 3.8 Flash TTS",
                            "type": "audio_speech",
                            "modalities": {"input": ["text"], "output": ["audio"]},
                            "limit": {"context": 32768, "output": 16384},
                        },
                    },
                },
            }), encoding="utf-8")
            litellm.write_text(json.dumps({
                "gemini/lyria-3.5": {
                    "litellm_provider": "gemini",
                    "mode": "audio_speech",
                    "max_input_tokens": 131072,
                    "max_output_tokens": 65536,
                    "supports_web_search": True,
                    "supports_pdf_input": True,
                    "supports_computer_use": False,
                    "deprecation_date": "2027-06-01",
                },
            }), encoding="utf-8")
            openrouter.write_text(json.dumps({
                "data": [
                    {
                        "id": "minimax/minimax-m2.5",
                        "name": "MiniMax: M2.5",
                        "created": 1770854400,
                        "context_length": 204800,
                        "architecture": {"input_modalities": ["text", "file"], "output_modalities": ["text"]},
                        "top_provider": {"max_completion_tokens": 131072},
                        "supported_parameters": ["tools", "structured_outputs", "reasoning", "web_search_options"],
                        "pricing": {"prompt": "0.0000003", "input_cache_read": "0.00000003"},
                        "knowledge_cutoff": "2025-08",
                    }
                ]
            }), encoding="utf-8")

            sources = {
                "models-dev-models": md_models,
                "models-dev-api": md_api,
                "litellm": litellm,
                "openrouter": openrouter,
            }
            result = self.run_builder(root / "out", sources=sources)
            self.assertEqual(result.returncode, 0, result.stderr)
            catalog_path, = (root / "out/model-catalog/v1").glob("catalog-*.json")
            records = json.loads(catalog_path.read_bytes())["records"]
            global_by_id = {
                r["canonicalModelId"]: r
                for r in records
                if r["source"] == "MODELS_DEV" and "providerScope" not in r
            }
            m25 = global_by_id["minimax/MiniMax-M2.5"]
            self.assertIs(m25["structured_output"], True)
            self.assertIs(m25["prompt_caching"], True)
            self.assertIs(m25["web_search"], True)
            self.assertEqual(m25["knowledge"], "2025-08")
            self.assertIn("pdf", m25["modalities"]["input"])

            # -highspeed 自动受控继承同族基座知识截止。
            m25_hs = global_by_id["minimax/MiniMax-M2.5-highspeed"]
            self.assertEqual(m25_hs["knowledge"], "2025-08")

            # 一方作用域独有模型已提升至全局并精准细分 REALTIME / SPEECH / MUSIC。
            self.assertEqual(global_by_id["google/gemini-3.8-live"]["workload"], "REALTIME")
            self.assertEqual(global_by_id["google/gemini-3.8-live"]["exactAliases"], ["gemini-3.8-live"])
            self.assertEqual(global_by_id["google/gemini-3.8-flash-tts"]["workload"], "SPEECH")
            lyria = global_by_id["google/lyria-3.5"]
            self.assertEqual(lyria["workload"], "MUSIC")
            self.assertEqual(lyria["exactAliases"], ["lyria-3.5"])
            self.assertIs(lyria["web_search"], True)
            self.assertIs(lyria["computer_use"], False)
            self.assertEqual(lyria["deprecation_date"], "2027-06-01")
            self.assertIn("pdf", lyria["modalities"]["input"])


if __name__ == "__main__":
    unittest.main()
