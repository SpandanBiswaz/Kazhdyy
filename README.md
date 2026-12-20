<div align="center">

<img src="site/favicon.png" width="76" alt="Kazhdyy Logo" />

# Kazhdyy

*Lightweight Android whiteboard & Class 10 NCERT study companion built for horizontal school smartboards (2–4 GB RAM) and mobile phones.*

<p align="center">
  <a href="https://kazhdyy.pages.dev"><img src="https://img.shields.io/badge/Web-kazhdyy.pages.dev-3B82F6?style=for-the-badge&logo=cloudflare&logoColor=white" alt="Website"></a>
  <a href="https://github.com/SpandanBiswaz/Kazhdyy/releases/latest"><img src="https://img.shields.io/badge/Release-v3.1-2563EB?style=for-the-badge&logo=github" alt="Latest Version"></a>
  <img src="https://img.shields.io/badge/Platform-Android_7.0%2B-14171D?style=for-the-badge&logo=android&logoColor=3B82F6" alt="Platform">
  <img src="https://img.shields.io/badge/RAM-%3C_100_MB-14171D?style=for-the-badge&logo=databricks&logoColor=3B82F6" alt="RAM Budget">
  <img src="https://img.shields.io/badge/Kotlin-100%25-14171D?style=for-the-badge&logo=kotlin&logoColor=3B82F6" alt="Kotlin">
</p>

### **[⬇ Download Latest APK](https://kazhdyy.pages.dev)** • **[📦 All Releases](https://github.com/SpandanBiswaz/Kazhdyy/releases)** • **[📋 Changelog (UPDATES.md)](UPDATES.md)**

</div>

---

## Core Features & Architecture

| Area | Highlights |
| :--- | :--- |
| **Subjects Hub** | Isolated per-subject boards (`filesDir/kazhdyy_boards/`), live stroke previews, search/filters, and 10-second atomic auto-save. |
| **Smart Inking & Gestures** | Low-latency Bézier smoothing, Pen/Highlighter/Laser, velocity-based scratch-out erase, palm-to-erase protection, and 2/3-finger Undo & Redo. |
| **Class 10 NCERT PDFs** | Built-in Math, Science, and Social Science catalog, pinned PDF card with true zoom, zero-offset ink writing, and custom region snip-to-board. |
| **Dual Board Split Mode** | Independent left and right split-screen whiteboards with mirrored toolbars and clean stroke merging on exit. |
| **Classroom Tools** | Ruler, protractor, compass, graph plotter, QuickShape snapping, handwriting-to-text, study timer, calculator, and PNG/PDF export. |
| **In-App Updates** | Background GitHub release checks, app-private APK streaming with progress bar (`0%–100%`), cached restart, and `PackageInstaller.Session`. |

---

## 🚀 Installation & Quick Start

1. Visit **[kazhdyy.pages.dev](https://kazhdyy.pages.dev)** or download the latest release APK from **[GitHub Releases](https://github.com/SpandanBiswaz/Kazhdyy/releases/latest)**.
2. Install the `.apk` on your Android device or school smartboard (allow *Install unknown apps* if prompted).
3. Future updates download and install automatically right inside the app.

<details>
<summary><b>🛠️ Developer Build & Release Guide (Windows CMD)</b></summary>

```bat
# Compile Kotlin & run unit tests
.\gradlew.bat compileDebugKotlin testDebugUnitTest --no-daemon

# Assemble release APK
.\gradlew.bat assembleRelease --no-daemon

# Copy output for distribution
copy /Y "app\build\outputs\apk\release\app-release.apk" "kazhdyy-v3.1.apk"
```

</details>

---

## 📚 Repository Documentation

- **[AGENTS.md](AGENTS.md)** — Shared AI engineering handbook, RAM guardrails (< 100 MB), architecture map, and documentation protocol.
- **[UPDATES.md](UPDATES.md)** — User-facing changelog and complete version history (`v1.9` → `v3.1`).
- **[SELF.md](SELF.md)** — Engineering diary documenting root causes, subtle invariants, and device test watch items.
- **[site/](site/)** — Single-page landing website source (`index.html` + `favicon.png`) for `kazhdyy.pages.dev`.

---

<div align="center">

© Class X-C 2026–27 • Developed by **Spandan Biswas**

</div>
