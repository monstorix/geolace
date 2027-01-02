#!/usr/bin/env python3
"""Record the bundled Geolace tutorial clips from the real Compose UI.

The clips are captured under Robolectric from the production MainActivity in a
reproducible 800x450dp landscape viewport (1600x900 frames at 24 fps). Each test
drives real taps, drags, pinch gestures, panels and dialogs through the app's
actual controls, and a touch indicator is composited over the captured frame.
No physical-device screenshots are used.

Pipeline:
1. Run app/src/test/.../tutorial/TutorialRecorderTest with
   GEOLACE_RECORD_TUTORIALS=1 to emit JPEG frames into build/tutorial-frames/.
2. Encode each clip with ffmpeg to a silent 1280x720 H.264 MP4 in res/raw/ and
   write the final clean frame as the 16:9 poster in res/drawable-nodpi/.

Requirements: JDK 17 (for Gradle/Robolectric), Android SDK, Pillow, ffmpeg.
"""
import argparse
import os
import shutil
import subprocess
from pathlib import Path

from PIL import Image

ROOT = Path(__file__).resolve().parent.parent
RES = ROOT / "app" / "src" / "main" / "res"
W, H = 1280, 720
FPS = 24
FRAMES_DIR = ROOT / "build" / "tutorial-frames"
RECORDER_TEST = "io.github.monstorix.geolace.tutorial.TutorialRecorderTest"
CLIPS = [
    "polygon",
    "circle",
    "segment",
    "zoom",
    "go_back",
    "edit_line",
    "last_point",
    "ink_stroke",
    "mirror",
    "thickness",
    "capture_screen",
]


def record_frames(frames_dir: Path) -> None:
    if frames_dir.exists():
        shutil.rmtree(frames_dir)
    frames_dir.mkdir(parents=True, exist_ok=True)
    env = os.environ.copy()
    env["GEOLACE_RECORD_TUTORIALS"] = "1"
    env["GEOLACE_TUTORIAL_OUT"] = str(frames_dir)
    cmd = [
        str(ROOT / "gradlew"),
        ":app:testDebugUnitTest",
        "--tests",
        RECORDER_TEST,
    ]
    print("Recording real UI frames via Robolectric...")
    result = subprocess.run(cmd, cwd=ROOT, env=env)
    if result.returncode != 0:
        raise SystemExit(f"Robolectric tutorial recorder failed ({result.returncode})")


def encode_clip(name: str, frames_dir: Path) -> None:
    clip_dir = frames_dir / name
    frames = sorted(clip_dir.glob("frame_*.jpg"))
    if not frames:
        raise SystemExit(f"No frames recorded for {name} in {clip_dir}")
    raw = RES / "raw"
    nodpi = RES / "drawable-nodpi"
    raw.mkdir(parents=True, exist_ok=True)
    nodpi.mkdir(parents=True, exist_ok=True)
    out = raw / f"{name}.mp4"
    cmd = [
        "ffmpeg", "-y", "-loglevel", "error",
        "-framerate", str(FPS), "-start_number", "0",
        "-i", str(clip_dir / "frame_%04d.jpg"),
        "-vf", f"scale={W}:{H}:flags=lanczos",
        "-an",
        "-c:v", "libx264", "-preset", "medium", "-crf", "23",
        "-pix_fmt", "yuv420p", "-movflags", "+faststart",
        str(out),
    ]
    result = subprocess.run(cmd)
    if result.returncode != 0:
        raise SystemExit(f"ffmpeg failed for {name}")

    with Image.open(frames[-1]) as last:
        poster = last.convert("RGB").resize((W, H), Image.Resampling.LANCZOS)
    poster.save(nodpi / f"tutorial_{name}.jpg", quality=88, optimize=True)
    seconds = len(frames) / FPS
    print(f"{name}: {len(frames)} frames ({seconds:.2f}s), {out.stat().st_size} bytes")


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument(
        "--encode-only",
        action="store_true",
        help="Reuse frames already present in --frames-dir instead of running Robolectric",
    )
    parser.add_argument(
        "--frames-dir",
        type=Path,
        default=FRAMES_DIR,
        help=f"Directory for intermediate JPEG frames (default: {FRAMES_DIR})",
    )
    args = parser.parse_args()
    frames_dir = args.frames_dir.resolve()
    if not args.encode_only:
        record_frames(frames_dir)
    for name in CLIPS:
        encode_clip(name, frames_dir)


if __name__ == "__main__":
    main()
