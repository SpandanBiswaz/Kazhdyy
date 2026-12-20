# Kazhdyy

**Kazhdyy** (`com.kazhdyy.whiteboard`) — A lightweight, low-latency Android whiteboard & Class 10 NCERT study companion built for horizontal school smartboards (2–4 GB RAM) and mobile phones.

> **`v3.1`** • **© Class X-C 2026-27** • Developed by **Spandan Biswas**

---

## Key Features

### Subjects Hub (Home Screen)
- Responsive obsidian-slate grid (`#111318`) with live stroke previews (`home_bg.jpg` backdrop at `0.65f` alpha).
- Isolated per-subject storage (`filesDir/kazhdyy_boards/board_<id>.json`).
- Real-time search, filters (`All`, `Recent`, `Starred`), and instant **Untitled** board creation.
- **Automatic & Manual GitHub Release Update Checker:** Checks `SpandanBiswaz/Kazhdyy` releases silently in the background on every app launch — plus a manual **`Check for Updates`** button inside the About dialog — using only `HttpURLConnection` + `org.json.JSONObject` (zero extra networking libraries). Streams updates strictly in-app into app-private storage (`filesDir/updates/kazhdyy-vX.Y.apk`) with a live cobalt **progress bar (`0%–100%`)**, atomic `.part` → `.apk` rename, validated APK caching (showing **`Ready to restart (vX.Y)`** with a **`Restart`** button in About if dismissed), stale APK cleanup, and **`PackageInstaller.Session`** install with `MY_PACKAGE_REPLACED` auto-relaunch.

### Smooth Two-Layer Canvas
- Cached offscreen bitmap + live Bézier-smoothed ink for responsive writing on low-end smartboards.
- **Pen / Highlighter / Eraser / Vanishing Laser Pointer** with a dedicated **Zoom & Move** tool across single-board docks, dual-board docks, and the Pen popover.
- **Palm-to-Erase** for temporary quick-erasing without switching the active toolbar tool.
- Instant **2-finger Undo / 3-finger Redo** (`< 220ms` quick tap) and **2-finger pinch-to-zoom** while writing.
- **10-second dirty-flag atomic auto-save** via `AtomicFileStore.kt`.

### True Independent Dual Board Mode
- Split-screen two-board writing with mirrored mini toolbars.
- Clean **stroke merging on exit** so work from both panes is preserved.

### Attached NCERT & Local PDF Layer
- Built-in **Class 10 NCERT chapter catalog** (Mathematics, Science, and full Social Science: History, Geography, Civics, Economics) plus local PDF picker (`ACTION_OPEN_DOCUMENT`).
- Acts as a **pinned document card** sized to actual page aspect ratio with touch pass-through outside the card, **unified zoom/pan** (`TransformOrigin(0f, 0f)`), attached control strip, resize handle, **Draw / Pan** mode toggle, and **Custom Region Snip-to-Board** (drag any rectangle over a PDF page with `Snip`, `Full Page`, and `Cancel` pills). Snipped images preserve their true aspect ratio and zoom/pan seamlessly with whiteboard strokes.
- Lazy single-page `PdfRenderer` caching using **`Bitmap.Config.ARGB_8888`** (required by Android's `PdfRenderer`), capped at **`1080×1440`** with deferred `.recycle()` to stay under **100 MB RAM**.

### Compact Extra Tools Popover
- Sleek 3-tab menu (`Geometry | Study | Board`):
  - **Geometry:** Ruler, Protractor, Compass, Set Squares, Coordinate Axes & Graph Plotter.
  - **Study:** Study Tape, Formula Stamps, Mini Calculator, Countdown Timer.
  - **Board:** QuickShape (polygon-first snapping), speed-based Scratch-Out erase (`event.eventTime`, `>= 1.25f px/ms` tuned gate), and PNG/PDF Export.

---

## Build & Install (Windows CMD)

```bat
.\gradlew.bat compileDebugKotlin testDebugUnitTest --no-daemon
.\gradlew.bat assembleRelease --no-daemon
copy /Y "app\build\outputs\apk\release\app-release.apk" "kazhdyy-v3.1.apk"
```

- **Versioning Plan:** `v3` → `v3.1` → `v3.2` → … → `v3.9` → `v4.0`.
- **Output APK:** `app/build/outputs/apk/release/app-release.apk` (copied locally as `kazhdyy-v3.1.apk` / `kazhdyy-vX.Y.apk`).
- **Release APKs** are excluded from Git via `.gitignore` — distribute them via GitHub Releases.

---

## Repository Docs

- [AGENTS.md](AGENTS.md) — Shared AI model handbook, `< 100 MB` RAM guardrails, architecture map, and documentation protocol.
- [UPDATES.md](UPDATES.md) — User-facing changelog and version history (`v1.9` → `v3.1`).
- [SELF.md](SELF.md) — Engineering diary documenting root causes, subtle invariants, and device-test watch items.

---

## Credits & Version

- **Version:** `v3.1` (`versionName = "3.1"`, `versionCode = 12`)
- **Copyright:** `© Class X-C 2026-27`
- **Developer:** **Spandan Biswas**
