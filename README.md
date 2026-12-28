# Geolace

Geolace is an independent Android drawing application built from scratch with
Kotlin and Jetpack Compose. Its starting point was the creative idea of a
point-grid drawing notebook, inspired by the original Geomme app: points,
lines, polygons, circles, circular-segment arcs, and point-defined strokes on
the same lattice. The point-snapped stroke model also draws on Dotgrid by
Hundredrabbits (MIT). All code, interface, icons, sample drawing, tutorial
clips and licence texts here are original; no assets from the archived Geomme
app are redistributed.

The user-facing name is **Geolace**. The application ID remains
`com.geomme.geomre` so existing local drawings and installations keep working.

The storage format is now **`.gmm` v5**, a superset of the earlier v2 model:
it keeps the geometry, colour palette, colour filter and camera fields, and
stores point-defined strokes as `shapeType: 3` shapes in the same shape list
as filled geometry. Strokes live in the same Y-up world coordinate system,
share the 15-unit lattice, and take part in the same selection, erase, pick,
undo, reorder and export flow. Line, circular-arc and bezier segments can be
mirrored in X, Y or both, and filled geometry stores the same mirror style so
polygons, circles and arcs can be placed together with their reflected copy.
Readers still accept v2 geometry and migrate v4
board/layer ink into world-space stroke shapes. The writer normalises camera
units and emits both semantic and short palette keys.

## Features

- Tap-based polygon, circle and quarter/half circular-segment construction,
  with duplicate/two-back point removal, collinear folding and
  self-intersection rejection.
- Fill, colour pick, erase, long-press selection and depth reordering.
- Lattice stroke tool: point-defined line, arc and bezier segments on the same
  world grid as the geometry; pending points are finished with the shared
  Finish/Clear controls; precise stroke width (1–100 with ±1/±5 steps and a
  slider) and X/Y mirror style; geometry mirroring; shared pick, erase,
  selection, reorder, undo/redo, persistence and export.
- Adaptive canvas reference marks: lattice dots, pending points, arc handles
  and stroke vertices choose a contrasting light/dark ink (with a halo for
  active handles) from the actual surface colour underneath.
- Pan and pinch zoom on a Y-up world grid; adaptive dot spacing and snapping.
- Camera mode (long-press empty canvas): hides editing chrome and offers a
  capture FAB that saves a 2× viewport PNG to `Pictures/Geolace`.
- Original 13-family / 104-color palette. Picking a color is direct: choose a
  family, then tap one of the eight final colors; recent picks stay one tap
  away. The custom tab combines hue/saturation/brightness sliders with a
  ready-to-use tonal scale.
- Empty home gallery, read-only bundled sample, Trash with restore/delete,
  `.gmm`/SVG/PNG import, export and sharing.
- Original light/dark Material 3 themes; force-dark is disabled so drawing
  colours stay true at night.
- Floating, rounded toolbar with custom icons for drawing tools, ink segment
  types, stroke thickness and mirroring; 48 dp touch targets throughout.
- English strings plus a Simplified Chinese translation (`values-zh-rCN`).
- Local licence list (AndroidX/Compose, Kotlin, Gson, Dotgrid) and local
  privacy page; no analytics, ads or network code.
- Original adaptive launcher icon, UI icon set and monochrome themed layer.
- Twelve bundled tutorial cards (eleven original MP4 clips plus a text-only
  card), including lattice ink, geometry mirroring and precise line width;
  each has a poster frame with the current brand mark and a TextureView player.

## Stack

- Kotlin 2.1.20, Jetpack Compose (BOM 2024.12.01), Material 3
- Single activity, state-based navigation
- Compose `Canvas` drawing plus Android `Canvas`/`Bitmap` export renderers
- Gson tree codec for `.gmm`, hand-written SVG and PNG exporters
- minSdk 24, compileSdk/targetSdk 36, applicationId `com.geomme.geomre`

## Build and test

Requirements: JDK 17, Android SDK platform 36 and build-tools 36.x, and the
checked-in Gradle wrapper (Gradle 8.11.1).

The build in the analysis sandbox used writable Gradle/Android homes; on a
normal developer machine those overrides are not required.

```bash
export GRADLE_USER_HOME=/home/monstorix/Git/Geomme/.gradle-home
export ANDROID_USER_HOME=/home/monstorix/Git/Geomme/.android-home
export JAVA_HOME=/usr/lib/jvm/java-17-openjdk
./gradlew :app:assembleDebug
./gradlew :app:testDebugUnitTest
```

`local.properties` must point `sdk.dir` at the Android SDK. The debug APK is
written to `app/build/outputs/apk/debug/app-debug.apk`, and
`./gradlew :app:assembleRelease` produces an R8-minified, resource-shrunk
release APK (~2.1 MB unsigned) at
`app/build/outputs/apk/release/app-release-unsigned.apk`. Install the debug
APK with:

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

`./gradlew :app:testDebugUnitTest` runs **58 tests**:

- JVM: `GmmCodecTest` (8), `GeoMathTest` (9), `ShapeBuilderTest` (8),
  `SvgExporterTest` (3), `InkRendererTest` (5), `InkRulesTest` (3)
- Robolectric/Compose: `PngExporterTest` (3), `DrawingRepositoryTest` (7),
  `PalettesTest` (4), `CanvasContrastTest` (2), `MainActivitySmokeTest` (6)

The debug build adds `kotlinx-coroutines-test:1.7.3` so the app and test APKs
resolve the same CoroutineExceptionHandler service provider. The six device
gesture tests in `app/src/androidTest/java/.../EditorGestureTest.kt` run with
`./gradlew :app:connectedDebugAndroidTest` on a connected device. The unit and
Robolectric suites pass, and the six instrumentation tests plus a manual
device pass (unified strokes, geometry mirroring, precise width dialog, sample,
new tutorials and logos, legacy-file migration and v5 saving) were verified on
a 1440×3200 Android 17 device. Keep the device awake
while running instrumentation tests; a sleeping screen pauses the activity and
can produce Compose "no compose hierarchies" failures.

## Original assets and helper tools

All bundled visual and audio-visual assets are generated by scripts in
`tools/` — they are not extracted from any archived application:

- `tools/generate_icons.py` — the original hooked-G brand mark, adaptive/
  monochrome/legacy launcher icons, and the UI vector icon set (requires
  Python 3 and Pillow; writes a preview sheet to `../analysis/frames/`).
- `tools/generate_tutorials.py` — the eleven original 1280×720 tutorial clips
  and their poster frames (requires Python 3, Pillow and `ffmpeg`).
- `tools/generate_sample.py` — the original “Lakeside study”
  `sample_meadow.gmm` v5 drawing with fine strokes at 2–4 width units.

Run them from the project root. The in-app credits and
licence page thank Geomme as the starting inspiration and credit Dotgrid by
Hundredrabbits (MIT) for the point-snapped stroke idea; neither project's
code, fonts or UI are included.

## Source layout

```
app/src/main/java/com/geomme/geomre/
  GeommeApplication.kt
  MainActivity.kt
  model/Models.kt            # GeoShape, DrawingFile, InkPath/InkStyle, palette/filter models
  geometry/GeoMath.kt        # arc geometry, hit testing, bounds/camera fitting
  geometry/InkRules.kt       # stroke validation, mirroring and lattice snapping rules
  geometry/StrokeMath.kt     # shared stroke path commands, flattening, bounds and hit tests
  geometry/ShapeBuilder.kt   # tap-based point/arc shape state machine
  geometry/Palettes.kt       # original 13-family colour library and tonal generator
  io/GmmCodec.kt             # .gmm v5 reader (v2/v4 compatible) / writer
  io/SvgExporter.kt          # SVG export including point-defined stroke paths
  io/GallerySaver.kt         # MediaStore / pre-Q public Pictures/Geolace capture
  render/ShapeRenderer.kt    # Compose Path / Android Canvas shape drawing
  render/InkRenderer.kt      # Compose/Android adapters for shared stroke geometry
  render/PngExporter.kt      # off-screen PNG export + 2x editor viewport capture
  data/DrawingRepository.kt  # drawing files + JSON index, trash/restore, exports
  data/SampleDrawing.kt      # bundled original sample loaded on demand
  ui/EditorController.kt     # editor state, undo/redo, stroke and geometry state, saving
  ui/EditorScreen.kt         # canvas, gestures, toolbars, stroke options, color sheet
  ui/HomeScreen.kt           # empty-state gallery, import/create/rename/delete, entries
  ui/SampleScreen.kt         # read-only pan/zoom view of the bundled sample
  ui/TutorialsScreen.kt      # tutorial cards with original clips
  ui/TutorialVideo.kt        # TextureView-backed tutorial player with poster frames
  ui/AboutScreen.kt          # version, feature summary, credits and legal links
  ui/TrashScreen.kt          # archived drawings: restore, delete, empty trash
  ui/LegalScreens.kt         # local licence list/dialogs and privacy page
  ui/Theme.kt, ui/App.kt, ui/ShareUtils.kt
app/src/main/res/raw/        # original sample .gmm, original tutorial MP4s, standard licence templates
app/src/main/res/drawable-nodpi/  # original tutorial poster frames
app/src/main/res/drawable/   # original UI/brand vector icons
app/src/main/res/mipmap-*/   # adaptive launcher icon and density fallbacks
app/src/main/res/values*/themes.xml  # light/dark platform themes; force-dark disabled
app/src/test/java/...        # codec/geometry builder/export/palette/repository/UI tests
app/src/androidTest/java/... # EditorGestureTest: on-device Compose gesture checks
```

## `.gmm` format

Version 5 is a JSON object with the v2 fields:

```json
{
  "version": 5,
  "shapeArray": {"shapeArray": [
    /* GeoShape records; point-defined strokes are shapeType 3 */
    {
      "points": [],
      "SegmentFlag": 0,
      "color": -14136477,
      "deleted": false,
      "shapeType": 3,
      "vertexFormat": 0,
      "stroke": {
        "segments": [
          {"type": "line", "vertices": [[-75, -45], [-60, -15], [-45, -45]]},
          {"type": "close", "vertices": []}
        ],
        "style": {
          "thickness": 10,
          "lineCap": "round",
          "lineJoin": "round",
          "color": -13735069,
          "fill": false,
          "mirrorStyle": 0
        }
      }
    }
  ]},
  "geoColorPalette": {"hue": 0, "scheme": 0, "withNeutrals": true, "a": 0, "b": 0, "c": true},
  "colorFilter": {"a": [true, false]},
  "bgColor": -725018,
  "color": -14136477,
  "center": [0, 0],
  "zoom": -1,
  "maxZoom": 100000,
  "scale": 1,
  "surfaceChanged": true
}
```

- Geometry points are world-space Y-up. Polygons use `shapeType` 0, circles 1
  (centre + radius point), arcs 2 (chord endpoints + `SegmentFlag` ±1 quarter /
  ±2 half). Arc fills are chord-bounded circular segments; half-arc sweep sign
  follows the flag.
- `shapeType` 3 is a point-defined stroke; its `stroke` carries `segments` and
  one `style`. Its vertices use the same world-space Y-up coordinates and
  15-unit lattice as the filled geometry. Segment `type` is one of `line`,
  `arc_c`, `arc_r`, `arc_c_full`, `arc_r_full`, `bezier` or `close`. `line`,
  arcs and bezier segments take two or more vertices (`bezier` takes 3, 5, 7
  or 9 vertices); `close` takes none. Arc radii are `|dx|,|dy|`; axis-aligned
  arcs become lines.
- Each stroke has `thickness` (clamped 1–100), `lineCap` (`butt`/`round`/
  `square`), `lineJoin` (`miter`/`round`/`bevel`), `color`, `fill`, and
  `mirrorStyle` (0 none, 1 X, 2 Y, 3 both). Mirror styles draw the base path
  plus one reflected copy across the world origin axes, matching Dotgrid's
  generator.
- Readers accept v2 files (missing `points` are recovered from tessellated
  `vertices`), normalise legacy camera fields when `surfaceChanged` is true,
  and accept the short `a`/`b`/`c` palette keys as well as the semantic names.
  Version 4 board/layer ink is converted to world-space stroke shapes in the
  same shape list; the removed v3 freehand ink is ignored.
- Writers always emit version 5, skip deleted shapes, normalise the camera to
  `scale = 1`, `maxZoom = 100000`, and emit both palette key forms.

## Status

See [docs/PARITY.md](docs/PARITY.md) for the capability matrix, clean-room
provenance notes, verification details and known gaps.
