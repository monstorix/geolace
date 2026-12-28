#!/usr/bin/env python3
"""Generate the original bundled GeommeRE sample drawing (GMM version 3)."""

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


shapes = [
    # Sun
    shape([-10, 58, 8, 58], 1, 0xFFE5A63A),
    # Distant, middle and foreground hills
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
    # Rounded cloud-like arches
    shape([-80, 78, -40, 78], 2, 0xFFCBD9D6, flag=-2),
    shape([40, 78, 80, 78], 2, 0xFFCBD9D6, flag=-2),
]

ink = {
    "mirror": 1,
    "strokes": [
        {
            "points": [18, -15, 24, -2, 20, 10, 26, 24],
            "color": color(0xFF1F3D36),
            "thickness": 1.8,
            "closed": False,
        },
        {
            "points": [20, -5, 30, 2, 36, -6],
            "color": color(0xFF2E6B63),
            "thickness": 1.2,
            "closed": False,
        },
        {
            "points": [6, -70, 14, -66, 22, -70, 30, -66, 38, -70],
            "color": color(0xFF2D5B7A),
            "thickness": 1.4,
            "closed": False,
        },
        {
            "points": [20, 34, 30, 40],
            "color": color(0xFFC8862D),
            "thickness": 1.2,
            "closed": False,
        },
        {
            "points": [-6, 40, 0, 44, 6, 40],
            "color": color(0xFF34495E),
            "thickness": 1.3,
            "closed": False,
        },
    ],
}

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
    "version": 3,
    "zoom": -1.0,
    "colorFilter": {
        "a": [True, True, True, True, True, True, True, False, False, False, False, False, False]
    },
    "ink": ink,
}

root = Path(__file__).resolve().parent.parent
out = root / "app/src/main/res/raw/sample_meadow.gmm"
out.write_text(json.dumps(payload, separators=(",", ":")), encoding="utf-8")
print(f"wrote {out} ({out.stat().st_size} bytes)")
