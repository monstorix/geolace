# Geolace

Geolace is an Android drawing app built around a dot grid. Shapes are
placed by tapping grid points, point-snapped strokes share the same grid as
polygons and arcs, and drawings can be exported or shared as `.gmm`, SVG or
PNG.

## Features

- **Dot grid construction** — polygons, circles and quarter/half
  circular-segment arcs from taps, with duplicate, collinear and
  self-intersection safeguards.
- **Unified point-snapped strokes** — line, arc and bezier strokes on the
  same grid; line width stored in drawing units and scales with zoom, with
  ±1/±5 steps, an expanding logarithmic slider and a live pixel readout;
  cap, join, transform copies and a shared Solid/Outline switch with the
  geometry tools. Width, cap/join style and transform settings expand inside the
  bottom tool panel instead of opening dialogs, so the drawing stays visible
  while adjusting them. Closed strokes can be filled or left as outlines; open
  strokes stay unfilled.
- **Transform copies** — shapes and point-snapped strokes can carry one
  generated companion copy, mirrored across the X/Y axes and then rotated,
  scaled and offset around the world origin. Open Transform copy in Shapes or Strokes to
  adjust it; the original stays editable in place and the companion follows.
- **Color selection** — a right-side color panel keeps part of the canvas in
  view; 104 colors across 13 families, with final shades shown directly;
  recent colors; custom hue, saturation and brightness
  sliders with a shade scale. A color-scheme selector adds the useful older
  palette logic (shades, open hues, analogous, monochrome, complement,
  split complement, rectangle, triad and square) without changing the direct
  swatch flow: a scheme only changes the swatches below, and tapping a
  swatch is what applies its final color.
- **Editing** — fill, color pick, erase, long-press selection, drag to move,
  rotate or flip the selection, duplicate and undo/redo for both geometry and
  strokes.
  Multiple objects can be selected to copy, cut, paste, duplicate, delete or
  recolor as one batch; a single selected object exposes its defining points
  for dragging or deletion. Rotate-left, rotate-right, flip-horizontal and
  flip-vertical actions sit beside Copy, Duplicate, Delete and More; More
  holds cut, depth order and vertex deletion. While the clipboard holds
  content, Paste is available in the selection bar, and a compact Paste chip
  remains in the tool options after deselecting; pasting consumes the
  clipboard. Selected shapes get a dashed outline, bounding box and a short
  hint so the active shape is easy to spot.
- **Canvas navigation** — pan and pinch zoom, adaptive dot grid spacing and
  reference marks that keep their contrast against the drawing surface. The
  dot grid keeps subdividing as you zoom in; at the maximum zoom a border
  and a notice confirm that the finest grid has been reached.
- **Animation preview and video** — preview a drawing as a simple layered pass:
  objects are traced bottom-to-top or all together, with gentle/standard/crisp
  tempo, adjustable 1.5–8 second duration, frame presets (original, 1:1, 16:9,
  9:16), drawing or app background, loop styles (off, forward loop,
  back-and-forth, draw-and-erase where erase follows the drawing direction)
  and staggered in-place transform-copy reveals. The
  preview plays with pause/replay controls; save one complete loop cycle as a
  silent H.264 MP4 (720p or 1080p, 30 or 60 fps) to the gallery or share it
  directly. The final frame matches the static drawing.
- **Files and export** — drawings are stored in a single `.gmm` file; import,
  rename, duplicate, trash/restore, share and export as `.gmm`, SVG or PNG,
  and save a 2× viewport image to the gallery. Auto-save stays silent on
  success; only a failed write interrupts the canvas with an error bar and
  Retry action.
- **Gallery tools** — search drawing titles and sort by recent edit or name,
  with the search field and sort selector sharing a borderless tonal filled
  style (same height, radius and typography as the gallery cards and
  tutorial/sample buttons); both reflow to full-width stacked rows at large
  font sizes.
- **Built-in help** — a bundled sample drawing with pan/zoom and one-tap
  “Copy to edit”, plus short tutorial clips recorded from the real editor UI
  covering common gestures and tools, with transport controls below the
  picture.
- **Settings and onboarding** — a first-run welcome screen and a settings
  screen for theme (system/light/dark), app colors (brand or system wallpaper
  palette on Android 12+, app chrome only), default stroke width, default
  solid/outline closed paths, one-handed toolbar placement, showing or
  hiding the editor toolbar, and replaying the welcome page. Preferences stay
  on the device.
- **Offline by design** — no ads, analytics, crash reporting or network
  features; English and Simplified Chinese.

## Design notes

Geolace is inspired by Geomme, and its point-snapped stroke model draws on
Dotgrid by Hundredrabbits (MIT). Thanks to both projects.

## Requirements

- Android 7.0 (API 24) or newer
- No account, network connection or extra permissions are required on
  current Android versions (storage permission is only used on Android 9 and
  earlier for gallery captures)

## Documentation

- [Development guide](docs/DEVELOPMENT.md) — build and test setup, source
  layout, architecture and asset generation
- [`.gmm` format](docs/GMM_FORMAT.md)
- [Capability and verification notes](docs/PARITY.md)
- [UX progress log](docs/UX_PROGRESS.md) — design decisions, P0/P1 changes,
  constraints and remaining work
- [Simple animation plan](docs/ANIMATION_PLAN.md) — planned simple reveal
  animation preview and MP4 export

## License

Geolace is released under the [MIT License](LICENSE).

Copyright © 2026 Monstorix. Third-party components remain under their own
licenses; see the in-app **Open source licenses** page for details.
