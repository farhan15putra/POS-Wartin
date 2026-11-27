"""Generate POS-Wartin PWA icons. Requires Pillow: pip install pillow."""
from pathlib import Path

from PIL import Image, ImageDraw

OUT = Path(__file__).resolve().parent.parent / "public" / "icons"
OUT.mkdir(parents=True, exist_ok=True)

LEAF = (30, 107, 79, 255)
PAPER = (247, 248, 241, 255)
INK = (23, 51, 44, 255)
SAFFRON = (232, 167, 34, 255)


def draw_icon(size: int, maskable: bool = False) -> Image.Image:
    scale = size / 512
    img = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)

    pad = 0 if maskable else int(18 * scale)
    radius = int(112 * scale)
    d.rounded_rectangle(
        (pad, pad, size - pad, size - pad),
        radius=radius,
        fill=LEAF,
    )

    # A receipt sheet: the visual motif of the whole design system.
    left = int((118 if maskable else 130) * scale)
    right = size - left
    top = int((120 if maskable else 132) * scale)
    bottom = int((420 if maskable else 404) * scale)
    d.rounded_rectangle(
        (left, top, right, bottom),
        radius=int(20 * scale),
        fill=PAPER,
    )

    # Saffron header band of the receipt.
    band = int(46 * scale)
    d.rounded_rectangle(
        (left, top, right, top + band),
        radius=int(20 * scale),
        fill=SAFFRON,
    )
    d.rectangle((left, top + band - int(20 * scale), right, top + band), fill=SAFFRON)

    # Ink lines: item, item, dashed separator, total.
    x = left + int(34 * scale)
    line_w = right - left - int(68 * scale)
    for y, width in (
        (top + int(88 * scale), int(0.82 * line_w)),
        (top + int(124 * scale), int(0.56 * line_w)),
    ):
        d.rounded_rectangle((x, y, x + width, y + int(12 * scale)), radius=int(6 * scale), fill=INK)

    sep_y = top + int(168 * scale)
    dash = int(16 * scale)
    gap = int(12 * scale)
    cx = x
    while cx < x + line_w:
        d.rectangle((cx, sep_y, cx + dash, sep_y + int(4 * scale)), fill=INK)
        cx += dash + gap

    d.rounded_rectangle(
        (x, top + int(200 * scale), x + int(0.7 * line_w), top + int(216 * scale)),
        radius=int(8 * scale),
        fill=INK,
    )

    # Two coin dots: the "change" moment.
    for i, color in enumerate((SAFFRON, PAPER)):
        cx = int((196 + i * 118) * scale)
        cy = int((362 if maskable else 350) * scale)
        r = int(38 * scale)
        d.ellipse((cx - r, cy - r, cx + r, cy + r), fill=color, outline=LEAF, width=max(1, int(6 * scale)))

    return img


def main() -> None:
    for size in (192, 512):
        draw_icon(size).save(OUT / f"icon-{size}.png")
    draw_icon(512, maskable=True).save(OUT / "icon-maskable-512.png")
    draw_icon(180).save(OUT / "apple-touch-icon.png")
    print(f"Wrote icons to {OUT}")


if __name__ == "__main__":
    main()
