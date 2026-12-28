#!/usr/bin/env python3
"""Generate the original GeommeRE brand and UI icon assets.

The mark is a square spiral drawn through snapped lattice points, ending in a
warm accent node. It is an original design combining the point/line and
geometric-shape ideas of GeommeRE.
"""
from pathlib import Path
from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parent.parent
RES = ROOT / "app" / "src" / "main" / "res"
OUT = ROOT.parent / "analysis" / "frames"

INK_BG = (23, 42, 58, 255)
IVORY = (244, 241, 232, 255)
AMBER = (255, 181, 71, 255)

# Mark geometry in the 108x108 adaptive viewport.
SPIRAL = [(74, 34), (34, 34), (34, 74), (74, 74), (74, 48), (48, 48)]
SPIRAL_PATH = "M74,34 L34,34 L34,74 L74,74 L74,48 L48,48"
STROKE = 5.6
NODE = 4.2


def vector(width, height, viewport_w, viewport_h, body, comment=None):
    comment = f"\n    <!-- {comment} -->" if comment else ""
    return f'''<?xml version="1.0" encoding="utf-8"?>
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="{width}dp"
    android:height="{height}dp"
    android:viewportWidth="{viewport_w}"
    android:viewportHeight="{viewport_h}">{comment}
{body}
</vector>
'''


def stroke_path(d, color="#FF000000", width=1.8, fill="none"):
    fill_color = "#00000000" if fill == "none" else fill
    return (f'    <path\n        android:fillColor="{fill_color}"\n'
            f'        android:strokeColor="{color}"\n'
            f'        android:strokeWidth="{width}"\n'
            f'        android:strokeLineCap="round"\n'
            f'        android:strokeLineJoin="round"\n'
            f'        android:pathData="{d}" />')


def fill_path(d, color="#FF000000"):
    return (f'    <path\n        android:fillColor="{color}"\n'
            f'        android:pathData="{d}" />')


def icon(name, body, comment=None, size=24):
    (RES / "drawable" / f"{name}.xml").write_text(
        vector(size, size, 24, 24, body, comment), encoding="utf-8")


def main():
    drawable = RES / "drawable"
    drawable.mkdir(parents=True, exist_ok=True)

    # Launcher foreground + monochrome, drawn inside the 66dp safe circle.
    fg_body = "\n".join([
        '    <path\n        android:fillColor="#00000000"\n'
        f'        android:strokeColor="#FFF4F1E8"\n'
        f'        android:strokeWidth="{STROKE}"\n'
        '        android:strokeLineCap="round"\n'
        '        android:strokeLineJoin="round"\n'
        f'        android:pathData="{SPIRAL_PATH}" />',
        fill_path("M48,48 m-4.2,0 a4.2,4.2 0 1,0 8.4,0 a4.2,4.2 0 1,0 -8.4,0", "#FFFFB547"),
    ])
    (drawable / "ic_launcher_foreground.xml").write_text(
        vector(108, 108, 108, 108, fg_body, "Original GeommeRE spiral mark."),
        encoding="utf-8")
    mono_body = "\n".join([
        '    <path\n        android:fillColor="#00000000"\n'
        '        android:strokeColor="#FFFFFFFF"\n'
        f'        android:strokeWidth="{STROKE}"\n'
        '        android:strokeLineCap="round"\n'
        '        android:strokeLineJoin="round"\n'
        f'        android:pathData="{SPIRAL_PATH}" />',
        fill_path("M48,48 m-4.2,0 a4.2,4.2 0 1,0 8.4,0 a4.2,4.2 0 1,0 -8.4,0", "#FFFFFFFF"),
    ])
    (drawable / "ic_launcher_monochrome.xml").write_text(
        vector(108, 108, 108, 108, mono_body, "Monochrome layer for themed icons."),
        encoding="utf-8")

    # In-app brand mark (single tintable colour).
    brand_body = "\n".join([
        stroke_path(SPIRAL_PATH, width=STROKE),
        fill_path("M48,48 m-4.2,0 a4.2,4.2 0 1,0 8.4,0 a4.2,4.2 0 1,0 -8.4,0"),
    ])
    (drawable / "ic_brand.xml").write_text(
        vector(24, 24, 108, 108, brand_body, "GeommeRE viewport spiral mark."),
        encoding="utf-8")

    # Original stroke-based UI icons (24dp grid, tinted by Compose Icon).
    icons = {
        "ic_folder": "M3.5,7.5 L8,7.5 L10,9.5 L20.5,9.5 L20.5,18.5 L3.5,18.5 Z",
        "ic_check": "M5,12.5 L10,17.5 L19,7",
        "ic_clear": "M6,6 L18,18 M18,6 L6,18",
        "ic_delete": "M5.5,7.5 L18.5,7.5 L17.4,20 L6.6,20 Z M4,7.5 L20,7.5 M9.5,4.5 L14.5,4.5 M10,11 L10,17 M14,11 L14,17",
        "ic_eraser": "M7.5,19.5 L3.5,15.5 L12.5,6.5 L19.5,13.5 L13.5,19.5 Z M8.5,10.5 L15.5,17.5 M4,21 L20,21",
        "ic_undo": "M8.5,7.5 L15,7.5 A5.5,5.5 0 0 1 15,18.5 L7,18.5 M11.5,4.5 L8,7.5 L11.5,10.5",
        "ic_redo": "M15.5,7.5 L9,7.5 A5.5,5.5 0 0 0 9,18.5 L17,18.5 M12.5,4.5 L16,7.5 L12.5,10.5",
        "bring_forward": "M12,19 L12,6 M6.5,11.5 L12,6 L17.5,11.5",
        "send_backward": "M12,5 L12,18 M6.5,12.5 L12,18 L17.5,12.5",
        "bring_to_front": "M12,17 L12,7 M7,11 L12,6 L17,11 M5,20.5 L19,20.5",
        "send_to_back": "M12,7 L12,17 M7,13 L12,18 L17,13 M5,3.5 L19,3.5",
    }
    for name, d in icons.items():
        icon(name, stroke_path(d), "Original GeommeRE UI icon.")

    icon("ic_palette", "\n".join([
        stroke_path("M12,3.5 A8.5,8.5 0 1 0 12,20.5 A8.5,8.5 0 1 0 12,3.5"),
        fill_path("M8,10.5 m-1.3,0 a1.3,1.3 0 1,0 2.6,0 a1.3,1.3 0 1,0 -2.6,0"),
        fill_path("M12,8.2 m-1.3,0 a1.3,1.3 0 1,0 2.6,0 a1.3,1.3 0 1,0 -2.6,0"),
        fill_path("M15.5,10.8 m-1.3,0 a1.3,1.3 0 1,0 2.6,0 a1.3,1.3 0 1,0 -2.6,0"),
        fill_path("M10,15.2 m-1.3,0 a1.3,1.3 0 1,0 2.6,0 a1.3,1.3 0 1,0 -2.6,0"),
    ]), "Original colour wheel icon.")
    icon("ic_fill", "\n".join([
        stroke_path("M12,3.5 C9,7 6,10 6,13.5 A6,6 0 0 0 18,13.5 C18,10 15,7 12,3.5 Z"),
        stroke_path("M8.5,15 Q10.25,16.4 12,15 T15.5,15"),
    ]), "Original paint drop icon.")
    icon("ic_pick", "\n".join([
        stroke_path("M4,20 L7,19.2 L18,8.2 L15.8,6 L4.8,17 Z"),
        stroke_path("M14.2,4.8 L19.2,9.8"),
    ]), "Original eyedropper icon.")
    icon("ic_camera", "\n".join([
        stroke_path("M3.5,8 L7,8 L9,5 L15,5 L17,8 L20.5,8 L20.5,19 L3.5,19 Z"),
        stroke_path("M12,10.5 A3,3 0 1 0 12,16.5 A3,3 0 1 0 12,10.5"),
    ]), "Original camera icon.")
    icon("ic_ink", "\n".join([
        stroke_path("M4,18 L9,10 L14,14.5 L20,5.5"),
        fill_path("M4,18 m-1.4,0 a1.4,1.4 0 1,0 2.8,0 a1.4,1.4 0 1,0 -2.8,0"),
        fill_path("M9,10 m-1.4,0 a1.4,1.4 0 1,0 2.8,0 a1.4,1.4 0 1,0 -2.8,0"),
        fill_path("M14,14.5 m-1.4,0 a1.4,1.4 0 1,0 2.8,0 a1.4,1.4 0 1,0 -2.8,0"),
        fill_path("M20,5.5 m-1.4,0 a1.4,1.4 0 1,0 2.8,0 a1.4,1.4 0 1,0 -2.8,0"),
    ]), "Original connected point-line icon.")

    # Retired legacy-derived drawables.
    for old in ("ic_chick", "ic_filter_list", "ic_view_module"):
        p = drawable / f"{old}.xml"
        if p.exists():
            p.unlink()

    # Legacy (pre-26) launcher PNGs. Rounded-square and round variants.
    def render_icon(size, round_icon):
        scale = 4
        S = size * scale
        im = Image.new("RGBA", (S, S), (0, 0, 0, 0))
        d = ImageDraw.Draw(im)
        if round_icon:
            d.ellipse((0, 0, S - 1, S - 1), fill=INK_BG)
        else:
            d.rounded_rectangle((0, 0, S - 1, S - 1), radius=round(S * 0.22), fill=INK_BG)
        # Keep the mark vertically/horizontally centred with a little extra
        # optical breathing room for legacy masks.
        k = S / 100.0
        off = S * 0.5 - 54 * k
        pts = [(x * k + off, y * k + off) for x, y in SPIRAL]
        w = max(2, round(STROKE * k))
        d.line(pts, fill=IVORY, width=w, joint="curve")
        r = w / 2
        for px, py in (pts[0], pts[-1]):
            d.ellipse((px - r, py - r, px + r, py + r), fill=IVORY)
        cx, cy = pts[-1]
        rr = NODE * k
        d.ellipse((cx - rr, cy - rr, cx + rr, cy + rr), fill=AMBER)
        return im.resize((size, size), Image.LANCZOS)

    densities = {"mdpi": 48, "hdpi": 72, "xhdpi": 96, "xxhdpi": 144, "xxxhdpi": 192}
    for density, size in densities.items():
        folder = RES / f"mipmap-{density}"
        folder.mkdir(parents=True, exist_ok=True)
        render_icon(size, False).save(folder / "ic_launcher.png")
        render_icon(size, True).save(folder / "ic_launcher_round.png")

    # Preview sheet for review.
    OUT.mkdir(parents=True, exist_ok=True)
    sheet = Image.new("RGB", (900, 300), (243, 239, 230))
    x = 0
    for size, round_icon in ((192, False), (192, True), (96, False), (48, False), (48, True)):
        im = render_icon(size, round_icon)
        sheet.paste(im, (x + 8, (300 - size) // 2), im)
        x += size + 20
    sheet.save(OUT / "brand_icon_preview.png")


if __name__ == "__main__":
    main()
