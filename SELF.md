# SELF.md — Engineering Diary

Personal technical journal for AI sessions working on Kazhdyy. Log root causes, subtle invariants, verification notes, and follow-ups here so future-self never repeats the same mistake.

---

## Baseline Entry (v2.2.1 — Repo Initialized)

### Root Causes Caught & Fixed
1. **`PdfRenderer` rejecting `RGB_565`:**
   - Attempted `Bitmap.Config.RGB_565` in `LazyPdfPageRenderer.kt` to halve memory usage. Android's native `PdfRenderer.Page.render()` strictly requires `ARGB_8888` and throws otherwise.
   - **Fix:** Always use `Bitmap.Config.ARGB_8888`, keep the `1080×1440` cap, and use deferred `.recycle()` to stay safely under the 100 MB RAM budget.
2. **Scratch-out gesture clock mismatch:**
   - `startPointerSession` mixed `elapsedRealtime()` while `processPointerMove` used `uptimeMillis()`. The clock skew corrupted stroke velocity math and made scratch-out unreliable.
   - **Fix:** Unified on `event.eventTime` with a `>= 1.6f px/ms` speed gate.
3. **`dispatchTouchEvent` swallowing PDF Pan touches:**
   - Pan mode events were intercepted before reaching the scroll/pan handler, making PDF panning feel broken/dead.
   - **Fix:** Adjusted touch dispatch gating so Pan mode receives pointer events cleanly.
4. **Double-transforming zoomed PDF ink:**
   - When the attached full-board PDF layer zoomed/panned, ink coordinates were transformed twice (drifting away from the underlying PDF content).
   - **Fix:** Attached full-board PDF layer now shares the single unified zoom/pan transform.

### Things to Watch on Next Device Test
- **Scratch-out threshold (`1.6f px/ms`):** Verify on physical smartboard hardware (lower touch sampling rates and larger screen dimensions can make px/ms feel noticeably different from a phone or emulator).
- **Zoomed PDF ink alignment:** Test writing directly under the finger/stylus at 1.5×–3× zoom on both single and attached PDF modes to confirm zero drift.
- **Note on versioning:** `app/build.gradle.kts` currently declares `versionCode = 4`, `versionName = "2.2.0"` — confirm whether to bump to `2.2.1` / `versionCode = 5` on the next release build.

### Reminders for Future-Self
- **Always check all 3 `CenterToolDock` call sites** (single board and dual board panes) whenever adding, removing, or renaming a toolbar tool.
- **Keep Gradle builds unblocked** — run `.\gradlew.bat compileDebugKotlin testDebugUnitTest --no-daemon` first for fast feedback before full `assembleRelease`.
- **Keep `.apk` and signing keys out of Git** — release APKs go to GitHub Releases, never into commits.
- **Never switch the active toolbar tool during Palm-to-Erase.**

---

## v2.2.1 Release Prep (2026-12-20)
- **Changes made:**
  - Bumped `app/build.gradle.kts` from `versionCode = 4` / `versionName = "2.2.0"` to `versionCode = 5` / `versionName = "2.2.1"`.
  - Updated the About dialog label in `HomeScreen.kt` from `"v2.2"` to `"v2.2.1"` (verified `© Class X-C 2026-27`, `Developed by Spandan Biswas`, `Updates weekly`, `v2.2.1`).
  - Added the mandatory GitHub Release rule under **Build & Release Workflow** in `AGENTS.md` (no APKs in git; copy to `Kazhdyy-universal.apk`; update docs; commit & push; publish GitHub Release with `gh` or print ready-to-paste release notes).
- **Verification:**
  - `.\gradlew.bat compileDebugKotlin testDebugUnitTest --no-daemon` — **PASS** (`BUILD SUCCESSFUL in 5m 21s`, 26 actionable tasks).
  - `.\gradlew.bat assembleRelease --no-daemon` — **PASS** (`BUILD SUCCESSFUL in 4m 38s`, 50 actionable tasks).
  - Copied `app\build\outputs\apk\release\app-release.apk` → `Kazhdyy-universal.apk`.
- **Note:** `gh` CLI is not installed on this machine, so GitHub Release publishing uses the manual drag-and-drop fallback on `https://github.com/SpandanBiswaz/Kazhdyy/releases/new`.

---

## v2.2.2 Device-Test Bug Fixes (2026-12-20)
### Root Causes Caught & Fixed
1. **PDF filled entire board & swallowed outside touches (`FloatingPdfWindow.kt`):**
   - Outer `Box` had a full-screen dimmed background (`.background(Color(0xFF0E1116).copy(alpha = 0.92f))`) and a full-screen `.pointerInput(...)` interceptor that blocked writing on the black whiteboard canvas around the PDF.
   - **Fix:** Removed full-screen background and full-screen `pointerInput`. Rendered PDF as a pinned card sized to actual page aspect ratio (respecting `windowWidthFraction` / `windowXFraction` / `windowYFraction`, leaving board visible around it). Control strip tracks the card's top edge in screen space at crisp 1:1 size, with a subtle bottom-right resize handle. Also fixed `pointerInput` keys so `onViewportChanged` no longer restarts gestures mid-pinch/pan (switched to `rememberUpdatedState`).
2. **Zoomed PDF ink landed below fingertip (`FloatingPdfWindow.kt`, `WhiteboardScreen.kt`, `PdfInkOverlayView.kt`):**
   - Compose `graphicsLayer` defaults to `TransformOrigin.Center`, while `WhiteboardCanvasView` transforms around `(0, 0)`. In addition, `FloatingPdfWindow` lived inside `safeDrawingPadding()` while `WhiteboardCanvasView` did not, adding an inset offset mismatch when zooming.
   - **Fix:** Moved `FloatingPdfWindow` outside `safeDrawingPadding()` so both layers share the exact pixel `(0, 0)` origin; applied `transformOrigin = TransformOrigin(0f, 0f)` with `translationX = worldLeftPx * zoomScale + panOffsetX`, `translationY = worldTopPx * zoomScale + panOffsetY`, `scaleX/Y = zoomScale`; kept `PdfInkOverlayView` at identity local transform `(1f, 0f, 0f)`. Also fixed `PdfInkOverlayView` laser pointer accidentally reading `View.x`/`View.y` instead of local `px`/`py`.
3. **Multitouch broken & 3-finger Redo stopped working (`WhiteboardCanvasView.kt`, `PdfInkOverlayView.kt`):**
   - `handlePinchZoomEvent` cleared `activeSessions` unconditionally on `ACTION_POINTER_DOWN` (`pointerCount == 2`), breaking pure Multi-Write. `PdfInkOverlayView.dispatchTouchEvent` returned `false` on `event.pointerCount >= 2`, making its multi-tap Undo/Redo detector dead code.
   - **Fix:** Unified gesture priority — 2-finger quick tap (`<= 220ms`, minimal movement) → Undo, 3-finger quick tap (`<= 220ms`, minimal movement) → Redo on `ACTION_UP` using `maxPointerCountThisGesture`, and 2-finger drag/pinch (past `12dp` touch slop) → Zoom & Pan (cancelling stray single-finger dot). Left `Multi-Write` with gestures OFF untouched so simultaneous drawing works cleanly. Scratch-Out Erase was NOT modified.
4. **Added `Zoom & Move` toggle in Pen tool popover (`WhiteboardScreen.kt`):**
   - Added `Zoom & Move` pill button (using `ic_tool_pan`) inside `RefPenPopover` wired through `PanePopoversHost` to `onSelectToolMode(BoardTool.PAN)`, keeping all 3 dock/popover call sites in sync.

### Verification
- `.\gradlew.bat compileDebugKotlin testDebugUnitTest --no-daemon` — **PASS** (`BUILD SUCCESSFUL in 4m 49s`, 26 actionable tasks).
- `.\gradlew.bat assembleRelease --no-daemon` — **PASS** (`BUILD SUCCESSFUL in 6m 3s`, 50 actionable tasks).
- Copied `app\build\outputs\apk\release\app-release.apk` → `Kazhdyy-universal.apk`.
- Bumped `app/build.gradle.kts` to `versionCode = 6`, `versionName = "2.2.2"` and `HomeScreen.kt` About label to `"v2.2.2"`.

---

## v2.2.3 Auto-Update Checker (2026-12-20)
### Implementation Notes
- **Zero-bloat networking (`AppUpdateChecker.kt`):**
  - Uses standard `HttpURLConnection` + `org.json.JSONObject` on `Dispatchers.IO` with `connectTimeout = 5000`, `readTimeout = 5000`, and `Accept: application/vnd.github+json` (NO Retrofit/OkHttp added; keeps RAM strictly under 100 MB).
  - Parses `tag_name` (strips leading `v`/`V`), `body`, `html_url`, and prefers `Kazhdyy-universal.apk` asset URL with fallback to the first `.apk` asset.
  - Compares numeric semantic segments (`major.minor.patch`) so `2.2.10 > 2.2.3` and ignores qualifiers after `-`/`+` (e.g. `-debug`).
  - Fails silently (returns `null`) on offline, timeout, rate limit, non-200 status, or parse errors.
- **Session-only prompt (`MainActivity.kt`, `HomeScreen.kt`):**
  - Runs silently inside `LaunchedEffect(Unit)` every time the app opens.
  - Shows a dark-slate `AlertDialog` (`#13161D`, `1dp` white @ 12% border, `#3B82F6` `Yes` button) with scrollable release notes.
  - `No` sets session-only state (`updateDismissedForSession = true`) — never persisted, so it prompts again on the next launch.
- **Download & Install (`AndroidManifest.xml`, `file_paths.xml`, `AppUpdateChecker.kt`):**
  - Added `REQUEST_INSTALL_PACKAGES` permission (alongside existing `INTERNET`) and `<external-files-path name="kazhdyy_updates" path="Download/" />` in `file_paths.xml`.
  - Uses `DownloadManager` + one-shot `BroadcastReceiver` (`RECEIVER_EXPORTED`) to launch `FileProvider` APK install on completion; handles Android 8+ `canRequestPackageInstalls()` via `ACTION_MANAGE_UNKNOWN_APP_SOURCES` and falls back to `Intent.ACTION_VIEW` on the URL if needed.
- **Unit Tests:** Added `AppUpdateCheckerTest.kt` covering numeric version comparison, preferred APK asset selection, fallback APK selection, and malformed JSON handling.

### Things to Watch on Device
- Test on Android 8+ smartboard hardware to verify the `ACTION_MANAGE_UNKNOWN_APP_SOURCES` flow (first-time update install permission prompt).
- Verify that `DownloadManager` completion broadcast fires promptly when the app stays foregrounded vs. backgrounded.

### Verification
- `.\gradlew.bat compileDebugKotlin testDebugUnitTest --no-daemon` — **PASS** (`BUILD SUCCESSFUL in 3m 33s`, 26 actionable tasks).
- `.\gradlew.bat assembleRelease --no-daemon` — **PASS** (`BUILD SUCCESSFUL in 4m 30s`, 50 actionable tasks).
- Copied `app\build\outputs\apk\release\app-release.apk` → `Kazhdyy-universal.apk`.
- Bumped `app/build.gradle.kts` to `versionCode = 7`, `versionName = "2.2.3"` and synced `HomeScreen.kt`, `README.md`, `AGENTS.md`, `UPDATES.md`, and `SELF.md`.
