#!/usr/bin/env python3
"""Generate the original bundled GeommeRE sample drawing (GMM version 5).

Geometry and point-defined strokes are the same kind of object: both live in the
shape list and share the world coordinate system and the 15-unit lattice.
"""

from pathlib import Path
import json


def color(argb: int) -> int:
    return argb - 0x100000000 if argb >= 0x80000000 else argb


def shape(points, shape_type, color_argb, flag=0, vertex_format=None):
    if vertex_format is None:
        vertex_format = 0 if shape_type == 0 else 1
    return {
        "points": points,
        "SegmentFlag": flag,
        "color": color(color_argb),
        "deleted": False,
        "shapeType": shape_type,
        "vertexFormat": vertex_format,
    }


def points(*values):
    return [[float(values[i]), float(values[i + 1])] for i in range(0, len(values), 2)]


def segment(kind, *values):
    return {"type": kind, "vertices": points(*values)}


def stroke_style(argb, mirror=0, fill=False, thickness=10.0):
    return {
        "thickness": thickness,
        "lineCap": "round",
        "lineJoin": "round",
        "color": color(argb),
        "fill": fill,
        "mirrorStyle": mirror,
    }


def stroke_shape(segments, style, color_argb):
    return {
        "points": [],
        "SegmentFlag": 0,
        "color": color(color_argb),
        "deleted": False,
        "shapeType": 3,
        "vertexFormat": 0,
        "stroke": {"segments": segments, "style": style},
    }


# Filled geometry on the same world lattice (all control points are multiples of 15).
shapes = [
    shape([-10, 58, 8, 58], 1, 0xFFE5A63A),
    shape(
        [-100, -42, -70, -8, -35, 8, 0, -5, 40, 4, 75, -10, 100, -30, 100, -100, -100, -100],
        0,
        0xFFA8C3B5,
    ),
    shape(
        [-100, -65, -60, -38, -20, -45, 20, -25, 65, -42, 100, -55, 100, -100, -100, -100],
        0,
        0xFF5E9388,
    ),
    shape(
        [-100, -84, -40, -66, 10, -76, 60, -60, 100, -72, 100, -100, -100, -100],
        0,
        0xFF2E6B63,
    ),
    shape([-80, 78, -40, 78], 2, 0xFFCBD9D6, flag=-2),
    shape([40, 78, 80, 78], 2, 0xFFCBD9D6, flag=-2),
]

# Point-defined strokes, stored bottom-to-top with the rest of the shape list.
# Coordinates from the former DotGrid board (x - 300, 150 - y) are now world units.
shapes.append(
    stroke_shape(
        [
            segment("line", -75, -45, -60, -15, -45, -45, -30, -15, -15, -45),
            segment("close"),
        ],
        stroke_style(0xFF2E6B63, fill=True),
        0xFF2E6B63,
    )
)
shapes.append(
    stroke_shape(
        [
            segment("bezier", -60, 0, -60, 30, -45, 30, -45, 0, -30, 0),
            segment("arc_r", -45, -15, -15, 15),
        ],
        stroke_style(0xFFC8862D, mirror=1),
        0xFFC8862D,
    )
)
shapes.append(
    stroke_shape(
        [
            segment("bezier", -75, 105, -60, 120, -45, 105, -30, 120, -15, 105, 0, 120, 15, 105),
            segment("arc_c", -90, 60, -75, 75, -60, 60),
            segment("line", 45, 60, 60, 60, 75, 60),
            segment("arc_c_full", 60, 30, 75, 15),
        ],
        stroke_style(0xFF284B63, mirror=0),
        0xFF284B63,
    )
)

payload = {
    "center": [0, 0],
    "geoColorPalette": {
        "hue": 0,
        "scheme": 0,
        "withNeutrals": True,
        "a": 0,
        "b": 0,
        "c": True,
    },
    "shapeArray": {"shapeArray": shapes},
    "bgColor": color(0xFFF4EFE6),
    "color": color(0xFF284B63),
    "maxZoom": 100000.0,
    "scale": 1.0,
    "surfaceChanged": True,
    "version": 5,
    "zoom": -1.0,
    "colorFilter": {
        "a": [True, True, True, True, True, True, True, False, False, False, False, False, False]
    },
}

root = Path(__file__).resolve().parent.parent
out = root / "app/src/main/res/raw/sample_meadow.gmm"
out.write_text(json.dumps(payload, separators=(",", ":")), encoding="utf-8")
print(f"wrote {out} ({out.stat().st_size} bytes)")
