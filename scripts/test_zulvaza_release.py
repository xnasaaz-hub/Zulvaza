#!/usr/bin/env python3
"""Unit and local-HTTP integration tests for scripts/zulvaza_release.py."""

from __future__ import annotations

import http.server
import io
import json
import os
import stat
import sys
import tempfile
import threading
import unittest
import uuid
import zipfile
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import zulvaza_release as zr


def make_valid_apk(path: Path, payload: bytes = b"DEX_BYTES") -> Path:
    with zipfile.ZipFile(path, "w", compression=zipfile.ZIP_DEFLATED) as zf:
        zf.writestr("AndroidManifest.xml", b"manifest")
        zf.writestr("resources.arsc", b"resources")
        zf.writestr("classes.dex", payload)
    return path


class _MockZulvazaServer:
    def __init__(self, handler_cls):
        self.httpd = http.server.ThreadingHTTPServer(("127.0.0.1", 0), handler_cls)
        self.port = self.httpd.server_address[1]
        self.thread = threading.Thread(target=self.httpd.serve_forever, daemon=True)

    def __enter__(self):
        self.thread.start()
        return self

    def __exit__(self, exc_type, exc, tb):
        self.httpd.shutdown()
        self.httpd.server_close()
        self.thread.join(timeout=2)


class TestZulvazaReleaseHelpers(unittest.TestCase):
    def test_uuidv5_is_stable_across_reruns_and_rejects_untrusted_events(self):
        id1 = zr.compute_release_id(
            repository="owner/zulvaza-seller",
            event_name="release",
            release_id="987654",
            tag_name="v1.4.1",
        )
        id2 = zr.compute_release_id(
            repository="owner/zulvaza-seller",
            event_name="release",
            release_id="987654",
            tag_name="v1.4.1",
        )
        id_other_release = zr.compute_release_id(
            repository="owner/zulvaza-seller",
            event_name="release",
            release_id="987655",
            tag_name="v1.4.2",
        )
        self.assertEqual(id1, id2)
        self.assertNotEqual(id1, id_other_release)
        parsed = uuid.UUID(id1)
        self.assertEqual(parsed.version, 5)

        wd1 = zr.compute_release_id(
            repository="owner/zulvaza-seller",
            event_name="workflow_dispatch",
            run_id="123456789",
        )
        wd2 = zr.compute_release_id(
            repository="owner/zulvaza-seller",
            event_name="workflow_dispatch",
            run_id="123456789",
        )
        wd_other = zr.compute_release_id(
            repository="owner/zulvaza-seller",
            event_name="workflow_dispatch",
            run_id="123456790",
        )
        self.assertEqual(wd1, wd2)
        self.assertNotEqual(wd1, wd_other)

        push1 = zr.compute_release_id(
            repository="owner/zulvaza-seller",
            event_name="push",
            commit_sha="abc123def456",
        )
        push2 = zr.compute_release_id(
            repository="owner/zulvaza-seller",
            event_name="push",
            commit_sha="abc123def456",
        )
        push_other = zr.compute_release_id(
            repository="owner/zulvaza-seller",
            event_name="push",
            commit_sha="999888777666",
        )
        self.assertEqual(push1, push2)
        self.assertNotEqual(push1, push_other)
        self.assertNotEqual(push1, wd1)

        with self.assertRaises(ValueError):
            zr.compute_release_id(repository="owner/zulvaza-seller", event_name="pull_request", run_id="1")

    def test_notes_clamped_to_4000_chars(self):
        long_notes = "A" * 4500
        normalized = zr.normalize_release_notes(long_notes)
        self.assertEqual(len(normalized), 4000)
        self.assertEqual(zr.normalize_release_notes("   "), "ZULVAZA Seller Center release.")

        auto_notes = zr.build_auto_release_notes(version_name="1.4.40", version_code=40)
        self.assertIn("v1.4.40", auto_notes)
        self.assertIn("Build 40", auto_notes)
        self.assertLessEqual(len(auto_notes), 4000)

    def test_apk_validation_rejects_aab_oversized_and_invalid_package(self):
        with tempfile.TemporaryDirectory() as tmp:
            tmp_dir = Path(tmp)

            aab = tmp_dir / "app-release.aab"
            with zipfile.ZipFile(aab, "w") as zf:
                zf.writestr("BundleConfig.pb", b"pb")
            with self.assertRaises(zr.ReleasePublishError):
                zr.validate_apk_file(aab)

            disguised_aab = tmp_dir / "disguised.apk"
            with zipfile.ZipFile(disguised_aab, "w") as zf:
                zf.writestr("BundleConfig.pb", b"pb")
                zf.writestr("base/manifest/AndroidManifest.xml", b"x")
            with self.assertRaises(zr.ReleasePublishError):
                zr.validate_apk_file(disguised_aab)

            apk = make_valid_apk(tmp_dir / "valid.apk")
            with self.assertRaises(zr.ReleasePublishError):
                zr.validate_apk_file(apk, max_bytes=10)

            # Fake apksigner/aapt2 scripts to test signature & package/version validation
            bad_signer = tmp_dir / "apksigner_fail.sh"
            bad_signer.write_text("#!/bin/sh\necho 'DOES NOT VERIFY' >&2\nexit 1\n")
            bad_signer.chmod(bad_signer.stat().st_mode | stat.S_IEXEC)
            with self.assertRaises(zr.ReleasePublishError):
                zr.validate_apk_file(apk, apksigner_bin=str(bad_signer))

            good_signer = tmp_dir / "apksigner_ok.sh"
            good_signer.write_text("#!/bin/sh\necho 'Verified using v2/v3'\nexit 0\n")
            good_signer.chmod(good_signer.stat().st_mode | stat.S_IEXEC)

            wrong_pkg_aapt2 = tmp_dir / "aapt2_wrong_pkg.sh"
            wrong_pkg_aapt2.write_text(
                "#!/bin/sh\necho \"package: name='com.other.app' versionCode='30' versionName='1.4.0'\"\n"
            )
            wrong_pkg_aapt2.chmod(wrong_pkg_aapt2.stat().st_mode | stat.S_IEXEC)
            with self.assertRaises(zr.ReleasePublishError):
                zr.validate_apk_file(apk, apksigner_bin=str(good_signer), aapt2_bin=str(wrong_pkg_aapt2))

            good_aapt2 = tmp_dir / "aapt2_ok.sh"
            good_aapt2.write_text(
                "#!/bin/sh\necho \"package: name='com.zulvaza.sellercenter' versionCode='31' versionName='1.4.1'\"\n"
            )
            good_aapt2.chmod(good_aapt2.stat().st_mode | stat.S_IEXEC)
            meta = zr.validate_apk_file(
                apk,
                min_version_code=31,
                apksigner_bin=str(good_signer),
                aapt2_bin=str(good_aapt2),
            )
            self.assertEqual(meta.package_name, "com.zulvaza.sellercenter")
            self.assertEqual(meta.version_code, 31)
            self.assertEqual(meta.version_name, "1.4.1")

            with self.assertRaises(zr.ReleasePublishError):
                zr.validate_apk_file(
                    apk,
                    min_version_code=32,
                    apksigner_bin=str(good_signer),
                    aapt2_bin=str(good_aapt2),
                )

    def test_sanitize_never_leaks_secret_or_signed_url_query(self):
        msg = "Failed PUT to https://storage.example.com/object/upload/apk?token=SUPER_SECRET_SIG with Bearer TOPSECRET123"
        cleaned = zr.sanitize_message(msg, ("TOPSECRET123",))
        self.assertNotIn("SUPER_SECRET_SIG", cleaned)
        self.assertNotIn("TOPSECRET123", cleaned)
        self.assertIn("https://storage.example.com/<redacted>", cleaned)

    def test_real_built_apk_passes_signature_package_and_size_checks(self):
        built_apk = Path(__file__).resolve().parent.parent / "app/build/outputs/apk/debug/app-debug.apk"
        if not built_apk.is_file():
            self.skipTest("Built APK not present on disk")
        meta = zr.validate_apk_file(
            built_apk,
            expected_package="com.zulvaza.sellercenter",
            min_version_code=29,
            require_sdk_tools=bool(zr.find_sdk_tool("apksigner") and zr.find_sdk_tool("aapt2")),
        )
        self.assertLessEqual(meta.size_bytes, zr.DEFAULT_MAX_APK_BYTES)
        if meta.package_name is not None:
            self.assertEqual(meta.package_name, "com.zulvaza.sellercenter")
            self.assertGreaterEqual(meta.version_code or 0, 29)


class TestZulvazaPublishProtocol(unittest.TestCase):
    def _run_with_server(self, handler_factory):
        state = {"requests": [], "put_bytes": b"", "put_headers": {}, "logs": []}

        class Handler(http.server.BaseHTTPRequestHandler):
            def log_message(self, format, *args):
                return

            def do_POST(self):
                length = int(self.headers.get("Content-Length", "0"))
                body = self.rfile.read(length)
                data = json.loads(body.decode("utf-8"))
                state["requests"].append(("POST", self.path, dict(self.headers), data))
                status, resp = handler_factory("POST", self.path, self.headers, data, state, self.server.server_port)
                encoded = json.dumps(resp).encode("utf-8")
                self.send_response(status)
                self.send_header("Content-Type", "application/json")
                self.send_header("Content-Length", str(len(encoded)))
                self.end_headers()
                self.wfile.write(encoded)

            def do_PUT(self):
                length = int(self.headers.get("Content-Length", "0"))
                body = self.rfile.read(length)
                state["put_bytes"] = body
                state["put_headers"] = {k.lower(): v for k, v in self.headers.items()}
                state["requests"].append(("PUT", self.path, dict(self.headers), len(body)))
                status, resp = handler_factory("PUT", self.path, self.headers, body, state, self.server.server_port)
                encoded = json.dumps(resp).encode("utf-8")
                self.send_response(status)
                self.send_header("Content-Type", "application/json")
                self.send_header("Content-Length", str(len(encoded)))
                self.end_headers()
                self.wfile.write(encoded)

        return _MockZulvazaServer(Handler), state

    def test_happy_path_prepare_stream_put_publish_and_clean_summary(self):
        secret = "zulvaza_secret_token_xyz"
        rel_id = zr.compute_release_id(
            repository="owner/repo",
            event_name="release",
            release_id="1001",
            tag_name="v1.4.2",
        )

        def handle(method, path, headers, data, state, port):
            if method == "POST" and path == "/api/public/app-release-upload":
                assert headers.get("Authorization") == f"Bearer {secret}"
                if data["action"] == "prepare":
                    return 200, {
                        "published": False,
                        "release_id": data["release_id"],
                        "upload_url": f"http://127.0.0.1:{port}/storage/private/apk.apk?token=SIGNED_UPLOAD_TOKEN",
                        "upload_method": "PUT",
                        "max_bytes": 209715200,
                    }
                if data["action"] == "publish":
                    # Must not send version/package/file path
                    assert set(data.keys()) == {"action", "release_id", "release_notes", "mandatory"}
                    return 200, {
                        "published": True,
                        "already_published": False,
                        "version_code": 31,
                        "version_name": "1.4.2",
                        "release_id": data["release_id"],
                        "warning": "Push alert queued with fallback batch.",
                    }
            if method == "PUT" and path.startswith("/storage/private/apk.apk"):
                return 200, {"ok": True}
            return 400, {"error": "unexpected"}

        srv, state = self._run_with_server(handle)
        with srv, tempfile.TemporaryDirectory() as tmp:
            apk = make_valid_apk(Path(tmp) / "app-release.apk", payload=b"X" * 200_000)
            notes = 'Line 1 "quoted"\n$HOME `cmd` & mandatory fix'
            outcome = zr.publish_android_release(
                api_url=f"http://127.0.0.1:{srv.port}/api/public/app-release-upload",
                secret_token=secret,
                apk_path=apk,
                release_id=rel_id,
                release_notes=notes,
                mandatory=True,
                verify_sdk_tools=False,
                allow_insecure_localhost=True,
                retry_delays=(0.01, 0.01),
            )
            self.assertEqual(outcome.status, "published")
            self.assertEqual(outcome.version_code, 31)
            self.assertEqual(outcome.version_name, "1.4.2")
            self.assertEqual(outcome.mandatory, True)
            self.assertIn("Push alert queued", outcome.warning)

            self.assertEqual(state["put_headers"].get("content-type"), "application/vnd.android.package-archive")
            self.assertEqual(state["put_headers"].get("x-upsert"), "false")
            self.assertEqual(state["put_bytes"], apk.read_bytes())

            summary = zr.format_summary_markdown(outcome)
            self.assertNotIn("SIGNED_UPLOAD_TOKEN", summary)
            self.assertNotIn(secret, summary)
            self.assertIn("Warning", summary)

    def test_prepare_already_published_exits_without_upload_or_publish(self):
        def handle(method, path, headers, data, state, port):
            if method == "POST" and data["action"] == "prepare":
                return 200, {"published": True, "release_id": data["release_id"]}
            raise AssertionError(f"Unexpected call after published=true: {method} {data}")

        srv, state = self._run_with_server(handle)
        with srv, tempfile.TemporaryDirectory() as tmp:
            apk = make_valid_apk(Path(tmp) / "app-release.apk")
            outcome = zr.publish_android_release(
                api_url=f"http://127.0.0.1:{srv.port}/api/public/app-release-upload",
                secret_token="tok",
                apk_path=apk,
                release_id=str(uuid.uuid4()),
                release_notes="notes",
                mandatory=False,
                verify_sdk_tools=False,
                allow_insecure_localhost=True,
                retry_delays=(0.01,),
            )
            self.assertEqual(outcome.status, "skipped_already_published")
            self.assertEqual(len(state["requests"]), 1)

    def test_upload_already_exists_proceeds_to_step_c_without_overwrite(self):
        def handle(method, path, headers, data, state, port):
            if method == "POST" and data["action"] == "prepare":
                return 200, {
                    "published": False,
                    "release_id": data["release_id"],
                    "upload_url": f"http://127.0.0.1:{port}/storage/apk.apk?token=xyz",
                    "upload_method": "PUT",
                    "max_bytes": 209715200,
                }
            if method == "PUT":
                return 409, {"error": "The resource already exists"}
            if method == "POST" and data["action"] == "publish":
                return 200, {
                    "published": True,
                    "already_published": True,
                    "version_code": 32,
                    "version_name": "1.4.3",
                    "release_id": data["release_id"],
                    "warning": "",
                }
            return 400, {"error": "bad"}

        srv, state = self._run_with_server(handle)
        with srv, tempfile.TemporaryDirectory() as tmp:
            apk = make_valid_apk(Path(tmp) / "app-release.apk")
            outcome = zr.publish_android_release(
                api_url=f"http://127.0.0.1:{srv.port}/api/public/app-release-upload",
                secret_token="tok",
                apk_path=apk,
                release_id=str(uuid.uuid4()),
                release_notes="retry notes",
                mandatory=False,
                verify_sdk_tools=False,
                allow_insecure_localhost=True,
                retry_delays=(0.01,),
            )
            self.assertEqual(outcome.status, "already_published")
            self.assertEqual([r[0] for r in state["requests"]], ["POST", "PUT", "POST"])

    def test_503_retries_with_same_release_id_and_401_409_fail_immediately(self):
        attempts = {"prepare": 0, "publish": 0}

        def handle_retry(method, path, headers, data, state, port):
            if method == "POST" and data["action"] == "prepare":
                attempts["prepare"] += 1
                if attempts["prepare"] == 1:
                    return 503, {"error": "temporarily unavailable"}
                return 200, {
                    "published": False,
                    "release_id": data["release_id"],
                    "upload_url": f"http://127.0.0.1:{port}/storage/apk.apk?token=xyz",
                    "upload_method": "PUT",
                    "max_bytes": 209715200,
                }
            if method == "PUT":
                return 200, {}
            if method == "POST" and data["action"] == "publish":
                attempts["publish"] += 1
                if attempts["publish"] == 1:
                    return 503, {"error": "retry me"}
                return 200, {
                    "published": True,
                    "already_published": False,
                    "version_code": 33,
                    "version_name": "1.4.4",
                    "release_id": data["release_id"],
                    "warning": "",
                }
            return 400, {}

        srv, state = self._run_with_server(handle_retry)
        with srv, tempfile.TemporaryDirectory() as tmp:
            apk = make_valid_apk(Path(tmp) / "app-release.apk")
            rel_id = str(uuid.uuid4())
            outcome = zr.publish_android_release(
                api_url=f"http://127.0.0.1:{srv.port}/api/public/app-release-upload",
                secret_token="tok",
                apk_path=apk,
                release_id=rel_id,
                release_notes="ok",
                mandatory=False,
                verify_sdk_tools=False,
                allow_insecure_localhost=True,
                retry_delays=(0.01, 0.01),
            )
            self.assertEqual(outcome.release_id, rel_id)
            self.assertEqual(attempts["prepare"], 2)
            self.assertEqual(attempts["publish"], 2)

        # Now verify 401 and 409 fail immediately without retry or publishing
        for err_status, expected_cat in ((401, "auth"), (409, "conflict"), (400, "invalid")):
            def handle_err(method, path, headers, data, state, port, code=err_status):
                return code, {"error": f"err {code}"}

            err_srv, err_state = self._run_with_server(handle_err)
            with err_srv, tempfile.TemporaryDirectory() as tmp:
                apk = make_valid_apk(Path(tmp) / "app-release.apk")
                with self.assertRaises(zr.ReleasePublishError) as ctx:
                    zr.publish_android_release(
                        api_url=f"http://127.0.0.1:{err_srv.port}/api/public/app-release-upload",
                        secret_token="bad_secret",
                        apk_path=apk,
                        release_id=str(uuid.uuid4()),
                        release_notes="ok",
                        mandatory=False,
                        verify_sdk_tools=False,
                        allow_insecure_localhost=True,
                        retry_delays=(0.01, 0.01),
                    )
                self.assertEqual(ctx.exception.category, expected_cat)
                self.assertEqual(len(err_state["requests"]), 1)

    def test_put_503_retries_then_succeeds_and_cli_fails_on_missing_apk(self):
        put_attempts = {"count": 0}

        def handle_put_retry(method, path, headers, data, state, port):
            if method == "POST" and data["action"] == "prepare":
                return 200, {
                    "published": False,
                    "release_id": data["release_id"],
                    "upload_url": f"http://127.0.0.1:{port}/storage/apk.apk?token=put_retry_tok",
                    "upload_method": "PUT",
                    "max_bytes": 209715200,
                }
            if method == "PUT":
                put_attempts["count"] += 1
                if put_attempts["count"] == 1:
                    return 503, {"error": "storage busy"}
                return 200, {"ok": True}
            if method == "POST" and data["action"] == "publish":
                return 200, {
                    "published": True,
                    "already_published": False,
                    "version_code": 34,
                    "version_name": "1.4.5",
                    "release_id": data["release_id"],
                    "warning": "",
                }
            return 400, {}

        srv, _ = self._run_with_server(handle_put_retry)
        with srv, tempfile.TemporaryDirectory() as tmp:
            apk = make_valid_apk(Path(tmp) / "app-release.apk")
            outcome = zr.publish_android_release(
                api_url=f"http://127.0.0.1:{srv.port}/api/public/app-release-upload",
                secret_token="tok",
                apk_path=apk,
                release_id=str(uuid.uuid4()),
                release_notes="put retry",
                mandatory=False,
                verify_sdk_tools=False,
                allow_insecure_localhost=True,
                retry_delays=(0.01, 0.01),
            )
            self.assertEqual(put_attempts["count"], 2)
            self.assertEqual(outcome.status, "published")

        # CLI must fail cleanly on non-existent APK without hitting network
        rc = zr.main([
            "--apk", "/tmp/does-not-exist-zulvaza.apk",
            "--event", "workflow_dispatch",
            "--repository", "owner/repo",
            "--run-id", "555",
        ])
        self.assertEqual(rc, 1)

    def test_verify_only_writes_notes_without_network_call(self):
        from unittest import mock

        with tempfile.TemporaryDirectory() as tmp:
            built_apk = Path(__file__).resolve().parent.parent / "app/build/outputs/apk/debug/app-debug.apk"
            target_apk = built_apk if built_apk.is_file() else make_valid_apk(Path(tmp) / "app-release.apk")
            min_code = "29" if built_apk.is_file() else "1"
            notes_path = Path(tmp) / "notes.txt"
            old_url = os.environ.pop("ZULVAZA_RELEASE_API_URL", None)
            old_sec = os.environ.pop("RELEASE_UPLOAD_SECRET", None)
            try:
                if built_apk.is_file():
                    rc = zr.main([
                        "--verify-only",
                        "--apk", str(target_apk),
                        "--event", "workflow_dispatch",
                        "--repository", "owner/repo",
                        "--run-id", "777",
                        "--version-name", "1.4.30",
                        "--min-version-code", min_code,
                        "--notes-out", str(notes_path),
                    ])
                else:
                    with mock.patch.object(zr, "find_sdk_tool", return_value=None):
                        rc = zr.main([
                            "--verify-only",
                            "--apk", str(target_apk),
                            "--event", "workflow_dispatch",
                            "--repository", "owner/repo",
                            "--run-id", "777",
                            "--version-name", "1.4.30",
                            "--min-version-code", min_code,
                            "--notes-out", str(notes_path),
                        ])
            finally:
                if old_url is not None:
                    os.environ["ZULVAZA_RELEASE_API_URL"] = old_url
                if old_sec is not None:
                    os.environ["RELEASE_UPLOAD_SECRET"] = old_sec
            self.assertEqual(rc, 0)
            self.assertTrue(notes_path.is_file())
            self.assertIn("v1.4.30", notes_path.read_text(encoding="utf-8"))


if __name__ == "__main__":
    unittest.main()
