"""Build the app's adaptive launcher icon from a cut-out car image ("CATALOGUE" lockup, Sport palette).

Usage: python3 tools/icon/make_icon.py <car.png> <out-dir> [--res]
  <car.png>  car cut out of its background (transparent PNG); it is only scaled uniformly, never reshaped
  <out-dir>  receives mipmap-*/ic_launcher_{foreground,background,monochrome}.webp and preview.png
  --res      write straight into app/src/main/res (makes this icon the app icon)

Layout (108 dp canvas = 432 px at xxxhdpi; launchers show the middle 72 dp; the 66 dp safe circle
holds everything important): the word CATALOGUE spans the car's body length, car and word are
centred as one group, slightly above the geometric centre.
"""
import math
import sys
from pathlib import Path

from PIL import Image, ImageDraw, ImageFont

N, C = 432, 216
CAR_W = 236
FONT = "/usr/share/fonts/opentype/inter/InterDisplay-SemiBold.otf"  # SIL Open Font License
TEXT = (244, 242, 236)          # chalk
BG1, BG2 = (32, 35, 40), (12, 13, 15)  # carbon -> asphalt
DENSITIES = {"mdpi": 108, "hdpi": 162, "xhdpi": 216, "xxhdpi": 324, "xxxhdpi": 432}


def background() -> Image.Image:
    img = Image.new("RGB", (N, N))
    px = img.load()
    cx, cy, rmax = N * 0.32, N * 0.22, math.hypot(N, N) * 0.8
    for y in range(N):
        for x in range(N):
            t = min(1.0, math.hypot(x - cx, y - cy) / rmax)
            px[x, y] = tuple(round(a + (b - a) * t) for a, b in zip(BG1, BG2))
    return img


def foreground(car_path: Path) -> Image.Image:
    car_src = Image.open(car_path).convert("RGBA")
    car = car_src.resize((CAR_W, round(car_src.height * CAR_W / car_src.width)), Image.LANCZOS)
    img = Image.new("RGBA", (N, N), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    font = ImageFont.truetype(FONT, 29)
    hb = font.getbbox("H")
    cap = hb[3] - hb[1]
    gap = 16
    top = C - (car.height + gap + cap) / 2 - 6
    img.alpha_composite(car, (C - CAR_W // 2, round(top)))
    # Track the word so it spans the car's body length (84% of the image width, without spoiler/shadow).
    word, width = "CATALOGUE", round(CAR_W * 0.84)
    widths = [d.textlength(ch, font=font) for ch in word]
    spacing = max(1.0, (width - sum(widths)) / (len(word) - 1))
    x, y = C - width / 2, top + car.height + gap - hb[1]
    for ch, w in zip(word, widths):
        d.text((x, y), ch, font=font, fill=TEXT + (255,))
        x += w + spacing
    return img


def monochrome(fg: Image.Image) -> Image.Image:
    """Single-colour silhouette for Android 13 themed icons (the system tints it)."""
    out = Image.new("RGBA", fg.size, (255, 255, 255, 0))
    out.putalpha(fg.getchannel("A"))
    return out


def main() -> None:
    car, out = Path(sys.argv[1]), Path(sys.argv[2])
    fg, bg = foreground(car), background()
    mono = monochrome(fg)
    for density, size in DENSITIES.items():
        d = out / f"mipmap-{density}"
        d.mkdir(parents=True, exist_ok=True)
        fg.resize((size, size), Image.LANCZOS).save(d / "ic_launcher_foreground.webp", "WEBP", lossless=True)
        bg.resize((size, size), Image.LANCZOS).save(d / "ic_launcher_background.webp", "WEBP", quality=92)
        mono.resize((size, size), Image.LANCZOS).save(d / "ic_launcher_monochrome.webp", "WEBP", lossless=True)
    if "--res" not in sys.argv:
        # Preview as a launcher shows it: middle 72 dp, rounded mask, 512 px.
        full = bg.convert("RGBA")
        full.alpha_composite(fg)
        crop = full.crop((72, 72, 360, 360)).resize((512, 512), Image.LANCZOS)
        mask = Image.new("L", (512, 512), 0)
        ImageDraw.Draw(mask).rounded_rectangle((0, 0, 511, 511), radius=164, fill=255)
        crop.putalpha(mask)
        crop.save(out / "preview.png")
    print("wrote", out)


if __name__ == "__main__":
    main()
