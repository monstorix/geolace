#!/usr/bin/env python3
"""Render original GeommeRE tutorial clips and poster frames.

Every control point, handle and cursor in these clips sits on the same dotted
lattice the app draws: the grid is anchored at the screen centre with a 48px
base step and the zoom clip scales that same lattice together with its shape.
"""
import math
import subprocess
from pathlib import Path
from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parent.parent
RES = ROOT / "app" / "src" / "main" / "res"
W, H = 1280, 720
FPS = 24
SECONDS = 3
FRAMES = FPS * SECONDS

PAPER = (243, 239, 230)
GRID = (205, 197, 183)
INK = (33, 46, 58)
ACCENT = (224, 128, 78)
TEAL = (45, 124, 118)
PALE_TEAL = (213, 229, 226)
PALE_ACCENT = (245, 222, 205)
WHITE = (250, 248, 243)
AXIS = (176, 166, 150)
SLIDER_TRACK = (92, 112, 128)

CENTER = (640.0, 352.0)
STEP = 48.0


def ease(t):
    t = max(0.0, min(1.0, t))
    return t * t * (3 - 2 * t)


def round_line(d, pts, color, width):
    if len(pts) < 2:
        return
    width = max(1, int(round(width)))
    d.line(pts, fill=color, width=width, joint="curve")
    r = width / 2
    for px, py in (pts[0], pts[-1]):
        d.ellipse((px - r, py - r, px + r, py + r), fill=color)


def grid_points(spacing, limit=32):
    """Lattice points anchored at CENTER, clipped to the drawing margins."""
    points = []
    for k in range(-limit, limit + 1):
        x = CENTER[0] + k * spacing
        if x < 40 or x > W - 40:
            continue
        for m in range(-limit, limit + 1):
            y = CENTER[1] + m * spacing
            if y < 40 or y > H - 40:
                continue
            points.append((x, y, k, m))
    return points


def dot_grid(d, spacing=STEP, color=GRID):
    for x, y, k, m in grid_points(spacing):
        r = 4.0 if k % 4 == 0 and m % 4 == 0 else 2.8
        d.ellipse((x - r, y - r, x + r, y + r), fill=color)


def snap(p, spacing=STEP):
    return (
        CENTER[0] + round((p[0] - CENTER[0]) / spacing) * spacing,
        CENTER[1] + round((p[1] - CENTER[1]) / spacing) * spacing,
    )


def move(a, b, t, spacing=STEP):
    t = ease(t)
    return snap((a[0] + (b[0] - a[0]) * t, a[1] + (b[1] - a[1]) * t), spacing)


def handle(d, p, active=True, radius=10):
    x, y = p
    if active:
        d.rectangle((x - radius, y - radius, x + radius, y + radius), fill=PAPER, outline=INK, width=3)
    else:
        d.rectangle((x - radius, y - radius, x + radius, y + radius), fill=GRID)


def ring(d, p, color=ACCENT, radius=19, width=4):
    x, y = p
    d.ellipse((x - radius, y - radius, x + radius, y + radius), outline=color, width=width)


def cursor(d, p, spacing=STEP):
    x, y = snap(p, spacing)
    d.ellipse((x - 15, y - 15, x + 15, y + 15), fill=ACCENT, outline=PAPER, width=4)


def brand_mark(d, x=1184, y=684, scale=0.5, color=INK, accent=ACCENT):
    # The same orbit-G mark the launcher and in-app brand glyph use:
    # a compass arc with a two-axis hook in the app's accent colour.
    r = 20.0 * scale
    stroke = max(2, round(8.5 * scale))
    d.arc((x - r, y - r, x + r, y + r), start=40, end=320, fill=color, width=stroke)
    for angle in (40, 320):
        a = math.radians(angle)
        px = x + r * math.cos(a)
        py = y + r * math.sin(a)
        cap = stroke / 2
        d.ellipse((px - cap, py - cap, px + cap, py + cap), fill=color)
    start = (
        x + r * math.cos(math.radians(40)),
        y + r * math.sin(math.radians(40)),
    )
    hook = [start, (start[0], y), (x + (56 - 54) * scale, y)]
    round_line(d, hook, accent, stroke)


def base(d, spacing=STEP):
    d.rectangle((0, 0, W, H), fill=PAPER)
    dot_grid(d, spacing)
    brand_mark(d)


def arc_points(cx, cy, rx, ry, start_deg, sweep_deg, steps=48):
    pts = []
    for i in range(steps + 1):
        a = math.radians(start_deg + sweep_deg * i / steps)
        pts.append((cx + rx * math.cos(a), cy + ry * math.sin(a)))
    return pts


def draw_polygon(d, t):
    base(d)
    pts = [(352, 160), (832, 160), (928, 496), (400, 496)]
    stage = min(t, 0.999) * 5
    placed = min(4, int(stage) + 1)
    frac = stage - int(stage)
    if stage >= 4:
        d.polygon(pts, fill=PALE_TEAL)
        round_line(d, pts + [pts[0]], INK, 9)
        for p in pts:
            handle(d, p)
        ring(d, pts[0])
        cursor(d, pts[0])
        return
    for p in pts[:placed]:
        handle(d, p)
    if placed >= 2:
        round_line(d, pts[:placed], INK, 9)
    if placed < 4:
        cur = move(pts[placed - 1], pts[placed], frac)
        round_line(d, [pts[placed - 1], cur], ACCENT, 5)
        cursor(d, cur)
    else:
        cur = move(pts[3], pts[0], frac)
        round_line(d, [pts[3], cur], ACCENT, 5)
        cursor(d, cur)


def draw_circle(d, t):
    base(d)
    center = (640, 352)
    if t < 0.18:
        handle(d, center)
        ring(d, center)
        cursor(d, move((832, 352), center, t / 0.18))
        return
    handle(d, center)
    ring(d, center)
    grow = ease((t - 0.18) / 0.45)
    steps = max(1, min(5, int(round(5 * grow))))
    rim = (center[0] + steps * 48, center[1])
    if steps < 5:
        round_line(d, [center, rim], INK, 7)
        handle(d, rim, active=False)
        cursor(d, rim)
        return
    rim = (center[0] + 5 * 48, center[1])
    d.ellipse((center[0] - 240, center[1] - 240, center[0] + 240, center[1] + 240),
              fill=PALE_TEAL, outline=INK, width=9)
    handle(d, rim)
    round_line(d, [center, rim], INK, 6)
    pulse = 1 + 0.05 * math.sin(t * math.tau * 3)
    ring(d, center, radius=20 * pulse)
    cursor(d, rim)


def draw_zoom(d, t):
    wave = 0.5 - 0.5 * math.cos(t * math.tau)
    spacing = 32.0 + 48.0 * wave
    base(d, spacing)
    half = 3 * spacing
    cx, cy = CENTER
    square = [
        (cx - half, cy - half), (cx + half, cy - half),
        (cx + half, cy + half), (cx - half, cy + half),
    ]
    d.polygon(square, fill=PALE_TEAL)
    round_line(d, square + [square[0]], INK, 9)
    for p in square:
        handle(d, p)
    sep = 5 * spacing
    for sx in (-1, 1):
        cursor(d, (cx + sx * sep, cy), spacing)
    round_line(d, [(cx - sep + 28, cy), (cx - 3 * spacing - 20, cy)], ACCENT, 4)
    round_line(d, [(cx + sep - 28, cy), (cx + 3 * spacing + 20, cy)], ACCENT, 4)


def quad_points(a, control, b, steps=24):
    pts = []
    for i in range(steps + 1):
        t = i / steps
        u = 1 - t
        pts.append((
            u * u * a[0] + 2 * t * u * control[0] + t * t * b[0],
            u * u * a[1] + 2 * t * u * control[1] + t * t * b[1],
        ))
    return pts


def dashed_line(d, a, b, color=AXIS, width=3, dash=16, gap=12):
    dx = b[0] - a[0]
    dy = b[1] - a[1]
    length = math.hypot(dx, dy)
    if length <= 0:
        return
    ux = dx / length
    uy = dy / length
    pos = 0.0
    while pos < length:
        end = min(length, pos + dash)
        d.line(
            [(a[0] + ux * pos, a[1] + uy * pos), (a[0] + ux * end, a[1] + uy * end)],
            fill=color,
            width=width,
        )
        pos += dash + gap


def tutorial_font(size, bold=True):
    candidates = [
        "/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf" if bold else
        "/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf",
        "/usr/share/fonts/TTF/DejaVuSans-Bold.ttf" if bold else
        "/usr/share/fonts/TTF/DejaVuSans.ttf",
    ]
    for path in candidates:
        try:
            return ImageFont.truetype(path, size)
        except OSError:
            pass
    return ImageFont.load_default()


def center_text(d, xy, text, font, fill):
    box = d.textbbox((0, 0), text, font=font)
    w = box[2] - box[0]
    h = box[3] - box[1]
    d.text((xy[0] - w / 2 - box[0], xy[1] - h / 2 - box[1]), text, font=font, fill=fill)


def type_strip(d, active):
    """Language-neutral Line / Arc / Curve icons, mirroring the in-app chips."""
    x0, y0, x1, y1 = 500, 596, 780, 668
    d.rounded_rectangle((x0, y0, x1, y1), radius=36, fill=INK)
    centers = [546, 640, 734]
    for index, cx in enumerate(centers):
        cy = 632
        if index == active:
            d.rounded_rectangle((cx - 36, y0 + 8, cx + 36, y1 - 8), radius=26, fill=(64, 88, 108))
            color = ACCENT
        else:
            color = PAPER
        if index == 0:
            round_line(d, [(cx - 14, cy + 6), (cx + 14, cy - 6)], color, 4)
        elif index == 1:
            d.arc((cx - 15, cy - 14, cx + 15, cy + 14), start=200, end=340, fill=color, width=4)
        else:
            round_line(
                d,
                [(cx - 14, cy + 7), (cx - 6, cy - 8), (cx + 3, cy + 2), (cx + 14, cy - 8)],
                color,
                4,
            )


def draw_ink_stroke(d, t):
    base(d)
    p0, p1, p2, p3 = (400, 448), (592, 448), (784, 304), (976, 304)
    control = (880, 208)
    segments = [
        [(p0[0] + (p1[0] - p0[0]) * i / 20, p0[1] + (p1[1] - p0[1]) * i / 20) for i in range(21)],
        quad_points(p1, (592, 304), p2),
        quad_points(p2, control, p3),
    ]
    if t < 0.10:
        type_strip(d, 0)
        handle(d, p0)
        ring(d, p0)
        cursor(d, move((640, 544), p0, t / 0.10))
        return
    progress = min(1.0, (t - 0.10) / 0.86)
    stage = progress * 3
    active = min(2, int(stage))
    frac = stage - active
    type_strip(d, active)
    for index in range(3):
        if index < active:
            round_line(d, segments[index], INK, 9)
        elif index == active:
            count = max(2, int(round(frac * 20)) + 1)
            round_line(d, segments[index][:count], INK, 9)
            current = segments[index][min(len(segments[index]) - 1, count - 1)]
            cursor(d, current)
    placed = [p0]
    if progress >= 1 / 3:
        placed.append(p1)
    if progress >= 2 / 3:
        placed.append(p2)
    if progress >= 1:
        placed.append(p3)
    for point in placed:
        handle(d, point)
    if active == 1:
        round_line(d, [p1, (592, 304)], AXIS, 2)
        round_line(d, [(592, 304), p2], AXIS, 2)
        handle(d, (592, 304), active=False, radius=7)
    if active == 2:
        round_line(d, [p2, control], AXIS, 2)
        round_line(d, [control, p3], AXIS, 2)
        handle(d, control, active=False, radius=7)
    if progress >= 1.0:
        ring(d, p3)


def draw_mirror(d, t):
    base(d)
    dashed_line(d, (640, 72), (640, 648), AXIS, 3, 16, 12)
    axis_x = CENTER[0]
    right = [(784, 208), (1024, 304), (880, 496), (688, 400)]
    left = [(2 * axis_x - x, y) for x, y in right]
    stage = min(t, 0.999) * 5
    if stage < 4:
        placed = min(4, int(stage) + 1)
        frac = stage - int(stage)
        for prefix in (right, left):
            for point in prefix[:placed]:
                handle(d, point)
            if placed >= 2:
                round_line(d, prefix[:placed], INK, 8)
            if placed < 4:
                cur = move(prefix[placed - 1], prefix[placed], frac)
                round_line(d, [prefix[placed - 1], cur], ACCENT, 5)
        cur = move(right[placed - 1] if placed < 4 else right[3],
                   right[placed] if placed < 4 else right[0], frac)
        cursor(d, cur)
        return
    for points in (right, left):
        d.polygon(points, fill=PALE_TEAL)
        round_line(d, points + [points[0]], INK, 8)
        for point in points:
            handle(d, point)
    ring(d, right[0])
    ring(d, left[0])
    cursor(d, right[0])


def thickness_value(t):
    if t < 0.16:
        return 15.0
    if t < 0.30:
        return 15.0 + 5.0 * ease((t - 0.16) / 0.14)
    if t < 0.42:
        return 20.0
    if t < 0.56:
        return 20.0 + ease((t - 0.42) / 0.14)
    if t < 0.64:
        return 21.0
    if t < 0.80:
        return 21.0 + 5.0 * ease((t - 0.64) / 0.16)
    return 26.0


def draw_thickness(d, t):
    base(d)
    value = thickness_value(t)
    px_width = max(6.0, value * 2.4)
    left, right = (352, 352), (928, 352)
    round_line(d, [left, right], INK, px_width)
    handle(d, left)
    handle(d, right)
    ring(d, right)
    cursor(d, right)

    x0, y0, x1, y1 = 352, 570, 928, 676
    d.rounded_rectangle((x0, y0, x1, y1), radius=30, fill=INK)
    buttons = [
        ("-5", 372, 436, 0.16),
        ("-1", 444, 508, 9.0),
        ("+1", 772, 836, 0.42),
        ("+5", 844, 908, 0.64),
    ]
    font = tutorial_font(22)
    value_font = tutorial_font(34)
    for label, bx0, bx1, press_start in buttons:
        if press_start < 2.0:
            pressed = press_start <= t < press_start + 0.18
        else:
            pressed = False
        fill = ACCENT if pressed else SLIDER_TRACK
        text_color = INK if pressed else PAPER
        d.rounded_rectangle((bx0, 588, bx1, 628), radius=12, fill=fill)
        center_text(d, ((bx0 + bx1) / 2, 608), label, font, text_color)
    center_text(d, (640, 608), str(int(round(value))), value_font, PAPER)

    sx0, sx1 = 392, 888
    sy = 650
    round_line(d, [(sx0, sy), (sx1, sy)], SLIDER_TRACK, 6)
    knob_x = sx0 + (sx1 - sx0) * (value - 1.0) / 99.0
    round_line(d, [(sx0, sy), (knob_x, sy)], ACCENT, 6)
    d.ellipse((knob_x - 12, sy - 12, knob_x + 12, sy + 12), fill=PAPER, outline=INK, width=3)


def draw_segment(d, t):
    base(d)
    a = (400, 400)
    b = (880, 400)
    if t < 0.12:
        handle(d, a)
        ring(d, a)
        cursor(d, move((592, 256), a, t / 0.12))
        return
    handle(d, a)
    if t < 0.3:
        handle(d, b, active=False)
        cursor(d, move(a, b, (t - 0.12) / 0.18))
        return
    handle(d, b)
    pull = ease((t - 0.3) / 0.5)
    cx, cy, r = 640, 400, 240
    if pull >= 0.999:
        d.pieslice((cx - r, cy - r, cx + r, cy + r), 180, 360, fill=PALE_TEAL, outline=INK, width=9)
        round_line(d, [(cx - r, cy), (cx + r, cy)], INK, 9)
    else:
        arc = arc_points(cx, cy, r, r, 180, 180 * pull)
        round_line(d, arc, INK, 9)
    cursor(d, b)
    if t > 0.85:
        ring(d, b)


def draw_go_back(d, t):
    base(d)
    pts = [(400, 208), (640, 400), (880, 208), (1024, 304)]
    if t < 0.55:
        for p in pts:
            handle(d, p)
        round_line(d, pts, INK, 9)
        cursor(d, pts[-1])
        return
    if t < 0.75:
        partial = move(pts[3], pts[2], (t - 0.55) / 0.2)
        round_line(d, pts[:3] + [partial], INK, 9)
        cursor(d, partial)
        return
    for p in pts[:3]:
        handle(d, p)
    round_line(d, pts[:3], INK, 9)
    ring(d, pts[2])
    cursor(d, pts[2])
    if t > 0.8:
        ring(d, pts[2], radius=30 + 8 * math.sin((t - 0.8) * math.tau * 4))


def draw_edit_line(d, t):
    base(d)
    a, b, c = (400, 400), (640, 400), (880, 400)
    if t < 0.25:
        cur = move(a, b, t / 0.25)
        handle(d, a)
        round_line(d, [a, cur], INK, 9)
        handle(d, cur, active=False)
        return
    if t < 0.75:
        cur = move(b, c, (t - 0.25) / 0.5)
        handle(d, a)
        handle(d, cur, active=False)
        round_line(d, [a, cur], INK, 9)
        cursor(d, cur)
        return
    handle(d, a)
    handle(d, c)
    round_line(d, [a, c], INK, 9)
    ring(d, c)
    cursor(d, c)


def draw_last_point(d, t):
    base(d)
    pts = [(400, 208), (832, 208), (832, 496), (400, 496)]
    if t < 0.55:
        for p in pts:
            handle(d, p)
        round_line(d, pts, INK, 9)
        cursor(d, pts[-1])
        return
    if t < 0.72:
        for p in pts:
            handle(d, p)
        round_line(d, pts, INK, 9)
        ring(d, pts[-1], radius=26)
        cursor(d, pts[-1])
        return
    d.polygon(pts, fill=PALE_TEAL)
    round_line(d, pts + [pts[0]], INK, 9)
    for p in pts:
        handle(d, p)
    ring(d, pts[0])
    cursor(d, pts[-1])


def draw_capture(d, t):
    base(d)
    # A small geometric study with every drawn point on the lattice.
    sun = (592, 304)
    d.ellipse((sun[0] - 96, sun[1] - 96, sun[0] + 96, sun[1] + 96),
              fill=PALE_ACCENT, outline=INK, width=8)
    handle(d, sun)
    hill = [(352, 496), (592, 304), (784, 496)]
    d.polygon(hill, fill=PALE_TEAL)
    round_line(d, hill + [hill[0]], INK, 8)
    river = [(496, 448), (592, 496), (688, 448), (784, 496)]
    for p in river:
        handle(d, p, active=False, radius=8)
    round_line(d, river, TEAL, 8)
    # Camera shutter button.
    ccx, ccy = 640, 616
    d.rounded_rectangle((ccx - 54, ccy - 38, ccx + 54, ccy + 38), radius=20, fill=INK)
    d.rounded_rectangle((ccx - 25, ccy - 50, ccx + 8, ccy - 34), radius=6, fill=INK)
    d.ellipse((ccx - 20, ccy - 20, ccx + 20, ccy + 20), outline=PAPER, width=6)
    d.ellipse((ccx + 26, ccy - 24, ccx + 38, ccy - 12), fill=ACCENT)
    pulse = 1 + 0.08 * math.sin(t * math.tau * 4)
    ring(d, (ccx, ccy), color=ACCENT, radius=64 * pulse, width=5)
    if 0.5 <= t < 0.68:
        alpha = math.sin((t - 0.5) / 0.18 * math.pi)
        frame = Image.new("RGB", (W, H), (255, 255, 255))
        return Image.blend(Image.new("RGB", (W, H), PAPER), frame, 0.45 * alpha)
    if t >= 0.68:
        bx, by = 1100, 150
        d.rounded_rectangle((bx - 74, by - 56, bx + 74, by + 56), radius=16, fill=PAPER, outline=INK, width=6)
        d.rectangle((bx - 48, by - 30, bx + 48, by + 30), fill=PALE_TEAL, outline=INK, width=5)
        round_line(d, [(bx - 28, by + 6), (bx - 8, by + 22), (bx + 34, by - 24)], ACCENT, 8)
    return None


DEMOS = {
    "polygon": draw_polygon,
    "circle": draw_circle,
    "zoom": draw_zoom,
    "ink_stroke": draw_ink_stroke,
    "mirror": draw_mirror,
    "thickness": draw_thickness,
    "segment": draw_segment,
    "go_back": draw_go_back,
    "edit_line": draw_edit_line,
    "last_point": draw_last_point,
    "capture_screen": draw_capture,
}
POSTER_T = {
    "polygon": 0.88, "circle": 0.86, "zoom": 0.78, "segment": 0.92,
    "go_back": 0.9, "edit_line": 0.9, "last_point": 0.92, "capture_screen": 0.84,
    "ink_stroke": 0.93, "mirror": 0.92, "thickness": 0.88,
}


def render_frame(name, t):
    im = Image.new("RGB", (W, H), PAPER)
    d = ImageDraw.Draw(im)
    overlay = DEMOS[name](d, t)
    if overlay is not None:
        im = overlay
    return im


def main():
    raw = RES / "raw"
    nodpi = RES / "drawable-nodpi"
    raw.mkdir(parents=True, exist_ok=True)
    nodpi.mkdir(parents=True, exist_ok=True)
    for name in DEMOS:
        out = raw / f"{name}.mp4"
        cmd = [
            "ffmpeg", "-y", "-loglevel", "error", "-f", "rawvideo", "-pix_fmt", "rgb24",
            "-s", f"{W}x{H}", "-r", str(FPS), "-i", "-", "-an",
            "-c:v", "libx264", "-preset", "medium", "-crf", "24",
            "-pix_fmt", "yuv420p", "-movflags", "+faststart", str(out),
        ]
        proc = subprocess.Popen(cmd, stdin=subprocess.PIPE, stderr=subprocess.PIPE)
        for i in range(FRAMES):
            t = i / FRAMES
            proc.stdin.write(render_frame(name, t).tobytes())
        proc.stdin.close()
        err = proc.stderr.read().decode()
        code = proc.wait()
        if code != 0:
            raise SystemExit(f"ffmpeg failed for {name}: {err}")
        poster = render_frame(name, POSTER_T[name])
        poster.save(nodpi / f"tutorial_{name}.jpg", quality=88, optimize=True)
        print(f"{name}: {out.stat().st_size} bytes")


if __name__ == "__main__":
    main()
