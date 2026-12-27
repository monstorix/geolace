# Geomme → GeommeRE parity matrix

Status legend: **Done** = implemented and covered by unit tests or logic
review; **Partial** = usable, but with known behavioural gaps; **Not yet** =
no equivalent in this baseline.

## Drawing tools

| Old Geomme capability | GeommeRE implementation | Status |
| --- | --- | --- |
| Free-form polygon; tap points, repeat first/last point to close, ignore backtracking/collinear points | `EditorController` pending points + `finishPolygon`; polygon tap-close/duplicate handling | Done (logic) |
| Triangle format / self-intersection protection while drawing | Polygon closes when >=3 points; no live winding/self-intersection checker yet | Partial |
| Circle from centre and radius point | Circle tool; picks two points, radius in world units, 14 px screen hit tolerance | Done |
| Quarter arc (`±1`) and half arc (`±2`), clockwise/counter-clockwise | Arc tool with four segment chips and the original centre formulas | Done (arc geometry tests) |
| Arc preview while dragging between two endpoints | Arc tool preview uses current segment flag and pointer position | Partial (tools are two-step rather than old drag-endpoint gesture) |
| Fill a shape or the whole canvas | Fill tool changes hit shape colour, otherwise background colour | Done |
| Pick colour under the pointer | Pick tool uses hit shape colour or background | Done |
| Erase a shape | Erase tool deletes the hit shape | Done |
| Select shape, drag to move | Select tool / long press and `moveSelectedTo` | Done |
| Reorder: to back, backward, forward, to front | Toolbar chips in select mode | Done |
| Undo / redo | Snapshot stack (100 entries), covering add/delete/colour/background/move/reorder | Done |
| Delete selected shape | Select-mode delete button | Done |

## Canvas interaction

| Old capability | GeommeRE | Status |
| --- | --- | --- |
| Pan, pinch zoom, inertial fling | `detectTransformGestures` pan/pinch in Compose; no fling inertia | Partial |
| Zoom saved/restored with the drawing | `centerX/centerY/halfHeight` saved through `DrawingFile` | Done |
| Grid overlay and snap-to-grid | Not implemented | Not yet |
| OpenGL ES 2 high-DPI rendering | Compose `Canvas`, viewport in pixels; draw scale follows `halfHeight` | Done (engine changed) |
| Picking by GPU depth/colour readback | Analytical hit testing in shape order | Done (engine changed) |
| Screen-capture FAB saved to `Pictures/Geomme` | Export PNG via document picker/SAF instead; no public-Pictures direct write | Partial |

## Colours

| Old capability | GeommeRE | Status |
| --- | --- | --- |
| 19 material colour groups with enable/disable filter, 192 swatches | `Palettes.groups` / `defaultColorFilter` / palette sheet | Done |
| Eight colour scheme families (`All`, `Analogous`, `Monochromatic`, `Complementary`, `Split complementary`, `Rectangle`, `Triadic`, `Square`) | `Palettes.schemeNames` + HSV generator | Partial (generated swatches, not the old exact wheel/ramp table) |
| Persist hue/scheme/neutrals in `.gmm` | Both semantic and legacy keys written; semantic preferred on read | Done |
| Colour filter persisted in `.gmm` | `colorFilter` list written/read | Done |

## Files and import/export

| Old capability | GeommeRE | Status |
| --- | --- | --- |
| `.gmm` v2 load/save with Gson and version migration (v0/v1 → v2) | `GmmCodec`; legacy vertices recovery, camera normalization, palette key compatibility | Done (unit tested) |
| Sample `chick_tutorial.gmm` opens | Copied into `res/raw`, seeded on first run; test verifies 16 shapes / 9 arcs | Done |
| Import `.gmm` via `ACTION_VIEW` / OpenDocument | Exported launcher activity with VIEW filters and in-app OpenDocument picker | Done |
| Rename/duplicate/delete drawing | Dialog rename, duplicate adds " copy", permanent delete | Done |
| Archive/trash table and restore | Index-based `DrawingMeta` list; no archive/trash | Partial |
| Share `.gmm`/SVG/PNG via `file://` | FileProvider content URIs + share sheet; exports via SAF CreateDocument | Done (modern replacement) |
| Export SVG | `SvgExporter` emits circle/polygon and arcs as circular sectors | Partial: old SVG closed arcs with a chord; GeommeRE deliberately follows the GL sector rendering, so SVGs differ on arc closure |
| Export PNG | `PngExporter` renders drawing off-screen at 1600 px, aspect clamped `0.25..4` | Partial: standalone artwork, not a screenshot of the editor viewport |
| Direct filesystem access under `Android/data`/`Pictures` with runtime storage permission | No broad storage permission; SAF/FileProvider/cache exports | Done (modern replacement) |

## Other screens and integrations

| Old capability | GeommeRE | Status |
| --- | --- | --- |
| 9 tutorial entries (8 bundled MP4s: polygon, circle, zoom, segment, go-back/undo, edit-line, last-point/close, capture-screen; reorder shown as text) | `TutorialsScreen` plays bundled raw videos with `VideoView` and uses the original titles/descriptions | Done (video playback not yet device-tested) |
| Open-source licences / privacy policy WebView | Simple About screen with version only | Partial |
| Google Play Analytics + crash reporting, opt-out preference | Not ported (intentionally removed) | Not yet (privacy-driven) |
| Set-as-wallpaper / notification share actions | Not ported | Not yet |
| Toolbar colour setting / navigation drawer / trash bin UI | Compose toolbar and palette sheet; no drawer/trash | Partial |

## Verified in this baseline

- `./gradlew :app:assembleDebug` succeeds (debug APK 16.7 MB).
- `./gradlew :app:testDebugUnitTest` passes 17 tests:
  `GmmCodecTest` (5), `GeoMathTest` (6), `SvgExporterTest` (2),
  `DrawingRepositoryTest` (3, Robolectric), `MainActivitySmokeTest`
  (1, Robolectric + Compose UI test).
- Robolectric smoke test launches `MainActivity`, verifies the seeded
  “Chick tutorial” appears, taps “New drawing”, verifies the editor opens, and
  returns home. Repository tests cover seed-once, save/reload, duplicate,
  rename, delete, `.gmm` re-decode, SVG output and PNG output.
- Repository tests caught and fixed a first-run duplicate-entry bug:
  `DrawingRepository.create()` wrote a new `.gmm` before loading the index, so
  a directory scan could add the same file twice. Index loading now precedes
  file writes in save/create/duplicate/delete/seed; titles are trimmed.
- The test build initially caught a real geometry bug: `GeoMath.arcSpec` derived
  an arc for non-arc shapes; it now rejects non-ARC shapes and invalid flags.

## Not verified

- No emulator/system image or connected device existed in the analysis
  environment, so install/launch, gestures, SAF chooser, sharing, video
  playback and rotation are unverified on-device.
- Old-app compatibility of newly written `.gmm` files (GeommeRE → Geomme) has
  not been tested against a running old APK (the original cannot run on the
  modern target); the writer follows the observed Gson schema.
