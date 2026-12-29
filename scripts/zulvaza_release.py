#!/usr/bin/env python3
"""Bounded-memory APK validation and release uploader for ZULVAZA Seller Center."""

from __future__ import annotations

import argparse
import dataclasses
import http.client
import json
import os
import re
import shutil
import ssl
import subprocess
import sys
import time
import urllib.parse
import uuid
import zipfile
from pathlib import Path
from typing import Callable, Iterable, Sequence

OFFICIAL_PACKAGE_ID = "com.zulvaza.sellercenter"
DEFAULT_MAX_APK_BYTES = 200 * 1024 * 1024  # 209,715,200 bytes (200 MiB)
MAX_RELEASE_NOTES_CHARS = 4000
CHUNK_SIZE_BYTES = 64 * 1024
DEFAULT_RETRY_DELAYS = (3.0, 8.0, 18.0, 30.0)

# Fixed UUIDv5 namespace derived for ZULVAZA Seller Center Android releases.
ZULVAZA_RELEASE_NAMESPACE = uuid.uuid5(uuid.NAMESPACE_DNS, "sellercenter.zulvaza.com")


class ReleasePublishError(RuntimeError):
    """Structured non-secret failure during APK validation or release publishing."""

    def __init__(self, message: str, status_code: int | None = None, category: str = "error") -> None:
        super().__init__(message)
        self.status_code = status_code
        self.category = category


@dataclasses.dataclass(frozen=True)
class ApkMetadata:
    path: Path
    size_bytes: int
    package_name: str | None = None
    version_code: int | None = None
    version_name: str | None = None


@dataclasses.dataclass(frozen=True)
class PublishOutcome:
    release_id: str
    status: str  # "published" | "already_published" | "skipped_already_published"
    version_code: int | None = None
    version_name: str | None = None
    warning: str = ""
    mandatory: bool = False


def compute_release_id(
    *,
    repository: str,
    event_name: str,
    release_id: str = "",
    tag_name: str = "",
    run_id: str = "",
    commit_sha: str = "",
) -> str:
    """Compute a deterministic UUIDv5 from repository + immutable GitHub release/push/run identity."""
    repo = repository.strip()
    if not repo:
        raise ValueError("repository must not be empty")

    event = event_name.strip()
    if event == "release":
        rel = release_id.strip()
        tag = tag_name.strip()
        if not rel or not tag:
            raise ValueError("release event requires non-empty release_id and tag_name")
        identity = f"repo={repo}|event=release|release_id={rel}|tag={tag}"
    elif event == "workflow_dispatch":
        rid = run_id.strip()
        if not rid:
            raise ValueError("workflow_dispatch event requires non-empty run_id")
        identity = f"repo={repo}|event=workflow_dispatch|run_id={rid}"
    elif event == "push":
        sha = commit_sha.strip()
        if not sha:
            raise ValueError("push event requires non-empty commit_sha")
        identity = f"repo={repo}|event=push|sha={sha}"
    else:
        raise ValueError(f"Unsupported untrusted trigger event: {event!r}")

    return str(uuid.uuid5(ZULVAZA_RELEASE_NAMESPACE, identity))


def parse_bool_flag(raw: str | bool | None) -> bool:
    if isinstance(raw, bool):
        return raw
    if raw is None:
        return False
    value = raw.strip().lower()
    if value in {"1", "true", "yes", "on"}:
        return True
    if value in {"", "0", "false", "no", "off"}:
        return False
    raise ValueError(f"Invalid boolean flag value: {raw!r}")


def normalize_release_notes(raw_notes: str | None, max_chars: int = MAX_RELEASE_NOTES_CHARS) -> str:
    text = (raw_notes or "").strip()
    if not text:
        text = "ZULVAZA Seller Center release."
    if len(text) > max_chars:
        text = text[:max_chars].rstrip()
    return text


def build_auto_release_notes(
    *,
    version_name: str = "",
    version_code: int | None = None,
    repo_dir: Path | None = None,
    max_chars: int = MAX_RELEASE_NOTES_CHARS,
) -> str:
    """Generate clean release notes from recent git commits since the previous v* tag."""
    cwd = str(repo_dir) if repo_dir is not None else None
    header = "ZULVAZA Seller Center"
    if version_name:
        header += f" v{version_name.lstrip('v')}"
    if version_code is not None:
        header += f" (Build {version_code})"

    commits: list[str] = []
    try:
        prev_tag_proc = subprocess.run(
            ["git", "describe", "--tags", "--abbrev=0", "--match", "v*", "HEAD^"],
            cwd=cwd,
            capture_output=True,
            text=True,
            check=False,
        )
        log_range = f"{prev_tag_proc.stdout.strip()}..HEAD" if prev_tag_proc.returncode == 0 and prev_tag_proc.stdout.strip() else "-n 8"
        cmd = ["git", "log", "--no-merges", "--pretty=format:- %s"]
        if log_range.startswith("-n "):
            cmd.extend(["-n", "8"])
        else:
            cmd.extend([log_range, "-n", "12"])
        log_proc = subprocess.run(cmd, cwd=cwd, capture_output=True, text=True, check=False)
        if log_proc.returncode == 0 and log_proc.stdout.strip():
            commits = [line.strip() for line in log_proc.stdout.splitlines() if line.strip()]
    except OSError:
        commits = []

    if commits:
        body = f"{header}\n\nChanges in this release:\n" + "\n".join(commits)
    else:
        body = f"{header} — performance, security, and stability update."
    return normalize_release_notes(body, max_chars=max_chars)


def redact_url(url: str) -> str:
    """Return scheme + host only, stripping all path and query secrets."""
    try:
        parsed = urllib.parse.urlsplit(url)
        if parsed.scheme and parsed.netloc:
            return f"{parsed.scheme}://{parsed.netloc}/<redacted>"
    except Exception:
        pass
    return "<redacted-url>"


def sanitize_message(text: str, secrets_to_mask: Iterable[str] = ()) -> str:
    """Strip any secret values or signed URL query strings before logging."""
    cleaned = text
    for item in secrets_to_mask:
        if item:
            cleaned = cleaned.replace(item, "<redacted>")
    cleaned = re.sub(r"https?://[^\s'\"<>]+", lambda m: redact_url(m.group(0)), cleaned)
    cleaned = re.sub(r"(?i)bearer\s+[A-Za-z0-9._~+/=-]+", "Bearer <redacted>", cleaned)
    return cleaned.strip()


def validate_api_url(api_url: str, *, allow_insecure_localhost: bool = False) -> str:
    url = api_url.strip()
    if not url:
        raise ReleasePublishError("ZULVAZA_RELEASE_API_URL is missing or empty.", category="config")
    parsed = urllib.parse.urlsplit(url)
    if parsed.scheme == "https" and parsed.netloc:
        return url
    if allow_insecure_localhost and parsed.scheme == "http" and parsed.hostname in {"127.0.0.1", "localhost"}:
        return url
    raise ReleasePublishError(
        "ZULVAZA_RELEASE_API_URL must be a valid https:// URL.",
        category="config",
    )


def find_sdk_tool(tool_name: str) -> str | None:
    """Locate Android SDK build-tools binary (apksigner / aapt2) if available."""
    sdk_root = os.environ.get("ANDROID_SDK_ROOT") or os.environ.get("ANDROID_HOME")
    if sdk_root:
        build_tools_dir = Path(sdk_root) / "build-tools"
        if build_tools_dir.is_dir():
            versions = sorted((p for p in build_tools_dir.iterdir() if p.is_dir()), reverse=True)
            for ver_dir in versions:
                candidate = ver_dir / tool_name
                if candidate.is_file() and os.access(candidate, os.X_OK):
                    return str(candidate)
    return shutil.which(tool_name)


def validate_apk_file(
    apk_path: Path,
    *,
    expected_package: str = OFFICIAL_PACKAGE_ID,
    min_version_code: int = 1,
    max_bytes: int = DEFAULT_MAX_APK_BYTES,
    verify_sdk_tools: bool = True,
    require_sdk_tools: bool = False,
    apksigner_bin: str | None = None,
    aapt2_bin: str | None = None,
) -> ApkMetadata:
    """Verify APK extension, zip structure (not AAB), size limit, signature, and package/version."""
    if not apk_path.is_file():
        raise ReleasePublishError(f"APK file not found: {apk_path}", category="apk")

    if apk_path.suffix.lower() != ".apk":
        raise ReleasePublishError(
            f"Expected a .apk file, got {apk_path.name} (AAB bundles cannot be uploaded as APKs).",
            category="apk",
        )

    size_bytes = apk_path.stat().st_size
    if size_bytes <= 0:
        raise ReleasePublishError("APK file is empty (0 bytes).", category="apk")
    if size_bytes > max_bytes:
        raise ReleasePublishError(
            f"APK size {size_bytes} bytes exceeds maximum allowed {max_bytes} bytes (200 MiB).",
            category="apk",
        )

    try:
        with zipfile.ZipFile(apk_path, "r") as zf:
            names = set(zf.namelist())
    except zipfile.BadZipFile as exc:
        raise ReleasePublishError(f"File is not a valid APK archive: {exc}", category="apk") from exc

    if "BundleConfig.pb" in names or "base/manifest/AndroidManifest.xml" in names:
        raise ReleasePublishError(
            "File appears to be an Android App Bundle (.aab), not an APK.",
            category="apk",
        )
    if "AndroidManifest.xml" not in names or "resources.arsc" not in names:
        raise ReleasePublishError(
            "APK archive is missing AndroidManifest.xml or resources.arsc.",
            category="apk",
        )
    if not any(name.startswith("classes") and name.endswith(".dex") for name in names):
        raise ReleasePublishError("APK archive does not contain any compiled DEX bytecode.", category="apk")

    resolved_apksigner = (apksigner_bin or find_sdk_tool("apksigner")) if verify_sdk_tools else None
    if resolved_apksigner:
        proc = subprocess.run(
            [resolved_apksigner, "verify", "--verbose", "--print-certs", str(apk_path)],
            capture_output=True,
            text=True,
            check=False,
        )
        if proc.returncode != 0:
            detail = (proc.stderr or proc.stdout or "").strip()[:500]
            raise ReleasePublishError(
                f"APK signature verification failed via apksigner: {detail}",
                category="signing",
            )
    elif verify_sdk_tools and require_sdk_tools:
        raise ReleasePublishError("apksigner binary not found in Android SDK build-tools.", category="signing")

    package_name: str | None = None
    version_code: int | None = None
    version_name: str | None = None

    resolved_aapt2 = (aapt2_bin or find_sdk_tool("aapt2")) if verify_sdk_tools else None
    if resolved_aapt2:
        proc = subprocess.run(
            [resolved_aapt2, "dump", "badging", str(apk_path)],
            capture_output=True,
            text=True,
            check=False,
        )
        if proc.returncode != 0:
            detail = (proc.stderr or proc.stdout or "").strip()[:500]
            raise ReleasePublishError(f"aapt2 failed to inspect APK metadata: {detail}", category="apk")

        match = re.search(
            r"package:\s+name='([^']+)'\s+versionCode='([0-9]+)'\s+versionName='([^']*)'",
            proc.stdout,
        )
        if not match:
            raise ReleasePublishError("Unable to read package/versionCode from aapt2 badging output.", category="apk")
        package_name = match.group(1)
        version_code = int(match.group(2))
        version_name = match.group(3)

        if package_name != expected_package:
            raise ReleasePublishError(
                f"APK package ID mismatch: expected '{expected_package}', found '{package_name}'.",
                category="apk",
            )
        if version_code < min_version_code:
            raise ReleasePublishError(
                f"APK versionCode {version_code} is below required minimum {min_version_code}.",
                category="apk",
            )
    elif verify_sdk_tools and require_sdk_tools:
        raise ReleasePublishError("aapt2 binary not found in Android SDK build-tools.", category="apk")

    return ApkMetadata(
        path=apk_path,
        size_bytes=size_bytes,
        package_name=package_name,
        version_code=version_code,
        version_name=version_name,
    )


def _open_connection(parsed: urllib.parse.SplitResult, timeout: float) -> http.client.HTTPConnection:
    host = parsed.hostname or ""
    if not host:
        raise ReleasePublishError("Invalid endpoint host.", category="config")
    port = parsed.port
    if parsed.scheme == "https":
        ctx = ssl.create_default_context()
        return http.client.HTTPSConnection(host, port=port or 443, timeout=timeout, context=ctx)
    return http.client.HTTPConnection(host, port=port or 80, timeout=timeout)


def _request_target(parsed: urllib.parse.SplitResult) -> str:
    path = parsed.path or "/"
    if parsed.query:
        return f"{path}?{parsed.query}"
    return path


def _extract_error_message(body_bytes: bytes, secrets_to_mask: Iterable[str]) -> str:
    raw = body_bytes[:2048].decode("utf-8", errors="replace").strip()
    if not raw:
        return "empty response body"
    try:
        parsed = json.loads(raw)
        if isinstance(parsed, dict):
            msg = parsed.get("error") or parsed.get("message") or parsed.get("detail")
            if isinstance(msg, str) and msg.strip():
                return sanitize_message(msg, secrets_to_mask)
    except ValueError:
        pass
    return sanitize_message(raw[:400], secrets_to_mask)


def post_json_api(
    *,
    api_url: str,
    secret_token: str,
    payload: dict[str, object],
    retry_delays: Sequence[float] = DEFAULT_RETRY_DELAYS,
    timeout: float = 60.0,
    sleep_fn: Callable[[float], None] = time.sleep,
) -> dict[str, object]:
    """Send a JSON POST request with Authorization bearer header and bounded retries on 503/network errors."""
    parsed = urllib.parse.urlsplit(api_url)
    target = _request_target(parsed)
    body = json.dumps(payload, ensure_ascii=False).encode("utf-8")
    headers = {
        "Authorization": f"Bearer {secret_token}",
        "Content-Type": "application/json",
        "Accept": "application/json",
        "User-Agent": "ZulvazaSellerRelease/1.0",
        "Content-Length": str(len(body)),
    }
    masks = (secret_token,)
    max_attempts = 1 + len(retry_delays)

    for attempt in range(1, max_attempts + 1):
        conn: http.client.HTTPConnection | None = None
        try:
            conn = _open_connection(parsed, timeout=timeout)
            conn.request("POST", target, body=body, headers=headers)
            resp = conn.getresponse()
            resp_bytes = resp.read(65536)
            status = resp.status

            if status == 200:
                try:
                    data = json.loads(resp_bytes.decode("utf-8"))
                except ValueError as exc:
                    raise ReleasePublishError(
                        "Server returned HTTP 200 with invalid JSON.",
                        status_code=200,
                        category="server",
                    ) from exc
                if not isinstance(data, dict):
                    raise ReleasePublishError(
                        "Server JSON response must be an object.",
                        status_code=200,
                        category="server",
                    )
                return data

            err_msg = _extract_error_message(resp_bytes, masks)
            if status == 401:
                raise ReleasePublishError(
                    f"Unauthorized (HTTP 401): verify RELEASE_UPLOAD_SECRET. Server message: {err_msg}",
                    status_code=401,
                    category="auth",
                )
            if status == 400:
                raise ReleasePublishError(
                    f"Invalid request or APK rejected (HTTP 400): {err_msg}",
                    status_code=400,
                    category="invalid",
                )
            if status == 409:
                raise ReleasePublishError(
                    "Release conflict (HTTP 409): ensure versionCode is strictly higher than all previously "
                    f"published ZULVAZA releases and that notes/mandatory match on rerun. Server message: {err_msg}",
                    status_code=409,
                    category="conflict",
                )

            retryable = status in {408, 429, 500, 502, 503, 504}
            if retryable and attempt < max_attempts:
                delay = retry_delays[attempt - 1]
                print(
                    f"Temporary server response (HTTP {status}) on {payload.get('action')}; "
                    f"retrying in {delay:.1f}s (attempt {attempt}/{max_attempts})..."
                )
                sleep_fn(delay)
                continue

            extra_hint = (
                " The ZULVAZA release server appears temporarily unavailable or overloaded (this is a backend issue, not an APK/signing failure)."
                if status in {502, 503, 504}
                else ""
            )
            raise ReleasePublishError(
                f"API request '{payload.get('action')}' failed (HTTP {status}): {err_msg}.{extra_hint}",
                status_code=status,
                category="temporary" if status in {502, 503, 504} else "server",
            )
        except ReleasePublishError:
            raise
        except (OSError, http.client.HTTPException) as exc:
            safe_exc = sanitize_message(str(exc), masks)
            if attempt < max_attempts:
                delay = retry_delays[attempt - 1]
                print(
                    f"Network error on {payload.get('action')}: {safe_exc}; "
                    f"retrying in {delay:.1f}s (attempt {attempt}/{max_attempts})..."
                )
                sleep_fn(delay)
                continue
            raise ReleasePublishError(
                f"Network error during '{payload.get('action')}' after {max_attempts} attempts: {safe_exc}",
                category="network",
            ) from exc
        finally:
            if conn is not None:
                try:
                    conn.close()
                except Exception:
                    pass

    raise ReleasePublishError("Exhausted API retry attempts.", category="network")


def _is_already_exists_upload_response(status: int, message: str) -> bool:
    if status == 409:
        return True
    lowered = message.lower()
    return status in {400, 412, 422} and (
        "already exists" in lowered or "duplicate" in lowered or "resource already exists" in lowered
    )


def stream_upload_apk(
    *,
    upload_url: str,
    apk_path: Path,
    upload_method: str = "PUT",
    retry_delays: Sequence[float] = DEFAULT_RETRY_DELAYS,
    timeout: float = 120.0,
    sleep_fn: Callable[[float], None] = time.sleep,
) -> str:
    """
    Stream the APK binary in bounded 64 KiB chunks to the temporary signed upload_url.
    Returns "uploaded" or "already_exists" (when storage rejects overwrite so Step C validates).
    """
    method = upload_method.strip().upper() or "PUT"
    if method != "PUT":
        raise ReleasePublishError(f"Unsupported upload method from prepare: {method}", category="server")

    parsed = urllib.parse.urlsplit(upload_url)
    if parsed.scheme not in {"https", "http"} or not parsed.netloc:
        raise ReleasePublishError("Invalid upload_url returned by prepare.", category="server")

    target = _request_target(parsed)
    file_size = apk_path.stat().st_size
    masks = (upload_url,)
    max_attempts = 1 + len(retry_delays)

    for attempt in range(1, max_attempts + 1):
        conn: http.client.HTTPConnection | None = None
        try:
            conn = _open_connection(parsed, timeout=timeout)
            conn.putrequest(method, target)
            conn.putheader("Content-Type", "application/vnd.android.package-archive")
            conn.putheader("User-Agent", "ZulvazaSellerRelease/1.0")
            conn.putheader("x-upsert", "false")
            conn.putheader("Content-Length", str(file_size))
            conn.endheaders()

            with apk_path.open("rb") as fh:
                while True:
                    chunk = fh.read(CHUNK_SIZE_BYTES)
                    if not chunk:
                        break
                    conn.send(chunk)

            resp = conn.getresponse()
            resp_bytes = resp.read(16384)
            status = resp.status

            if status in {200, 201, 204}:
                return "uploaded"

            err_msg = _extract_error_message(resp_bytes, masks)
            if _is_already_exists_upload_response(status, err_msg):
                print(
                    "Storage object already exists for this release_id (no overwrite performed); "
                    "proceeding to Step C publish verification."
                )
                return "already_exists"

            retryable = status in {408, 429, 500, 502, 503, 504}
            if retryable and attempt < max_attempts:
                delay = retry_delays[attempt - 1]
                print(
                    f"Temporary storage upload response (HTTP {status}); "
                    f"retrying in {delay:.1f}s (attempt {attempt}/{max_attempts})..."
                )
                sleep_fn(delay)
                continue

            raise ReleasePublishError(
                f"APK storage upload failed (HTTP {status}): {err_msg}",
                status_code=status,
                category="upload",
            )
        except ReleasePublishError:
            raise
        except (OSError, http.client.HTTPException) as exc:
            safe_exc = sanitize_message(str(exc), masks)
            if attempt < max_attempts:
                delay = retry_delays[attempt - 1]
                print(
                    f"Network error during APK stream upload: {safe_exc}; "
                    f"retrying in {delay:.1f}s (attempt {attempt}/{max_attempts})..."
                )
                sleep_fn(delay)
                continue
            raise ReleasePublishError(
                f"Network error uploading APK after {max_attempts} attempts: {safe_exc}",
                category="network",
            ) from exc
        finally:
            if conn is not None:
                try:
                    conn.close()
                except Exception:
                    pass

    raise ReleasePublishError("Exhausted upload retry attempts.", category="network")


def publish_android_release(
    *,
    api_url: str,
    secret_token: str,
    apk_path: Path,
    release_id: str,
    release_notes: str,
    mandatory: bool,
    expected_package: str = OFFICIAL_PACKAGE_ID,
    min_version_code: int = 1,
    verify_sdk_tools: bool = True,
    require_sdk_tools: bool = False,
    allow_insecure_localhost: bool = False,
    retry_delays: Sequence[float] = DEFAULT_RETRY_DELAYS,
    sleep_fn: Callable[[float], None] = time.sleep,
) -> PublishOutcome:
    """Execute full validate -> prepare -> stream PUT -> publish flow."""
    token = secret_token.strip()
    if not token:
        raise ReleasePublishError(
            "RELEASE_UPLOAD_SECRET is missing or empty. Configure it in GitHub Actions secrets.",
            category="auth",
        )

    validated_api_url = validate_api_url(api_url, allow_insecure_localhost=allow_insecure_localhost)
    apk_meta = validate_apk_file(
        apk_path,
        expected_package=expected_package,
        min_version_code=min_version_code,
        max_bytes=DEFAULT_MAX_APK_BYTES,
        verify_sdk_tools=verify_sdk_tools,
        require_sdk_tools=require_sdk_tools,
    )
    notes = normalize_release_notes(release_notes)

    print(
        f"Validated APK ({apk_meta.size_bytes} bytes"
        + (f", pkg={apk_meta.package_name}, versionCode={apk_meta.version_code}" if apk_meta.version_code else "")
        + f"). Preparing release_id={release_id}..."
    )

    # Step A: prepare
    prep = post_json_api(
        api_url=validated_api_url,
        secret_token=token,
        payload={"action": "prepare", "release_id": release_id},
        retry_delays=retry_delays,
        sleep_fn=sleep_fn,
    )

    if prep.get("published") is True:
        print(f"Release {release_id} is already published; exiting cleanly without re-upload.")
        return PublishOutcome(
            release_id=str(prep.get("release_id") or release_id),
            status="skipped_already_published",
            version_code=apk_meta.version_code,
            version_name=apk_meta.version_name,
            warning="",
            mandatory=mandatory,
        )

    upload_url_raw = prep.get("upload_url")
    if not isinstance(upload_url_raw, str) or not upload_url_raw.strip():
        raise ReleasePublishError("Server prepare response missing upload_url.", category="server")
    upload_url = upload_url_raw.strip()

    parsed_upload = urllib.parse.urlsplit(upload_url)
    if parsed_upload.scheme != "https" and not (
        allow_insecure_localhost and parsed_upload.scheme == "http" and parsed_upload.hostname in {"127.0.0.1", "localhost"}
    ):
        raise ReleasePublishError("Server prepare returned an invalid upload_url scheme.", category="server")

    upload_method = str(prep.get("upload_method") or "PUT").strip().upper()
    max_bytes_raw = prep.get("max_bytes")
    max_bytes = int(max_bytes_raw) if isinstance(max_bytes_raw, (int, float)) else DEFAULT_MAX_APK_BYTES
    if apk_meta.size_bytes > max_bytes:
        raise ReleasePublishError(
            f"APK size {apk_meta.size_bytes} exceeds server max_bytes {max_bytes}.",
            category="apk",
        )

    # Step B: stream APK binary to temporary signed URL (never log upload_url)
    print(f"Streaming APK binary to private storage host ({redact_url(upload_url)})...")
    stream_upload_apk(
        upload_url=upload_url,
        apk_path=apk_path,
        upload_method=upload_method,
        retry_delays=retry_delays,
        sleep_fn=sleep_fn,
    )

    # Step C: publish (never send version/package/file path; server reads from APK)
    print(f"Publishing release metadata for release_id={release_id} (mandatory={mandatory})...")
    pub = post_json_api(
        api_url=validated_api_url,
        secret_token=token,
        payload={
            "action": "publish",
            "release_id": release_id,
            "release_notes": notes,
            "mandatory": mandatory,
        },
        retry_delays=retry_delays,
        sleep_fn=sleep_fn,
    )

    if pub.get("published") is not True:
        raise ReleasePublishError(
            "Server publish response did not confirm published=true.",
            category="server",
        )

    already_published = pub.get("already_published") is True
    warning_raw = pub.get("warning")
    warning = warning_raw.strip() if isinstance(warning_raw, str) else ""
    resp_ver_code = pub.get("version_code")
    resp_ver_name = pub.get("version_name")

    return PublishOutcome(
        release_id=str(pub.get("release_id") or release_id),
        status="already_published" if already_published else "published",
        version_code=int(resp_ver_code) if isinstance(resp_ver_code, (int, float)) else apk_meta.version_code,
        version_name=str(resp_ver_name) if resp_ver_name else apk_meta.version_name,
        warning=warning,
        mandatory=mandatory,
    )


def format_summary_markdown(outcome: PublishOutcome) -> str:
    status_label = {
        "published": "Published to ZULVAZA",
        "already_published": "Already Published (Safe Retry Confirmed)",
        "skipped_already_published": "Skipped (Release Already Published)",
    }.get(outcome.status, outcome.status)

    ver_text = (
        f"v{outcome.version_name or '?'} (Build {outcome.version_code})"
        if outcome.version_code is not None
        else (f"v{outcome.version_name}" if outcome.version_name else "Verified by server")
    )

    lines = [
        "## ZULVAZA Seller Center Android Release",
        f"- **Result**: {status_label}",
        f"- **Version**: {ver_text}",
        f"- **Mandatory**: `{str(outcome.mandatory).lower()}`",
        f"- **Release ID**: `{outcome.release_id}`",
    ]
    if outcome.warning:
        lines.append(f"- **Warning**: {sanitize_message(outcome.warning)}")
    return "\n".join(lines) + "\n"


def write_step_summary(markdown: str, summary_path: str | None = None) -> None:
    target = summary_path if summary_path is not None else os.environ.get("GITHUB_STEP_SUMMARY", "")
    if not target:
        return
    with open(target, "a", encoding="utf-8") as fh:
        fh.write(markdown)


def main(argv: Sequence[str] | None = None) -> int:
    parser = argparse.ArgumentParser(description="Validate and publish signed Android APK to ZULVAZA.")
    parser.add_argument("--apk", required=True, help="Path to signed release .apk file")
    parser.add_argument("--event", required=True, help="GitHub event name (push, release, or workflow_dispatch)")
    parser.add_argument("--repository", required=True, help="GitHub repository (owner/name)")
    parser.add_argument("--release-id-input", default="", help="Immutable GitHub release ID for release events")
    parser.add_argument("--tag-name", default="", help="Git tag name for release events")
    parser.add_argument("--run-id", default="", help="GitHub Actions run_id for workflow_dispatch events")
    parser.add_argument("--sha", default="", help="Immutable commit SHA for push events")
    parser.add_argument("--version-name", default="", help="Expected release versionName for auto-notes")
    parser.add_argument("--notes-out", default="", help="Optional output file to save normalized release notes")
    parser.add_argument("--min-version-code", type=int, default=1, help="Minimum expected APK versionCode")
    parser.add_argument("--require-sdk-tools", action="store_true", help="Require apksigner and aapt2 checks")
    parser.add_argument(
        "--verify-only",
        action="store_true",
        help="Validate APK signature/package/versionCode and write release notes without uploading to the server",
    )
    args = parser.parse_args(argv)

    api_url = os.environ.get("ZULVAZA_RELEASE_API_URL", "")
    secret_token = os.environ.get("RELEASE_UPLOAD_SECRET", "")
    raw_notes = os.environ.get("INPUT_RELEASE_NOTES", "")
    raw_mandatory = os.environ.get("INPUT_MANDATORY", "false")

    try:
        mandatory = parse_bool_flag(raw_mandatory)
        resolved_notes = (
            normalize_release_notes(raw_notes)
            if raw_notes.strip()
            else build_auto_release_notes(version_name=args.version_name, version_code=args.min_version_code)
        )
        if args.notes_out:
            Path(args.notes_out).write_text(resolved_notes, encoding="utf-8")

        if args.verify_only:
            apk_meta = validate_apk_file(
                Path(args.apk),
                expected_package=OFFICIAL_PACKAGE_ID,
                min_version_code=args.min_version_code,
                max_bytes=DEFAULT_MAX_APK_BYTES,
                verify_sdk_tools=True,
                require_sdk_tools=args.require_sdk_tools,
            )
            print(
                f"APK verified ({apk_meta.size_bytes} bytes"
                + (
                    f", pkg={apk_meta.package_name}, versionCode={apk_meta.version_code}, versionName={apk_meta.version_name}"
                    if apk_meta.version_code is not None
                    else ""
                )
                + ")."
            )
            return 0

        stable_release_id = compute_release_id(
            repository=args.repository,
            event_name=args.event,
            release_id=args.release_id_input,
            tag_name=args.tag_name,
            run_id=args.run_id,
            commit_sha=args.sha,
        )
        outcome = publish_android_release(
            api_url=api_url,
            secret_token=secret_token,
            apk_path=Path(args.apk),
            release_id=stable_release_id,
            release_notes=resolved_notes,
            mandatory=mandatory,
            min_version_code=args.min_version_code,
            require_sdk_tools=args.require_sdk_tools,
        )
        summary = format_summary_markdown(outcome)
        write_step_summary(summary)
        print(summary.strip())
        return 0
    except (ReleasePublishError, ValueError) as exc:
        safe_msg = sanitize_message(str(exc), (secret_token,))
        fail_summary = (
            "## ZULVAZA Seller Center Android Release Failed\n"
            f"- **Error**: {safe_msg}\n"
        )
        write_step_summary(fail_summary)
        print(f"ERROR: {safe_msg}", file=sys.stderr)
        return 1


if __name__ == "__main__":
    sys.exit(main())
