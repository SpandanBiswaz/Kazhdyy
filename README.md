# Kazhdyy

**Kazhdyy** is a native Android classroom whiteboard and study companion app built for **Class X (2026–27)**. It gives every subject its own isolated multi-page drawing canvas, on-device handwriting and math recognition, dual-board split view, classroom/geometry tools, and a floating NCERT textbook PDF viewer with persistent ink annotations.

> **© Class X-C 2026-27**  
> **Developed by Spandan Biswas**  
> Updates weekly · **v2.2**

---

## App Specifications

| Property | Value |
| --- | --- |
| **App Name** | Kazhdyy |
| **Application ID** | `com.kazhdyy.whiteboard` (`.debug` suffix on debug builds) |
| **Display Version (About)** | `v2.2` |
| **Gradle `versionName` / `versionCode`** | `2.2.0` / `4` |
| **Platform** | Android |
| **Min SDK** | 24 (Android 7.0 Nougat) |
| **Target / Compile SDK** | 35 (Android 15) |
| **Java / JVM Target** | Java 17 |
| **UI Framework** | Jetpack Compose + Material 3 (Dark Theme) + Custom Android Canvas Views |
| **Language** | Kotlin `2.2.21` |
| **Build System** | Gradle (`AGP 9.0.1`) |
| **Permissions** | `INTERNET` (used for NCERT PDF downloads & ML Kit model downloads) |
| **Storage** | Fully local, isolated JSON files in app-private `filesDir/kazhdyy_boards/` |
| **Signing** | Uses `keystore.properties` if present; otherwise falls back to debug signing so release APKs remain installable |

---

## v2.1 Release Highlights

- **PDF Pan/Draw Lockup Fix**: Ink strokes now render inside the exact same transform/offset as the PDF page so they move smoothly WITH the page during pan/zoom. Gesture flags (`isPanning`, `activePointerId`) reset cleanly in `ACTION_UP` / `ACTION_CANCEL`, and a new **Draw / Pan mode toggle pill** in the PDF header prevents accidental panning while writing.
- **PDF Snip-to-Board**: A **Snip** button in the floating PDF header crops the active page bitmap and drops it directly onto the whiteboard as a `BoardImageSnip` (downsampled to fit screen).
- **Compact Extra Tools Popover**: `ExtraToolsPanel` redesigned as a sleek `wrapContentSize` floating popover anchored above the bottom toolbar (max width `360dp`, max height `320dp`, `#14171D` @ 96% alpha, `20dp` corners, `1dp` hairline). Uses a 3-tab switcher (Geometry | Study | Board) and fully disposes from memory when closed.
- **< 100 MB RAM Guardrail**: PDF pages render with `Bitmap.Config.RGB_565` (half the RAM of `ARGB_8888`), old bitmaps are `.recycle()`-ed on page flip/close, and all `BoardImageSnip` + `home_bg.jpg` are downsampled via `inSampleSize`.
- **Unified Dark-Slate Surfaces**: Consistent `#111318` / `#14171D` base with subtle `1dp` hairline borders; lightweight 150–180ms GPU-friendly fade+scale popover animations and active-tool micro-pulse feedback.
- **Home Wallpaper Opacity**: `home_bg.jpg` set to `0.65f` alpha behind a soft `#0B0D11` dark scrim for crisp card/search contrast.
- **Tighter Shape Classifier**: Polygon corner checks run before circle/ellipse, with a `0.085` radial std-dev threshold and `0.86` fill-ratio sanity check so squares/rectangles never misclassify.
- **v2.2 New Features**: Dual-board exit merge preserves all strokes with a toast confirmation; 2-finger pinch-to-zoom while writing cancels accidental dots; speed-based scratch-out erase on both whiteboard + PDF; graph plotter now draws crisp axes with arrowheads + tick labels and smooth curves; compass renders single crisp arcs/circles; speed-gated scratch-out prevents accidental erasing; improved handwriting model download + status toasts; polished About dialog and release notes to v2.2.
---

## Features & What's Inside

### 1. Subject Hub (Home Screen)
- **Full-screen custom wallpaper** (`res/drawable-nodpi/home_bg.jpg`) rendered edge-to-edge with `ContentScale.Crop` behind a translucent dark scaffold.
- **Floating header bar** with the Kazhdyy logo, live board count badge, real-time subject search bar (`Search subjects...`), **About** button, **Quick Untitled** shortcut, and **New Board** dialog.
- **Filter tabs**: `All`, `Recent`, and `Starred`.
- **Subject board cards**: Live miniature stroke preview canvas (`StrokeMiniPreviewCanvas`), color-coded subject dot, page count and stroke count badge (`2p • 93 strokes`), last-updated timestamp, star indicator, and overflow menu (Star/Unstar, Rename, Delete).
- **Centered About Dialog**: Displays `© Class X-C 2026-27`, `Developed by Spandan Biswas`, `Updates weekly`, and `v2.1` inside a centered modal card.

### 2. Multi-Page Whiteboard Canvas
- **Pen & Ink Tools** (`StrokeToolKind`):
  - Standard Pen (`PEN_STANDARD`)
  - Marker (`PEN_MARKER`)
  - Fountain Pen (`PEN_FOUNTAIN`)
  - Geometric Pen (`PEN_GEOMETRIC`)
  - Highlighter (`HIGHLIGHTER`)
  - Pixel Eraser (`ERASER_PIXEL`), plus Stroke/Palm/Scratch erase icons & tools
- **Canvas Templates** (`BackgroundTemplate`): `Blank`, `Ruled`, `Grid`, and `Dots` (plus custom background image/color support, default charcoal `#282B30`).
- **Dual Board Mode**: Side-by-side / split primary & secondary stroke layers (`DualBoardContainerView`, `BoardPaneController`).
- **Page Navigator Panel**: Manage multiple pages per subject board with live previews.
- **Board Elements**:
  - Freehand vector strokes with pressure/width scaling & timestamps
  - Text boxes (`BoardTextItem`)
  - Study tapes / conceal-and-reveal strips (`StudyTapeItem`)
  - Inserted image snips (`BoardImageSnip`)
- **Undo / Redo**, lasso/move/pan/select tools, and clear board.

### 3. Smart Recognition & Math Utilities
- **On-device Handwriting Recognition**: Powered by Google ML Kit Digital Ink Recognition (`com.google.mlkit:digital-ink-recognition:19.0.0`).
- **Shape Recognition**: Detects and snaps drawn shapes (`ShapeRecognizer`).
- **Math Expression Evaluator & Formatter**: Evaluates and formats mathematical expressions directly on the board (`MathExpressionEvaluator`, `MathTextFormatter`).
- **Vector Stamp Library**: Reusable vector stamps (`VectorStampLibrary`).

### 4. Floating NCERT Textbook PDF Reader & Annotations
- Built-in **Class 10 NCERT Catalog** (`NcertCatalog.kt`) fetching official PDFs from `https://ncert.nic.in/textbook/pdf/<code>.pdf`:
  - **Mathematics** (`jemh101`–`jemh114`): 14 chapters (Real Numbers through Probability)
  - **Science** (`jesc101`–`jesc113`): 13 chapters (Chemical Reactions and Equations through Our Environment)
  - **Social Science (Full Catalog)**:
    - **History** (`jess301`–`jess305`): 5 chapters (Nationalism in Europe through Print Culture)
    - **Geography** (`jess101`–`jess107`): 7 chapters (Resources through Lifelines of National Economy)
    - **Civics** (`jess401`–`jess406`): 6 chapters (Power-sharing through Challenges to Democracy)
    - **Economics** (`jess201`–`jess205`): 5 chapters (Development through Consumer Rights)
- **Lazy PDF Page Renderer** (`LazyPdfPageRenderer`) for smooth memory-friendly rendering (`largeHeap="true"`).
- **Floating, resizable, minimizable PDF window** (`FloatingPdfWindow`) anchored inside any subject whiteboard.
- **Normalized ink overlay** (`PdfInkOverlayView`): PDF annotations are stored in normalized `[0f..1f]` page coordinates so ink stays perfectly aligned when moving or resizing the PDF window.

### 5. Classroom & Geometry Overlays
- Interactive geometry tools (`GeometryOverlays`) and classroom utilities (`ClassroomOverlays`, `ExtraToolsPanel`) including graphs/axes, tables, and formulas.

### 6. Export & Sharing
- Export boards via `BoardExporter` (PNG / PDF) using Android's `FileProvider` (`${applicationId}.fileprovider`).

---

## How It Works

### Architecture
Kazhdyy follows a clean, single-activity MVVM + Compose architecture paired with high-performance custom `View` canvases for low-latency inking:

- **Navigation**: `MainActivity` switches between `HomeScreen` (`activeBoardId == null`) and `WhiteboardScreen` (`activeBoardId != null`).
- **State Management**: `HomeViewModel` and `WhiteboardViewModel` expose reactive `StateFlow` UI state to Compose screens.
- **Hybrid Rendering**: UI chrome (header, dialogs, grids, floating sheets) is built in Jetpack Compose + Material 3; freehand drawing and PDF ink overlays use custom Android `View` classes (`WhiteboardCanvasView`, `PdfInkOverlayView`) for responsive touch/stylus rendering.
- **Isolated Atomic Persistence**:
  - Every board is saved in its own file: `filesDir/kazhdyy_boards/board_<uuid>.json`.
  - A reconciled catalog is maintained in `boards_index.json`.
  - All writes go through `AtomicFileStore` (safe atomic UTF-8 file replacement) protected by a coroutine `Mutex` inside `BoardRepository`, preventing corruption or cross-subject overwrites.
  - Boards support automatic background saves (every ~10 seconds).
- **Network Security**: Uses `res/xml/network_security_config.xml` with bundled ISRG root certificates (`res/raw/isrg_root_*.pem`) so HTTPS downloads from NCERT work reliably even on older Android devices.

---

## Tech Stack & Dependencies

Managed via Gradle Version Catalog (`gradle/libs.versions.toml`):

| Library | Version | Purpose |
| --- | --- | --- |
| Android Gradle Plugin | `9.0.1` | Build tooling |
| Kotlin | `2.2.21` | Language & Compose compiler plugin |
| Jetpack Compose BOM | `2025.12.00` | UI, Graphics, Material 3, Icons, Preview |
| `androidx.core:core-ktx` | `1.15.0` | Android KTX extensions |
| `androidx.lifecycle:*` | `2.8.7` | Runtime & ViewModel Compose |
| `androidx.activity:activity-compose` | `1.10.0` | Edge-to-edge activity & Compose host |
| `com.google.mlkit:digital-ink-recognition` | `19.0.0` | Handwriting recognition |
| `androidx.work:work-runtime` | `2.9.1` | Background task scheduling |
| `junit` / `kotlinx-coroutines-test` / `org.json` | `4.13.2` / `1.9.0` / `20240303` | Unit testing |

---

## Project Structure

```text
Kazhdyy.apk/
├── app/
│   ├── build.gradle.kts
│   └── src/
│       ├── main/
│       │   ├── AndroidManifest.xml
│       │   ├── java/com/kazhdyy/whiteboard/
│       │   │   ├── MainActivity.kt
│       │   │   ├── canvas/       # WhiteboardCanvasView, DualBoardContainerView, Shape/Math/Handwriting recognition, VectorStampLibrary
│       │   │   ├── data/         # BoardRepository, AtomicFileStore, BoardJsonCodec, UiSettingsStore
│       │   │   ├── export/       # BoardExporter (PNG/PDF)
│       │   │   ├── model/        # BoardDocument, BoardPage, StrokeData, PdfAttachment, etc.
│       │   │   ├── pdf/          # NcertCatalog, PdfLibraryManager, LazyPdfPageRenderer, PdfInkOverlayView
│       │   │   └── ui/
│       │   │       ├── board/    # WhiteboardScreen, WhiteboardViewModel, PageNavigatorPanel
│       │   │       ├── home/     # HomeScreen, HomeViewModel
│       │   │       ├── icons/    # DrawableIconMap, KazhdyyIcons
│       │   │       ├── pdf/      # ContentLibrarySheet, FloatingPdfWindow
│       │   │       ├── theme/    # KazhdyyTokens, KazhdyyTheme
│       │   │       └── tools/    # ClassroomOverlays, ExtraToolsPanel, GeometryOverlays
│       │   └── res/
│       │       ├── drawable-nodpi/  # App tool icons & home_bg.jpg wallpaper
│       │       ├── mipmap-*/        # Adaptive & legacy launcher icons
│       │       ├── raw/             # ISRG root certificates for NCERT HTTPS
│       │       ├── values/          # colors.xml, strings.xml, themes.xml
│       │       └── xml/             # file_paths.xml, network_security_config.xml
│       └── test/                    # BoardPaneControllerTest, BoardRepositoryTest, Phase4ToolsTest
├── assets/ui_sheets/                # Design & icon reference sheets
├── gradle/libs.versions.toml        # Dependency version catalog
├── Kazhdyy-universal.apk            # Built APK artifact
└── README.md
```

---

## How to Build

### Prerequisites
- JDK 17
- Android SDK (API 35) configured in `local.properties` or `ANDROID_HOME`

### Gradle Commands (Windows PowerShell)

```powershell
# Compile Kotlin sources (quick check)
.\gradlew.bat compileDebugKotlin

# Run unit tests
.\gradlew.bat testDebugUnitTest

# Build debug APK
.\gradlew.bat assembleDebug

# Build release APK (falls back to debug signing if keystore.properties is absent)
.\gradlew.bat assembleRelease
```

The release APK is generated at `app\build\outputs\apk\release\app-release.apk` (and copied to `Kazhdyy-universal.apk` in the project root).

---

## Design Tokens (`Theme.kt`)

| Token | Hex |
| --- | --- |
| `BgCanvas` | `#07080B` |
| `BgSurface` | `#0D0F14` |
| `BgElevated` | `#13161D` |
| `BgSubtle` | `#1A1E27` |
| `TextPrimary` | `#F4F4F5` |
| `TextSecondary` | `#949BA8` |
| `TextMuted` | `#636B7A` |
| `AccentCobalt` | `#3B82F6` |
| `AccentCobaltSoft` | `#60A5FA` |
| `StatusSaved` | `#34D399` |
| `StatusPending` | `#FBBF24` |
| `Danger` | `#F87171` |
