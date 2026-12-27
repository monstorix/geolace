# Geomme → GeommeRE parity matrix

Status legend: **Done** = implemented and covered by unit tests or logic
review; **Partial** = usable, but with known behavioural gaps; **Not yet** =
no equivalent in this baseline.

## Drawing tools

| Old Geomme capability | GeommeRE implementation | Status |
| --- | --- | --- |
| Free-form polygon; tap points, repeat first/last point to close, ignore backtracking/collinear points | `ShapeBuilder` unified point state machine: duplicate point, two-back removal, collinear fold, self-intersection rejection, closing by first/last repeat; `finishPolygon` added as an explicit button | Done (`ShapeBuilderTest`) |
| Circle from centre and radius point | Same `ShapeBuilder`: two points, repeat the radius point to close a circle | Done (`ShapeBuilderTest`) |
| Quarter arc (`±1`) and half arc (`±2`), clockwise/counter-clockwise | Same `ShapeBuilder`: tap two points, then drag away from either endpoint; 24 dp endpoint capture, each 48 dp perpendicular step selects ±1/±2; original centre formulas | Done (geometry + gesture review) |
| Arc preview while dragging between two endpoints | Outline polyline from `GeoMath.arcPoints` shown while the arc step is non-zero; pending points drawn as squares with the last two in the active colour | Done (logic) |
| Fill a shape or the whole canvas | Fill tool changes hit shape colour, otherwise background colour | Done |
| Pick colour under the pointer | Pick tool uses hit shape colour or background | Done |
| Erase a shape | Erase tool deletes the hit shape | Done |
| Long-press selects a shape and enters reorder mode; tapping empty canvas returns to drawing | `Tool.SELECT` selection outline; long press selects topmost hit, empty tap clears | Done |
| Reorder: to back, backward, forward, to front | Icon action row in select mode | Done |
| Undo / redo | Snapshot stack (100 entries), covering add/delete/colour/background/move/reorder | Done |
| Delete selected shape | Select-mode delete button | Done |

## Canvas interaction

| Old capability | GeommeRE | Status |
| --- | --- | --- |
| Pan, pinch zoom, inertial fling | `detectTransformGestures` pan/pinch in Compose; no fling inertia | Partial |
| Zoom saved/restored with the drawing | `centerX/centerY/halfHeight` saved through `DrawingFile` | Done |
| Grid overlay and snap-to-grid | Adaptive grid `2^floor(log2(192*halfHeight/dpHeight))`; grey point-sprite-like dots, `round(world/spacing)*spacing` snapping | Done (logic) |
| OpenGL ES 2 high-DPI rendering | Compose `Canvas`, viewport in pixels; draw scale follows `halfHeight` | Done (engine changed) |
| Picking by GPU depth/colour readback | Analytical hit testing in shape order | Done (engine changed) |
| Screen-capture FAB saved to `Pictures/Geomme` | Long-press empty canvas enters camera mode (editing chrome, grid, pending points and selection hidden; capture FAB shown); tap anywhere exits. The FAB renders the current viewport at 2x via `PngExporter.viewportBytes` and writes `Pictures/Geomme/yyyy-MM-dd-HHmmss.png` through `GallerySaver` (MediaStore on API 29+, public directory + media scan below) | Done (logic + `PngExporterTest` + Compose smoke; verified on-device: PNG 2880×5566 in `Pictures/Geomme`) |
| Forced-dark system inversion tinted the canvas/palette | Explicit Material 3 day/night colour schemes plus a dark platform theme in `values-night`; `forceDarkAllowed=false` in both themes and recursively on views; MIUI `force_dark_google` opt-out metadata; canvas/sample colours stay true in dark mode | Done (unit tests + device check, light and dark) |

## Colours

| Old capability | GeommeRE | Status |
| --- | --- | --- |
| 19 material colour groups with enable/disable filter, 192 swatches | `Palettes.groups` / `defaultColorFilter`; palette sheet shows colour groups with All/None, active group count, empty hint, and single-swatch selection | Done (`PalettesTest` + Compose smoke) |
| Eight colour scheme families (`All`, `Analogous`, `Monochromatic`, `Complementary`, `Split complementary`, `Rectangle`, `Triadic`, `Square`) | `Palettes.schemeNames` + HSV generator; swatches deduplicated before display (fixes repeated hues such as Square/Complementary) | Partial (generated swatches, not the old exact wheel/ramp table) |
| Persist hue/scheme/neutrals in `.gmm` | Both semantic and legacy keys written; semantic preferred on read | Done |
| Colour filter persisted in `.gmm` | `colorFilter` list written/read | Done |

## Files and import/export

| Old capability | GeommeRE | Status |
| --- | --- | --- |
| `.gmm` v2 load/save with Gson and version migration (v0/v1 → v2) | `GmmCodec`; legacy vertices recovery, camera normalization, palette key compatibility | Done (unit tested) |
| Sample `chick_tutorial.gmm` opens | Copied into `res/raw` and opened read-only from the home toolbar icon beside Tutorials; no longer auto-seeded into the gallery. A one-time migration deletes an untouched legacy auto-seed, keeping edited copies; test verifies 16 shapes / 9 arcs / 6 polygons / 1 circle | Done |
| Import `.gmm` via `ACTION_VIEW` / OpenDocument | Exported launcher activity with VIEW filters and in-app OpenDocument picker | Done |
| Rename/duplicate/delete drawing | Dialog rename, duplicate adds " copy", "Move to trash" with Undo snackbar; permanent delete only from Trash with confirmation | Done |
| Archive/trash table and restore | Index-based archived flag; Trash screen lists archived drawings, restores with Undo, permanently deletes with confirmation, and Empty trash; covered by repository + Compose smoke tests | Done (confirmation replaces old pending-delete undo) |
| Share `.gmm`/SVG/PNG via `file://` | FileProvider content URIs + share sheet; exports via SAF CreateDocument | Done (modern replacement) |
| Export SVG | `SvgExporter` emits circle/polygon and arcs closed by a chord (circular segment), matching both the old GL fan fill and old SVG exporter | Done (unit tested, XML parsed) |
| Export PNG | `PngExporter` renders artwork off-screen at 1600 px, aspect clamped `0.25..4`; camera-mode viewport capture is covered by the row above | Partial: standalone artwork export; editor-viewport capture is handled by the camera-mode row |
| Direct filesystem access under `Android/data`/`Pictures` with runtime storage permission | API 29+ uses MediaStore without a storage permission; API 24–28 requests `WRITE_EXTERNAL_STORAGE` for `Pictures/Geomme` capture. Drawings/exports otherwise stay in app storage or use SAF/FileProvider | Done (modern replacement) |

## Other screens and integrations

| Old capability | GeommeRE | Status |
| --- | --- | --- |
| 9 tutorial entries (8 bundled MP4s: polygon, circle, zoom, segment, go-back/undo, edit-line, last-point/close, capture-screen; reorder shown as text) | `TutorialsScreen` plays bundled raw videos in a `TextureView` player (`TutorialVideo.kt`) with poster frames and original tutorial wording; play/pause verified on-device | Done |
| Open-source licences / privacy policy WebView | About screen links to local `LicensesScreen` (original four entries plus AndroidX/Compose/Kotlin, MIT/Apache text from raw templates) and `PrivacyScreen`; no WebView or network | Done (modern local replacement) |
| Google Play Analytics + crash reporting, opt-out preference | Not ported (intentionally removed) | Not yet (privacy-driven) |
| Set-as-wallpaper / notification share actions | Not ported | Not yet |
| Toolbar colour setting / navigation drawer / trash bin UI | Material 3 top bar with icon actions (including Trash), bottom icon tool dock and palette sheet; trash view implemented; toolbar colour setting and drawer not ported | Partial |
| Material Design / tonal surfaces for gallery, tutorial and about screens | Material 3 expressive colour schemes, tonal cards, rounded sheets, icon-only tool controls; theme changes with day/night mode | Done (device-checked light/dark for gallery, editor chrome and sample) |
| Launcher icon | Original magenta Geomme mark rebuilt as an adaptive icon: 108dp foreground and monochrome vector layers fitted into the 66dp safe circle, solid `#D92265` background, plus legacy density PNG fallbacks and round icon | Done (device app-info/icon check) |

## Verified in this baseline

- `./gradlew :app:assembleDebug` succeeds (debug APK ~17.2 MB).
- `./gradlew :app:testDebugUnitTest` passes 42 tests:
  `GmmCodecTest` (5), `GeoMathTest` (7), `ShapeBuilderTest` (8), `SvgExporterTest` (2),
  `PngExporterTest` (3, Robolectric), `DrawingRepositoryTest` (8, Robolectric),
  `PalettesTest` (3, Robolectric), `MainActivitySmokeTest` (6, Robolectric + Compose UI).
- `./gradlew :app:connectedDebugAndroidTest` passes 4 device instrumentation tests
  (`EditorGestureTest`) on the physical device: closing a polygon by tapping its
  first point, dragging an arc endpoint into a `-2` semicircle, pinch-zoom
  persistence, and long-press reorder entry/background exit. The debug build
  includes `kotlinx-coroutines-test:1.7.3` so the app/test APKs share the
  CoroutineExceptionHandler ServiceLoader provider required by `runTest`.
- Compose smoke tests launch `MainActivity`, verify the empty home state and
  toolbar icon actions, open the editor and check icon tools, open the palette
  sheet and exercise colour-group None/All filtering, open the read-only
  sample then return home, and enter/exit the long-press camera mode while
  checking the capture FAB. Two additional tests move a drawing to Trash,
  restore it, trash and permanently delete it, and open the licence/privacy
  pages from About. `PngExporterTest` verifies a viewport capture keeps
  the requested pixel dimensions and an oversized capture scales down while
  preserving aspect ratio. Repository tests cover no auto-seed, one-time legacy
  seed cleanup (untouched removed, edited kept), save/reload, duplicate,
  rename, delete, `.gmm` re-decode, SVG output and PNG output. Palette tests
  verify all 192 group colours are unique and every scheme/hue/neutrals
  combination produces deduplicated swatches.
- Repository tests caught and fixed a first-run duplicate-entry bug:
  `DrawingRepository.create()` wrote a new `.gmm` before loading the index, so
  a directory scan could add the same file twice. Index loading now precedes
  file writes in save/create/duplicate/delete/seed; titles are trimmed.
- The test build initially caught a real geometry bug: `GeoMath.arcSpec` derived
  an arc for non-arc shapes; it now rejects non-ARC shapes and invalid flags.
- A later parity review corrected the arc fill from a sector to a chord-bounded
  circular segment; `ShapeBuilderTest` now covers duplicate/two-back/collinear/
  self-intersection transitions and arc preview polylines, and hit testing is
  verified against the segment region.
- A visual check against the old GL fan found the half-arc sweep sign was
  reversed in `GeoMath.arcSpec` (the sample eggshell and eyes): `flag > 0` now
  sweeps +180° and `flag < 0` −180°, matching `gl/e/a.java::b()`.
  `GeoMathTest.halfArcBulgeDirectionMatchesLegacyFlagSign` locks the
  eggshell/eye orientation; the corrected sample was rendered on-device.
- P4 parity work added the original archive/trash flow: the index has an
  `archived` flag, drawing cards move items to Trash with an Undo snackbar, and
  `TrashScreen` supports restore-with-Undo, confirmed permanent delete and
  confirmed Empty trash; About now links to local licence and privacy pages
  using the bundled MIT/Apache templates.
- Dark mode previously left the sample screen with inverted colours. The
  activity now resolves a genuine dark platform theme from
  `values-night/themes.xml`; `forceDarkAllowed=false` is set in both theme
  styles and recursively on every view; MIUI's `force_dark_google` opt-out
  metadata was added. `BackHandler` now returns non-home screens to the
  gallery. Verified on device in both light and dark system themes.
- The unified draw gesture now offers grid dots, square pending markers, arc
  outline preview during endpoint drag, and long-press selection; the four key
  gestures are exercised on-device by `EditorGestureTest`.
- The Material 3 redesign replaced text tool buttons with icon controls and
  rebuilt the palette sheet: colour-group filters gained All/None controls and
  an active-group count, and duplicated generated swatches are removed before
  display. The sample is now a read-only checker screen with pan/zoom rather
  than a seeded editable drawing. These UI flows are covered by Robolectric
  Compose tests; the gallery, editor chrome and sample were visually verified
  on a device, while the palette sheet was not.
- Tutorial clips were reproduced as black frames because `VideoView` uses a
  `SurfaceView` that is not composited inside the clipped/rounded Compose card
  hierarchy. They now render through `TextureView` with extracted poster frames;
  playback frames and pause state were verified on-device.
- The camera mode from the original "Save to gallery" tutorial was ported:
  long-press on empty canvas hides the editing toolbars/grid, shows the capture
  FAB, and a tap exits; the FAB saves a 2x viewport PNG into
  `Pictures/Geomme`. The nine tutorial descriptions were restored to the
  original strings, so the on-screen instructions now describe the implemented
  gesture flows. Automated checks cover the mode transition and PNG dimensions;
  the full-resolution capture run (2880×5566 PNG saved to `Pictures/Geomme`)
  was verified on-device.

## Not verified

- A physical Redmi K60 (`22127RK46C`, Android 17) was used for a check:
  install/launch, home, editor chrome, the read-only sample, light and dark
  system themes, the corrected sample geometry, tutorial video playback/pause
  and system back navigation were verified. Camera-mode capture/gallery save and
  four gesture flows (polygon close, arc drag, pinch-zoom persistence, reorder
  entry/exit) were verified (the gestures by instrumentation tests). The palette
  sheet, SAF chooser, sharing and rotation remain unverified on-device; so do
  other OEM force-dark engines. The Trash and legal screens are exercised by
  Robolectric Compose tests but were not visually checked on the device.
- Old-app compatibility of newly written `.gmm` files (GeommeRE → Geomme) has
  not been tested against a running old APK (the original cannot run on the
  modern target); the writer follows the observed Gson schema.
