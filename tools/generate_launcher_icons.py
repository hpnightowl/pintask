#!/usr/bin/env python3
"""Generate pintask launcher icons from the logo artwork.

    python3 tools/generate_launcher_icons.py [SOURCE] [--res DIR] [--store-icon PATH]

SOURCE defaults to docs/brand/logo.png. Requires Pillow, numpy and cwebp (libwebp-tools).

Only the colour foreground and the legacy raster icons are generated here. The themed-icon
(monochrome) layer is a vector — res/drawable/ic_launcher_monochrome.xml — because the system
recolours it against a solid backdrop, where a downscaled outline reads as almost nothing.
"""
import argparse
import pathlib
import subprocess

import numpy as np
from PIL import Image, ImageDraw

REPO = pathlib.Path(__file__).resolve().parent.parent

BG = np.array([0x0A, 0x13, 0x1C], np.float32)   # logo backdrop
FG = np.array([0x58, 0x50, 0x96], np.float32)   # logo stroke, as drawn
# The mark is re-inked lighter for the icon only: #585096 on the logo backdrop is ~2.5:1,
# which reads as a faint outline at 48dp. Same hue, same backdrop, legible contrast.
INK = np.array([0xB7, 0xA9, 0xF0], np.uint8)
MARK_ROWS = (231, 598)                          # excludes the "pintask" wordmark

# Density buckets: (dir suffix, legacy icon px, adaptive layer px @108dp)
BUCKETS = [("mdpi", 48, 108), ("hdpi", 72, 162), ("xhdpi", 96, 216),
           ("xxhdpi", 144, 324), ("xxxhdpi", 192, 432)]

# Adaptive icons reserve the outer ~25%: only the middle 66 of 108dp is guaranteed visible.
SAFE_FRACTION = 0.62
LEGACY_FRACTION = 0.80


def extract_mark(src: pathlib.Path) -> Image.Image:
    """Un-composite the flat artwork against its known backdrop into clean RGBA."""
    rgb = np.asarray(Image.open(src).convert("RGB")).astype(np.float32)
    rgb = rgb[MARK_ROWS[0]:MARK_ROWS[1]]

    # Project each pixel onto the BG->FG axis; that projection is its coverage.
    axis = FG - BG
    alpha = ((rgb - BG) @ axis) / (axis @ axis)
    alpha = np.clip(alpha, 0.0, 1.0)

    # The artwork is a JPEG-ish gradient, not flat, so the backdrop projects to a small
    # non-zero coverage. Without this floor the mark's bbox spans the whole canvas.
    alpha[alpha < 0.08] = 0.0
    alpha = np.clip((alpha - 0.08) / 0.92, 0.0, 1.0)

    out = np.zeros(rgb.shape[:2] + (4,), np.uint8)
    out[..., 0], out[..., 1], out[..., 2] = INK
    out[..., 3] = (alpha * 255).round().astype(np.uint8)
    img = Image.fromarray(out, "RGBA")
    return img.crop(img.getbbox())


def ink_radius(mark: Image.Image) -> float:
    """Radius of the smallest circle centred on the mark that contains all its ink.

    Scaling by the bounding box would under-size a wide mark like this one, and would
    still let the pin head and the tail of the check escape a circular launcher mask,
    which is the only shape the adaptive safe zone actually guarantees.
    """
    alpha = np.asarray(mark.getchannel("A"))
    ys, xs = np.nonzero(alpha > 128)
    cx, cy = mark.width / 2.0, mark.height / 2.0
    return float(np.hypot(xs - cx, ys - cy).max())


def fit(mark: Image.Image, canvas: int, fraction: float, by_circle: bool = False) -> Image.Image:
    """Centre the mark on a transparent square, scaled to `fraction` of the canvas."""
    target = canvas * fraction
    if by_circle:
        scale = (target / 2.0) / ink_radius(mark)
    else:
        scale = min(target / mark.width, target / mark.height)
    w, h = max(1, round(mark.width * scale)), max(1, round(mark.height * scale))
    layer = Image.new("RGBA", (canvas, canvas), (0, 0, 0, 0))
    layer.paste(mark.resize((w, h), Image.LANCZOS), ((canvas - w) // 2, (canvas - h) // 2))
    return layer


def on_background(layer: Image.Image, round_icon: bool) -> Image.Image:
    size = layer.width
    base = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    if round_icon:
        ImageDraw.Draw(base).ellipse((0, 0, size - 1, size - 1), fill=tuple(BG.astype(int)) + (255,))
    else:
        ImageDraw.Draw(base).rounded_rectangle(
            (0, 0, size - 1, size - 1), radius=round(size * 0.19),
            fill=tuple(BG.astype(int)) + (255,))
    base.alpha_composite(layer)
    return base


def write_webp(img: Image.Image, path: pathlib.Path):
    path.parent.mkdir(parents=True, exist_ok=True)
    png = path.with_suffix(".tmp.png")
    img.save(png)
    subprocess.run(["cwebp", "-quiet", "-lossless", "-alpha_q", "100",
                    str(png), "-o", str(path)], check=True)
    png.unlink()


def main():
    parser = argparse.ArgumentParser(description=__doc__,
                                     formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("source", nargs="?", type=pathlib.Path,
                        default=REPO / "docs/brand/logo.png",
                        help="logo artwork (default: docs/brand/logo.png)")
    parser.add_argument("--res", type=pathlib.Path, default=REPO / "app/src/main/res",
                        help="res/ directory to write into (default: app/src/main/res)")
    parser.add_argument("--store-icon", type=pathlib.Path,
                        help="also write a 512x512 Play Store icon here")
    args = parser.parse_args()

    if not args.source.exists():
        parser.error(f"source artwork not found: {args.source}")

    mark = extract_mark(args.source)
    print("extracted mark: %dx%d" % mark.size)

    for suffix, legacy_px, adaptive_px in BUCKETS:
        d = args.res / ("mipmap-" + suffix)

        # Adaptive foreground, kept inside the safe zone.
        fg = fit(mark, adaptive_px, SAFE_FRACTION, by_circle=True)
        d.mkdir(parents=True, exist_ok=True)
        fg.save(d / "ic_launcher_foreground.png")

        # Legacy raster icons for launchers without adaptive support (API 24-25).
        legacy = fit(mark, legacy_px, LEGACY_FRACTION, by_circle=True)
        write_webp(on_background(legacy, False), d / "ic_launcher.webp")
        write_webp(on_background(legacy, True), d / "ic_launcher_round.webp")
        print("  %-8s legacy %3dpx  adaptive %3dpx" % (suffix, legacy_px, adaptive_px))

    if args.store_icon:
        store = fit(mark, 512, LEGACY_FRACTION, by_circle=True)
        on_background(store, False).convert("RGB").save(args.store_icon)
        print("play store icon -> %s" % args.store_icon)


if __name__ == "__main__":
    main()
