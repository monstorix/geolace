# Geolace capability and provenance notes

Geolace keeps the drawing-notebook concept and read compatibility with the
earlier `.gmm` v2 data model. Its code, interface and bundled assets were
produced for Geolace. Geomme is credited as the starting inspiration, and
Dotgrid by Hundredrabbits (MIT) as the inspiration for the point-snapped
stroke model.

Status legend: **Done** = implemented and covered by tests or static
verification; **Partial** = usable with known gaps; **Not yet** = not
implemented.

## Drawing and editing

| Capability | Implementation | Status |
| --- | --- | --- |
| Polygon from taps; repeat first/last point to close; reject duplicates, collinear points and self-intersections | `ShapeBuilder` state machine + `EditorController.finishPolygon` | Done (`ShapeBuilderTest`) |
| Circle from centre and radius point | Two-point close in `ShapeBuilder` | Done (`ShapeBuilderTest`) |
| Quarter/half circular-segment arcs | Two points then endpoint drag; `GeoMath.arcSpec`/`arcPoints`; chord-bounded fill | Done (`GeoMathTest`, gesture review) |
| Arc preview while dragging | Pending outline shown during arc drag | Done |
| Fill shape or canvas background | Fill tool hits topmost shape else background | Done |
| Colour pick | Pick tool reads hit shape colour else background | Done |
| Erase shape | Delete tool deletes hit shape | Done |
| Select, multi-select, move, duplicate, reorder | Long-press selects topmost shape; tapping adds or removes objects; drag moves the selection as one undo entry; to back/backward/forward/front, duplicate and delete actions operate on the selection | Done (`EditorControllerTest`; device gesture tests) |
| Copy, cut, paste and batch recolor | Internal shape clipboard; pasted/duplicated objects are offset by one lattice step and selected; choosing a color while objects are selected recolors them together as one undo entry, while schemes only change the visible swatches | Done (`EditorControllerTest`, smoke test, device gesture test; manual device check) |
| Point/vertex editing | A single selected polygon, circle, arc or stroke exposes its defining points; drag snaps a point to the lattice with one undo entry; polygons can drop a vertex when more than three remain, and strokes can drop a segment when more than one remains | Done (`EditorControllerTest`; manual device check) |
| Per-object style and ordering | One unified z-order list holds geometry and strokes with independent color, fill/outline, width, cap/join and generator settings; reordering never shares or replaces styles, so no separate layer model is needed | Done (`GmmCodecTest`, `EditorControllerTest`) |
| Undo/redo | Snapshot stack covering geometry edits, point-defined stroke edits, moves, duplication, colour/fill/background and reorder | Done |
| Unified lattice strokes | `GeoShape` with `shapeType` 3 and `InkPath` (segments + style); same Y-up world coordinates and adaptive lattice snapping as geometry; line, quarter/full arcs, bezier (3/5/7/9 points) and close segments; thickness/cap/join/color and generator transforms (mirror 0–3, rotation, scale, offset); shared Finish/Clear, pick, erase, select, reorder, undo/redo, persistence and export | Done (`InkRulesTest`, `InkRendererTest`, `GmmCodecTest`, `DrawingRepositoryTest`) |
| Generator transforms | Geometry and strokes carry `mirrorStyle` 0–3 plus `generatorRotation` (0–359°), `generatorScale` (0.1–10) and `generatorOffsetX/Y` (±10000); draw/export/hit-test/bounds add one mirrored-then-rotated/scaled/translated companion around the world origin while the original remains editable; orthogonal arc transforms flip sweep for single-axis mirrors, other angles sample the arc; v5 codec round-trips the fields with legacy defaults (mirror 0, rotation 0, scale 1, offsets 0) | Done (`GeoMathTest`, `InkRendererTest`, `GmmCodecTest`, `SvgExporterTest`; updated device generator test compiled, pending device rerun) |
| Shared filled/outline mode | Geometry shapes carry `fill` (legacy default true) and `outlineThickness`; the Draw and Ink tools share one closed-style switch. Outline geometry renders and exports as an outline with round caps/joins; selection hit-tests and bounds account for the stroke width | Done (`GeoMathTest`, `GmmCodecTest`, `SvgExporterTest`, `EditorControllerTest`; device gesture test) |
| Compact tool options and selection actions | Draw and Ink options sit in `FlowRow` rows; stroke cap/join are grouped into a line-style dialog (`ic_line`/`ink_style_chip`) that still exposes every option in one tap after opening; selection keeps Copy, Paste, Duplicate, Delete and More visible, while Cut, depth order and vertex deletion live under More. The compact panel was checked in centered and one-handed layouts | Done (device gesture tests; manual centered/one-handed check) |
| Stroke caps, joins and closed-stroke fill | Butt/round/square caps and miter/round/bevel joins; tapping the first point again closes the path, and the shared Filled/Outline switch decides whether the closed stroke is filled or an outline. Finish leaves it open and unfilled. Legacy `fill: true` open strokes are normalized on read/write; closed outlines are preserved; style persists in `.gmm` and renders in editor, PNG and SVG | Done (`EditorControllerTest`, `InkRulesTest`, `SvgExporterTest`, `InkRendererTest`; device gesture test) |
| Precise stroke width | Viewport-aware picker range (starts at 100 and grows as the canvas zooms out, up to 200000 drawing units), ±1/±5 steps, logarithmic slider and live pixel readout; stored width scales with zoom and is preserved by exports; previews keep a 1.2px hairline floor | Done (`InkRulesTest`, `EditorControllerTest`, `SvgExporterTest`; device width dialog test) |
| Adaptive canvas reference marks | Lattice dots, pending points, arc handles and stroke vertices pick a contrasting light/dark ink from the surface underneath; active handles get a halo | Done (`CanvasContrastTest`, device review) |
| Pan and pinch zoom, no fling inertia | Compose transform gestures over a Y-up world camera | Partial |
| Adaptive dot grid and snap | Grid spacing derived from camera height and subdivides as the view zooms in; a border and notice mark the maximum-zoom limit; tap snapping uses the current grid; hidden in camera mode | Done (`EditorControllerTest`; device zoom-limit test) |
| Read-only sample view | Own 10-shape sample (6 filled shapes + 4 point-defined stroke objects, 7 segments) with thinner 2–4 unit strokes, pan/zoom and fitted camera | Done (`DrawingRepositoryTest`, smoke test) |

## Capture, files and gallery

| Capability | Implementation | Status |
| --- | --- | --- |
| Camera mode | Long-press empty canvas hides chrome/grid/selection and shows a capture FAB; tap exits | Done (Robolectric smoke) |
| Save viewport PNG to gallery | `PngExporter.viewportBytes` at 2×; `GallerySaver` writes MediaStore `Pictures/Geolace` (or legacy public dir); size capped at 8192 px / 24 MP with aspect preserved | Done (unit + device check) |
| `.gmm` v5 load/save | `GmmCodec`; geometry, palette, filter, camera and unified `shapeType` 3 stroke shapes; version-5 writer; v2/v4 reader compatibility with v4 board ink migrated to world-space strokes; legacy vertices recovery; camera normalisation; invalid stroke values normalised/dropped | Done (`GmmCodecTest`) |
| Import `.gmm` | Exported VIEW activity and in-app OpenDocument picker | Done |
| Import SVG/PNG? | Not part of current editor | Not yet |
| Export/share `.gmm`, SVG, PNG | FileProvider content URIs and share sheet; SVG includes shapes and strokes; PNG renderer includes strokes | Done (unit tested) |
| Rename/duplicate/trash/restore/permanent delete | Index metadata; Undo snackbar; Trash screen with restore and permanent delete | Done (Robolectric smoke) |
| Local storage | App-private drawing files and JSON index; no storage permission on API 29+; legacy public Pictures path on API 24–28 with permission | Done |

## Colour and themes

| Capability | Implementation | Status |
| --- | --- | --- |
| Palette | 12 procedurally generated hue families + Graphite, 8 final colors each = 13 families / 104 swatches; one palette page holds a family chip and a scheme chip (tonal scale, open hues, analogous, monochrome, complement, split complement, rectangle, triad, square) above the final-color grid, with the custom color editor folded underneath; Graphite hides the scheme selector | Done (`PalettesTest`, smoke test, manual device check) |
| Direct color picking | Standard tab shows family chips, the color scheme selector, optional neutrals and the final colors directly; schemes only change the swatches, and tapping a swatch applies its color (or recolors the current selection); recent picks are kept for quick reuse | Done (smoke test + device review) |
| Custom colors | Tonal scale generated from the current hue/saturation, alongside hue/saturation/brightness sliders; with a selection active the custom tab applies through an explicit button | Done (`PalettesTest` tonal-scale test + device review) |
| Persist palette/filter/background/colour | `.gmm` semantic and short palette keys, `colorFilter.a`, `bgColor`, `color` | Done |
| Day/night themes and app colors | Explicit light and dark brand Material 3 schemes, System/Light/Dark theme modes, and an independent Brand/System app-color source (dynamic wallpaper palette on Android 12+, brand fallback on older versions); app chrome only, drawing colors never change; forced system dark opt-out; MIUI metadata opt-out | Done (`AppSettingsTest`, smoke test, manual device check) |

## Screens and assets

| Capability | Implementation | Status |
| --- | --- | --- |
| Home gallery | Empty on first launch (no automatic sample), sample/tutorials/about/trash shortcuts, create/import/rename/delete | Done (smoke test) |
| Settings | Local settings apply immediately: theme, app colors, default stroke width, default filled/outline closed paths, one-handed toolbar placement, editor toolbar visibility and replaying the first-run welcome; no feedback entry is shown | Done (`AppSettingsTest`, smoke test, manual device check) |
| Welcome/onboarding | First-run welcome with start action; skipping after first completion, replayable from Settings; no analytics | Done (smoke test, manual device check) |
| One-handed toolbar | Editor toolbar can be centered or moved left/right for thumb reach; a small bottom button restores it when the toolbar is hidden, without hiding the lattice or top bar | Done (smoke test; manual device check) |
| Tutorials | Twelve cards: eleven MP4 clips with posters plus one text card, including lattice ink, the Generator, precise width and depth editing; copy matches the current Filled/Outline chip and More menu; TextureView player; posters and videos use the hooked-G mark | Done (Robolectric; regenerated clips device playback checked) |
| Sample drawing | `res/raw/sample_meadow.gmm` (“Lakeside study”), generated by `tools/generate_sample.py`; 10 shapes (6 filled shapes + 4 world-space stroke shapes, 7 segments) with 2–4 unit strokes; read-only viewer | Done |
| Tutorial clips and posters | Generated by `tools/generate_tutorials.py`; every control point, handle and cursor lands on the centred 48 px dot lattice | Done (asset generation + contact-sheet visual check) |
| Brand/UI icons | Hooked-G mark (ivory open ring + amber riser on ink-blue gradient); adaptive, monochrome and density fallback launcher icons; complete UI vector set; generated by `tools/generate_icons.py` | Done (asset generation + preview check) |
| About, licences, privacy | Local screens; licence list covers AndroidX/Compose, Kotlin, Gson and Dotgrid (creative inspiration, MIT); credits thank Geomme as the starting inspiration; privacy states no analytics/network/permissions and `Pictures/Geolace` captures | Done (smoke test) |
| Wallpaper / notification actions | Not implemented | Not yet |
| Analytics/crash reporting | Intentionally absent | N/A |

## Provenance notes

- The earlier `chick_tutorial.gmm` sample, legacy icon drawables, old tutorial
  clips/posters and derived logo/asset references were removed. The raw
  directory now contains `sample_meadow.gmm`, the tutorial clips and standard
  MIT/Apache licence templates.
- Bundled assets are reproducible from `tools/generate_icons.py`,
  `tools/generate_tutorials.py` and `tools/generate_sample.py`.
- Source comments and UI copy were rewritten for this project. Dotgrid
  (Hundredrabbits, MIT) is credited as conceptual inspiration; its code,
  embedded fonts and UI are not included.
- `.gmm` v2 read compatibility and the v2 geometry vocabulary are retained for
  data interoperability; no archived app source or resource is bundled.
- Physical-device verification of the unified v5 build is recorded below.

## Verified in this working tree

- `./gradlew :app:assembleDebug` succeeds.
- `./gradlew :app:assembleRelease` succeeds with R8 minification and resource
  shrinking (`proguard-rules.pro` kept minimal); `app-release-unsigned.apk` is
  about 2.1 MB vs. 16 MB for the debug APK.
- `./gradlew :app:testDebugUnitTest` passes **80 tests**:
  `GmmCodecTest` (10), `GeoMathTest` (11), `ShapeBuilderTest` (8),
  `SvgExporterTest` (5), `InkRendererTest` (6), `InkRulesTest` (4), `PngExporterTest` (3), `DrawingRepositoryTest` (7),
  `EditorControllerTest` (11), `PalettesTest` (5), `CanvasContrastTest` (2),
  `AppSettingsTest` (1), `MainActivitySmokeTest` (7).
- Unit tests cover: v2/v4/v5 codec migration and round trips including invalid
  stroke normalisation, legacy palette keys, legacy vertices recovery, arc
  geometry and containment, unified stroke path rules/mirroring/bounds/hit testing,
  shape-builder transitions, SVG/PNG export and XML/SVG
  validity, repository persistence/trash/export, palette uniqueness/filtering/
  schemes, multi-select/clipboard/vertex editing, settings persistence, and
  Compose smoke flows including welcome, home empty state, sample, palette and
  scheme sheet, Settings/About/licence/privacy, Trash and long-press camera mode.
- `./gradlew :app:connectedDebugAndroidTest` compiles **13 device gesture
  tests** (polygon close, drag-created semicircle, pinch zoom persistence,
  long-press reorder, geometry generator companion, width ±1/±5 dialog, plus newly
  added selected-shape drag/duplicate, ink line-style dialog cap/join
  controls, ink
  close-to-fill/outline, shared fill/outline mode, multi-select copy/paste/batch
  recolor, vertex drag/delete, and the maximum-zoom grid notice).
  The thirteen tests last passed together on a connected 1440×3200 Android 17
  device before the P3 Generator/layout work; the updated generator test
  compiles and the P3 pass is pending a connected device. Keep the screen
  awake during the run; a screen timeout stops the activity and breaks the
  Compose test hierarchy.
- Manual device pass on the unified v5 build: old v4 files migrate and show
  their strokes; a new lattice line stroke is saved as `version: 5` with
  `shapeType: 3`; sample drawing renders the 10 unified shapes; regenerated
  grid-aligned tutorial posters and video playback were confirmed.
- The Geolace rename, direct color sheet, rewritten About/privacy/tutorial
  copy, image-style sample entry icon, split two-row sample hint card and
  thinner sample strokes were verified on the same Android 17 device with the
  Simplified Chinese locale; English resources are exercised by the Robolectric
  smoke tests. The sheet was checked in both the standard and custom tabs,
  including recent colors and the scrollable tonal scale.
- `Palettes.kt` is pure Kotlin (no Android graphics dependency), so codec and
  palette tests run on the plain JVM as well as under Robolectric.
- `material-icons-extended` was removed from the app dependencies; only core
  Material icon symbols are used.
- The new width range, hairline preview floor, stroke cap/join controls,
  shared filled/outline mode and geometry/stroke drag/duplicate are verified
  by JVM unit tests and compilation, and by the connected device gesture suite.
- Manual device pass after the P2 work: welcome screen and replay, Settings
  (theme switch, default width/closed style, one-handed left/right toolbar),
  fused palette schemes (tonal scale, complementary with neutrals, final
  swatch selection), multi-select hint, batch recolor, copy/paste, and
  polygon vertex handle drag/delete.
- Manual device pass after the compact toolbar update: INK and DRAW options
  fit in one option row in centered mode; the line-style dialog selects cap
  and join; single selection shows Copy/Duplicate/Delete/More and the More
  menu exposes Cut and depth order; copying adds Paste and the five-button row
  still fits in one-handed left mode.
- P3 implementation is covered by unit tests and AndroidTest compilation, but
  still needs device verification: app color modes, the single-page palette,
  the toolbar show/hide button, and the Generator dialog's mirror, rotation,
  scale and offset controls.

## Not verified / known gaps

- Writing v5 files readable by the archived app is not expected or tested.
  v2 and v4 files remain readable here; v4 board/layer ink is migrated to
  world-space stroke shapes on load.
- Release signing/versioning is not configured yet (the release APK is unsigned
  and has not been installed on hardware).
- The palette is an original procedural library, not a reproduction of the
  archived app's exact wheel.
