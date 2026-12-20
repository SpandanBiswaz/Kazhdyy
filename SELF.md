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
