# AGENTS.md — Shared Engineering Handbook for Kazhdyy

Every AI model working in this repository MUST read `AGENTS.md`, `UPDATES.md`, and `SELF.md` before starting any task.

## 1. Project Identity
- **App:** Kazhdyy (`com.kazhdyy.whiteboard`)
- **Platform:** Native Android, Kotlin + Jetpack Compose (`minSdk 24`, `compileSdk 35`, `targetSdk 35`, Java 17)
- **Target Hardware:** Low-end **horizontal school smartboards (2–4 GB RAM)** and mobile phones.
- **Core Philosophy:** Fast, offline-first, low-memory, zero-bloat classroom whiteboard with integrated NCERT textbook PDF reader and annotation layers.

## 2. Hard Guardrails
- **Strict RAM Budget (< 100 MB):**
  - `LazyPdfPageRenderer.kt` **MUST** use `Bitmap.Config.ARGB_8888` — Android's `PdfRenderer.Page.render()` throws an exception on `RGB_565`.
  - Keep the **`1080×1440`** bitmap resolution cap and deferred `.recycle()` so bitmaps are never recycled while still drawn.
- **Data Integrity & Persistence:**
  - All board saves use **atomic JSON writes** (`filesDir/kazhdyy_boards/` via `AtomicFileStore.kt`).
  - Preserve the **10-second dirty-flag auto-save** cycle.
- **Input Ergonomics:**
  - **Palm-to-Erase** must **NEVER** switch the active toolbar tool.
  - Keep single-board and dual-board `CenterToolDock` call sites in sync whenever adding/changing tools.
- **Editing Discipline:**
  - Always inspect existing files before editing.
  - Never leave stubs, TODO placeholders, or partial refactors.

## 3. Architecture Map
- `app/src/main/java/com/kazhdyy/whiteboard/ui/home/HomeScreen.kt` — Home gallery, board cards, About dialog, Update Found dialog, `home_bg.jpg` backdrop.
- `app/src/main/java/com/kazhdyy/whiteboard/update/AppUpdateChecker.kt` — Lightweight GitHub Release update checker (`HttpURLConnection` + `org.json.JSONObject`), in-app streaming downloader into `filesDir/updates/`, cached APK validator, and `PackageInstaller.Session` installer.
- `app/src/main/java/com/kazhdyy/whiteboard/ui/board/WhiteboardScreen.kt` — Main board UI, `CenterToolDock` call sites (single & dual board), overlays, PDF docking.
- `app/src/main/java/com/kazhdyy/whiteboard/canvas/WhiteboardCanvasView.kt` — Core ink/touch engine, palm-to-erase, scratch-out gesture, zoom/pan transform, rendering.
- `app/src/main/java/com/kazhdyy/whiteboard/ui/board/WhiteboardViewModel.kt` — Board state, tool state, undo/redo, dirty-flag auto-save orchestration.
- `app/src/main/java/com/kazhdyy/whiteboard/canvas/BoardPaneController.kt` — Per-pane controller for single/dual board mode and dual-exit stroke merge.
- `app/src/main/java/com/kazhdyy/whiteboard/ui/pdf/FloatingPdfWindow.kt` — Floating and attached full-board PDF reader, pan/annotate controls, snip-to-board.
- `app/src/main/java/com/kazhdyy/whiteboard/pdf/PdfInkOverlayView.kt` — PDF annotation ink layer sharing unified zoom/pan transform.
- `app/src/main/java/com/kazhdyy/whiteboard/pdf/LazyPdfPageRenderer.kt` — Memory-safe `PdfRenderer` wrapper (`ARGB_8888`, `1080×1440` cap, deferred `.recycle()`).
- `app/src/main/java/com/kazhdyy/whiteboard/canvas/ShapeRecognizer.kt` — Heuristic shape recognition for drawn strokes.
- `app/src/main/java/com/kazhdyy/whiteboard/ui/tools/ExtraToolsPanel.kt` — Compact 3-tab extra classroom tools panel (geometry, 3D shapes, graph plotter, etc.).
- `app/src/main/java/com/kazhdyy/whiteboard/pdf/NcertCatalog.kt` — Built-in NCERT textbook catalog (including full Class 10 Social Science).
- `app/src/main/java/com/kazhdyy/whiteboard/ui/theme/Theme.kt` — Material 3 colors, typography, and smartboard-friendly contrast tokens.

## 4. Build & Release Workflow (Windows CMD)
```bat
.\gradlew.bat compileDebugKotlin testDebugUnitTest --no-daemon
.\gradlew.bat assembleRelease --no-daemon
copy /Y "app\build\outputs\apk\release\app-release.apk" "kazhdyy-v3.apk"
```
### Versioning Plan (v3+)
- Use clean short versioning: **`v3` → `v3.1` → `v3.2` → … → `v3.9` → `v4.0`**.
- Release APK naming: **`kazhdyy-v3.apk`**, **`kazhdyy-v3.1.apk`**, **`kazhdyy-v3.2.apk`**, …, **`kazhdyy-v4.0.apk`** (matched by regex `^kazhdyy-v\d+(\.\d+)*\.apk$`).

### Mandatory Release Rule (All Future Versions)
- Do **NOT** commit `.apk` files into git history (keep them ignored via `.gitignore`).
- After every verified build (`compileDebugKotlin`, `testDebugUnitTest`, `assembleRelease`):
  1. Copy `app\build\outputs\apk\release\app-release.apk` to **`kazhdyy-vX.apk`** / **`kazhdyy-vX.Y.apk`** (e.g. `kazhdyy-v3.apk`, `kazhdyy-v3.1.apk`).
  2. Update **`README.md`**, **`UPDATES.md`** (user-facing changelog), and **`SELF.md`** (engineering diary).
  3. Commit and push source + docs to `origin main`:
     `git add . && git commit -m "vX.Y: <short summary>" && git push origin main`
  4. **Publish a GitHub Release** for tag `vX.Y` (or `v3`) attaching `kazhdyy-vX.Y.apk` with the latest `UPDATES.md` section as the release update log:
     - If `gh` CLI is installed and authenticated, run:
       `gh release create vX.Y kazhdyy-vX.Y.apk --title "Kazhdyy vX.Y" --notes-file <release_notes.md>`
     - If `gh` is NOT installed, print the exact ready-to-paste release title, tag, and markdown notes so the user can drag-and-drop `kazhdyy-vX.Y.apk` onto `https://github.com/SpandanBiswaz/Kazhdyy/releases/new`.

## 5. Documentation Protocol (Mandatory After Every Task)
1. **Before starting:** Read `AGENTS.md`, `UPDATES.md`, and `SELF.md`.
2. **After completing a task (before committing):**
   - Append a concise user-facing entry to `UPDATES.md` (what changed / fixed / added).
   - Append a concise engineering note to `SELF.md` (root causes, trade-offs, verification status, things to watch on device).
3. Keep entries crisp, factual, and reverse-chronological or clearly versioned so future sessions can catch up in seconds.
