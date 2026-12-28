#!/usr/bin/env python3
"""Render original GeommeRE tutorial clips and poster frames.

The visual language is intentionally different from the archived app: warm
paper, a dotted lattice, deep-ink linework and terracotta/teal accents drawn
with the same geometric primitives the app itself edits.
"""
import math
import subprocess
from pathlib import Path
from PIL import Image, ImageDraw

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


def dot_grid(d, spacing=56, color=GRID):
    for y in range(56, H - 40, spacing):
        for x in range(56, W - 40, spacing):
            d.ellipse((x - 2, y - 2, x + 2, y + 2), fill=color)


def handle(d, p, active=True, radius=10):
    x, y = p
    if active:
        d.rectangle((x - radius, y - radius, x + radius, y + radius), fill=PAPER, outline=INK, width=3)
    else:
        d.rectangle((x - radius, y - radius, x + radius, y + radius), fill=GRID)


def ring(d, p, color=ACCENT, radius=19, width=4):
    x, y = p
    d.ellipse((x - radius, y - radius, x + radius, y + radius), outline=color, width=width)


def cursor(d, p):
    x, y = p
    d.ellipse((x - 15, y - 15, x + 15, y + 15), fill=ACCENT, outline=PAPER, width=4)


def brand_mark(d, x=1150, y=618, scale=0.55, color=INK, accent=ACCENT):
    pts = [(74, 34), (34, 34), (34, 74), (74, 74), (74, 48), (48, 48)]
    pts = [(x + (px - 54) * scale, y + (py - 54) * scale) for px, py in pts]
    round_line(d, pts, color, 6 * scale)
    cx, cy = pts[-1]
    r = 4.2 * scale
    d.ellipse((cx - r, cy - r, cx + r, cy + r), fill=accent)


def base(d):
    d.rectangle((0, 0, W, H), fill=PAPER)
    dot_grid(d)
    brand_mark(d)


def lerp(a, b, t):
    return a + (b - a) * t


def lerp_pt(a, b, t):
    return (lerp(a[0], b[0], t), lerp(a[1], b[1], t))


def arc_points(cx, cy, rx, ry, start_deg, sweep_deg, steps=48):
    pts = []
    for i in range(steps + 1):
        a = math.radians(start_deg + sweep_deg * i / steps)
        pts.append((cx + rx * math.cos(a), cy + ry * math.sin(a)))
    return pts


def draw_polygon(d, t):
    base(d)
    pts = [(380, 250), (840, 235), (930, 515), (420, 555)]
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
    for i, p in enumerate(pts[:placed]):
        handle(d, p)
    if placed >= 2:
        round_line(d, pts[:placed], INK, 9)
    if placed < 4:
        nxt = pts[placed]
        cur = lerp_pt(pts[placed - 1], nxt, ease(frac))
        round_line(d, [pts[placed - 1], cur], ACCENT, 5)
        cursor(d, cur)
    else:
        cur = lerp_pt(pts[3], pts[0], ease(frac))
        round_line(d, [pts[3], cur], ACCENT, 5)
        cursor(d, cur)


def draw_circle(d, t):
    base(d)
    center = (600, 360)
    radius = 230
    if t < 0.18:
        handle(d, center)
        ring(d, center)
        cursor(d, lerp_pt((700, 360), center, ease(t / 0.18)))
        return
    handle(d, center)
    ring(d, center)
    grow = ease((t - 0.18) / 0.45)
    rim = (center[0] + radius * grow, center[1])
    if grow < 1:
        round_line(d, [center, rim], INK, 7)
        cursor(d, rim)
        return
    rim = (center[0] + radius, center[1])
    d.ellipse((center[0] - radius, center[1] - radius, center[0] + radius, center[1] + radius),
              fill=PALE_TEAL, outline=INK, width=9)
    handle(d, rim)
    round_line(d, [center, rim], INK, 6)
    pulse = 1 + 0.05 * math.sin(t * math.tau * 3)
    ring(d, center, radius=20 * pulse)
    cursor(d, rim)


def draw_zoom(d, t):
    base(d)
    wave = 0.5 - 0.5 * math.cos(t * math.tau)
    spacing = lerp(88, 42, wave)
    for y in range(80, H - 40, int(round(spacing))):
        for x in range(60, W - 40, int(round(spacing))):
            d.ellipse((x - 3, y - 3, x + 3, y + 3), fill=GRID)
    size = lerp(390, 250, wave)
    cx, cy = 640, 340
    square = [(cx - size / 2, cy - size / 2), (cx + size / 2, cy - size / 2),
              (cx + size / 2, cy + size / 2), (cx - size / 2, cy + size / 2)]
    d.polygon(square, fill=PALE_TEAL)
    round_line(d, square + [square[0]], INK, 9)
    for p in square:
        handle(d, p)
    sep = lerp(70, 195, wave)
    for sx in (-1, 1):
        cursor(d, (cx + sx * sep, cy))
    round_line(d, [(cx - sep + 28, cy), (cx - 58, cy)], ACCENT, 4)
    round_line(d, [(cx + sep - 28, cy), (cx + 58, cy)], ACCENT, 4)


def draw_segment(d, t):
    base(d)
    a, b = (380, 420), (900, 420)
    if t < 0.12:
        handle(d, a)
        ring(d, a)
        cursor(d, lerp_pt((520, 300), a, ease(t / 0.12)))
        return
    handle(d, a)
    if t < 0.3:
        handle(d, b)
        cursor(d, lerp_pt(a, b, ease((t - 0.12) / 0.18)))
        return
    handle(d, b)
    pull = ease((t - 0.3) / 0.5)
    cx, cy, r = 640, 420, 260
    arc = arc_points(cx, cy, r, r, 180, 180 * pull)
    if pull >= 0.999:
        d.pieslice((cx - r, cy - r, cx + r, cy + r), 180, 360, fill=PALE_TEAL, outline=INK, width=9)
        round_line(d, [(cx - r, cy), (cx + r, cy)], INK, 9)
    else:
        round_line(d, arc, INK, 9)
    cursor(d, arc[-1] if arc else b)
    if t > 0.85:
        ring(d, b)


def draw_go_back(d, t):
    base(d)
    pts = [(370, 470), (560, 260), (810, 470), (1010, 300)]
    if t < 0.55:
        for p in pts:
            handle(d, p)
        round_line(d, pts, INK, 9)
        cursor(d, pts[-1])
        return
    removed = ease((t - 0.55) / 0.2)
    if removed < 1:
        partial = lerp_pt(pts[3], pts[2], removed)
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
    a, b, c = (340, 440), (650, 440), (1000, 440)
    if t < 0.25:
        handle(d, a)
        round_line(d, [a, lerp_pt(a, b, ease(t / 0.25))], INK, 9)
        handle(d, lerp_pt(a, b, ease(t / 0.25)))
        return
    if t < 0.75:
        handle(d, a)
        cur = lerp_pt(b, c, ease((t - 0.25) / 0.5))
        handle(d, cur)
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
    pts = [(400, 250), (860, 250), (930, 520), (390, 520)]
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
    # A small geometric study on the canvas.
    sun = (520, 290)
    d.ellipse((sun[0] - 105, sun[1] - 105, sun[0] + 105, sun[1] + 105), fill=PALE_ACCENT, outline=INK, width=8)
    hill = [(330, 520), (540, 360), (720, 520)]
    d.polygon(hill, fill=PALE_TEAL)
    round_line(d, hill + [hill[0]], INK, 8)
    river = arc_points(650, 520, 240, 70, 200, 140)
    round_line(d, river, TEAL, 8)
    # Camera shutter button.
    ccx, ccy = 640, 610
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
        # Saved-frame badge in the top-right corner.
        bx, by = 1100, 150
        d.rounded_rectangle((bx - 74, by - 56, bx + 74, by + 56), radius=16, fill=PAPER, outline=INK, width=6)
        d.rectangle((bx - 48, by - 30, bx + 48, by + 30), fill=PALE_TEAL, outline=INK, width=5)
        round_line(d, [(bx - 28, by + 6), (bx - 8, by + 22), (bx + 34, by - 24)], ACCENT, 8)
    return None


DEMOS = {
    "polygon": draw_polygon,
    "circle": draw_circle,
    "zoom": draw_zoom,
    "segment": draw_segment,
    "go_back": draw_go_back,
    "edit_line": draw_edit_line,
    "last_point": draw_last_point,
    "capture_screen": draw_capture,
}
POSTER_T = {
    "polygon": 0.88, "circle": 0.86, "zoom": 0.78, "segment": 0.92,
    "go_back": 0.9, "edit_line": 0.9, "last_point": 0.92, "capture_screen": 0.84,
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
