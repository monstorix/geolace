#!/usr/bin/env python3
"""Generate the original Geolace brand and UI icon assets.

The brand mark is an "orbit G": a nearly closed ivory ring with a warm amber
bar.  It combines the geometry of a compass arc with the soft dot of a point,
and is reused unchanged from the launcher icon to the in-app brand glyph.
"""
from pathlib import Path
from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parent.parent
RES = ROOT / "app" / "src" / "main" / "res"
OUT = ROOT.parent / "analysis" / "frames"

INK_BG_TOP = (28, 49, 66, 255)
INK_BG_BOTTOM = (16, 33, 46, 255)
INK_BG = (23, 42, 58, 255)
IVORY = (244, 241, 232, 255)
AMBER = (255, 181, 71, 255)

# Mark geometry in the 108x108 adaptive viewport.
CX = CY = 54.0
ARC_R = 20.0
MARK_STROKE = 8.5
BIG_ARC = "M69.3,66.9 A20,20 0 1 1 69.3,41.1"
BAR = "M69.3,66.9 L69.3,54 L56,54"
MARK_BOUNDS = (29.7, 29.7, 78.3, 78.3)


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


def circle(x, y, r, color="#FF000000"):
    return fill_path(
        f"M{x},{y} m-{r},0 a{r},{r} 0 1,0 {2 * r},0 a{r},{r} 0 1,0 -{2 * r},0",
        color,
    )


def icon(name, body, comment=None, size=24):
    (RES / "drawable" / f"{name}.xml").write_text(
        vector(size, size, 24, 24, body, comment), encoding="utf-8")


def brand_paths(color, bar_color, width=MARK_STROKE):
    return "\n".join([
        stroke_path(BIG_ARC, color, width),
        stroke_path(BAR, bar_color, width),
    ])


def main():
    drawable = RES / "drawable"
    drawable.mkdir(parents=True, exist_ok=True)

    # Adaptive background: a quiet vertical ink gradient.
    background = '''<?xml version="1.0" encoding="utf-8"?>
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="108dp"
    android:height="108dp"
    android:viewportWidth="108"
    android:viewportHeight="108">
    <path android:pathData="M0,0 L108,0 L108,108 L0,108 Z">
        <aapt:attr xmlns:aapt="http://schemas.android.com/aapt" name="android:fillColor">
            <gradient
                android:startX="0"
                android:startY="0"
                android:endX="108"
                android:endY="108"
                android:type="linear">
                <item android:offset="0.0" android:color="#FF1D3547" />
                <item android:offset="1.0" android:color="#FF10212E" />
            </gradient>
        </aapt:attr>
    </path>
</vector>
'''
    (drawable / "ic_launcher_background.xml").write_text(background, encoding="utf-8")

    # Launcher foreground + monochrome, drawn inside the 66dp safe circle.
    (drawable / "ic_launcher_foreground.xml").write_text(
        vector(108, 108, 108, 108,
               brand_paths("#FFF4F1E8", "#FFFFB547"), "Geolace orbit-G mark."),
        encoding="utf-8")
    (drawable / "ic_launcher_monochrome.xml").write_text(
        vector(108, 108, 108, 108,
               brand_paths("#FFFFFFFF", "#FFFFFFFF"), "Monochrome layer for themed icons."),
        encoding="utf-8")

    # In-app brand mark (single tintable colour).
    (drawable / "ic_brand.xml").write_text(
        vector(24, 24, 108, 108, brand_paths("#FF000000", "#FF000000"),
               "Geolace orbit-G brand mark."),
        encoding="utf-8")

    # Adaptive icon definitions point at the gradient background.
    for name in ("ic_launcher", "ic_launcher_round"):
        p = RES / "mipmap-anydpi-v26" / f"{name}.xml"
        p.write_text(f'''<?xml version="1.0" encoding="utf-8"?>
<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">
    <background android:drawable="@drawable/ic_launcher_background" />
    <foreground android:drawable="@drawable/ic_launcher_foreground" />
    <monochrome android:drawable="@drawable/ic_launcher_monochrome" />
</adaptive-icon>
''', encoding="utf-8")

    # Original stroke-based UI icons (24dp grid, tinted by Compose Icon).
    strokes = {
        "ic_back": "M15,5 L8,12 L15,19",
        "ic_chevron_right": "M9,5 L16,12 L9,19",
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
        "ic_add": "M12,5 L12,19 M5,12 L19,12",
        "ic_edit": "M4.5,19.5 L8,18.8 L19.5,7.3 L16.7,4.5 L5.2,16 Z M14.5,6.7 L17.3,9.5",
        "ic_share": "M17.8,6.2 L6.2,11.8 M6.2,12.2 L17.8,17.8",
        "ic_lock": "M6.5,10.5 L6.5,20 L17.5,20 L17.5,10.5 Z M9,10.5 L9,7.5 A3,3 0 0 1 15,7.5 L15,10.5",
        "ic_line": "M5,19 L19,5",
        "ic_arc": "M4.5,18 A8.5,8.5 0 0 1 19.5,18",
        "ic_curve": "M4,18 C4,8 20,16 20,6",
        "ic_outline": "M5.5,5.5 L18.5,5.5 L18.5,18.5 L5.5,18.5 Z",
        "ic_mirror": "M12,3 L12,7 M12,10 L12,14 M12,17 L12,21 M4,8 L8,12 L4,16 Z M20,8 L16,12 L20,16 Z",
        "ic_save": "M5,4.5 L16,4.5 L19.5,8 L19.5,19.5 L5,19.5 Z M9,4.5 L9,9 L15.5,9 L15.5,4.5 M8.5,19.5 L8.5,13.5 L15.5,13.5 L15.5,19.5",
        "ic_file": "M6,3.5 L14,3.5 L19,8.5 L19,20.5 L6,20.5 Z M14,3.5 L14,8.5 L19,8.5 M9,13 L16,13 M9,16.5 L14.5,16.5",
        "ic_image": "M4,5 L20,5 L20,19 L4,19 Z M4.5,16 L9,11.5 L12.5,15 L15,12.5 L19.5,17",
        "ic_duplicate": "M8.5,8.5 L19.5,8.5 L19.5,19.5 L8.5,19.5 Z M5.5,15.5 L5.5,4.5 L15.5,4.5",
        "ic_copy": "M9,5 L15,5 L15,8.5 L18.5,8.5 L18.5,19 L9,19 Z M5.5,15.5 L5.5,8.5 L9,8.5",
        "ic_cut": "M8.5,8.5 L19,19 M8.5,15.5 L19,5",
        "ic_paste": "M8,5.5 L5.5,5.5 L5.5,20 L18.5,20 L18.5,5.5 L16,5.5 M8.5,6 L8.5,4 L15.5,4 L15.5,6 M8.5,11 L15.5,11 M8.5,15 L15.5,15",
        "ic_chevron_down": "M5,9 L12,16 L19,9",
        "ic_settings": "M12,3.5 L13.4,5.2 L15.6,4.5 L16.5,6.6 L18.7,7.5 L18,9.7 L19.7,11.1 L19.7,12.9 L18,14.3 L18.7,16.5 L16.5,17.4 L15.6,19.5 L13.4,18.8 L12,20.5 L10.6,18.8 L8.4,19.5 L7.5,17.4 L5.3,16.5 L6,14.3 L4.3,12.9 L4.3,11.1 L6,9.7 L5.3,7.5 L7.5,6.6 L8.4,4.5 L10.6,5.2 Z",
        "ic_pause": "M8,5 L8,19 M16,5 L16,19",
        "ic_rotate_left": "M5.5,12 A6.5,6.5 0 1 1 7.3,16.5 M5.5,12 L5.5,6.5 M5.5,12 L11,12",
        "ic_rotate_right": "M18.5,12 A6.5,6.5 0 1 0 16.7,16.5 M18.5,12 L18.5,6.5 M18.5,12 L13,12",
        "ic_flip_horizontal": "M12,3 L12,21 M4,5 L9,5 L4,19 Z M20,5 L15,5 L20,19 Z",
        "ic_flip_vertical": "M3,12 L21,12 M5,4 L5,9 L19,4 Z M5,20 L5,15 L19,20 Z",
        "ic_search": "M10.5,4.5 A6,6 0 1 0 10.5,16.5 A6,6 0 1 0 10.5,4.5 M15,15 L20,20",
        "ic_sort": "M4,6 L14,6 M4,12 L11,12 M4,18 L8,18 M17,5 L17,19 M14,16 L17,19 L20,16",
    }
    for name, d in strokes.items():
        icon(name, stroke_path(d), "Original Geolace UI icon.")

    icon("ic_info", "\n".join([
        stroke_path("M12,3.5 A8.5,8.5 0 1 0 12,20.5 A8.5,8.5 0 1 0 12,3.5"),
        circle(12, 8, 1.25),
        stroke_path("M12,11.5 L12,17.5"),
    ]), "Original information icon.")
    icon("ic_more", "\n".join([
        circle(12, 5.5, 1.6), circle(12, 12, 1.6), circle(12, 18.5, 1.6),
    ]), "Original overflow icon.")
    icon("ic_play", fill_path("M8,5.5 L19,12 L8,18.5 Z"), "Original play icon.")
    icon("ic_stroke", "\n".join([
        stroke_path("M5,7 L19,7", width=1.4),
        stroke_path("M5,12 L19,12", width=2.4),
        stroke_path("M5,17 L19,17", width=3.4),
    ]), "Original line-weight icon.")
    icon("ic_palette", "\n".join([
        stroke_path("M12,3.5 A8.5,8.5 0 1 0 12,20.5 A8.5,8.5 0 1 0 12,3.5"),
        circle(8, 10.5, 1.3),
        circle(12, 8.2, 1.3),
        circle(15.5, 10.8, 1.3),
        circle(10, 15.2, 1.3),
    ]), "Original colour wheel icon.")
    icon("ic_fill", "\n".join([
        stroke_path("M12,3.5 C9,7 6,10 6,13.5 A6,6 0 0 0 18,13.5 C18,10 15,7 12,3.5 Z"),
        stroke_path("M8.5,15 Q10.25,16.4 12,15 T15.5,15"),
    ]), "Original paint drop icon.")
    icon("ic_filled", fill_path(
        "M6,4.5 H18 A1.5,1.5 0 0 1 19.5,6 V18 A1.5,1.5 0 0 1 18,19.5 H6 A1.5,1.5 0 0 1 4.5,18 V6 A1.5,1.5 0 0 1 6,4.5 Z"
    ), "Original filled-shape icon.")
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
        circle(4, 18, 1.4), circle(9, 10, 1.4),
        circle(14, 14.5, 1.4), circle(20, 5.5, 1.4),
    ]), "Original connected point-line icon.")
    icon("ic_line", "\n".join([
        stroke_path("M5,19 L19,5"),
        circle(5, 19, 1.8), circle(19, 5, 1.8),
    ]), "Original line-endpoint icon.")
    icon("ic_arc", "\n".join([
        stroke_path("M4.5,18 A8.5,8.5 0 0 1 19.5,18"),
        circle(4.5, 18, 1.6), circle(19.5, 18, 1.6),
    ]), "Original arc icon.")
    icon("ic_curve", "\n".join([
        stroke_path("M4,18 C4,8 20,16 20,6"),
        circle(4, 18, 1.8), circle(20, 6, 1.8),
    ]), "Original curve icon.")
    icon("ic_share", "\n".join([
        stroke_path("M17.8,6.2 L6.2,11.8 M6.2,12.2 L17.8,17.8"),
        circle(18, 5.5, 2.1), circle(6, 12, 2.1), circle(18, 18.5, 2.1),
    ]), "Original share icon.")
    icon("ic_cut", "\n".join([
        stroke_path("M8.5,8.5 L19,19 M8.5,15.5 L19,5"),
        stroke_path("M5,8 A2.7,2.7 0 1 0 5.01,8 M5,16 A2.7,2.7 0 1 0 5.01,16"),
    ]), "Original cut icon.")
    icon("ic_settings", "\n".join([
        stroke_path("M12,3.5 L13.4,5.2 L15.6,4.5 L16.5,6.6 L18.7,7.5 L18,9.7 L19.7,11.1 L19.7,12.9 L18,14.3 L18.7,16.5 L16.5,17.4 L15.6,19.5 L13.4,18.8 L12,20.5 L10.6,18.8 L8.4,19.5 L7.5,17.4 L5.3,16.5 L6,14.3 L4.3,12.9 L4.3,11.1 L6,9.7 L5.3,7.5 L7.5,6.6 L8.4,4.5 L10.6,5.2 Z"),
        stroke_path("M12,9.5 A2.5,2.5 0 1 0 12,14.5 A2.5,2.5 0 1 0 12,9.5"),
    ]), "Original settings icon.")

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
        # Vertical mask + gradient background.
        mask = Image.new("L", (S, S), 0)
        md = ImageDraw.Draw(mask)
        if round_icon:
            md.ellipse((0, 0, S - 1, S - 1), fill=255)
        else:
            md.rounded_rectangle((0, 0, S - 1, S - 1), radius=round(S * 0.22), fill=255)
        grad = Image.new("RGBA", (S, S))
        gd = ImageDraw.Draw(grad)
        for y in range(S):
            t = y / max(1, S - 1)
            col = tuple(round(INK_BG_TOP[i] * (1 - t) + INK_BG_BOTTOM[i] * t) for i in range(4))
            gd.line([(0, y), (S, y)], fill=col)
        im.paste(grad, (0, 0), mask)
        d = ImageDraw.Draw(im)

        # Scale the 108 viewport mark slightly up for legacy masks.
        k = S / 108.0 * 1.16
        cx = cy = S / 2.0
        r = ARC_R * k
        w = max(2, round(MARK_STROKE * k))
        bbox = (cx - r, cy - r, cx + r, cy + r)
        d.arc(bbox, start=40, end=320, fill=IVORY, width=w)
        for ang in (40, 320):
            import math
            ex = cx + r * math.cos(math.radians(ang))
            ey = cy + r * math.sin(math.radians(ang))
            d.ellipse((ex - w / 2, ey - w / 2, ex + w / 2, ey + w / 2), fill=IVORY)
        # Amber hook connects the lower arc end to the crossbar.
        hook = [(cx + (69.3 - 54) * k, cy + (66.9 - 54) * k),
                (cx + (69.3 - 54) * k, cy),
                (cx + (56 - 54) * k, cy)]
        d.line(hook, fill=AMBER, width=w, joint='curve')
        for px, py in hook:
            d.ellipse((px - w / 2, py - w / 2, px + w / 2, py + w / 2), fill=AMBER)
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
