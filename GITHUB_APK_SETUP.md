# GitHub APK Build, Signing & ZULVAZA Release Setup — Seller Center

This repository uses two GitHub Actions workflows:
- `.github/workflows/release-app.yml`: Automatically runs tests, computes an increasing version, generates release notes from commits, builds & verifies a signed release APK (`com.zulvaza.sellercenter`), publishes it to **ZULVAZA** via `scripts/zulvaza_release.py`, and creates a GitHub Release on every push to `main`/`master`, published GitHub release, or manual workflow dispatch.
- `.github/workflows/build-apk.yml`: Pull-request verification check only (runs unit tests + debug build with zero secrets).

## 1. Required Android Signing Secrets (Existing Release Key Only)

`app/build.gradle.kts` reads your existing release keystore using:
- Keystore path: `KEYSTORE_PATH` (decoded temporarily in CI outside `app/src/`, never committed)
- Key alias: `upload`
- Passwords: `STORE_PASSWORD` and `KEY_PASSWORD`

Add these 3 **Repository Secrets** under **GitHub -> Settings -> Secrets and variables -> Actions -> Secrets**:
1. `RELEASE_KEYSTORE_BASE64` — single-line Base64 of your **existing** `my-upload-key.jks`
   - Linux/macOS: `base64 -w 0 my-upload-key.jks` (macOS: `base64 -i my-upload-key.jks | tr -d '\n'`)
   - Windows PowerShell: `[Convert]::ToBase64String([IO.File]::ReadAllBytes("my-upload-key.jks"))`
2. `STORE_PASSWORD` — keystore password for `my-upload-key.jks`
3. `KEY_PASSWORD` — key password for the `upload` alias

> **Important:** Always reuse your existing release keystore so installed users of `com.zulvaza.sellercenter` can update cleanly. Do **not** generate a new keystore per release. (`generate-signing-key.yml` is strictly a one-time helper if no release key exists yet.)

## 2. Required ZULVAZA Release Endpoint Config

Under **GitHub -> Settings -> Secrets and variables -> Actions**:
1. **Secrets -> New repository secret**:
   - `RELEASE_UPLOAD_SECRET` = token generated from ZULVAZA's secure form (separate from Android signing secrets).
2. **Variables -> New repository variable**:
   - `ZULVAZA_RELEASE_API_URL` = `https://sellercenter.zulvaza.com/api/public/app-release-upload`
   *(If already saved under Secrets instead of Variables, the workflow also reads `secrets.ZULVAZA_RELEASE_API_URL`.)*

## 3. Manual Test Run & Safe Rerun Guide

### Manual Test Run (`workflow_dispatch`)
1. Open **Actions -> ZULVAZA Seller Center Release -> Run workflow**.
2. Fill in `release_notes` (max 4000 characters) and select `mandatory` (`false` for optional update, `true` for mandatory).
3. Ensure the computed `versionCode` is strictly higher than all previously published ZULVAZA releases (you can also enter `override_version_code` if needed).
4. Run the workflow. If unit tests, Python helper tests, `apksigner` signature check, or `aapt2` package/version checks fail, nothing is uploaded or published.

### Safe Rerun Behavior
- **Click "Re-run all jobs" (or "Re-run failed jobs")** on the same failed workflow run:
  - `release_id` is a deterministic **UUIDv5** derived from repository + immutable GitHub release/run identity (`github.event.release.id` + `tag_name`, or `github.run_id`).
  - `versionCode`, `release_notes`, and `mandatory` remain identical across reruns.
  - Step A (`prepare`) exits cleanly if already published; Step B streams the APK with `x-upsert: false` and hands off to Step C (`publish`) without overwriting if the storage object already exists; Step C treats `already_published: true` as a safe retry.
- Do **not** edit a published GitHub release's body to re-publish with the same ID (`release` triggers only on `published`). Create a new GitHub Release / new workflow run with a higher `versionCode` for subsequent updates.
