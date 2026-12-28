#!/usr/bin/env python3
"""Generate the original bundled Geolace sample drawing (GMM version 5).

A quiet geometric lakeside: layered mountain ranges, a wave-topped lake, a
warm sun, two pale cloud arcs, a cream sail, mirrored navy birds, and an amber
boat with ripples.  Geometry and point-defined strokes share the same world
coordinate system and the 15-unit lattice.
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


# Filled geometry.  Vertices sit on (or near) the 15-unit working lattice.
shapes = [
    # Warm sun, upper-left of centre
    shape([32, 42, 47, 42], 1, 0xFFE5A63A),
    # Far mountain ridge (sage)
    shape(
        [-90, -25, -75, 0, -60, -8, -45, 15, -30, -5, -15, 18, 0, 0,
         15, 12, 30, -12, 45, 8, 60, -15, 75, 5, 90, -20, 90, -90, -90, -90],
        0,
        0xFFA8C3B5,
    ),
    # Near mountain ridge (teal)
    shape(
        [-90, -45, -75, -32, -60, -38, -45, -22, -30, -30, -15, -15, 0, -28,
         15, -16, 30, -28, 45, -20, 60, -32, 75, -26, 90, -38, 90, -90, -90, -90],
        0,
        0xFF5E9388,
    ),
    # Wave-topped lake (deep teal)
    shape(
        [-90, -48, -75, -45, -60, -47, -45, -44, -30, -46, -15, -43, 0, -45,
         15, -43, 30, -46, 45, -44, 60, -47, 75, -45, 90, -48, 90, -90, -90, -90],
        0,
        0xFF2E6B63,
    ),
    # Pale cloud arcs (upper circular segments)
    shape([-85, 62, -55, 62], 2, 0xFFCBD9D6, flag=-2),
    shape([55, 66, 75, 66], 2, 0xFFCBD9D6, flag=-2),
]

# Point-defined strokes, stored bottom-to-top with the rest of the shape list.
# 1) Cream sail filling the space between mast and boom.
shapes.append(
    stroke_shape(
        [
            segment("line", -42, -10, -16, -46, -42, -46),
            segment("close"),
        ],
        stroke_style(0xFFFAF6EC, fill=True, thickness=2.0),
        0xFFFAF6EC,
    )
)
# 2) Mirrored pair of navy gulls, each with a curled tail (mirror X).
shapes.append(
    stroke_shape(
        [
            segment("bezier", 48, 48, 52, 58, 55, 52, 59, 58, 64, 48),
            segment("arc_r", 64, 48, 70, 50),
        ],
        stroke_style(0xFF284B63, mirror=1, thickness=3.5),
        0xFF284B63,
    )
)
# 3) Amber boat: hull and mast.
shapes.append(
    stroke_shape(
        [
            segment("line", -64, -45, -55, -54, -29, -54, -20, -45),
            segment("line", -42, -8, -42, -46),
        ],
        stroke_style(0xFFE5A63A, mirror=0, thickness=4.0),
        0xFFE5A63A,
    )
)
# 4) Fine amber ripples on the lake, thinner than the boat.
shapes.append(
    stroke_shape(
        [
            segment("line", -82, -65, -62, -68, -42, -65, -22, -68, -2, -65),
            segment("line", 5, -72, 25, -75, 45, -72, 65, -75, 85, -72),
        ],
        stroke_style(0xFFE5A63A, mirror=0, thickness=2.5),
        0xFFE5A63A,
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
