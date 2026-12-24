<div align="center">
  <img src="app/src/main/res/mipmap-xxxhdpi/ic_launcher.png" width="128" height="128" alt="Pixel Installer Icon">
  <h1>Pixel Installer</h1>
  <p>A modern, powerful Android package manager and sideloading tool for Phones and Tablets.</p>

  <p>
    <a href="https://github.com/hoanghuysoft/pixel-installer/releases">
      <img src="https://img.shields.io/github/v/release/hoanghuysoft/pixel-installer" alt="Latest Release">
    </a>
    <a href="https://github.com/hoanghuysoft/pixel-installer/releases">
      <img src="https://img.shields.io/github/downloads/hoanghuysoft/pixel-installer/total" alt="Downloads">
    </a>
    <a href="LICENSE">
      <img src="https://img.shields.io/badge/License-GPL--3.0--only-blue.svg" alt="License">
    </a>
  </p>

  <h4>Download</h4>
  <p>
    <a href="https://github.com/hoanghuysoft/pixel-installer/releases">
      <img src="https://raw.githubusercontent.com/NeoApplications/Neo-Backup/034b226cea5c1b30eb4f6a6f313e4dadcbb0ece4/badge_github.png" height="55" alt="GitHub Release">
    </a>
  </p>
</div>

---

Pixel Installer is a fork of [Universal Installer](https://github.com/pass-with-high-score/universal-installer), rebuilt for phones and tablets only: the standard system installer engine, the `opensource` flavor, and no Play services, Firebase, telemetry, or privileged install backends.

---

## Supported Platforms

| Platform | Module | Description |
| :--- | :--- | :--- |
| 📱 **Phone & Tablet** | `:app` | Material 3 UI, dynamic colors & spring animations |

---

## Supported Formats

- **Single APK**: `.apk`
- **Split APK Bundles**: `.apks`, `.xapk`, `.apkm`, `.apk+`
- **Manual Splits**: Merge multiple individual `.apk` files into a single installation session
- **Game Data**: Automatic extraction & background placement of `.obb` expansion files

---

## Key Features

- **⚡ Standard System Installer**:
  - Installs through the Android system installer ([Ackpine](https://ackpine.solrudev.ru/) core) — no Shizuku, no root, no silent or privileged installs.

- **🔑 Keystore Library**:
  - Import your own `.jks` / `.p12` keystores in Settings and re-sign an APK with them during installation.

- **📦 Seamless OBB Support**:
  - Auto-extracts `.obb` files from XAPK/APKM archives directly to `Android/obb/<package>/`.
  - Attach standalone OBB files to APK installs.
  - Multi-tier write strategy: Direct I/O or Storage Access Framework (SAF).

- **🛡️ VirusTotal Security**:
  - Automatic SHA-256 hash lookup before install.
  - Engine detection breakdown (malicious, suspicious, clean).
  - On-demand file upload scan for unindexed packages (up to 650 MB).

- **🌐 Local Sharing & Send to TV**:
  - Built-in HTTP server and web dashboard for transferring APKs from PC or mobile browser.
  - Push packages directly to Android TV via QR code scanning.
  - Optional PIN security for local network access.

- **🔄 App Updates**:
  - Track installed apps and check for new releases from GitHub, APKMirror, and other sources, with Markdown changelogs.

- **🗂️ App Manager**:
  - Inspect installed user & system apps with rich details (SDK targets, size, permissions, signatures).
  - Sort and filter by name, install date, size, or last used time.
  - Batch uninstall with detailed status logs.

- **📥 Remote Downloader & Intake**:
  - Download APK packages directly from web URLs with download history.
  - Deep-link and intent handling to open packages from browsers, messaging apps, and file managers.

---

## Tech Stack

- **UI**: [Jetpack Compose](https://developer.android.com/jetpack/compose), Material 3
- **Installer Engine**: [Ackpine](https://ackpine.solrudev.ru/) (core)
- **Networking**: [Ktor](https://ktor.io/)
- **Storage & Async**: [Room](https://developer.android.com/training/data-storage/room), [DataStore](https://developer.android.com/topic/libraries/architecture/datastore), [WorkManager](https://developer.android.com/topic/libraries/architecture/workmanager)
- **Dependency Injection**: [Koin](https://insert-koin.io/)

---

## Project Structure

```text
├── app/        # Android Phone & Tablet application (includes in-app update checking)
└── core/       # Shared engine (package parsing, installers, storage, networking)
```

---

## Building from Source

### Prerequisites
- Android Studio Ladybug or newer
- JDK 21
- Android SDK 37

### Build Commands
```bash
# Build Phone app (open-source flavor, release)
./gradlew :app:assembleOpensourceRelease

# Build Phone app (open-source flavor, debug)
./gradlew :app:assembleOpensourceDebug
```

> **Note:** Pixel Installer ships only the `opensource` flavor — there is no Play build
> and no Firebase in this fork.

---

## Contributing & License

- **Issues & Requests**: [GitHub Issues](https://github.com/hoanghuysoft/pixel-installer/issues)
- **License**: [GNU General Public License v3.0 (GPL-3.0)](LICENSE)
- **Maintainer**: [hoanghuysoft](https://github.com/hoanghuysoft)
