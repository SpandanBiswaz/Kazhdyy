# UPDATES.md — Kazhdyy Changelog & Version History

User-facing release notes and major milestones for Kazhdyy (`com.kazhdyy.whiteboard`).

---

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
