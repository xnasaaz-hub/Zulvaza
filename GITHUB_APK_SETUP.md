# GitHub APK Build & Signing Setup — Seller Center

This project includes a GitHub Actions workflow at `.github/workflows/build-apk.yml` that runs unit tests, builds, and signs a single universal APK artifact on every push to `main` (GitHub Releases disabled).

## 1. Current Signing Status
- **Debug Fallback APK (`debug.keystore`)**: Built (`*-debug.apk`) using `debug.keystore.base64` only when release secrets are not configured.
- **Release Signed APK (`my-upload-key.jks`)**: Built (`*-release.apk`) automatically with R8 shrinking (`isMinifyEnabled = true`, `isShrinkResources = true`) once your 3 signing secrets are added to GitHub (`upload` key alias).

## 2. Create Your Release Signing Key (One-Time)

### Option A: Directly Inside GitHub (No PC Required)
1. Open your GitHub repository → **Actions** tab → **Generate Signing Key & Base64 File**.
2. Click **Run workflow**, enter your store details (`CN`, `OU`, City, Province, Country) and choose a `store_password` & `key_password` (min 6 characters).
3. Download the **`zulvaza-signing-key-files`** ZIP artifact — it contains `my-upload-key.jks`, `RELEASE_KEYSTORE_BASE64.txt`, and `HOW_TO_ADD_SECRETS_URDU.txt`.
4. Keep `my-upload-key.jks` backed up safely outside the repo, copy `RELEASE_KEYSTORE_BASE64.txt` for Step 3 below, and delete that workflow run after downloading.

### Option B: On Your Computer (with Java JDK installed)
```bash
keytool -genkeypair -v -keystore my-upload-key.jks \
  -alias upload -keyalg RSA -keysize 2048 -validity 10000 \
  -dname "CN=ZULVAZA, OU=ZULVAZA, O=ZULVAZA, L=Quetta, ST=Balochistan, C=PK"
```

Convert the `.jks` file to a single-line Base64 string:
- **Linux / macOS**: `base64 -w 0 my-upload-key.jks` (macOS: `base64 -i my-upload-key.jks | tr -d '\n'`)
- **Windows PowerShell**: `[Convert]::ToBase64String([IO.File]::ReadAllBytes("my-upload-key.jks"))`

> Keep `my-upload-key.jks` and your passwords backed up safely outside the repo. Never commit `.jks` files to GitHub.

## 3. Add 3 Secrets in GitHub
Open your GitHub repository → **Settings → Secrets and variables → Actions → New repository secret**, and add:
1. `RELEASE_KEYSTORE_BASE64` — the Base64 string from Step 2
2. `STORE_PASSWORD` — your keystore password
3. `KEY_PASSWORD` — your `upload` key password

## 4. Automatic Versioning & Signed APK Artifacts
1. Every push to `main` (or manual **Run workflow** in **Actions**) automatically increments `versionCode` and `versionName` (`1.3.<run_number>`) and uploads the signed universal APK as a workflow artifact (`zulvaza-seller-apk`). GitHub Releases are disabled.
2. Firebase & ProGuard keep rules (`app/src/main/res/raw/keep.xml` and `app/proguard-rules.pro`) ensure Google Services configuration is preserved in shrunk release builds.
