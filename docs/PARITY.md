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
| Copy, cut, paste and batch recolor | Internal shape clipboard; pasted/duplicated objects are offset by one dot-grid step and selected; pasting consumes the clipboard so Paste disappears afterward, and while it has content Paste is available in the selection bar or as a chip in the tool options after deselecting; choosing a color while objects are selected recolors them together as one undo entry, while schemes only change the visible swatches | Done (`EditorControllerTest`, smoke test, device gesture test; manual device check) |
| Point/vertex editing | A single selected polygon, circle, arc or stroke exposes its defining points; drag snaps a point to the dot grid with one undo entry; polygons can drop a vertex when more than three remain, and strokes can drop a segment when more than one remains | Done (`EditorControllerTest`; manual device check) |
| Per-object style and ordering | One unified z-order list holds geometry and strokes with independent color, Solid/Outline style, width, cap/join and transform-copy settings; reordering never shares or replaces styles, so no separate layer model is needed | Done (`GmmCodecTest`, `EditorControllerTest`) |
| Undo/redo | Snapshot stack covering geometry edits, point-defined stroke edits, moves, duplication, colour/fill/background and reorder | Done |
| Unified point-snapped strokes | `GeoShape` with `shapeType` 3 and `InkPath` (segments + style); same Y-up world coordinates and adaptive point-grid snapping as geometry; line, quarter/full arcs, bezier (3/5/7/9 points) and close segments; thickness/cap/join/color and transform-copy settings (mirror 0–3, rotation, scale, offset); shared Finish/Clear, pick, erase, select, reorder, undo/redo, persistence and export | Done (`InkRulesTest`, `InkRendererTest`, `GmmCodecTest`, `DrawingRepositoryTest`) |
| Transform copies | Geometry and strokes carry `mirrorStyle` 0–3 plus `generatorRotation` (0–359°), `generatorScale` (0.1–10) and `generatorOffsetX/Y` (±10000); draw/export/hit-test/bounds add one mirrored-then-rotated/scaled/translated companion around the world origin while the original remains editable; orthogonal arc transforms flip sweep for single-axis mirrors, other angles sample the arc; v5 codec round-trips the fields with legacy defaults (mirror 0, rotation 0, scale 1, offsets 0) | Done (`GeoMathTest`, `InkRendererTest`, `GmmCodecTest`, `SvgExporterTest`; device gesture test) |
| Shared Solid/Outline mode | Geometry shapes carry `fill` (legacy default true) and `outlineThickness`; the Shapes and Strokes tools share one closed-style switch. Outline geometry renders and exports as an outline with round caps/joins; selection hit-tests and bounds account for the stroke width | Done (`GeoMathTest`, `GmmCodecTest`, `SvgExporterTest`, `EditorControllerTest`; device gesture test) |
| Bottom tool panel and selection actions | Shapes and Strokes options sit in `FlowRow` rows; width, line style and Transform copy settings expand inline in the full-width bottom panel rather than modal dialogs, and the toolbar can be collapsed with its chevron; an expanded adjustment panel closes as soon as a shape/selection starts and does not pop back when that context ends; the right-side color panel slides over part of the canvas only and hides the bottom toolbar while open. Auto-save stays silent on success; save failures appear immediately with Retry. Tool-row icons keep stable anchors across parameter and parameterless tools. Selection exposes rotate-left/right, flip-horizontal/vertical, Copy, Paste when clipboard has content, Duplicate, Delete and More; More holds cut, depth order and vertex deletion. Checked in centered and one-handed layouts | Done (18 device gesture tests passed 2026-12-31; manual panel/color-panel/one-handed check) |
| Stroke caps, joins and closed-stroke fill | Butt/round/square caps and miter/round/bevel joins; tapping the first point again closes the path, and the shared Solid/Outline switch decides whether the closed stroke is filled or an outline. Finish leaves it open and unfilled. Legacy `fill: true` open strokes are normalized on read/write; closed outlines are preserved; style persists in `.gmm` and renders in editor, PNG and SVG | Done (`EditorControllerTest`, `InkRulesTest`, `SvgExporterTest`, `InkRendererTest`; device gesture test) |
| Precise stroke width | Viewport-aware picker range (starts at 100 and grows as the canvas zooms out, up to 200000 drawing units), ±1/±5 steps, logarithmic slider and live pixel readout; stored width scales with zoom and is preserved by exports; previews keep a 1.2px hairline floor | Done (`InkRulesTest`, `EditorControllerTest`, `SvgExporterTest`; device inline width test) |
| Adaptive canvas reference marks | Dot-grid marks, pending points, arc handles and stroke vertices pick a contrasting light/dark ink from the surface underneath; active handles get a halo | Done (`CanvasContrastTest`, device review) |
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
| Palette | 12 procedurally generated hue families + Graphite, 8 final colors each = 13 families / 104 swatches; the right-side color panel uses 44dp family dots (no duplicate family dropdown), a scheme dropdown (tonal scale, open hues, analogous, monochrome, complement, split complement, rectangle, triad, square), 8 directly selectable shades, current-color injection/selection, recent colors and a folded custom editor; Graphite hides the scheme selector; height wraps content and the panel has no dead space when custom is folded; the top-bar palette button shows a current-color dot | Done (`PalettesTest`, smoke test, manual 2026-12-31 device check) |
| Direct color picking | The side color panel shows family dots, the color scheme selector, optional neutrals and the final colors directly; schemes only change the swatches, and tapping a swatch applies its color (or recolors the current selection); recent picks are kept for quick reuse; the current color is always present in the displayed shade grid | Done (smoke test + device review; current color injection covered by smoke test) |
| Custom colors | Tonal scale generated from the current hue/saturation, alongside hue/saturation/brightness sliders; with a selection active the custom tab applies through an explicit button | Done (`PalettesTest` tonal-scale test + device review) |
| Palette accessibility and focus | Swatches expose family, shade index and full hex in `contentDescription`, plus selected/state description; scheme selector announces the active scheme and the custom toggle announces expanded/collapsed state; opening the color panel clears background semantics and moves initial focus to the close button; closing returns focus to the palette trigger button; 44dp family-dot touch targets | Done in code and smoke tests; 2026-12-31 device pass; manual full TalkBack walkthrough pending device availability |
| Persist palette/filter/background/colour | `.gmm` semantic and short palette keys, `colorFilter.a`, `bgColor`, `color` | Done |
| Day/night themes and app colors | Explicit light and dark brand Material 3 schemes, System/Light/Dark theme modes, and an independent Brand/System app-color source (dynamic wallpaper palette on Android 12+, brand fallback on older versions); app chrome only, drawing colors never change; forced system dark opt-out; MIUI metadata opt-out | Done (`AppSettingsTest`, smoke test, manual device check) |

## Screens and assets

| Capability | Implementation | Status |
| --- | --- | --- |
| Home gallery | Empty on first launch (no automatic sample), sample/tutorials/about/trash shortcuts, create/import/rename/delete, title search with no-match state, recent/name sort, cached thumbnail decoding with loading dot-grid placeholder; blank drawings show a neutral dot-grid + “Blank” placeholder; search and sort share a borderless 56dp tonal filled style matching cards/buttons and stack below 420dp width or at large font sizes | Done (smoke/unit/regression tests, local Robolectric screenshot check) |
| Settings | Local settings apply immediately: theme, app colors, default stroke width, default filled/outline closed paths, one-handed toolbar placement, editor toolbar visibility and replaying the first-run welcome; no feedback entry is shown | Done (`AppSettingsTest`, smoke test, manual device check) |
| Welcome/onboarding | First-run welcome with start action; feature icons use neutral surface backgrounds; skipping after first completion, replayable from Settings; no analytics | Done (smoke test, manual device check) |
| One-handed toolbar | Editor toolbar can be centered or moved left/right for thumb reach; a small bottom button restores it when the toolbar is hidden, without hiding the dot grid or top bar | Done (smoke test; manual device check) |
| Tutorials | Featured main video at the top, then three collapsed-by-default chapters (Drawing basics, Strokes and style, Editing and capture) with animated expand/collapse; eleven MP4 clips with posters plus one static depth diagram; copy matches the current Solid/Outline chip, Shapes/Strokes labels and More menu; TextureView player keeps the 16:9 picture clear and puts play/pause, 44dp draggable progress/time and divider in a separate transport bar below the picture | Done (smoke layout assertions, local Robolectric screenshot, recorder frame review; device playback of new clips pending) |
| Sample drawing | `res/raw/sample_meadow.gmm` (“Lakeside study”), generated by `tools/generate_sample.py`; 10 shapes (6 filled shapes + 4 world-space stroke shapes, 7 segments) with 2–4 unit strokes; read-only viewer with TopAppBar “Copy to edit” creating an editable copy | Done (`MainActivitySmokeTest`) |
| Animation preview and video | Export/share menu → Preview animation: layered reveal of existing shapes/strokes with playback order (sequential/together), tempo (gentle/standard/crisp), 1.5–8 s pass duration, frame (original/1:1/16:9/9:16), background (drawing/app), 720p/1080p, 30/60 fps, loop styles (off/forward/back-and-forth/draw-and-erase with erase following drawing direction) and staggered in-place generator transform-copy reveals; preview repeats the selected loop; video export renders exactly one complete cycle (forward, forward+reverse or forward+erase); Save video writes silent H.264 MP4 to `Movies/Geolace`; Share opens the system chooser; progress is cancelleable and cleans temp files | Done (`RevealPlanTest`, `RevealCycleTest`, `AnimationVideoConfigTest`, `RevealBitmapRendererTest`, `AppSettingsTest`, smoke test, 5 exporter instrumentation tests; manual device options/save/share/cancel check) |
| Tutorial clips and posters | Captured from the production Compose UI under Robolectric by `app/src/test/.../tutorial/TutorialRecorderTest.kt` (800×450dp landscape, 1600×900 frames at 24 fps, real taps/drags/pinches/panels with a touch indicator), then encoded by `tools/generate_tutorials.py` to 1280×720 silent H.264 MP4s and final-frame JPEG posters; no Pillow diagrams or device screenshots | Done (11/11 recorder clips, contact-sheet/frame review, 1280×720 24 fps ffprobe check) |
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
- `./gradlew :app:testDebugUnitTest` passes **135 tests**:
  `GmmCodecTest` (10), `GeoMathTest` (11), `ShapeBuilderTest` (8),
  `SvgExporterTest` (5), `InkRendererTest` (6), `InkRulesTest` (4), `PngExporterTest` (4), `DrawingRepositoryTest` (9),
  `HomeScreenLogicTest` (2), `RevealPlanTest` (12), `RevealCycleTest` (4),
  `AnimationVideoConfigTest` (6), `EditorControllerTest` (16), `PalettesTest` (5),
  `CanvasContrastTest` (2), `AppSettingsTest` (2), `SystemBarAppearanceTest` (1),
  `ThemeContrastTest` (2), `RevealBitmapRendererTest` (7),
  `MainActivitySmokeTest` (15), `UiRegressionTest` (4).
- Unit tests cover: v2/v4/v5 codec migration and round trips including invalid
  stroke normalisation, legacy palette keys, legacy vertices recovery, arc
  geometry and containment, unified stroke path rules/mirroring/bounds/hit testing,
  shape-builder transitions, SVG/PNG export and XML/SVG
  validity, repository persistence/trash/export, palette uniqueness/filtering/
  schemes, multi-select/clipboard/vertex editing, settings persistence, and
  Compose smoke flows including welcome, home empty state, sample, palette and
  side color panel, Settings/About/licence/privacy, Trash, long-press capture
  mode and pristine untitled-discard behavior.
- `./gradlew :app:connectedDebugAndroidTest` compiles **18 device gesture
  tests** (polygon close, drag-created semicircle, pinch zoom persistence,
  long-press reorder, geometry generator companion, width ±1/±5 inline panel,
  plus newly added selected-shape drag/duplicate, ink inline line-style
  cap/join controls, ink
  close-to-fill/outline, shared fill/outline mode, multi-select copy/paste/batch
  recolor, vertex drag/delete, selected-object rotation/flip, stable tool-row
  anchors across tool switches, maximum-zoom grid notice, Generator panel
  auto-close after starting a shape, palette hiding the toolbar, and one-shot
  clipboard paste from the options chip). All eighteen tests passed together on a connected
  1440×3200 Android 17 device on 2026-12-31 after the first UX tier. Keep
  the screen awake during the run; a screen timeout stops the activity and
  breaks the Compose test hierarchy.
- Manual device pass on the unified v5 build: old v4 files migrate and show
  their strokes; a new dot-grid line stroke is saved as `version: 5` with
  `shapeType: 3`; sample drawing renders the 10 unified shapes; regenerated
  grid-aligned tutorial posters and video playback were confirmed.
- The Geolace rename, direct color side panel, rewritten About/privacy/tutorial
  copy, image-style sample entry icon, split two-row sample hint card and
  thinner sample strokes were verified on the same Android 17 device with the
  Simplified Chinese locale; English resources are exercised by the Robolectric
  smoke tests. The side panel was checked with its family/scheme chips, final
  swatches, folded custom color section and recent colors.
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
- Manual device pass after the bottom-panel/side-panel update: the full-width
  Shapes/Strokes tool rows fit in one-handed left mode; the width panel expands
  inline inside the bottom panel with its slider and step buttons; the color
  panel slides in from the right with its close button, family/scheme chips
  and folded custom section; the Transform copy mirror/rotation/scale/offset
  controls open in the same bottom panel; object rotation and flips pass the
  connected gesture test.
- P3 app-color modes, single-page palette, toolbar show/hide button and
  Transform copy controls are covered by the smoke/unit suites and the connected
  device pass; the remaining device gap is a manual full-matrix pass across
  every theme/one-handed combination.
- 2026-12-31 UX round (first-tier items 1–5): unit/Robolectric suite passes
  **82 tests** and `assembleDebug` succeeds. Additions: palette re-layout with
  current-color dot/injection, 44dp family dots, swatch/accessibility labels
  and panel focus isolation; Shapes/Strokes, Solid/Outline, Transform copy and
  dot-grid terminology; save success/failure feedback driven by
  `EditorController.saveEvent`; 180ms inline-panel/content transitions keeping
  the tool rail fixed; blank-drawing dot-grid placeholder, neutral welcome
  feature icons and rounded-corner token unification. The full connected
  device suite passed 15/15 on 2026-12-31 after the first UX tier.
- 2026-12-31 UX second-tier item 6: tutorial information architecture with a
  featured main video, collapsed groups, static depth illustration and video
  duration/progress/drag-to-seek; unit/Robolectric suite passes **83 tests**
  after adding `tutorialsFeatureMainVideoAndCollapsibleGroups`; the 15-test
  connected suite passes again and `assembleRelease` succeeds.
- 2026-12-31 UX second-tier item 7: sample TopAppBar “Copy to edit” creates an
  editable copy and opens it; sample canvas extends under the navigation bar;
  `SystemBarIconAppearance` overrides bar icon contrast by canvas luminance in
  the sample and in the editor's camera/hidden-toolbar modes. Unit/Robolectric
  suite passes **85 tests** including `sampleCanBeCopiedToEditableDrawing` and
  `SystemBarAppearanceTest`; the 15-test connected suite passes again and
  `assembleRelease` succeeds. Bright/dark canvas screenshots verified the
  sample viewer, hidden-toolbar and camera-mode system-bar icon contrast.
- 2026-12-31 UX third-tier item 9: added `ui/Responsive.kt` width caps
  (640dp reading / 720dp gallery), large-text detection and RTL glyph
  mirroring; Home/Settings/About/Welcome/Legal/Tutorials/Trash/Sample and the
  editor tool rail, chips, inline panels and palette adapt to 2.0× font scale,
  landscape and RTL without ellipsis/clipping. The fixed `CenteredContentFrame`
  modifier order and large-font palette header were validated with device
  screenshots (`r9_*_font2*`, `r9_*_landscape*`, `r9_*_rtl3`). The 85-test
  unit/Robolectric suite, 15-test connected suite and `assembleRelease` pass.
- 2026-12-31 UX third-tier item 10: `DrawingRepository.thumbnail(id)` keeps a
  24-entry LRU of decoded `DrawingFile` thumbnails and invalidates on
  `save`/`delete`/`emptyTrash`; Home and Trash thumbnails use the cached path
  and `meta.editedAt` as refresh key, with a neutral dot-grid loading
  placeholder while preserving the blank-drawing placeholder. Home adds
  title search, recent/name sorting (pure `filterAndSortDrawings`), a
  match/total count badge, a no-match state with clear action, large-text
  stacked layout, and original `ic_search`/`ic_sort` vector icons. The
  90-test unit/Robolectric suite, 15-test connected suite and
  `assembleRelease` pass; search/no-results/clear/sort were spot-checked on
  the physical device.
- 2026-12-31 UX third-tier item 11: duplicate accessibility labels were
  removed (`ToolButton`, `LearnButton`, `ThicknessStepButton`,
  `ActionLabelButton` and `PaletteSchemePicker`), palette scheme and custom
  expanded/collapsed state are announced, and `ThemeContrastTest` checks
  brand light/dark contrast plus adaptive canvas overlay contrast. The
  93-test unit/Robolectric suite and 15-test connected suite passed;
  device `animator_duration_scale=0` operation and touch-target audit passed;
  the full manual TalkBack walk-through remains pending device hands-on time.
- 2026-12-31 UX third-tier item 12: `UiRegressionTest` adds three
  configuration-driven Compose UI regressions (320dp light, 360dp dark with
  2.0× font scale, 640×360 landscape camera/palette) asserting key controls
  remain reachable and horizontally unclipped. The 96-test
  unit/Robolectric suite passes.
- 2026-12-31 second refactoring-ui walkthrough: Generator panel compacted to
  two-by-two sliders and auto-collapses once drawing starts without returning
  after the shape ends; clipboard no longer replaces the tool options
  permanently, Paste appears contextually and pasting consumes it; the bottom
  toolbar hides while the color panel is open; Delete is visually de-emphasized.
  The 96-test unit/Robolectric suite and 18-test connected suite passed.
- 2027-01-02 save-notice follow-up: user feedback reported the delayed/rate-limited
  “Drawing saved” pill still popped up frequently during intermittent editing.
  The success pill and its timers were removed entirely; auto-save is silent on
  success and only failures show the error bar with Retry. `EditorContent`
  derives `saveFailed` via `derivedStateOf` so successful save events no longer
  recompose the editor. `testDebugUnitTest` still passes 103 tests; device
  tests were not re-run for this UI-only removal.
- 2027-01-01 third refactoring-ui walkthrough (local Robolectric simulation, device unavailable):
  - Fixed a data-loss path where backing out before a drawing finished loading
    could delete or overwrite it (`isPristineUntitled` requires loaded/no error,
    `discardPristine` is now suspend, `close`/save skip unloaded or errored state).
  - Fixed populated home at 360dp where the sort button squeezed the search
    field into four wrapped lines; `GalleryTools` stacks below 420dp and keeps
    the placeholder single-line. Local 360×800 native Canvas screenshots were
    used to inspect Welcome, Home, Editor, Palette, Tutorials, Sample and
    Settings after the fixes.
  - Fixed palette header hex truncation, wrapped “Standard palette” heading,
    stale custom HSV sliders after picking a swatch, and removed unused palette
    keys; tutorial groups now emit real lazy items so only visible clips create
    players, and a single clip plays at a time with a 44dp seek slider.
  - Moved GMM/SVG/PNG export, share, and 2× gallery capture off the main
    thread from immutable snapshots; coalesced autosave writes during drags;
    cached prepared Compose paths and adaptive overlay colors per frame;
    added `DrawingFrame` + `PngExporter.frameBytes` and shared
    `ComposeScene` renderer as the foundation for future animation frames.
  - `./gradlew :app:testDebugUnitTest` passes **103 tests**. On 2027-01-02 the
    18-test `EditorGestureTest` suite passed on the connected 22127RK46C device;
    device spot-checks covered tutorial play/pause, hidden-UI gallery capture
    saving a PNG, PNG sharing opening the system chooser, sample copy-to-edit,
    and the 360dp dark home/palette layouts. GMM/SVG export/share dialogs and
    the full manual TalkBack walkthrough remain unverified.

- 2027-01-02 Stage A simple animation preview: added `animation/RevealPlan.kt`
  (pure contour/length/window/frame planning), `animation/RevealComposeRenderer.kt`
  (shared ComposeScene paths, exact final-frame fallback), `ui/AnimationPreview.kt`
  (one-shot preview with pause/replay and 1.5–8 s duration slider persisted in
  `AppSettings.animationDurationSeconds`), and an Animation section in the
  editor export/share menu (disabled for empty drawings). Local Robolectric
  UI tests cover opening from a copied sample, completion/replay state,
  duration persistence and close; `RevealPlanTest` covers ordering, windows,
  contour slicing, strokes, arcs, generator variants and degenerate input;
  113-test unit/Robolectric suite passes and local NATIVE screenshots verified
  mid/final preview frames. Device gesture suite was not re-run because the
  device was disconnected. Loading spinners for Home/Editor/Sample/Trash were
  replaced with the static dot placeholder to avoid Robolectric idle races on
  instantaneous local loads; Trash restore/delete/empty now refresh items in
  the same coroutine.
- Stage A follow-up decision: section 4 of `ANIMATION_PLAN.md` was revised so
  lightweight behavior/format customization (order/rhythm presets, aspect/
  resolution presets) is treated as future optional scope behind presets,
  while timelines, keyframes, audio and free-form editor complexity remain
  non-goals.

- 2027-01-03 animation loop forms: replaced the boolean loop switch with
  `AnimationLoopMode` (NONE/FORWARD/PING_PONG/FORWARD_ERASE) and added
  `RevealCycle` phases. Ping-pong alternates DRAW and REVERSE passes;
  draw-and-erase runs DRAW then an ERASE phase where objects disappear in
  forward z-order (first drawn removed first) while later objects stay
  complete. Video export now samples exactly one complete cycle (one pass for
  forward/off; two passes for ping-pong and draw-erase), so exported durations
  double for the alternating modes and the last frame meets the first for
  seamless looping. Legacy `animation_loop` boolean preferences migrate to
  forward/off. Tests add `RevealCycleTest` (4), erase-frame/renderer checks and
  a device ping-pong cycle duration test; local suite passes **135 tests** and
  device suite passes **22 tests**.
- 2027-01-03 ping-pong preview fix: `RevealSample.progress` pre-inverted reverse
  progress while `RevealPlan.statesAt(REVERSE, progress)` inverted it again, so
  the reverse phase drew forward in preview and export. `RevealSample` now carries
  only phase-local `phaseProgress`; DRAW/REVERSE/ERASE mapping happens once in
  `RevealPlan.statesAt`. Added an integration test verifying reverse samples map
  to the descending timeline (start full, quarter = 0.75, end empty).
- 2027-01-03 transform-copy transition rework: the previous identity→final
  transform interpolation made companions appear to be flung across the canvas
  toward their mirrored/rotated/offset positions. `RevealCompanion` now always
  draws at its final transformed pose and `companionRevealAt` staggers its
  trace/fill reveal (30% delay, then same trace/fill thresholds); forward erase
  erases the companion in place too. Tests verify the reveal stagger and that
  early frames show no pixels on the companion side while later frames reveal
  the final mirrored pose; static last-frame equality remains covered. Local
  suite passes **135 tests**, device suite remains 23.
- 2027-01-03 forward-erase direction fix: the ERASE phase previously retracted
  each element's tail (the same visual direction as ping-pong reverse, only in
  forward z-order). `RevealContour.sliceRange`, `RevealElement.eraseSlices` and
  `RevealElementState.erasing/eraseFraction` now remove the leading part of each
  contour and keep the suffix, so the erasing front travels from the path start
  toward the end in the same direction as drawing while fill fades and earlier
  elements disappear first. Compose/Android renderers both implement forward
  erase; tests assert slice direction, erase state order and a 2×-duration erase
  cycle export on device (23 device tests total, 134 local tests).
- 2027-01-03 Stage C completion: extended the animation plan with
  `AnimationTempo` (gentle/standard/crisp: different window overlap, hold and
  easing), staggered in-place generator companion reveals (`RevealCompanion` at
  its final pose, revealed after a short delay in Compose and Android renderers,
  with exact static fallback on completion), `AnimationBackground`
  (drawing or app background), `AnimationVideoQuality` (720p/1080p),
  `AnimationFrameRate` (30/60 fps), and loop preview (holds 650 ms and restarts;
  export remains one-shot). All are persisted in `AppSettings` and exposed in
  the scrollable “Animation options” dialog; main preview controls remain
  unchanged. Local suite passes **127 tests** (added tempo, custom background,
  1080p/60 fps, generator-transition and settings persistence tests); device
  suite passes **21 tests** (18 gestures + 3 exporter cases, including 1080×1080
  60 fps custom background with frame pixel check). Animated GIF/WebP remains
  intentionally unimplemented (no bundled dependency; MP4 is the single video
  format for now).
- 2027-01-03 Stage B + early Stage C animation work: added
  `RevealFrameRenderer` (reusing `ShapeRenderer.drawPreparedShape` /
  `InkRenderer.drawAndroidPath` with cached Android paths so the final encoded
  frame matches static rendering), `AnimationVideoConfig` (720 short side,
  1280 long cap, even dimensions, 30 fps, frame progress math),
  `AnimationVideoExporter` (MediaCodec H.264 + MediaMuxer MP4, YUV420 planes,
  progress callback, cancellation cleanup), `VideoSaver` (MediaStore Movies/
  Geolace on Android 10+, public Movies fallback), file-based sharing via
  `shareFile`, and preview Save video/Share actions with determinate progress
  and Cancel. Early Stage C added persisted presets in `AppSettings`:
  playback order (sequential/together) and frame (original/1:1/16:9/9:16),
  exposed through a secondary “Animation options” dialog so the main preview
  stays uncluttered. `AnimationVideoExporterInstrumentedTest` verifies H.264,
  expected size, ~1.5 s duration, silent track and progress; a second case
  verifies 720×720 square output. Device manual checks: exported sample MP4
  was 776×720 / 3.0 s / H.264 / no audio; square preset exported 720×720;
  Save wrote into `Movies/Geolace`; Share opened the chooser with the drawing
  title `.mp4`; cancelling an 8 s export left the gallery count unchanged and
  removed the cached temp file. Local suite passes **122 tests**; connected
  device suite passes **20 tests** (18 gestures + 2 exporter). Remaining
  optional Stage C items (rhythm presets, loop preference, Generator companion
  transition, resolution/fps presets, alternate backgrounds, GIF/WebP) stay
  proposal-only until feedback.

- 2027-01-03 tutorial real-UI recording and transport bar: replaced the
  Pillow-drawn tutorial clips/posters with real Compose UI recordings captured
  under Robolectric from `MainActivity` in an 800×450dp landscape viewport
  (1600×900 @24fps, with a composited touch indicator), driving the actual
  polygon/circle/arc/pinch/stroke/transform-copy/width-panel/capture-mode
  interactions. All 11 recorder tests pass and produce 1280×720 24fps silent
  H.264 MP4s plus final-frame posters (2.4–5.9 s each). `TutorialVideo` now
  moves play/pause, the 44dp draggable progress slider and time readout into a
  separate transport bar below the 16:9 picture (surfaceContainerLowest + top
  divider), so controls never cover the video; the video surface keeps image
  semantics (`tutorial_video_desc`) and touch-to-toggle. The smoke test now
  asserts the progress node sits below the video bounds with a ≥44dp height
  and the play control has a click action. Local suite passes **135 tests**
  (recorder excluded unless `GEOLACE_RECORD_TUTORIALS=1`); device playback of
  the new clips was not re-run in this round.
- 2027-01-03 device verification of tutorial re-record: installed the new
  debug and androidTest APKs on `6a6b6915` (22127RK46C, Android 17,
  1440×3200, Chinese dark theme) and ran the instrumentation suite directly:
  **23/23** passed (18 gestures + 5 exporter). On device the featured polygon
  tutorial showed the new real-UI poster with transport controls below the
  16:9 picture, played with a pause icon and advancing `0:01 / 0:03` time,
  paused/resumed from the bar, toggled play/pause when tapping the video,
  and a slider drag sought from `0:02` to `0:01 / 0:03` with the frame
  updating; expanding Drawing basics showed the new circle/segment posters
  and the circle clip played independently (`0:00 / 0:02`) with the touch
  indicator clearly visible.
- 2027-01-03 device bounds check for the tutorial transport bar: the device UI
  hierarchy reported the featured video at `[115,1116][1325,1797]` and its
  progress control at `[244,1801][1080,1949]`, confirming the same
  below-picture placement and ≥44dp touch height asserted by the smoke test.

## Not verified / known gaps

- Writing v5 files readable by the archived app is not expected or tested.
  v2 and v4 files remain readable here; v4 board/layer ink is migrated to
  world-space stroke shapes on load.
- Release signing/versioning is not configured yet (the release APK is unsigned
  and has not been installed on hardware).
- The palette is an original procedural library, not a reproduction of the
  archived app's exact wheel.
