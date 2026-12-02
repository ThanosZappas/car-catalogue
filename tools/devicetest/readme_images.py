"""Turn the raw phone captures from ReadmeScreenshots into README images.

Usage: python3 tools/devicetest/readme_images.py <raw-dir> <out-dir>

Crops the bands behind the status bar and the navigation bar, scales to 540 px wide and rounds the
corners; saved as WebP.
"""
import sys
from pathlib import Path

from PIL import Image, ImageDraw

WIDTH = 540
RADIUS = 30


def main() -> None:
    raw, out = Path(sys.argv[1]), Path(sys.argv[2])
    out.mkdir(parents=True, exist_ok=True)
    insets = dict(line.split("=") for line in (raw / "insets.txt").read_text().split())
    top = int(insets["status_bar_px"])
    bottom = int(insets.get("navigation_bar_px", 0))
    for png in sorted(raw.glob("*.png")):
        img = Image.open(png).convert("RGB")
        img = img.crop((0, top, img.width, img.height - bottom))
        img = img.resize((WIDTH, round(img.height * WIDTH / img.width)), Image.LANCZOS)
        mask = Image.new("L", img.size, 0)
        ImageDraw.Draw(mask).rounded_rectangle((0, 0, img.width - 1, img.height - 1), radius=RADIUS, fill=255)
        img = img.convert("RGBA")
        img.putalpha(mask)
        target = out / (png.stem + ".webp")
        img.save(target, "WEBP", quality=88, method=6)
        print(f"{target}  {img.width}x{img.height}  {target.stat().st_size // 1024} KB")


if __name__ == "__main__":
    main()
