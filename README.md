# GeommeRE

GeommeRE is a modern Android rewrite of the legacy Geomme drawing app (package
`com.geomme.geomme`, version 1.0.9, targetSdk 23). The original APK is kept
outside this repository as a reference; the old decompilation notes live in
`../analysis/`.

This repository is a runnable baseline with a Material 3 UI. It compiles as a
modern Android app (compileSdk 36) and reproduces the core drawing workflow:
free-form polygons, circles, quarter/half circular arcs, selection/reordering,
fill, erase, colour picking, palettes, undo/redo, and `.gmm`/SVG/PNG import and
export. The home screen starts empty; the bundled chick sample is opened
read-only from its toolbar icon instead of being auto-seeded as a user drawing.
The editor uses icon tool buttons and a colour sheet with All/None group
filters and deduplicated swatches. Dark mode uses explicit Material 3 day/night
colour schemes, a genuine dark platform theme (`values-night/themes.xml`), and
force-dark disabled on the theme and every view, so canvas and sample colours
stay true at night. It is not yet
pixel- or feature-identical to the old app; see
[docs/PARITY.md](docs/PARITY.md).

## Stack

- Kotlin 2.1.20, Jetpack Compose (BOM 2024.12.01), Material 3
- Single activity, state-based navigation (no navigation library yet)
- Custom drawing with Compose `Canvas` instead of OpenGL ES 2
- Gson for `.gmm`, hand-written SVG and Android `Bitmap`/PNG exporters
- minSdk 24, targetSdk 36, applicationId `com.geomme.geomre`

## Build and test

Requirements: JDK 17, Android SDK platform 36 and build-tools 36.x, and the
Gradle wrapper checked into this repository (Gradle 8.11.1).

The build in the analysis sandbox used a writable Gradle home; on a normal
developer machine `GRADLE_USER_HOME` and `ANDROID_USER_HOME` overrides are
not required.

```bash
export GRADLE_USER_HOME=/home/monstorix/Git/Geomme/.gradle-home
export ANDROID_USER_HOME=/home/monstorix/Git/Geomme/.android-home
export JAVA_HOME=/usr/lib/jvm/java-17-openjdk
./gradlew :app:assembleDebug
./gradlew :app:testDebugUnitTest
```

`local.properties` must point `sdk.dir` at the Android SDK
(`/home/monstorix/Android/Sdk` on this machine). The debug APK is written to
`app/build/outputs/apk/debug/app-debug.apk`.

Install on a device/emulator with:

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

The baseline is verified by building the APK, by JVM unit tests of the codec,
geometry, shape builder and exporters, and by 12 Robolectric tests (repository
persistence, palette generation, the home/editor/sample Compose flows).
`./gradlew :app:testDebugUnitTest` runs 34 tests in total. It was also installed
on a physical Redmi K60 (Android 17): launch, the home/editor/read-only sample
screens, light and dark system themes, the corrected sample geometry and back
navigation were checked visually. Tutorial video playback and pause were also
verified on-device (TextureView player with poster frames; the old
`VideoView`/`SurfaceView` stayed black inside rounded Compose cards). Gestures,
the palette sheet, SAF/share and rotation still need an on-device pass.

## Source layout

```
app/src/main/java/com/geomme/geomre/
  GeommeApplication.kt
  MainActivity.kt
  model/Models.kt            # GeoShape, DrawingFile, palette and filter models
  geometry/GeoMath.kt        # arc geometry, hit testing, bounds/camera fitting
  geometry/ShapeBuilder.kt   # legacy unified point/arc builder state machine
  geometry/Palettes.kt       # 19 material colour groups and scheme generator
  io/GmmCodec.kt             # .gmm v2 reader/writer with legacy migration
  io/SvgExporter.kt          # SVG export
  io/PngExporter.kt          # off-screen PNG export
  render/ShapeRenderer.kt    # Compose Path / Bitmap drawing of shapes
  data/DrawingRepository.kt  # local drawing files + JSON index, legacy seed cleanup
  data/SampleDrawing.kt      # bundled chick sample loaded on demand
  ui/EditorController.kt     # editor state, undo/redo, tools, save logic
  ui/EditorScreen.kt         # canvas, gestures, toolbars, palette sheet
  ui/HomeScreen.kt           # empty-state gallery, import/create/rename/delete, sample & tutorials entry
  ui/SampleScreen.kt         # read-only pan/zoom view of the chick sample
  ui/TutorialsScreen.kt      # bundled tutorial videos in Material 3 cards
  ui/TutorialVideo.kt        # TextureView-backed tutorial player with poster frames
  ui/AboutScreen.kt          # version, feature summary and credits
  ui/Theme.kt, ui/App.kt, ui/ShareUtils.kt
app/src/main/res/raw/       # GMM sample and tutorial MP4s copied from the APK
app/src/main/res/drawable-nodpi/  # poster frames extracted from the tutorial MP4s
app/src/main/res/values*/themes.xml  # light/night platform themes; force-dark disabled
app/src/test/java/...       # GmmCodec/GeoMath/ShapeBuilder/SvgExporter/Palettes JVM tests,
                            # DrawingRepository + Compose MainActivity Robolectric tests
```

## `.gmm` compatibility

The reader accepts both the semantic palette keys used by shipped `.gmm` files
(`hue`, `scheme`, `withNeutrals`) and the obfuscated legacy field names
(`a`, `b`, `c`). It also recovers shapes that only carry `vertices` by
rebuilding their point lists the same way the old migration code did. The old
camera stores `center`, `zoom`, `maxZoom` and `scale`; GeommeRE normalizes
those into shape-space units when `surfaceChanged` is true and writes
`scale = 1`, `maxZoom = 100000` back.

Shapes remain world-space Y-up. The editor converts screen coordinates with
`halfHeight` and renders with a negated Y scale, matching the old GL camera
expectations used by the sample file. Arc fills are circular segments bounded
by the chord (the row arc and fill centre is the chord midpoint in the old GL
fan), not sectors through the supporting circle's centre.
The half-arc sweep sign follows the same fan (`flag > 0` sweeps +180°,
`flag < 0` sweeps −180°); this is covered by `GeoMathTest` and matches the
sample's eggshell/eye orientation on-device.

## Next work

1. Verify the remaining UI on a device/emulator (gesture handling, palette
   sheet, SAF share/export, rotation/state restoration).
2. Visually check the palette sheet on-device under both light and dark themes
   (home/editor/sample and tutorial playback were already checked).
3. Fill the remaining parity gaps listed in [docs/PARITY.md](docs/PARITY.md),
   especially reorder/mode edge cases, image/screenshot export fidelity and
   gallery archive/trash.
4. Add instrumentation tests on a device and wire CI.
5. Add release signing/versioning and an adaptive launcher icon.

The original Geomme APK is used only as a behavioural reference; check the
original project's licensing before distributing anything derived from its
resources or assets.
