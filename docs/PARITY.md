# GeommeRE capability and provenance notes

GeommeRE is an independent implementation. It keeps the drawing-notebook
concept and read compatibility with the earlier `.gmm` v2 data model, but its
code, interface, icons, sample drawing, tutorial clips, brand mark and licence
texts are original. Nothing is copied from the archived Geomme application.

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
| Select/reorder shapes | Long-press selects topmost shape; to back/backward/forward/front and delete actions | Done |
| Undo/redo | Snapshot stack covering geometry edits, point-defined stroke edits, colour/fill/background and reorder | Done |
| Unified lattice strokes | `GeoShape` with `shapeType` 3 and `InkPath` (segments + style); same Y-up world coordinates and adaptive lattice snapping as geometry; line, quarter/full arcs, bezier (3/5/7/9 points) and close segments; thickness/cap/join/fill/color and mirror 0–3; shared Finish/Clear, pick, erase, select, reorder, undo/redo, persistence and export | Done (`InkRulesTest`, `InkRendererTest`, `GmmCodecTest`, `DrawingRepositoryTest`) |
| Geometry mirror | Filled polygons, circles and arcs carry `mirrorStyle` 0–3; draw/export/hit-test/bounds include the reflected copy; arc sweep flips under a single-axis mirror; v5 codec round-trips the field with legacy default 0 | Done (`GeoMathTest`, `GmmCodecTest`, `SvgExporterTest`, device gesture test) |
| Precise stroke width | 1–100 range with ±1/±5 step buttons and slider in the width dialog; `InkRules.clampThickness` clamps persisted values | Done (device gesture test) |
| Adaptive canvas reference marks | Lattice dots, pending points, arc handles and stroke vertices pick a contrasting light/dark ink from the surface underneath; active handles get a halo | Done (`CanvasContrastTest`, device review) |
| Pan and pinch zoom, no fling inertia | Compose transform gestures over a Y-up world camera | Partial |
| Adaptive dot grid and snap | Grid spacing derived from camera height; tap snapping uses rounded grid; hidden in camera mode | Done |
| Read-only sample view | Own 9-shape sample (6 filled shapes + 3 point-defined stroke objects, 8 segments) with pan/zoom and fitted camera | Done (`DrawingRepositoryTest`, smoke test) |

## Capture, files and gallery

| Capability | Implementation | Status |
| --- | --- | --- |
| Camera mode | Long-press empty canvas hides chrome/grid/selection and shows a capture FAB; tap exits | Done (Robolectric smoke) |
| Save viewport PNG to gallery | `PngExporter.viewportBytes` at 2×; `GallerySaver` writes MediaStore `Pictures/Geomme` (or legacy public dir); size capped at 8192 px / 24 MP with aspect preserved | Done (unit + earlier device run; current build not re-checked on device) |
| `.gmm` v5 load/save | `GmmCodec`; geometry, palette, filter, camera and unified `shapeType` 3 stroke shapes; version-5 writer; v2/v4 reader compatibility with v4 board ink migrated to world-space strokes; legacy vertices recovery; camera normalisation; invalid stroke values normalised/dropped | Done (`GmmCodecTest`) |
| Import `.gmm` | Exported VIEW activity and in-app OpenDocument picker | Done |
| Import SVG/PNG? | Not part of current editor | Not yet |
| Export/share `.gmm`, SVG, PNG | FileProvider content URIs and share sheet; SVG includes shapes and strokes; PNG renderer includes strokes | Done (unit tested) |
| Rename/duplicate/trash/restore/permanent delete | Index metadata; Undo snackbar; Trash screen with restore and permanent delete | Done (Robolectric smoke) |
| Local storage | App-private drawing files and JSON index; no storage permission on API 29+; legacy public Pictures path on API 24–28 with permission | Done |

## Colour and themes

| Capability | Implementation | Status |
| --- | --- | --- |
| Original palette | 12 procedurally generated hue families + Graphite, 8 shades each = 13 groups / 104 swatches; default filter enables 7 groups (56 swatches) | Done (`PalettesTest`) |
| Group filtering | Palette sheet with All/None, active count, empty hint and deduplicated swatches | Done (smoke test) |
| Hue schemes | Eight schemes generated from a custom 12-colour hue wheel; swatches deduplicated | Done (`PalettesTest`) |
| Persist palette/filter/background/colour | `.gmm` semantic and short palette keys, `colorFilter.a`, `bgColor`, `color` | Done |
| Day/night themes | Explicit light and dark Material 3 schemes; genuine dark platform theme; recursive force-dark opt-out; MIUI metadata opt-out | Done (unit; device check was on an earlier baseline) |

## Screens and assets

| Capability | Implementation | Status |
| --- | --- | --- |
| Home gallery | Empty on first launch (no automatic sample), sample/tutorials/about/trash shortcuts, create/import/rename/delete | Done (smoke test) |
| Tutorials | Twelve original cards: eleven original MP4 clips with posters plus one text card, including lattice ink, geometry mirror and precise width; TextureView player; regenerated posters/videos use the hooked-G mark | Done (Robolectric; regenerated clips device playback checked) |
| Original sample | `res/raw/sample_meadow.gmm` (“Lakeside study”), generated by `tools/generate_sample.py`; 9 shapes (6 filled shapes + 3 world-space stroke shapes, 8 segments); read-only viewer | Done |
| Original tutorial images/clips | Regenerated by `tools/generate_tutorials.py`; every control point, handle and cursor lands on the centred 48 px dot lattice | Done (asset generation + contact-sheet visual check) |
| Brand/UI icons | Original hooked-G mark (ivory open ring + amber riser on ink-blue gradient); adaptive, monochrome and density fallback launcher icons; complete UI vector set; generated by `tools/generate_icons.py` | Done (asset generation + preview check) |
| About, licences, privacy | Local screens; licence list covers AndroidX/Compose, Kotlin, Gson and Dotgrid (creative inspiration, MIT); privacy states no analytics/network/permissions | Done (smoke test) |
| Wallpaper / notification actions | Not implemented | Not yet |
| Analytics/crash reporting | Intentionally absent | N/A |

## Provenance / clean-room notes

- The original `chick_tutorial.gmm` sample, legacy icon drawables, old tutorial
  clips/posters and any derived logo/asset references were removed. The raw
  directory now contains only `sample_meadow.gmm`, the original tutorial clips
  and standard MIT/Apache licence templates.
- All original assets are reproducible from `tools/generate_icons.py`,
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
- `./gradlew :app:testDebugUnitTest` passes **57 tests**:
  `GmmCodecTest` (8), `GeoMathTest` (9), `ShapeBuilderTest` (8),
  `SvgExporterTest` (3), `InkRendererTest` (5), `InkRulesTest` (3), `PngExporterTest` (3), `DrawingRepositoryTest` (7),
  `PalettesTest` (3), `CanvasContrastTest` (2), `MainActivitySmokeTest` (6).
- Unit tests cover: v2/v4/v5 codec migration and round trips including invalid
  stroke normalisation, legacy palette keys, legacy vertices recovery, arc
  geometry and containment, unified stroke path rules/mirroring/bounds/hit testing,
  shape-builder transitions, SVG/PNG export and XML/SVG
  validity, repository persistence/trash/export, palette uniqueness/filtering/
  schemes, and Compose smoke flows including home empty state, sample, palette
  filter, About/licence/privacy, Trash and long-press camera mode.
- `./gradlew :app:connectedDebugAndroidTest` passes **6 device gesture tests**
  on a connected 1440×3200 Android 17 device (polygon close, drag-created
  semicircle, pinch zoom persistence, long-press reorder, geometry mirror twin,
  width ±1/±5 dialog). Keep the screen awake
  during the run; a screen timeout stops the activity and breaks the Compose
  test hierarchy.
- Manual device pass on the unified v5 build: old v4 files migrate and show
  their strokes; a new lattice line stroke is saved as `version: 5` with
  `shapeType: 3`; sample drawing renders the 9 unified shapes; regenerated
  grid-aligned tutorial posters and video playback were confirmed.
- `Palettes.kt` is pure Kotlin (no Android graphics dependency), so codec and
  palette tests run on the plain JVM as well as under Robolectric.
- `material-icons-extended` was removed from the app dependencies; only core
  Material icon symbols are used.

## Not verified / known gaps

- Writing v5 files readable by the archived app is not expected or tested.
  v2 and v4 files remain readable here; v4 board/layer ink is migrated to
  world-space stroke shapes on load, and the removed v3 freehand ink is ignored.
- Release signing/versioning is not configured yet (the release APK is unsigned
  and has not been installed on hardware).
- The palette is an original procedural library, not a reproduction of the
  archived app's exact wheel.
