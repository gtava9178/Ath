# RootBox: Virtual Android Sandbox & Isolated Fake Root

[![Build & Release Debug APK](https://github.com/OWNER/REPO/actions/workflows/build-apk.yml/badge.svg)](https://github.com/OWNER/REPO/actions/workflows/build-apk.yml)
[![Android](https://img.shields.io/badge/Platform-Android%207.0%2B-green.svg)](https://android.com)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.0%2B-purple.svg)](https://kotlinlang.org)
[![Material 3](https://img.shields.io/badge/Design-Material%203-blue.svg)](https://m3.material.io)

**RootBox** is a lightweight, user-space virtual Android sandbox environment designed to clone, isolate, and run Android applications with simulated root permissions (Fake UID 0 / Superuser interception) without modifying or rooting the host device.

---

## 📥 How to Download the APK

### 1. Direct Download from GitHub Releases (Recommended)
1. Go to the **[Releases](../../releases)** tab on GitHub.
2. Select the latest release.
3. Under **Assets**, click **`RootBox-debug.apk`** to download directly to your Android device or computer.
4. Install the APK on your device (enable "Install unknown apps" if prompted).

### 2. Download from GitHub Actions Run Artifacts
1. Go to the **[Actions](../../actions/workflows/build-apk.yml)** tab.
2. Click on the latest completed workflow run.
3. Scroll down to the **Artifacts** section at the bottom of the summary page.
4. Click on **`RootBox-debug-apk`** to download the ZIP file containing the APK.

---

## ⚙️ Triggering Automatic Builds

### Automated Triggers:
- **Push to `main` or `master`:** Automatically compiles the debug APK and publishes a new release.
- **Git Tags (`v*`):** Pushing a version tag (e.g. `git tag v1.0.0 && git push origin v1.0.0`) automatically publishes a tagged release.

### Manual Trigger (Workflow Dispatch):
1. Navigate to **Actions** → **Build & Release Debug APK**.
2. Click **Run workflow**.
3. (Optional) Provide a custom release tag or choose whether to publish to GitHub Releases.
4. Click **Run workflow** — the build will start immediately and finish within ~1-2 minutes.

---

## 🛠️ Local Development & Building

To build the APK locally on your machine:

```bash
# Clone the repository
git clone https://github.com/OWNER/REPO.git
cd REPO

# Ensure the debug keystore is decoded
if [ -f debug.keystore.base64 ]; then
  base64 -d debug.keystore.base64 > debug.keystore
fi

# Build debug APK
./gradlew assembleDebug

# Output APK location:
# app/build/outputs/apk/debug/app-debug.apk
```

---

## 🚀 Key Features

- **Application Cloning & Virtual Isolation:** Clones installed applications via `PackageManager`, isolating data directories to internal private storage (`virtual_space/data/<package_name>`).
- **Simulated Superuser & Fake Root:** Intercepts `su` binary queries (`/system/bin/su`), simulates root permission granting, and spoofs process identity to UID 0.
- **Root Policy Control:** Granular per-app permission policies (Always Granted, Interactive Prompt, or Denied).
- **Interactive Superuser Prompt:** In-app authorization prompt simulating real SuperSU/Magisk request dialogs.
- **Diagnostic Terminal Logs:** Real-time logging of virtual filesystem redirection, package cloning events, and root calls.
- **Cyberpunk Material 3 Interface:** Responsive dark theme optimized for system engineering inspection.
