#!/usr/bin/env python3
"""
Generate SOHO launcher/dashboard assets from the supplied artwork.

The supplied portrait was not reachable from the Windows development host
when v0.7 was built, so the app currently ships a monogram placeholder
(res/drawable/soho_logo.xml) shaped exactly like the real asset. When you
have ThorfinnVinlandArc2.webp available, run:

    pip install Pillow
    python tools/make_soho_assets.py /path/to/ThorfinnVinlandArc2.webp

This produces:
  * app/src/main/res/drawable-nodpi/soho_logo.webp        (dashboard/About, portrait, max 900px wide)
  * app/src/main/res/mipmap-*/ic_launcher*.png            (legacy densities, square crop)
  * app/src/main/res/drawable-{mdpi..xxxhdpi}/ic_launcher_foreground.png (adaptive, safe-zone padded)
  * app/src/main/res/mipmap-anydpi-v26/ic_launcher*.xml   (adaptive-icon entries pointing at them)

The square crop is biased to the upper part of the portrait (faces usually
sit in the upper third). Override with --crop-top-fraction 0.15 if the face
is cut. The placeholder vector drawable soho_logo.xml is removed by this
script once a real soho_logo.webp exists in drawable-nodpi, so delete
drawable/soho_logo.xml manually if the build complains about a duplicate
resource name (Android prefers the density-qualified one).

v0.9 logo refinement: --zoom (default 1.06) crops an even ~6% margin from
every edge of the artwork before any other step, removing the thin dark
edge stripes/padding while preserving proportions and centring. The source
image itself is never modified.
"""
import argparse
import pathlib
import sys

try:
    from PIL import Image
except ImportError:
    print("Pillow is required: pip install Pillow", file=sys.stderr)
    sys.exit(1)

DENSITIES = {
    "mdpi": 48,
    "hdpi": 72,
    "xhdpi": 96,
    "xxhdpi": 144,
    "xxxhdpi": 192,
}
ADAPTIVE_SIZES = {
    "mdpi": 108,
    "hdpi": 162,
    "xhdpi": 216,
    "xxhdpi": 324,
    "xxxhdpi": 432,
}


def square_crop(image: Image.Image, top_fraction: float, zoom: float = 1.0) -> Image.Image:
    """Largest centred square, optionally zoomed in by cropping an even margin.

    zoom > 1.0 crops (zoom-1)/2 of the width/height from every edge, removing
    outer padding/stripes while keeping the subject centred at the same aspect.
    """
    width, height = image.size
    side = min(width, height)
    if zoom > 1.0:
        trimmed = int(side / zoom)
        side = max(1, trimmed)
    left = (width - side) // 2
    top = int((height - side) * top_fraction)
    top = max(0, min(top, height - side))
    return image.crop((left, top, left + side, top + side))


def zoom_crop(image: Image.Image, zoom: float) -> Image.Image:
    """Crop an even margin from all four edges (proportions preserved)."""
    if zoom <= 1.0:
        return image
    width, height = image.size
    crop_w = int(width / zoom)
    crop_h = int(height / zoom)
    left = (width - crop_w) // 2
    top = (height - crop_h) // 2
    return image.crop((left, top, left + crop_w, top + crop_h))


def main() -> int:
    parser = argparse.ArgumentParser(description="Build SOHO launcher/dashboard assets from supplied artwork.")
    parser.add_argument("source", help="Path to the supplied portrait (e.g. ThorfinnVinlandArc2.webp)")
    parser.add_argument("--crop-top-fraction", type=float, default=0.22,
                        help="0=top of portrait, 1=bottom (default 0.22 keeps the face)")
    parser.add_argument("--zoom", type=float, default=1.06,
                        help="Zoom in by cropping this factor from every edge "
                             "(v0.9: 1.06 removes the dark edge stripes; 1.0 = no zoom)")
    parser.add_argument("--root", default=".", help="Repository root (default: current directory)")
    args = parser.parse_args()

    source = pathlib.Path(args.source)
    if not source.is_file():
        print(f"Source image not found: {source}", file=sys.stderr)
        return 1

    root = pathlib.Path(args.root)
    res = root / "app" / "src" / "main" / "res"

    image = Image.open(source).convert("RGB")
    square = square_crop(image, args.crop_top_fraction, zoom=args.zoom)

    # Dashboard / About portrait (nodpi, capped width, aspect preserved, zoomed)
    dashboard_dir = res / "drawable-nodpi"
    dashboard_dir.mkdir(parents=True, exist_ok=True)
    portrait = zoom_crop(image, args.zoom)
    if portrait.width > 900:
        portrait = portrait.resize((900, int(portrait.height * 900 / portrait.width)), Image.LANCZOS)
    portrait.save(dashboard_dir / "soho_logo.webp", "WEBP", quality=88)
    print("wrote", dashboard_dir / "soho_logo.webp")

    # Legacy launcher densities (square)
    for density, size in DENSITIES.items():
        out_dir = res / f"mipmap-{density}"
        out_dir.mkdir(parents=True, exist_ok=True)
        resized = square.resize((size, size), Image.LANCZOS)
        for name in ("ic_launcher.png", "ic_launcher_round.png"):
            resized.save(out_dir / name, "PNG", optimize=True)
        print(f"wrote {out_dir}/ic_launcher.png ({size}px)")

    # Adaptive-icon foregrounds: artwork scaled into the 66dp safe zone of 108dp
    for density, canvas_size in ADAPTIVE_SIZES.items():
        out_dir = res / f"drawable-{density}"
        out_dir.mkdir(parents=True, exist_ok=True)
        inner = int(canvas_size * 66 / 108)
        artwork = square.resize((inner, inner), Image.LANCZOS)
        canvas = Image.new("RGB", (canvas_size, canvas_size), (11, 11, 12))
        offset = (canvas_size - inner) // 2
        canvas.paste(artwork, (offset, offset))
        canvas.save(out_dir / "ic_launcher_foreground.png", "PNG", optimize=True)
        print(f"wrote {out_dir}/ic_launcher_foreground.png ({canvas_size}px)")

    # Adaptive-icon entries
    anydpi = res / "mipmap-anydpi-v26"
    anydpi.mkdir(parents=True, exist_ok=True)
    xml = """<?xml version="1.0" encoding="utf-8"?>
<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">
    <background android:drawable="@color/ic_launcher_background" />
    <foreground android:drawable="@drawable/ic_launcher_foreground" />
</adaptive-icon>
"""
    (anydpi / "ic_launcher.xml").write_text(xml, encoding="utf-8")
    (anydpi / "ic_launcher_round.xml").write_text(xml, encoding="utf-8")
    print("wrote adaptive-icon entries in", anydpi)
    print("Done. Delete res/drawable/soho_logo.xml (placeholder vector) before building "
          "if both resources named soho_logo cause a duplicate-resource error.")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
