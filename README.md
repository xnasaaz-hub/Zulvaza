# ZULVAZA Seller Center — Android App & Automated APK Release

Official Android Seller Center app (`com.zulvaza.sellercenter`, Kotlin + Jetpack Compose, Gradle `9.3.1`, JDK `21`, AGP `9.1.1`).

## Required GitHub Secrets & Variables

Open **GitHub Repository -> Settings -> Secrets and variables -> Actions**:

### 1. Android Signing Secrets (Required — Preserve Existing Keystore)
Matches `signingConfigs.release` in `app/build.gradle.kts` (`keyAlias = "upload"`):
- `RELEASE_KEYSTORE_BASE64`: Single-line Base64 string of your existing `my-upload-key.jks` keystore (**never generate a new key per build or commit `.jks` files**).
- `STORE_PASSWORD`: Existing keystore password.
- `KEY_PASSWORD`: Existing `upload` key alias password.

### 2. ZULVAZA Release Upload Configuration (Required for `.github/workflows/release-app.yml`)
- **Secret** `RELEASE_UPLOAD_SECRET`: Token generated in ZULVAZA's secure form (never paste in chat/source/logs).
- **Variable** `ZULVAZA_RELEASE_API_URL` (under **Variables** tab): `https://sellercenter.zulvaza.com/api/public/app-release-upload` (also supported if placed in Secrets).

> Never use `RELEASE_UPLOAD_SECRET` as an Android signing credential, and never commit secrets or private storage URLs.

## Automatic & Manual Release Workflow (`.github/workflows/release-app.yml`)

- **Push to `main` / `master`**: Automatically computes an increasing `versionCode` & `versionName`, generates release notes from git commits (`<= 4000` chars), builds & signs the Release APK, verifies signature (`apksigner`) and package (`aapt2`), uploads & publishes to **ZULVAZA**, and creates a **GitHub Release** (`v<versionName>`) with the APK and notes attached.
- **Published GitHub Release (`release: published`)**: Uses the release tag and release body as notes to build, verify, and publish to ZULVAZA without creating duplicate releases.
- **Manual test run (`workflow_dispatch`)**:
  1. Go to **Actions -> ZULVAZA Seller Center Release -> Run workflow**.
  2. Enter `release_notes` (or leave empty to auto-generate from commits), choose `mandatory` (`false` or `true`), and optionally specify `override_version_code` if jumping past an earlier manual build.
  3. On failure before publish (tests, signing verification, or temporary `503`), click **Re-run all jobs** / **Re-run failed jobs** — the workflow reuses the exact same deterministic UUIDv5 `release_id`, `versionCode`, `release_notes`, and `mandatory` flag cleanly without overwriting or duplicating releases.

See [`GITHUB_APK_SETUP.md`](GITHUB_APK_SETUP.md) for detailed keystore encoding and troubleshooting steps.

## Local Verification Commands

```bash
# Android unit + Robolectric tests
./gradlew :app:testDebugUnitTest --no-daemon --console=plain

# Release uploader + security/protocol unit tests
python3 -m unittest discover -s scripts -p "test_*.py" -v
```
