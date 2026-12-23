# UPDATES.md — Kazhdyy Changelog & Version History

User-facing release notes and major milestones for Kazhdyy (`com.kazhdyy.whiteboard`).

---

## v3.2
- **Fixed 3-Finger Tap Redo Gesture:** Tracked `maxPointerCountThisGesture` unconditionally across every `ACTION_POINTER_DOWN` before `ACTION_UP` (never reset by pinch/pan flags), prevented pinch-zoom from claiming 3-finger chords, cancelled stray single-finger dots without pushing to Undo or clearing Redo history, widened chord/tap timing (`450ms` / `500ms`), and invoked `onThreeFingerRedo()` directly on final `ACTION_UP`.
- **Less Aggressive Scratch-Out Erase:** Tightened `ShapeRecognizer.isScratchOutGesture(...)` to require `>= 16` points, a crisp `180ms–1200ms` scribble window, `pathLen >= diag * 3.0f`, `>= 5` tight direction reversals (`6dp` min step), and `>= 2.2f px/ms` average reversal speed so normal cursive words and S-curves never trigger accidental erasure.
- **Mutually Exclusive `Multi-Write` & `2-Finger Zoom`:** Turning **`Multi-Write` ON** now automatically turns **`2-Finger Zoom` OFF**, and turning **`2-Finger Zoom` ON** automatically turns **`Multi-Write` OFF** across both single-board and dual-board Pen popovers (while still allowing both to be OFF for single-finger writing).
- Bumped app version to **`3.2` (`versionCode = 13`)**, display label **`v3.2`**, APK **`kazhdyy-v3.2.apk`**, and synced `README.md`, `AGENTS.md`, `UPDATES.md`, and `SELF.md`.

## v3.1
- **Fixed 3-Finger Redo Gesture:** Allowed staggered 2→3 finger chords to promote cleanly inside the chord window (`350ms` chord / `400ms` max tap duration / `48dp` slop), raised the 2-finger pinch start threshold (`18dp`) so micro-jiggles don't cancel 3-finger Redo, and ensured cancelled single-finger touches never push to the undo stack or wipe Redo history.
- **Smooth 2-Finger Pinch-Resize on Snips (Zero Lag):** Snip drag and 2-finger pinch-resize now use a GPU-only transient `graphicsLayer` transform during the gesture and commit the final aspect-locked position/size to the ViewModel only on release, consuming touches so they don't fight board zoom/pan.
- **About Dialog Immediate Cached Update Detection:** Opening **About** now scans `filesDir/updates/` on `Dispatchers.IO` and immediately shows **`Ready to restart (vX.Y)`** with a **`Restart`** button whenever a valid newer APK is cached — even before tapping **Check for Updates**.
- **Selector Tool Can Select & Move the PDF Card:** With the **Selector** (or Lasso) tool active, the PDF card shows a subtle `#3B82F6` highlight border and can be dragged cleanly in world space without affecting **Draw** mode (0-offset ink) or **Pan** mode.
- Bumped app version to **`3.1` (`versionCode = 12`)**, display label **`v3.1`**, APK **`kazhdyy-v3.1.apk`**, and synced `README.md`, `AGENTS.md`, `UPDATES.md`, and `SELF.md`.

## v3
- **Custom Region Snip Tool:** Tapping **`Snip`** on the PDF control strip lets you drag a freeform rectangle of any size directly over the PDF page (with a translucent dark dim, crisp `#3B82F6` border, and tiny **`Snip` / `Full Page` / `Cancel`** pills right beneath your selection).
- **Unstretched, Zoomable Snips on Board:** Snipped diagrams save their true aspect ratio (`width / height`), spawn at a comfortable size (never stretched across the whole screen), and zoom & pan seamlessly with all whiteboard strokes while keeping aspect ratio locked during resizing.
- **In-App Update Progress Bar & App-Private APK Caching:** Updates now stream strictly in-app into app-private storage (`filesDir/updates/kazhdyy-vX.Y.apk`) with real `0%–100%` progress inside the Update Found dialog, atomic `.part` → `.apk` rename, validated caching (skipping re-downloads and showing **`Ready to restart (vX.Y)`** + **`Restart`** in the About dialog), and direct `PackageInstaller.Session` installation — with `DownloadManager` / browser fallback removed.
- **Clean Short Versioning (`v3` → `v3.1` → … → `v3.9` → `v4.0`):** Updated version parsing and release APK matching (`^kazhdyy-v\d+(\.\d+)*\.apk$`) so `v3`, `v3.1`, `v3.10`, and `v4.0` compare numerically.
- **Removed Duplicate Pan Mode:** Removed the duplicate **Pan** tile from inside the **Selector** tool popover so **Pan** lives cleanly in one place in the dock.
- Bumped app version to **`3.0` (`versionCode = 11`)**, display label **`v3`**, and updated `README.md`, `AGENTS.md`, `UPDATES.md`, and `SELF.md`.

## v2.2.6
- **Fixed PDF Zoom Letterboxing (True Magnification):** Replaced screen-clamped `Modifier.size(...)` with unbounded `wrapContentSize(Alignment.TopStart, unbounded = true)` + `requiredSize(scaledWDp, scaledHDp)` and `ContentScale.FillBounds` (with exact locked page aspect ratio) so zooming to `200%`, `421%`, or `500%` magnifies the actual PDF text and ink together with zero white side bars and zero offset.
- Kept `ARGB_8888` and the strict `1080×1440` bitmap cap to stay well under `100 MB RAM` on 2–4 GB smartboards.
- Bumped app version to **`2.2.6` (`versionCode = 10`)**, updated About dialog to **`v2.2.6`**, and synced `README.md`, `UPDATES.md`, and `SELF.md`.

## v2.2.5
- **In-App `PackageInstaller.Session` Updates + Progress Bar & Caching:** Downloading updates now streams internally on `Dispatchers.IO` with a sleek cobalt **progress bar (`0%–100%`)**, stages and commits via Android's `PackageInstaller.Session` API (single system confirmation sheet, `MY_PACKAGE_REPLACED` relaunch), skips re-downloading valid cached APKs, and cleans up stale older APKs automatically.
- **"Ready to restart" Fallback in About Dialog:** If an update APK is already downloaded and dismissed, the **About** dialog displays **`Ready to restart`** with a **`Restart`** button to install immediately without re-downloading.
- **PDF Aspect Ratio Lock & Pan-Zoom Offset Fix:** Strictly locked the PDF card height to `cardWidthPx / pageAspectRatio` with `ContentScale.Fit` so pages never stretch at any zoom level, and converted pinch centroid to screen space so Pan-Zoom mode matches `WhiteboardCanvasView` with zero shift.
- **Empty Pages Cleanup Prompt on Back:** When returning Home with extra empty pages, Kazhdyy offers to **`Delete Empty Pages`** (saving storage atomically while always keeping at least 1 page) or **`Keep`** all pages.
- **3-Finger Redo Fixed:** Tuned the chord/tap window to `280ms`, reset all gesture/pinch state cleanly on every `ACTION_DOWN`/`ACTION_UP`/`ACTION_CANCEL`, and widened touch slop slightly (`42dp`) so staggered 3-finger Redo taps work reliably multiple times in a row.
- **2-Finger Zoom Toggle in Pen Popover:** Kept Pen active while toggling **`2-Finger Zoom`** in the Pen popover, separate from the `1-Finger Pan` tool in the main dock/select menu.
- Bumped app version to **`2.2.5` (`versionCode = 9`)**, updated About dialog to **`v2.2.5`**, and synced `README.md`, `AGENTS.md`, `UPDATES.md`, and `SELF.md`.

## v2.2.4
- **Manual "Check for Updates" Button in About Dialog:** Added a compact dark-slate **`Check for Updates`** button right below `v2.2.4` inside the About dialog with inline `Checking...` progress, up-to-date confirmation, offline error messaging, and direct handoff to the Update Found dialog when a newer version is available.
- **Uniform Versioned APK Naming (`kazhdyy-vX.X.X.apk`):** Switched releases and `AppUpdateChecker` to prefer `kazhdyy-vX.X.X.apk` (regex `^kazhdyy-v\d+\.\d+\.\d+\.apk$`, fallback to first `.apk` asset) so every release APK is clearly versioned.
- **Fixed Zoomed PDF Ink Offset:** Laid out the PDF card and `PdfInkOverlayView` directly at the exact zoomed pixel size and position (removing `graphicsLayer` scale from `AndroidView`) so drawing at `167%` or any zoom level lands directly under your finger/stylus tip with zero vertical drift. Kept `staticInkBitmap` capped at `1080×1440` to stay strictly under 100 MB RAM.
- **Fixed Dual Board Exit Merging Right-Side Strokes:** Exiting Dual Board mode now snapshots and merges right-pane strokes with the exact right-half horizontal offset, rebuilds the offscreen bitmap cache, and marks the board dirty so cyan right-side strokes are never lost.
- **Clearer Zoom & Move Highlight:** Strengthened the active highlight border/fill on **`Zoom & Move`** inside the Pen popover so active Pan/Zoom mode is unmistakable.
- **Tuned Scratch-Out Erase:** Adjusted the timestamp-based velocity gate (`>= 1.25f px/ms`, `>= 150ms`) so deliberate fast scratch-outs erase crisply without triggering on slow careful handwriting.
- Bumped app version to **`2.2.4` (`versionCode = 8`)**, updated About dialog to **`v2.2.4`**, and synced `README.md`, `AGENTS.md`, `UPDATES.md`, and `SELF.md`.

## v2.2.3
- **Automatic GitHub Release Update Checker:** Checks `SpandanBiswaz/Kazhdyy` silently in the background every time the app opens using lightweight `HttpURLConnection` + `org.json.JSONObject` (zero extra networking libraries, stays strictly under 100 MB RAM).
- **In-App Update Found Prompt:** When a newer release is available, a clean dark-slate dialog displays the latest version, current version comparison, and scrollable GitHub release notes with **Yes / No** buttons.
- **One-Tap Download & Install:** Tapping **Yes** downloads `Kazhdyy-universal.apk` via Android `DownloadManager` and launches the installer via `FileProvider` (handling Android 8+ install permissions cleanly, with `ACTION_VIEW` fallback).
- **Session-Only Dismissal:** Tapping **No** dismisses the prompt for the current session only — it checks and prompts again on the next app launch.
- Bumped app version to **`2.2.3` (`versionCode = 7`)**, updated the About dialog label to **`v2.2.3`**, and synced `README.md`, `AGENTS.md`, `UPDATES.md`, and `SELF.md`.

## v2.2.2
- **Pinned PDF Card on the Whiteboard:** PDFs now act like a stuck document card sized to their actual page aspect ratio instead of filling the whole screen. Touches outside the PDF card pass straight through to the canvas so you can draw, erase, and write freely around and beside the PDF.
- **Exact Zoomed PDF Ink Alignment:** Fixed `TransformOrigin(0f, 0f)` pivot and shared `(0, 0)` origin with `WhiteboardCanvasView` so zoomed drawing lands directly under your fingertip at every zoom level (including 2×).
- **Attached PDF Control Strip & Resize Handle:** Slim control strip (`< 1/N >`, `Draw`/`Pan`, `Snip`, zoom `%`, minimize, close) now tracks the top edge of the PDF card at crisp 1:1 size, with a subtle bottom-right resize handle.
- **Multi-Touch & 3-Finger Redo Restored:** Clean gesture priority — 2-finger quick tap (`< 220ms`) triggers Undo, 3-finger quick tap (`< 220ms`) triggers Redo on `ACTION_UP`, and 2-finger drag/pinch zooms & pans without breaking Multi-Write or Dual Board drawing.
- **Zoom & Move in Pen Popover:** Added a dedicated **`Zoom & Move`** button (using `ic_tool_pan`) inside the Pen tool popover for quick one-tap switching.
- Bumped app version to **`2.2.2` (`versionCode = 6`)** and updated the About dialog label to **`v2.2.2`**.

## v2.2.1
- Fixed PDF **Pan mode** touch-blocking so scrolling and repositioning pages works reliably.
- Attached full-board PDF layer now shares a **unified zoom/pan transform** with the board canvas so ink stays aligned when zoomed.
- Improved **speed-based scratch-out** gesture detection by fixing the timestamp clock (`event.eventTime`) and tuning the velocity gate (`>= 1.6f px/ms`).
- Added a dedicated **Zoom/Pan** tool across all 3 `CenterToolDock` call sites (single board and dual board).
- Added **2-finger pinch-to-zoom** while writing.
- Bumped app version to **`2.2.1` (`versionCode = 5`)** and updated the About dialog label to **`v2.2.1`**.
- Added mandatory GitHub Release workflow to `AGENTS.md`.

## v2.2
- Fixed **Dual Board exit** stroke merge so strokes from both panes are preserved cleanly on exit.
- Added crash guard for **3D Shapes** rendering/interaction.
- Improved **Graph Plotter** curve contrast for better visibility on smartboards.
- Cleaned up **Compass** vector arc rendering.

## v2.1
- Redesigned `ExtraToolsPanel` into a compact **3-tab** panel.
- Added **PDF Snip-to-Board** to capture PDF regions straight onto the whiteboard.
- Added `home_bg.jpg` Home screen background at `0.65f` alpha.
- Fixed `PdfRenderer` crash by switching bitmap config to **`ARGB_8888`** (while preserving the `1080×1440` cap and deferred `.recycle()`).

## v2.0
- Added the full **Class 10 Social Science NCERT** catalog to `NcertCatalog.kt`.
- Added About dialog crediting **`© Class X-C 2026-27 / Developed by Spandan Biswas`**.

## v1.9
- Baseline smartboard-optimized whiteboard release with atomic JSON persistence, 10-second dirty-flag auto-save, lazy PDF rendering, palm-to-erase, shape recognition, and dual-board mode.

## v4.5TEST (test prerelease — hidden from public website)
- **Complete Firetheme UI Icon Overhaul (`v4.2TEST`–`v4.5TEST`):** Sliced all 13 sprite sheets (84 transparent `128×128` PNG drawables in `res/drawable-nodpi/`, corner watermarks removed) and wired them cleanly across all docks and popovers:
  - **50 Color-Swapping Pen Icons (`DrawableIconMap.kt`, `WhiteboardScreen.kt`):** Normal Pen, Marker, Fountain Pen, Highlighter, and Magic Pen × 10 colors (`white`, `black`, `red`, `orange`, `yellow`, `green`, `cyan`, `blue`, `purple`, `pink`). Both the Center Tool dock and Pen popover dynamically swap icons to match the active pen type and ink color.
  - **Eraser Icons:** Replaced generic vectors with `ic_eraser_stroke`, `ic_eraser_pixel`, and `ic_eraser_clear_all` (plus `ic_eraser_lasso` drawable ready in `drawable-nodpi/`).
  - **Shapes & QuickShape Icons:** Wired `ic_tool_shapes` on the Center Tool dock, `ic_quickshape` on the QuickShape toggle, and all 12 `ic_shape_*` icons (2D + 3D) inside the Shapes popover.
  - **Select & Lasso Icons:** Updated `ic_tool_select` and `ic_tool_lasso`; the Center Tool dock dynamically swaps to match whichever mode is active.
  - **Pan, Undo, Redo & Page Navigator Icons:** Wired `ic_tool_pan`, `ic_action_undo`, `ic_action_redo`, `ic_page_add`, `ic_page_prev`, `ic_page_next`, plus `ic_dock_swap_left` / `ic_dock_swap_right` on the far-outer-edge `SideSwapHandleButton` (`alpha = 0.45f`).
  - **Options Dock Icons:** Wired all 6 options icons (`ic_opt_menu`, `ic_opt_hide_eye`, `ic_opt_unhide_eye`, `ic_opt_tools`, `ic_opt_content`, `ic_opt_web_search`), dynamically toggling between `ic_opt_hide_eye` and `ic_opt_unhide_eye` (also used on the floating Simple View restore pill).
- Preserved the `v4.1TEST` deep `#14171D` dock ember-glow edge, rising ember sparks, far-outer-edge swap arrows, PDF zoom, zero-offset PDF writing, and empty-page cleanup on Back.
- Bumped version to **`versionCode = 23`, `versionName = "4.5TEST"`**, APK **`kazhdyy-v4.5TEST.apk`**.

## v4.1TEST (test prerelease — hidden from public website)
- **Removed "White Fog" Flame Wash (`FireDockTheme.kt`):** Replaced the hazy white sine-wave mist inside `FireDockContainer` with a crisp deep `#14171D` dock surface (~94% alpha), a thin `1.dp` border with a gently breathing ember-to-amber bottom accent (`#FF5722` → `#F59E0B` at 45–55% alpha), and 4 tiny rising ember sparks inside the bottom `10.dp`.
- **Arrow Swap Handles on Far Outer Edges (`FireDockTheme.kt`, `WhiteboardScreen.kt`):** Replaced `"RHS"` / `"LHS"` text labels on `SideSwapHandleButton` with compact arrow icons (`→` sends dock right, `←` sends dock left) at `24.dp` width and `0.40f` alpha. Fixed placement so the left dock always puts `→` at its far-left start and the right dock always puts `←` at its far-right end (never on the inner side next to the center dock), keeping Page Navigator order `[+] [<] [1/1] [>]`.
- Bumped version to **`versionCode = 19`, `versionName = "4.1TEST"`**, APK **`kazhdyy-v4.1TEST.apk`**.

## v4TEST (test prerelease — hidden from public website)
- **Minimal Top Bar (`WhiteboardScreen.kt`):** Clean left-aligned standard Back button (`←`) + single-line ellipsized Board Name, paired with a live device clock and trailing Save Status Dot (emerald green when saved, amber/orange when dirty/unsaved).
- **Subtle Animated White Flame Docks (`FireDockTheme.kt`):** Added a low-height procedural Jetpack Compose `Canvas` white flame background (`alpha = 0.35f` / ~65% transparent) inside all 3 bottom floating dock containers, automatically paused via `LifecycleEventObserver` when backgrounded.
- **Custom Fire-Themed Vector Icons (`FireDockTheme.kt`):** Replaced generic Material/PNG dock icons with crisp custom sharp-stroke vectors (white + warm ember/amber accents) including Menu with flame tip, Eye with flame inside (switching to a crossed-out Eye with animated fire behind it in Simple View), crossed Wrench & Hammer for Extra Tools, Content book with flame bookmark, and Web Search lens (`KazhBrowser` slot).
- **Swappable 3-Part Bottom Dock (`isDockSwapped`):** Added narrow, ~60% transparent (`alpha = 0.40f`) **`RHS` / `LHS`** handles on Dock 1 (Options) and Dock 3 (Page Navigator) to cleanly swap left/right positions on tap.
- **Streamlined Center Tools Dock:** Houses **Pen** (now containing **Standard**, **Marker**, **Fountain Pen**, **Highlighter**, and **Magic Pen** plus existing Multi-Write / 2/3-finger gesture / 2-finger zoom toggles), **Eraser** (Magic/Normal/Clear Page), **Shapes**, **Select**, **Pan**, and **Undo / Redo** — synced across both single-board and dual-board call sites.
- Bumped version to **`versionCode = 18`, `versionName = "4TEST"`**, APK **`kazhdyy-v4TEST.apk`**.

## v3.6TEST (test prerelease — hidden from public website)
- **Subtle Glowing Text Effects (`HomeScreen.kt`):** Added lightweight `TextStyle(shadow = Shadow(...))` ember/amber glows on headings, active filter pill text (`All` / `Starred` / `Subjects`), the `CLASS X-C • 90%+` pill & widget headings, `Kazhdyy TEST` in About, `New Update Found`, and `New Subject Whiteboard` — plus soft colored glows on each card's subject dot and title while keeping body text, timestamps, and release notes crisp.
- **Persistent Subject Dot Color Picker (`BoardModels.kt`, `BoardJsonCodec.kt`, `HomeScreen.kt`):** Persisted `dotColorHex` in both `boards_index.json` and `board_<id>.json` (migrating existing/blank/`Untitled` boards cleanly to grey `#94A3B8`). Added 8 theme-friendly dot swatches (`Grey`, `Blue`, `Cyan`, `Emerald`, `Amber`, `Orange`, `Rose`, `Violet`) with a glowing active ring inside `+ New Subject`, automatic grey default for `Quick Untitled`/blank names, and a **`Dot Color`** picker inside each card's 3-dot menu.
- **Card Badge & Torn-Paper Polish (`HomeScreen.kt`):** Fixed stroke pluralization (`1 stroke` vs `N strokes`, keeping `1p`) and sharpened `TornPaperDivider` tooth variance (`12.dp`, ~`2–3.dp` notches) with a brighter ember/amber hairline crest.
- Bumped version to **`versionCode = 17`, `versionName = "3.6TEST"`**, APK **`kazhdyy-v3.6TEST.apk`**.

## v3.5TEST (test prerelease — hidden from public website)
- **macOS-Style Right-Side Update Notification:** Replaced the centered modal `AlertDialog` with a non-blocking floating notification card anchored to the top-right (`#14171D` @ `96%` alpha, `340.dp` max width, `16.dp` corners, ember-glow border) that slides in smoothly with spring physics (`dampingRatio = 0.78f`). Appears on every launch until you tap **`Yes`** (in-app `PackageInstaller.Session` download + progress bar) or **`No`** (session-only dismissal).
- **Clean Structured Release Notes (No Raw Markdown):** Added a zero-dependency `formatReleaseNotes` Compose formatter rendering `###`/`##` headings in bold `#F8FAFC`, `-`/`*` bullets as `• `, `**bold**` spans, and `` `code` `` highlights in `#93C5FD` monospace inside a scrollable container (`heightIn(max = 220.dp)`).
- **Fixed Double-`v` Version Display & Decimal TEST Versions:** Normalized version tags (`normalizeTag` / `formatVersionLabel`) across `AppUpdateChecker.kt` and `HomeScreen.kt` so labels never show `vv3TEST`, and extended prerelease version parsing to support dotted TEST versions (`v3.5TEST`, `v3.10TEST`).
- **macOS-Style Fluid Micro-Animations (GPU-Only):** Added spring press scale (`0.97f`) with brighter ember border glow, staggered card entrance (`12.dp → 0.dp`, `35ms` stagger), and springy `scaleIn(0.92f) + fadeIn` transitions on `About`, `+ New Subject`, and the bottom-right `CLASS X-C • 90%+` widget.
- **Comeback Season Glowing Borders:** Upgraded flat grey borders on the top bar, search bar, active filter pills, subject cards, floating cards, bottom-right widget, and update notification to lightweight `#FF5722 → #F59E0B` gradient strokes with subtle `drawBehind` outer halos (zero heavy blur shaders).
- **Procedural Torn-Paper Card Dividers:** Replaced the straight horizontal divider on whiteboard cards with a deterministic, board-`id`-seeded torn-paper `Canvas` edge featuring a subtle dark ridge and faint ember-tinted top crest.
- Bumped version to **`versionCode = 16`, `versionName = "3.5TEST"`**, APK **`kazhdyy-v3.5TEST.apk`**.

## v3TEST (test prerelease — hidden from public website)
- **Cleaner Top Bar & Live Board Count Badge:** Removed the redundant 3-vertical-dots menu button from the Home Screen top bar and replaced the version pill beside the signature logo with a live board count badge (e.g., `7 boards` / `1 board`). The **`v3TEST`** label now lives strictly inside the About card.
- **Google Drive–Style Slide-Down Cards for `About` & `+ New Subject`:** Both **About** and **New Subject** now open as animated `180ms` slide-down + fade floating cards with subtle ember border glow, dim click-to-dismiss backdrop, and close `×` buttons. About displays the cleaned signature logo, `Kazhdyy TEST`, `v3TEST`, `© Class X-C 2026-27`, `Developed by Spandan Biswas`, `Updates weekly`, cached `Ready to restart` banner (if present), and working `Check for Updates`.
- **Live 31-Day December Quotes (`site/quotes.json`):** Added a 31-day December quote feed and switched `HomeScreen.kt` to fetch from `https://raw.githubusercontent.com/SpandanBiswaz/Kazhdyy/main/site/quotes.json` on `Dispatchers.IO`, matching `Calendar.DAY_OF_MONTH` with atomic local cache (`filesDir/daily_quote.json`) and offline fallback.
- **Preserved All `v2TEST` Fixes:** Kept all sparkle-free brand drawables and mipmaps, low-opacity grey-line canvas watermark, pure-Canvas animated flame background, unclipped `All` / `Starred` / `Subjects` pills, full-width 16:10 grid, collapsible bottom-right `CLASS X-C • 90%+` widget, and prerelease-aware `AppUpdateChecker.kt`.
- Bumped version to **`versionCode = 15`, `versionName = "3TEST"`**, APK **`kazhdyy-v3TEST.apk`**.

## v2TEST (test prerelease — hidden from public website)
- **Cleaned All Brand Logos & Fixed Launcher Icons:** Removed Gemini sparkle watermarks cleanly from every logo asset (`logo of app`, `about icon`, `signature logo`, `special favicon`, `watermark`), removed dark backgrounds (including interior letter holes inside `a` and `d` on the signature logo), downscaled all drawables from 3–5 MB raw PNGs to crisp 38–124 KB assets to protect the `< 100 MB` RAM budget, updated `ic_launcher_background` (`#17181D`), replaced `ic_launcher_fg_logo.png` with the blazing flame-outlined `K`, and regenerated all 5 `mipmap-*` densities (`mdpi`–`xxxhdpi`) for `ic_launcher` and `ic_launcher_round`.
- **Grey-Line Canvas Watermark:** Wired the cleaned transparent grey-line `ic_watermark.png` (no glow, low opacity) into both single-board and dual-board top-center watermarks.
- **Brand-New `HomeScreen.kt` (Comeback Season):** Rebuilt from scratch with dark-slate `#0E1117` / `#141821` surfaces, crisp `1.dp` translucent borders, ember `#FF5722` / `#F59E0B` accents, a single non-overlapping top bar (transparent signature logo + `v2TEST` pill, full padded `Search subjects...` bar, `+ New Subject`, `Quick Untitled`, circular flame-`K` About button, and working 3-dot Menu), unclipped full-width `All` / `Starred` / `Subjects` filter pills + board count label, and a full-width responsive 16:10 subject cards grid (no right sidebar).
- **Real-Time Animated Flame Background:** Replaced static background images with a smooth lifecycle-aware Jetpack Compose `Canvas` animation featuring breathing bottom ember radial glows, 5 procedural sine-wave flame wisps, and 30 drifting ember sparks (`1.5.dp–3.5.dp`) that automatically pause when backgrounded or when a board is open.
- **Collapsible Bottom-Right Widget (Google Drive Style):** Added a floating bottom-right collapsible pop-up defaulting to a compact **`CLASS X-C • 90%+`** pill with expand chevron that smoothly slides/fades open (`180ms`) into a `300.dp` card displaying `CLASS X-C`, `90%+ IN BOARDS`, minimize button, and the Daily Quote (fixed `android.util.Base64` decoding for API 24+, atomic cache, offline fallback).
- **Fixed About Dialog & Test-Build Update Logic:** About now dynamically displays **`v2TEST`** and distinguishes prerelease test builds (`UpdateCheckResult.UpToDateTestBuild`) from public releases so test builds never falsely report *"You're on the latest version (v2TEST)"*. Also fixed the double-`v` (`vv2TEST`) display bug in update prompts.
- Bumped version to **`versionCode = 14`, `versionName = "2TEST"`**, APK **`kazhdyy-v2TEST.apk`**.

## v1TEST (test prerelease — hidden from public website)
- **NEW:** Rebuilt HomeScreen with Comeback Season dark slate + flames aesthetic (Plus Jakarta Sans, ember/glow accents)
- **NEW:** Lightweight looping fire background animation (`< 2%` CPU, pauses in background/board)
- **NEW:** Top header bar with K signature logo, Search, Menu, About, Quick Untitled, New Subject
- **NEW:** Filter pills (All / Starred / Subjects) with animated selection indicator
- **NEW:** Subject cards grid with live stroke previews, star toggle, 3-dot menu (Rename/Star/Delete)
- **NEW:** Right sidebar: CLASS X-C card + 90%+ IN BOARDS graphic + Daily Quotes widget (online + offline fallback via HttpURLConnection + local cache)
- **NEW:** Empty state: `NO WHITEBOARDS YET!!` with Quick Untitled and New Subject actions
- **NEW:** About dialog: `Kazhdyy TEST v1TEST`, `© Class X-C 2026-27`, `Developed by Spandan Biswas`, `Updates weekly`, Check for Updates
- **NEW:** `AppUpdateChecker.kt` updated to detect `vXTEST` prereleases via `?per_page=15` API + `^v(\d+)TEST$` regex filter, matching `^kazhdyy-v\d+TEST\.apk$` assets
- **NEW:** Brand assets wired: launcher icon, favicon, signature logo, about button logo, PDF watermark (outlined grey K flame, low opacity, no glow)
- **NEW:** Fixed 4 bugs: board rename persistence, palm erase zoom-independence, stroke crispness on lift-off, duplicate tool removal
- Set `versionCode = 13`, `versionName = "1TEST"` in `app/build.gradle.kts`
