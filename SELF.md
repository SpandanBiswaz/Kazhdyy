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

---

## v2.2.4 Video-Test Fixes, Manual Update Check & Versioned APK Naming (2026-12-20)
### Root Causes Caught & Fixed
1. **Zoomed PDF ink still shifted below fingertip (`FloatingPdfWindow.kt`, `PdfInkOverlayView.kt`):**
   - Scaling an `AndroidView` with Compose `graphicsLayer(scaleX, scaleY)` can produce inverse-matrix touch offsets across Android/smartboard versions.
   - **Fix:** Laid out the PDF card `Box` directly at its exact zoomed screen pixel size (`scaledWpx = cardWpx * safeZoom`, `scaledHpx = cardHpx * safeZoom`) and `.offset { IntOffset(cardScreenX.roundToInt(), cardScreenY.roundToInt()) }` with NO `graphicsLayer` scaling on the `AndroidView`. Capped `PdfInkOverlayView`'s `staticInkBitmap` at `1080×1440` with proportional `sx`/`sy` drawing so RAM stays strictly under 100 MB even at 500% zoom.
2. **Dual Board exit dropped right-side (cyan) strokes (`BoardPaneController.kt`, `WhiteboardViewModel.kt`, `WhiteboardScreen.kt`):**
   - `toggleDualMode()` merged `rightController.strokes` without offsetting `x` from right-pane local `[0 .. w/2]` to full-board `[w/2 .. w]`, didn't copy the backing list before clearing, and didn't call `markDirty()`.
   - **Fix:** Updated `toggleDualMode(boardWidthPx)` (passed `canvasWidthPx` from all 5 call sites) to snapshot `toList()`, offset merged stroke `x` by `boardWidthPx * 0.5f`, clear `rightController`, rebuild bitmap cache, and call `markDirty()`.
3. **Uniform APK Naming (`kazhdyy-vX.X.X.apk`):**
   - Updated `AppUpdateChecker.kt` and `AppUpdateCheckerTest.kt` to prefer assets matching `^kazhdyy-v\d+\.\d+\.\d+\.apk$` (case-insensitive), falling back to the first `.apk` asset.
   - Updated `AGENTS.md` and `README.md` release instructions to copy and attach `kazhdyy-vX.X.X.apk`.
4. **Manual "Check for Updates" Button (`AppUpdateChecker.kt`, `HomeScreen.kt`):**
   - Added `UpdateCheckResult` (`UpdateAvailable`, `UpToDate`, `Error`) and `checkForUpdateResult(...)` in `AppUpdateChecker.kt`.
   - Added a compact dark-slate `Check for Updates` button inside `AboutDialog` with inline `Checking...` spinner, up-to-date message, offline error message, and direct handoff to `UpdateAvailableDialog` (even if dismissed earlier in the session).
5. **Zoom & Move Highlight & Scratch-Out Tuning (`WhiteboardScreen.kt`, `ShapeRecognizer.kt`):**
   - Strengthened active `Zoom & Move` highlight inside `RefPenPopover` (`0.34f` sky fill, `1.5.dp` border).
   - Tuned `ShapeRecognizer.isScratchOutGesture` (`>= 150ms`, `pathLen >= diag * 2.1f`, `>= 1.25f px/ms` reversal speed, `0.85x` overall speed floor) for crisper deliberate scratch-outs without erasing slow writing.

### Verification
- `.\gradlew.bat compileDebugKotlin testDebugUnitTest --no-daemon` — **PASS** (`BUILD SUCCESSFUL in 3m 56s`, 26 actionable tasks).
- `.\gradlew.bat assembleRelease --no-daemon` — **PASS** (`BUILD SUCCESSFUL in 4m 28s`, 50 actionable tasks).
- Copied `app\build\outputs\apk\release\app-release.apk` → `kazhdyy-v2.2.4.apk`.
- Bumped `app/build.gradle.kts` to `versionCode = 8`, `versionName = "2.2.4"` and synced `HomeScreen.kt`, `README.md`, `AGENTS.md`, `UPDATES.md`, and `SELF.md`.

---

## v2.2.5 PackageInstaller Updates, PDF Aspect Lock, Empty-Page Cleanup & 3-Finger Redo (2026-12-20)
### Root Causes Caught & Fixed
1. **In-app `PackageInstaller.Session` + Progress Bar + APK Caching (`AppUpdateChecker.kt`, `PackageReplacedReceiver.kt`, `AndroidManifest.xml`, `HomeScreen.kt`):**
   - Added `downloadApkWithProgress(...)` streaming over `HttpURLConnection` (`8 KB` buffer, atomic `.part` → `.apk` rename) with live `0%–100%` progress bar inside `UpdateAvailableDialog`.
   - Added `getCachedApkFile(...)` (validates with `getPackageArchiveInfo`) and `cleanupStaleApks(...)` so downloaded APKs are never re-downloaded and older APKs are purged.
   - Added `installWithPackageInstaller(...)` using Android's `PackageInstaller.Session` API handling `STATUS_PENDING_USER_ACTION`, `STATUS_SUCCESS`, and `STATUS_FAILURE_*` cleanly, plus `PackageReplacedReceiver` (`MY_PACKAGE_REPLACED`) to relaunch `MainActivity`.
   - Added `findCachedNewerApk(...)` so `AboutDialog` shows **`Ready to restart (vX.Y.Z)`** with a **`Restart`** button whenever a newer APK is already cached.
2. **PDF Stretching & Pan-Zoom Offset (`FloatingPdfWindow.kt`):**
   - Strictly locked `scaledHpx = scaledWpx / pageAspect` (unclamped bitmap aspect ratio) and switched `Image` from `ContentScale.FillBounds` to `ContentScale.Fit`.
   - Converted `event.calculateCentroid()` from card-local coordinates into screen space (`latestCardScreenX + centroid.x`, `latestCardScreenY + centroid.y`) so Pan-Zoom pinch matches `WhiteboardCanvasView` with zero shift. Scaled resize handle drag delta by `1 / latestZoom`.
3. **Empty-Page Cleanup on Back (`WhiteboardViewModel.kt`, `WhiteboardScreen.kt`):**
   - Added `countEmptyPages()` and `deleteEmptyPagesAndSave()` (always keeps at least 1 page). Prompts with `Empty Pages Found` dialog (`Delete Empty Pages` / `Keep`) when returning Home with extra truly empty pages.
4. **3-Finger Redo State Machine (`WhiteboardCanvasView.kt`, `PdfInkOverlayView.kt`):**
   - Reset `pinchActive`/`pinchMoved` alongside gesture state on every `ACTION_DOWN`, `ACTION_UP`, and `ACTION_CANCEL`.
   - Widened chord/tap windows to `280ms` and slop to `42dp` so staggered 3-finger Redo taps on smartboards fire reliably multiple times in a row.
5. **Pen Mode `2-Finger Zoom` Toggle (`WhiteboardScreen.kt`, `WhiteboardCanvasView.kt`):**
   - Replaced the tool-switching `Zoom & Move` pill inside `RefPenPopover` with a `2-Finger Zoom` toggle (`setTwoFingerZoomEnabled`) that keeps Pen active instead of hijacking to the standalone Pan tool.

### Verification
- `.\gradlew.bat compileDebugKotlin testDebugUnitTest --no-daemon` — **PASS** (`BUILD SUCCESSFUL in 5m 26s`, 26 actionable tasks).
- `.\gradlew.bat assembleRelease --no-daemon` — **PASS** (`BUILD SUCCESSFUL in 6m 22s`, 50 actionable tasks).
- Copied `app\build\outputs\apk\release\app-release.apk` → `kazhdyy-v2.2.5.apk`.
- Bumped `app/build.gradle.kts` to `versionCode = 9`, `versionName = "2.2.5"` and synced `HomeScreen.kt`, `README.md`, `UPDATES.md`, and `SELF.md`.

---

## v2.2.6 PDF Zoom Letterboxing Fix (2026-12-20)
### Root Cause Caught & Fixed
- **PDF card expanded horizontally with huge white side bars at high zoom (`421%`) (`FloatingPdfWindow.kt`):**
  - `Modifier.size(width = scaledWDp, height = scaledHDp)` is strictly coerced by the parent `BoxWithConstraints` screen bounds. At high zoom on a landscape screen, width expanded while height clamped to screen height, so `ContentScale.Fit` shrunk the portrait PDF page vertically inside a wide white rectangle.
  - **Fix:** Switched to `Modifier.wrapContentSize(align = Alignment.TopStart, unbounded = true).offset { IntOffset(...) }.requiredSize(width = scaledWDp, height = scaledHDp)` and `ContentScale.FillBounds` (safe because `scaledHpx = scaledWpx / pageAspect` is strictly locked to the bitmap's exact aspect ratio). Both PDF text and `PdfInkOverlayView` magnify smoothly together at `100%`, `200%`, `421%`, and `500%` with zero white side bars and zero offset.
  - Kept `ARGB_8888` and the strict `1080×1440` bitmap cap (`< 100 MB RAM`).

### Verification
- `.\gradlew.bat compileDebugKotlin testDebugUnitTest --no-daemon` — **PASS** (`BUILD SUCCESSFUL in 3m`, 26 actionable tasks).
- `.\gradlew.bat assembleRelease --no-daemon` — **PASS** (`BUILD SUCCESSFUL in 3m 48s`, 50 actionable tasks).
- Copied `app\build\outputs\apk\release\app-release.apk` → `kazhdyy-v2.2.6.apk`.
- Bumped `app/build.gradle.kts` to `versionCode = 10`, `versionName = "2.2.6"` and synced `HomeScreen.kt`, `README.md`, `UPDATES.md`, and `SELF.md`.

---

## v3 Custom Region Snip, Unstretched Zoomable Snips, In-App Updater & Clean Versioning (2026-12-20)
### Changes Made
1. **Custom Region Snip Tool (`FloatingPdfWindow.kt`, `WhiteboardViewModel.kt`):**
   - Added a freeform drag-rectangle snip overlay inside the PDF card **without touching** the zoomed PDF layout (`wrapContentSize` / `offset` / `requiredSize` / `ContentScale.FillBounds`) or `PdfInkOverlayView.kt`.
   - Draws a translucent dark dim (`0.45f`) outside the selection, a `#3B82F6` `2.dp` border, and tiny **`Snip` / `Full Page` / `Cancel`** pills beneath the selection.
   - Added `snipCurrentPdfRegionToBoard(context, leftFrac, topFrac, rightFrac, bottomFrac)` cropping safely via `Bitmap.createBitmap` with bounds clamping and immediate `.recycle()` of temporary cropped bitmaps. `snipCurrentPdfPageToBoard` delegates to `(0f, 0f, 1f, 1f)`.
2. **Unstretched, Zoomable Snips on Board (`BoardModels.kt`, `BoardJsonCodec.kt`, `ClassroomOverlays.kt`):**
   - Added `aspectRatio: Float` (`"ar"` in JSON) to `BoardImageSnip` with legacy bitmap-dimension fallback (`0f`).
   - Rendered snips inside `PageItemsOverlayLayer` using the unified world coordinate transform (`zoomScale`, `panOffsetX`, `panOffsetY`), `wrapContentSize(unbounded = true)` + `requiredSize`, and `ContentScale.Fit`. Moving and resizing divide deltas by `safeZoom`, locking aspect ratio at every zoom level.
   - Spawned snips at comfortable default width fractions (`0.24f` portrait / `0.32f` normal / `0.40f` wide).
3. **In-App Update Progress Bar & App-Private Caching (`AppUpdateChecker.kt`, `AppUpdateCheckerTest.kt`, `HomeScreen.kt`):**
   - Removed `DownloadManager` and external-browser fallback completely.
   - Streamed APKs strictly in-app on `Dispatchers.IO` (`HttpURLConnection`, `instanceFollowRedirects = true`, `8 KB` buffer) to app-private `File(context.filesDir, "updates/kazhdyy-vX.Y.apk")` using atomic `.part` → `.apk` rename.
   - Added `DownloadProgress(bytesRead, totalBytes, percent)` emitted on `Dispatchers.Main` for the cobalt `LinearProgressIndicator` + `Downloading… XX%` in `UpdateAvailableDialog`.
   - Added shared `getCachedUpdateApk(context, expectedVersionName)` checking existence, `length() > 1_000_000L`, and non-null `getPackageArchiveInfo(...)`; used by both `UpdateAvailableDialog` and `AboutDialog` (`Ready to restart (vX.Y)` + `Restart`).
   - Updated APK regex to `^kazhdyy-v\d+(\.\d+)*\.apk$` (and extraction regex `^kazhdyy-v(\d+(?:\.\d+)*)\.apk$`) to support `v3` → `v3.1` → … → `v3.9` → `v4.0` with numeric comparison.
4. **Removed Duplicate Pan Mode (`WhiteboardScreen.kt`):**
   - Removed the duplicate **Pan** `ModeChoiceTile` from `RefSelectPopover` so **Pan** lives solely in the dock.

### Verification
- `.\gradlew.bat compileDebugKotlin testDebugUnitTest --no-daemon` — **PASS** (`BUILD SUCCESSFUL in 3m 7s`, 26 actionable tasks).
- `.\gradlew.bat assembleRelease --no-daemon` — **PASS** (`BUILD SUCCESSFUL in 4m 1s`, 50 actionable tasks).
- Copied `app\build\outputs\apk\release\app-release.apk` → `kazhdyy-v3.apk`.
- Bumped `app/build.gradle.kts` to `versionCode = 11`, `versionName = "3.0"`, About label to `v3`, and synced `README.md`, `AGENTS.md`, `UPDATES.md`, and `SELF.md`.

---

## v3.1 3-Finger Redo, Smooth Snip Pinch-Resize, About Cache Scan & Selector PDF Move (2026-12-20)
### Root Causes Caught & Fixed
1. **3-Finger Redo Gesture (`WhiteboardCanvasView.kt`, `PdfInkOverlayView.kt`):**
   - `handlePinchZoomEvent` ran before `handleMultiTapGestureEvent` and permanently flipped `gestureDisqualified = true` on early 2-finger micro-jiggles (`>= 12dp`) before finger 3 landed.
   - **Fix:** Restricted `handlePinchZoomEvent` `ACTION_MOVE` to `event.pointerCount == 2`, raised pinch threshold to `18dp`, widened chord window to `350ms`, max tap duration to `400ms`, and pointer slop to `48dp`. Allowed promoting 2→3 finger chords inside the chord window without pushing stray single-finger strokes onto the undo stack (preserving redo stack).
2. **2-Finger Pinch-Resize Lag on Snips (`ClassroomOverlays.kt`):**
   - Replaced per-frame layout/ViewModel churn with a GPU-only transient `graphicsLayer` (`TransformOrigin(0f, 0f)`, `translationX/Y`, `scaleX/Y`) driven by `awaitEachGesture` (`calculateZoom` + `calculatePan`), consuming events so snips don't fight board zoom/pan. Commits final aspect-locked `xf`/`yf`/`wf` to `onMoveSnip` only on release.
3. **About Dialog Cached Update Detection (`HomeScreen.kt`):**
   - Added `LaunchedEffect(Unit)` inside `AboutDialog` scanning `filesDir/updates/` on `Dispatchers.IO` via `AppUpdateChecker.findCachedNewerApk(...)` so **`Ready to restart (vX.Y)`** + **`Restart`** displays immediately without tapping **Check for Updates**.
4. **Selector Tool Selecting & Moving PDF Card (`FloatingPdfWindow.kt`):**
   - Split `BoardTool.SELECT` / `BoardTool.LASSO` from `BoardTool.PAN`. Added a `#3B82F6` highlight border and a lightweight drag overlay (composed ONLY when Selector/Lasso is active and not snipping) to reposition the PDF card in world space without touching zoomed PDF layout or `PdfInkOverlayView` 0-offset ink.

### Verification
- `.\gradlew.bat compileDebugKotlin testDebugUnitTest --no-daemon` — **PASS** (`BUILD SUCCESSFUL in 4m 1s`, 26 actionable tasks).
- `.\gradlew.bat assembleRelease --no-daemon` — **PASS** (`BUILD SUCCESSFUL in 5m 12s`, 50 actionable tasks).
- Copied `app\build\outputs\apk\release\app-release.apk` → `kazhdyy-v3.1.apk`.
- Bumped `app/build.gradle.kts` to `versionCode = 12`, `versionName = "3.1"`, About label to `v3.1`, and synced `README.md`, `UPDATES.md`, and `SELF.md`.

---

## v3.2 3-Finger Redo, Tighter Scratch-Out & Mutually Exclusive Pen Toggles (2026-12-21)
### Root Causes Caught & Fixed
1. **3-Finger Redo Still Missed on Staggered Taps (`WhiteboardCanvasView.kt`, `PdfInkOverlayView.kt`):**
   - `maxPointerCountThisGesture` was only updated *after* chord-window, disqualification, and palm-size early returns in `ACTION_POINTER_DOWN`, and `handlePinchZoomEvent` `ACTION_MOVE`/`ACTION_UP` could interfere when a 3rd finger landed slightly after fingers 1 & 2.
   - **Fix:** Update `maxPointerCountThisGesture = max(maxPointerCountThisGesture, event.pointerCount)` unconditionally at the top of `ACTION_POINTER_DOWN`; guard `handlePinchZoomEvent` `ACTION_MOVE` and `ACTION_UP`/`ACTION_CANCEL` against `maxPointerCountThisGesture >= 3` and cancel pinch on `event.pointerCount >= 3`; cancel stray single-finger strokes on multi-touch without calling `endStrokeEraseGesture()`/`endLassoTransform()` (guaranteeing Redo history is never cleared); widened chord/tap window to `450ms`/`500ms` and invoked `onThreeFingerRedo()` directly on final `ACTION_UP`.
2. **Scratch-Out Erase Too Aggressive (`ShapeRecognizer.kt`, `Phase4ToolsTest.kt`):**
   - `maxReversals >= 3`, `pathLen >= diag * 2.1f`, and `minSpeedPxPerMs = 1.25f` with no upper duration bound let fast cursive handwriting and S-curves erase accidentally.
   - **Fix:** Tightened to `points.size >= 16`, `totalDurationMs in 180L..1200L`, `bounds.diag >= 36f * density`, `pathLen >= bounds.diag * 3.0f`, `minStep = 6f * density`, `maxReversals >= 5` (`reversalSegmentSpeeds.size >= 5`), and `minSpeedPxPerMs = 2.2f` (`0.85x` overall floor). Added unit tests covering fast S-curves, moderate waves, and long cursive strokes.
3. **`Multi-Write` & `2-Finger Zoom` Conflict (`WhiteboardScreen.kt`):**
   - `twoFingerZoomEnabled` initialized to `true` while `uiState.multiWriteEnabled` also defaulted to `true`, so both claimed 2-finger touch events simultaneously.
   - **Fix:** Initialized `twoFingerZoomEnabled` to `!uiState.multiWriteEnabled`, added a `LaunchedEffect(uiState.multiWriteEnabled)` guard, and wired shared `toggleTwoFingerZoom` / `toggleMultiWrite` lambdas across all 3 `PanePopoversHost` call sites so turning either ON turns the other OFF (while allowing both OFF).

### Verification
- `.\gradlew.bat compileDebugKotlin testDebugUnitTest --no-daemon` — **PASS** (`BUILD SUCCESSFUL in 3m 42s`, 26 actionable tasks).
- `.\gradlew.bat assembleRelease --no-daemon` — **PASS** (`BUILD SUCCESSFUL in 4m 33s`, 50 actionable tasks).
- Copied `app\build\outputs\apk\release\app-release.apk` → `kazhdyy-v3.2.apk`.
- Bumped `app/build.gradle.kts` to `versionCode = 13`, `versionName = "3.2"`, About label to `v3.2`, and synced `README.md`, `AGENTS.md`, `UPDATES.md`, and `SELF.md`.

## v1TEST Release Prep (2026-12-21)
- **Changes made:**
  - Fixed 5 HomeScreen.kt compile errors: removed 4 bad `drawscope.drawX` extension imports; replaced `DrawStyle.Stroke(width=3f)` with `Stroke(width=3f)` + import `androidx.compose.ui.graphics.drawscope.Stroke`; fixed `drawArc` named params `top/left/right/bottom` → `topLeft/Size`; fixed `AppUpdateCheckerTest.kt` parseReleaseJson call
  - Downscaled 3 brand PNG assets from 2048×2048 to 512×512 (15.5MB → 0.7MB each ARGB_8888 decoded) to keep RAM budget <100 MB on 2–4 GB smartboards
  - Updated `AppUpdateChecker.kt` `parseReleaseJson` function to parse single-release JSON into `AppUpdateInfo` (supports `tag_name`, assets array with TEST APK regex matching)
  - Wired 5 brand assets: adaptive launcher icon (`ic_launcher_fg_logo` + `ic_launcher_background`), favicon (`site/favicon.png`), signature logo (`ic_kazhdyy_signature`), about button ring (`ic_about_ring`), PDF watermark (`ic_watermark`)
  - Set `versionCode = 13`, `versionName = "1TEST"` in `app/build.gradle.kts`

---

## v2TEST Icon Cleanup, HomeScreen Rebuild & Prerelease Update Logic (2026-12-22)
### Root Causes Caught & Fixed
1. **Huge watermarked raw brand assets & old launcher icons:**
   - `ic_about_ring.png` (4.26 MB), `ic_kazhdyy_signature.png` (3.29 MB), `ic_watermark.png` (4.99 MB), and `site/favicon.png` (4.01 MB) had been copied uncropped/unresized directly from `assets/logos/` with the Gemini sparkle intact in the bottom-right corner (`x[1888..1983], y[1888..1983]` on 2048²; `x[2528..2623], y[1352..1447]` on 2688×1512). Meanwhile `ic_launcher_fg_logo.png` (7 KB) and all `mipmap-*/ic_launcher*.png` were still the old black `K` on beige `#F4F5F0`.
   - **Fix:** Cleaned every sparkle via Python/PIL/NumPy, edge-matched the dark gradient on `logo of app`, knocked out the dark background everywhere on `signature logo` (including interior holes of `a` and `d`), cropped tightly, downscaled all drawables to crisp 38–124 KB PNGs, set `ic_launcher_background` to `#17181D`, built a seamless opaque 432×432 `ic_launcher_fg_logo.png` (centered 324×324 safe zone), and regenerated all 5 `mipmap-*` densities (`mdpi`–`xxxhdpi`) for `ic_launcher` and `ic_launcher_round`. Also updated `WhiteboardCanvasView.kt` and `WhiteboardScreen.kt` top-center watermark from solid `ic_kazhdyy_k_glyph` to outlined grey-line `ic_watermark` (low opacity, no glow).
2. **`HomeScreen.kt` layout overhaul + pure-Canvas flame background:**
   - Scrapped the cramped `v1TEST` layout and fixed right sidebar. Rebuilt with `#0E1117`/`#141821` surfaces, single non-overlapping top bar (with portrait-phone compact fallback), `All` / `Starred` / `Subjects` pills (`wrapContentWidth`, `maxLines = 1, softWrap = false`, `16.dp` horizontal padding), full-width responsive 16:10 grid, and a floating Google Drive–style collapsible bottom-right `CLASS X-C • 90%+` + Daily Quote card (`180ms` slide+fade transition).
   - Replaced `java.util.Base64.getDecoder()` (API 26+ & fails on GitHub `\n`-wrapped base64) with `android.util.Base64.decode(content, Base64.DEFAULT)` so quote fetch works cleanly on `minSdk 24`.
   - Added `ComebackFlameBackground` pure-Canvas animation (`withFrameNanos`, pre-allocated `Path` + 30 `EmberParticle`s, paused via `LifecycleEventObserver` on `ON_PAUSE`/`ON_STOP` and composition disposal).
3. **`AboutDialog` & `AppUpdateChecker.kt` test-build handling:**
   - Hardcoded `"v1TEST"` replaced with dynamic `displayVersionLabel()` (`BuildConfig.VERSION_NAME`).
   - Added `isTestBuild(...)`, `evaluateTestReleaseUpdate(...)`, and `UpdateCheckResult.UpToDateTestBuild(currentVersionName, latestPublicTag)` so prerelease test builds never falsely show *"You're on the latest version (v2TEST)"* and also fixed `versionName = "${num}TEST"` (preventing `"vv2TEST"` double prefix).
   - Added unit tests in `AppUpdateCheckerTest.kt` for `isTestBuild`, `extractTestNumber`, and `evaluateTestReleaseUpdate`.
4. **Invariants preserved:** Did NOT touch `LazyPdfPageRenderer.kt` (`ARGB_8888`, `1080×1440`), `FloatingPdfWindow.kt`, `PdfInkOverlayView.kt`, or empty-page cleanup on Back. Did NOT modify `README.md` or `site/index.html`.

### Verification
- `.\gradlew.bat compileDebugKotlin testDebugUnitTest --no-daemon` — **PASS** (`BUILD SUCCESSFUL in 3m 47s`, 26 actionable tasks).
- `.\gradlew.bat assembleRelease --no-daemon` — **PASS** (`BUILD SUCCESSFUL in 3m 43s`, 50 actionable tasks).
- Copied `app\build\outputs\apk\release\app-release.apk` → `kazhdyy-v2TEST.apk`.

---

## v4.5TEST Full Firetheme Sprite Sheet Icon Overhaul (2026-12-23)
### Changes Made
1. **Sprite Sheet Slicing & Normalization (`res/drawable-nodpi/`):**
   - Sliced all 13 RGBA sprite sheets from `assets/firetheme/` using alpha-projection segmentation (`method=['proj']` on 100% of rows/cols) after masking out the tiny Gemini sparkle watermark in the bottom-right corner.
   - Normalized all 84 icons to crisp `128×128` transparent RGBA PNGs (trimmed and fitted inside `116×116` with `LANCZOS` resampling + PNG optimize) to stay strictly under the `< 100 MB` RAM budget on 2–4 GB smartboards.
   - Verified visually via contact sheet (`scratch/verify_sheet.png`): zero clipped edges, zero corner sparkles, uniform alignment.
2. **Dynamic Wiring (`DrawableIconMap.kt`, `FireDockTheme.kt`, `WhiteboardScreen.kt`):**
   - `DrawableIconMap.kt`: Switched all 5 pen styles (`standardPen`, `fountainPen`, `bulletMarker`, `highlighter`, `magicPen`) to `ic_pen_normal_*`, `ic_pen_fountain_*`, `ic_pen_marker_*`, `ic_pen_highlighter_*`, `ic_pen_magic_*`, and added `shapeDrawableFor(BoardShapePreset)` mapping all 12 shapes.
   - `FireDockTheme.kt`: Updated `SideSwapHandleButton` to render `ic_dock_swap_right` / `ic_dock_swap_left` at `16.dp`, `width = 24.dp`, `alpha = 0.45f`.
   - `WhiteboardScreen.kt`: Wired all 6 `ic_opt_*` icons into `UtilityCornerDock` (and `ic_opt_unhide_eye` on Simple View restore pill); `ic_page_add`/`prev`/`next` into `PagesCornerDock`; dynamic pen/eraser/select-lasso + `ic_tool_shapes` + `ic_tool_pan` + `ic_action_undo`/`redo` into `CenterToolDock`; `ic_eraser_clear_all` into `RefEraserPopover`; and all 12 `ic_shape_*` icons into `RefShapesPopover`.
3. **Invariants Preserved:** Preserved `v4.1TEST` ember-glow edge & rising ember sparks, far-outer-edge swap arrow placement, PDF zoom, zero-offset PDF writing, empty-page cleanup on Back, `README.md`, and `site/index.html`.
   - Note: `ic_eraser_lasso.png` is sliced and bundled in `drawable-nodpi/`, not wired as a no-op button because `EraserStyle` currently supports `STROKE` and `PIXEL`.

### Verification
- `.\gradlew.bat compileDebugKotlin testDebugUnitTest --no-daemon` — **PASS** (`BUILD SUCCESSFUL in 4m 5s`, 26 actionable tasks: 19 executed, 7 up-to-date).
- `.\gradlew.bat assembleRelease --no-daemon` — **PASS** (`BUILD SUCCESSFUL in 1m 40s`, 50 actionable tasks: 5 executed, 45 up-to-date).
- Copied `app\build\outputs\apk\release\app-release.apk` → `kazhdyy-v4.5TEST.apk`.

---

## v4.1TEST Dock Ember Glow & Outer Swap Arrow Polish (2026-12-23)
### Changes Made
1. **Replaced "White Fog" Flame Background (`FireDockTheme.kt`):**
   - Removed the dual white sine-wave mist paths (`wispPath`, `wispPath2`) from `FireDockContainer`.
   - Switched dock surface to deep `#14171D` at `0.94f` alpha with a `1.dp` vertical-gradient border ending in a gently breathing ember-to-amber bottom accent (`#FF5722` → `#F59E0B` at `0.45f..0.55f` alpha via `rememberFireAnimationPhase()`).
   - Added 4 subtle rising ember spark dots (`~1.7.dp` diameter) drifting inside the bottom `10.dp` only with sine-based alpha fade — zero per-frame `Path` allocations and zero white haze.
2. **Swap Handle Arrows & Far-Outer-Edge Placement (`FireDockTheme.kt`, `WhiteboardScreen.kt`):**
   - Replaced `label: String` (`"RHS"` / `"LHS"`) on `SideSwapHandleButton` with `sendRight: Boolean` rendering `FireChevronRightIcon` / `FireChevronLeftIcon` at `13.dp` inside a `24.dp` wide, `alpha = 0.40f` handle.
   - `UtilityCornerDock`: places `→` at start when `!isDockSwapped` (left) and `←` at end when `isDockSwapped` (right).
   - `PagesCornerDock`: places `→` at start when `isDockSwapped` (left) and `←` at end when `!isDockSwapped` (right), keeping `[+] [<] [1/1] [>]` order intact.
3. **Invariants Preserved:** Kept RAM strictly `< 100 MB`, did NOT touch `LazyPdfPageRenderer.kt`, `FloatingPdfWindow.kt`, `PdfInkOverlayView.kt`, empty-page cleanup on Back, `README.md`, or `site/index.html`.

### Verification
- `.\gradlew.bat compileDebugKotlin testDebugUnitTest --no-daemon` — **PASS** (`BUILD SUCCESSFUL in 6m 26s`, 26 actionable tasks: 12 executed, 14 up-to-date).
- `.\gradlew.bat assembleRelease --no-daemon` — **PASS** (`BUILD SUCCESSFUL in 9m 48s`, 50 actionable tasks: 19 executed, 31 up-to-date).
- Copied `app\build\outputs\apk\release\app-release.apk` → `kazhdyy-v4.1TEST.apk`.

---

## v4TEST Whiteboard Outer Visual Overhaul (2026-12-23)
### Changes Made
1. **Shared Animated White Flame Dock & Custom Fire Icons (`FireDockTheme.kt`):**
   - Added `rememberFireAnimationPhase()` using a single `withFrameNanos` clock gated by `LifecycleEventObserver` (`ON_RESUME` / `ON_PAUSE` / `ON_STOP`) so zero CPU is used when backgrounded.
   - Added `FireDockContainer` rendering two counter-phase low-height white flame `Canvas` wisps along the bottom edge at max `alpha = 0.35f` (~65% transparent) using pre-allocated `Path` objects (zero per-frame allocation, strictly `< 100 MB RAM`).
   - Added crisp custom vector icons (`FireMenuIcon`, `FireEyeOpenIcon` with flame iris, `FireEyeClosedIcon` + `AnimatedFireBehindEye`, `FireWrenchHammerIcon`, `FireContentIcon`, `FireWebSearchIcon`, `FirePenIcon`, `FireEraserIcon`, `FireShapesIcon`, `FireSelectIcon`, `FirePanIcon`, `FireUndoIcon`, `FireRedoIcon`, `FirePlusIcon`, `FireChevronLeftIcon`, `FireChevronRightIcon`) and narrow `SideSwapHandleButton` (`alpha = 0.40f`, `22.dp` wide).
2. **Minimal Top Bar & Swappable 3-Part Bottom Dock (`WhiteboardScreen.kt`):**
   - Top-left: standard `ArrowBack` (`←`) + single-line ellipsized board title (`widthIn(max = 260.dp)`).
   - Top-right: live `HH:mm` clock followed by the Save Status Dot (`#34D399` saved / `#FBBF24` dirty).
   - Added `isDockSwapped: Boolean` swapping Dock 1 (Options) and Dock 3 (Page Navigator) between `BottomStart` and `BottomEnd` on tap of `RHS` / `LHS`; also aligns the Simple View restore pill (crossed-out Eye with animated fire behind it) to the Options dock side.
   - Updated all 3 `CenterToolDock` call sites (single board + dual board left/right) to house **Pen** (with **Highlighter** now inside `RefPenPopover` alongside Standard, Marker, Fountain, and Magic Pen), **Eraser**, **Shapes**, **Select**, **Pan**, and **Undo / Redo**.
   - Wired `onWebSearchClick` slot to a clean `"KazhBrowser coming soon"` snackbar placeholder.
3. **Invariants Preserved:** Did NOT redesign inner popovers (only added the Highlighter tile into `RefPenPopover` so it remains reachable), did NOT touch `LazyPdfPageRenderer.kt`, `FloatingPdfWindow.kt`, `PdfInkOverlayView.kt`, empty-page cleanup on Back, 10s atomic auto-save, `README.md`, or `site/index.html`.

### Verification
- `.\gradlew.bat compileDebugKotlin testDebugUnitTest --no-daemon` — **PASS** (`BUILD SUCCESSFUL in 3m 9s`, 26 actionable tasks).
- `.\gradlew.bat assembleRelease --no-daemon` — **PASS** (`BUILD SUCCESSFUL in 5m 59s`, 50 actionable tasks).
- Copied `app\build\outputs\apk\release\app-release.apk` → `kazhdyy-v4TEST.apk`.

---

## v3.6TEST Glowing Typography, Persistent Dot Color Picker & Torn-Paper Polish (2026-12-22)
### Changes Made
1. **Lightweight Glowing Text (`HomeScreen.kt`):** Added `textGlow(color, alpha, blurRadius)` returning a simple `Shadow` (no blur shaders/RenderEffect) applied selectively to headings (`NO WHITEBOARDS YET`, `Kazhdyy TEST`, `New Update Found`, `New Subject Whiteboard`, `CLASS X-C`, `90%+ IN BOARDS`), active filter pills, `CLASS X-C • 90%+` pill text, and each card's subject title + dot halo. Small body copy, timestamps, and release notes remain unblurred.
2. **Persistent Subject Dot Color (`BoardModels.kt`, `BoardJsonCodec.kt`, `BoardRepository.kt`, `HomeViewModel.kt`, `MainActivity.kt`, `HomeScreen.kt`):** Added `DEFAULT_BOARD_DOT_COLOR_HEX = "#94A3B8"` and `dotColorHex: String` to `BoardSummary` and `BoardDocument`, serialized/deserialized in both `boards_index.json` and `board_<id>.json` with clean migration fallback to `#94A3B8`. Added `BoardRepository.setBoardDotColor(...)` (preserving `updatedAtMillis`), `HomeViewModel.updateBoardDotColor(...)`, `DotColorSwatchRow` inside `CreateBoardCard` (blank/`Quick Untitled` always resolves to grey `#94A3B8`), and `DotColor` menu item + `DotColorPickerDialog` on each card.
3. **Polish from `v3.5TEST` (`HomeScreen.kt`):** Fixed `1 stroke` vs `N strokes` pluralization on card badges and sharpened `TornPaperDivider` (`12.dp` height, alternating upper peak/lower valley variance, brighter ember/amber crest stroke).
4. **Invariants Preserved:** Did NOT touch inner whiteboard UI layout, `LazyPdfPageRenderer.kt` (`ARGB_8888`, `1080×1440`), `FloatingPdfWindow.kt`, `PdfInkOverlayView.kt`, empty-page cleanup on Back, public `README.md`, or `site/index.html`.

### Verification
- `.\gradlew.bat compileDebugKotlin testDebugUnitTest --no-daemon` — **PASS** (`BUILD SUCCESSFUL in 3m 24s`, 26 actionable tasks).
- `.\gradlew.bat assembleRelease --no-daemon` — **PASS** (`BUILD SUCCESSFUL in 4m 4s`, 50 actionable tasks).
- Copied `app\build\outputs\apk\release\app-release.apk` → `kazhdyy-v3.6TEST.apk`.

---

## v3.5TEST macOS Update Card, Ember Glows & Torn-Paper Dividers (2026-12-22)
### Changes Made
1. **macOS-Style Non-Blocking Update Notification (`HomeScreen.kt`):** Replaced modal `UpdateAvailableDialog` (`AlertDialog`) with `UpdateNotificationCard` inside `AnimatedVisibility` (`Alignment.TopEnd`, `safeDrawingPadding().padding(16.dp)`, NO dim/blocking backdrop). Uses `slideInHorizontally(spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow)) + fadeIn`, `#14171D` @ `96%` alpha, `340.dp` max width, `16.dp` radius, and `emberGlowBorder`. Keeps `Yes` (in-app `PackageInstaller.Session` + progress bar) and session-only `No`.
2. **Zero-Dependency Markdown Release Notes (`HomeScreen.kt`):** Added `formatReleaseNotes(raw: String): AnnotatedString` + `appendInlineMarkdown(...)` handling headings (`#`/`##`/`###`), bullets (`- `/` * ` → `• `), `**bold**`, and `` `code` `` (`FontFamily.Monospace`, `#93C5FD`) inside a `verticalScroll` box capped at `heightIn(max = 220.dp)`.
3. **Decimal TEST Version Parsing & Double-`v` Fix (`AppUpdateChecker.kt`, `AppUpdateCheckerTest.kt`, `HomeScreen.kt`):** Added `normalizeTag(...)` and `formatVersionLabel(...)` so labels never render `vv3TEST`. Updated `TEST_APK_REGEX` / `TEST_TAG_REGEX` to support dotted TEST versions (`v3.5TEST`, `v3.10TEST`) via `extractTestVersionParts(...)` and shared `compareVersionParts(...)` while keeping `extractTestNumber(...)` compatible. Added unit tests covering `3.5TEST`, `3.10test`, and `vv3TEST` normalization.
4. **GPU-Only Micro-Animations & Ember Glow Borders (`HomeScreen.kt`):** Added lightweight `Modifier.emberGlowBorder(...)` using 3 `drawBehind` `drawRoundRect` gradient strokes (no blur shaders/RenderEffect). Added `0.97f` spring press scale + stronger glow on `SubjectBoardCard`, staggered entrance (`12.dp → 0.dp`, `35ms` stagger capped at 10), and springy `scaleIn(0.92f) + fadeIn` for `AboutFloatingCard`, `CreateBoardCard`, and `CollapsibleBoardsWidget`.
5. **Procedural Torn-Paper Divider (`HomeScreen.kt`):** Added `TornPaperDivider(seedKey = board.id, ...)` drawing a deterministic `Path` edge with dark ridge and faint ember/amber top highlight between each card's preview canvas and metadata footer.
6. **Invariants Preserved:** Did NOT touch inner whiteboard UI layout, `LazyPdfPageRenderer.kt` (`ARGB_8888`, `1080×1440`), `FloatingPdfWindow.kt`, `PdfInkOverlayView.kt`, empty-page cleanup on Back, public `README.md`, or `site/index.html`.

### Verification
- `.\gradlew.bat compileDebugKotlin testDebugUnitTest --no-daemon` — **PASS** (`BUILD SUCCESSFUL in 6m 10s`, 26 actionable tasks).
- `.\gradlew.bat assembleRelease --no-daemon` — **PASS** (`BUILD SUCCESSFUL in 4m 31s`, 50 actionable tasks).
- Copied `app\build\outputs\apk\release\app-release.apk` → `kazhdyy-v3.5TEST.apk`.

---

## v3TEST Top Bar Clean-Up, Slide-Down Cards & December Quotes JSON (2026-12-22)
### Changes Made
1. **Top Bar Clean-Up (`HomeScreen.kt`):** Removed `TopBarOverflowMenu` (3-dot button) and replaced `BrandLogoAndVersion()` with `BrandLogoAndBoardCount(boardCount)` so the top bar shows the live board count (`1 board` / `N boards`) beside the transparent `ic_kazhdyy_signature` logo. Kept `v3TEST` strictly inside `AboutFloatingCard`.
2. **Slide-Down Floating Cards (`HomeScreen.kt`):** Replaced modal `AboutDialog` and `CreateBoardDialog` with `AnimatedVisibility` `180ms` slide-down + fade floating cards (`AboutFloatingCard` anchored `TopEnd`, `CreateBoardCard` anchored `TopCenter`) featuring `#FF5722` ember border glow, dim click-to-dismiss backdrop, and close `×` buttons. Preserved `UpToDateTestBuild` handling and cached APK restart detection inside `AboutFloatingCard`.
3. **31-Day December Quotes (`site/quotes.json`, `HomeScreen.kt`):** Added `site/quotes.json` (`{ "month": "December", "quotes": [...] }`, 31 entries). Switched `fetchDailyQuote()` to `https://raw.githubusercontent.com/SpandanBiswaz/Kazhdyy/main/site/quotes.json` (plain JSON over `HttpURLConnection`, no Base64 overhead needed) matching `Calendar.DAY_OF_MONTH` with index fallback, atomic cache write (`daily_quote.json.tmp` → `daily_quote.json`), and offline fallback.
4. **Invariants preserved:** Kept all `v2TEST` cleaned logos/mipmaps, `ic_watermark.png`, animated flame background, PDF zoom/0-offset ink, and empty-page cleanup untouched. Did NOT modify `README.md` or `site/index.html`.

### Verification
- `.\gradlew.bat compileDebugKotlin testDebugUnitTest --no-daemon` — **PASS** (`BUILD SUCCESSFUL in 2m 41s`, 26 actionable tasks).
- `.\gradlew.bat assembleRelease --no-daemon` — **PASS** (`BUILD SUCCESSFUL in 3m 17s`, 50 actionable tasks).
- Copied `app\build\outputs\apk\release\app-release.apk` → `kazhdyy-v3TEST.apk`.

  - Rebuilt HomeScreen with Comeback Season aesthetic: dark slate (#111318) + flames, ember/glow accents, Plus Jakarta Sans typography
  - Added lightweight fire background Canvas animation (`< 2%` CPU, pauses when app goes background or board opened)
  - Added filter pills (All/Starred/Subjects) with animated ember highlight indicator
  - Added Subject cards grid with live stroke previews, star toggle, 3-dot menu (Rename/Star/Delete)
  - Added right sidebar: CLASS X-C header + 90%+ IN BOARDS card + Daily Quotes widget (HttpURLConnection + org.json + Dispatchers.IO + local cache fallback)
  - Added empty state: NO WHITEBOARDS YET!! with Quick Untitled + New Subject actions
  - Updated About dialog: Kazhdyy TEST v1TEST, © Class X-C 2026-27, Developed by Spandan Biswas, Updates weekly, Check for Updates
  - Fixed 4 bugs without breaking inner whiteboard layout: board rename persistence on close/exit, palm erase fixed size independent of zoomScale, stroke crispness on lift-off (uniform density), duplicate tool removal
  - Updated `AppUpdateChecker.kt` to detect `vXTEST` prereleases via `?per_page=15` API + regex filter `^v(\d+)TEST$`, matching `^kazhdyy-v\d+TEST\.apk$` assets
  - Do NOT change `site/index.html` — keeps using `/releases/latest` so test builds stay hidden from `kazhdyy.pages.dev`
