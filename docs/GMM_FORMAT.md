# `.gmm` format

Version 5 is a JSON object with the earlier v2 fields:

```json
{
  "version": 5,
  "shapeArray": {"shapeArray": [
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
  (center + radius point), arcs 2 (chord endpoints + `SegmentFlag` ±1 quarter /
  ±2 half). Arc fills are chord-bounded circular segments; half-arc sweep sign
  follows the flag. Geometry entries carry `fill` (default `true`) and
  `outlineThickness` (clamped 1–200000 drawing units, default 15). When `fill`
  is `false`, only the outline is drawn with round caps and joins. Geometry
  entries may also carry `mirrorStyle` (0 none, 1 X, 2 Y, 3 both),
  `generatorRotation` (degrees, normalized 0–360, default 0), `generatorScale`
  (clamped 0.1–10, default 1), and `generatorOffsetX` / `generatorOffsetY`
  (clamped ±10000, default 0). Files without these keys load as filled,
  untransformed geometry.
- `shapeType` 3 is a point-defined stroke; its `stroke` carries `segments` and
  one `style`. Its vertices use the same world-space Y-up coordinates and
  15-unit lattice as the geometry. Segment `type` is one of `line`,
  `arc_c`, `arc_r`, `arc_c_full`, `arc_r_full`, `bezier` or `close`. `line`,
  arcs and bezier segments take two or more vertices (`bezier` takes 3, 5, 7
  or 9 vertices); `close` takes none. Arc radii are `|dx|,|dy|`; axis-aligned
  arcs become lines.
- Each stroke has `thickness` (clamped 1–200000 drawing units; the picker
  exposes a viewport-aware range, previews use a 1.2 px hairline floor, and
  exports keep the stored width), `lineCap` (`butt`/`round`/
  `square`), `lineJoin` (`miter`/`round`/`bevel`), `color`, `fill`, and
  the generator keys `mirrorStyle` (0 none, 1 X, 2 Y, 3 both),
  `generatorRotation` (degrees, normalized 0–360, default 0),
  `generatorScale` (clamped 0.1–10, default 1), and `generatorOffsetX` /
  `generatorOffsetY` (clamped ±10000, default 0). Generator settings draw the
  base path plus one companion copy: mirror first, then rotate, scale and
  translate around the world origin. A path is closed when its segments
  include `close`. A closed path is filled only when its style has
  `fill: true`; a closed path with `fill: false` is an unfilled outline. Open
  paths never carry a fill.
  Readers normalize legacy v5 strokes that carry `fill: true` without a
  `close` segment by appending one, while preserving closed outlines. Writers
  emit the explicit `fill` value.
- Readers accept v2 files (missing `points` are recovered from tessellated
  `vertices`), normalise legacy camera fields when `surfaceChanged` is true,
  and accept the short `a`/`b`/`c` palette keys as well as the semantic names.
  Version 4 board/layer ink is converted to world-space stroke shapes in the
  same shape list.
- Writers always emit version 5, skip deleted shapes, normalise the camera to
  `scale = 1`, `maxZoom = 100000`, and emit both palette key forms.

See also the [development guide](DEVELOPMENT.md) and
[capability notes](PARITY.md).
