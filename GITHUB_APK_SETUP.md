# GitHub APK Build & Signing Setup — ZULVAZA Seller Center

This project includes a GitHub Actions workflow at `.github/workflows/build-apk.yml` that builds, signs, and publishes a **GitHub Release** automatically on every push to `main` (so in-app **Check for Updates** immediately detects new versions).

## 1. Current Signing Status
- **Debug APK & Base AAB (`debug.keystore`)**: Automatically built (`*-debug.apk` and `*-debug.aab`) and signed during every workflow run using the repository's `debug.keystore.base64`. Good for testing and sideloaded debug updates.
- **Release APK & Base AAB (`my-upload-key.jks`)**: Automatically built (`*-release.apk` and Play-ready base `*-release.aab`) and signed once you add your 3 signing secrets to GitHub. `app/build.gradle.kts` expects key alias `upload`.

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

Then convert the `.jks` file to a single-line Base64 string:
- **Linux / macOS**: `base64 -w 0 my-upload-key.jks` (macOS: `base64 -i my-upload-key.jks | tr -d '\n'`)
- **Windows PowerShell**: `[Convert]::ToBase64String([IO.File]::ReadAllBytes("my-upload-key.jks"))`

> Keep `my-upload-key.jks` and your passwords backed up safely outside the repo. Never commit `.jks` files to GitHub.

## 3. Add 3 Secrets in GitHub
Open your GitHub repository → **Settings → Secrets and variables → Actions → New repository secret**, and add:
1. `RELEASE_KEYSTORE_BASE64` — the Base64 string from step 2
2. `STORE_PASSWORD` — your keystore password
3. `KEY_PASSWORD` — your `upload` key password

## 4. Automatic Versioning & Releases
1. Every push to `main` (or manual **Run workflow** in **Actions**) automatically increments `versionCode` and `versionName` (`1.3.<run_number>`) and creates a fresh **Latest** GitHub Release (`v1.3.<run_number>`).
2. When your 3 signing secrets are configured, GitHub Releases publishes your **signed slim Release APKs** (`arm64-v8a` for modern phones and `armeabi-v7a` for 32-bit phones) plus your **Play Store `.aab` base bundle** (`*-play-store.aab`).
3. Inside ZULVAZA Seller Center → **Settings → App Updates → Check for Updates**, sellers see the new release and can open the download safely in their browser.
4. To eliminate Play Protect / OEM "unverified source" sideload notices for all buyers and sellers, upload the signed `*-play-store.aab` bundle to **Google Play Console**.

> **Important Android Rule**: A Debug-signed app can only update in-place to a newer Debug APK, and a Release-signed app can only update in-place to a newer Release APK signed with the same keystore.
