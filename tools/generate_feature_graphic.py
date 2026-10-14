#!/usr/bin/env python3
"""Play Store feature graphic (1024x500) for pintask.

Uses the app's own fonts and mark so the listing matches the product. Play may crop the edges
on some surfaces and can overlay a play button, so everything that must be read sits inside a
centred safe area rather than running to the bezel.
"""
import math
import pathlib
import subprocess
import sys

from PIL import Image, ImageDraw, ImageFilter, ImageFont

REPO = pathlib.Path("/home/ubuntu/AndroidStudioProjects/pintask")
FONTS = REPO / "app/src/main/res/font"
W, H = 1024, 500

BG = (10, 19, 28)            # ic_launcher_background #0A131C
INK = (183, 169, 240)        # brand mark #B7A9F0
HEADING = (207, 188, 255)    # #CFBCFF
BODY = (168, 162, 184)
CARD = (28, 27, 34)
CARD_LINE = (58, 55, 70)
ACCENT = (124, 104, 190)     # notif_icon_tint #7C68BE


def font(name, size):
    return ImageFont.truetype(str(FONTS / name), size)


# ── The mark, rendered from the same geometry as the launcher/notification icons ───────────
def rot(pts, deg, cx, cy):
    t = math.radians(deg)
    c, s = math.cos(t), math.sin(t)
    return [((x - cx) * c - (y - cy) * s + cx, (x - cx) * s + (y - cy) * c + cy) for x, y in pts]


def tack_polys(cx, cy, deg, scale):
    cap = [(-4.0, -4.6), (4.0, -4.6), (4.0, -2.9), (-4.0, -2.9)]
    grip = [(-2.6, -2.9), (2.6, -2.9), (4.3, 1.2), (-4.3, 1.2)]
    point = [(-1.0, 1.2), (1.0, 1.2), (0.0, 5.4)]
    out = []
    for shape in (cap, grip, point):
        s = [(x * scale + cx, y * scale + cy) for x, y in shape]
        out.append(rot(s, deg, cx, cy))
    return out


def draw_mark(img, box_x, box_y, box_size, colour):
    """Draws the pin+check mark, supersampled for clean edges."""
    ss = 4
    size = box_size * ss
    layer = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    d = ImageDraw.Draw(layer)
    unit = size / 24.0

    for poly in tack_polys(cx=7.5, cy=7.6, deg=-45, scale=0.92):
        d.polygon([(x * unit, y * unit) for x, y in poly], fill=colour)

    check = [(6.8, 14.2), (11.0, 18.4), (20.2, 6.6)]
    d.line([(x * unit, y * unit) for x, y in check],
           fill=colour, width=int(3.0 * unit), joint="curve")
    # round the stroke ends, which ImageDraw.line does not do
    r = 1.5 * unit
    for x, y in (check[0], check[-1]):
        d.ellipse([x * unit - r, y * unit - r, x * unit + r, y * unit + r], fill=colour)

    layer = layer.resize((box_size, box_size), Image.LANCZOS)
    img.alpha_composite(layer, (box_x, box_y))


def rounded_card(img, box, radius, fill, outline=None):
    d = ImageDraw.Draw(img)
    d.rounded_rectangle(box, radius=radius, fill=fill, outline=outline, width=2)


def main():
    img = Image.new("RGBA", (W, H), BG + (255,))

    # Soft brand glow behind the mark; keeps a flat dark panel from looking dead.
    glow = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    ImageDraw.Draw(glow).ellipse([-120, -190, 520, 450], fill=(90, 70, 170, 115))
    img.alpha_composite(glow.filter(ImageFilter.GaussianBlur(110)))

    draw = ImageDraw.Draw(img)

    # ── Left: identity ────────────────────────────────────────────────────────────────────
    draw_mark(img, 74, 96, 104, INK + (255,))

    draw.text((196, 104), "pintask", font=font("hanken_grotesk_bold.ttf", 88),
              fill=HEADING)
    draw.text((78, 232), "Pin your lists to the", font=font("hanken_grotesk_semibold.ttf", 44),
              fill=(238, 236, 244))
    draw.text((78, 284), "notification shade", font=font("hanken_grotesk_semibold.ttf", 44),
              fill=(238, 236, 244))
    draw.text((80, 352), "Tick tasks off without opening the app.",
              font=font("inter_regular.ttf", 26), fill=BODY)
    draw.text((80, 392), "No account  ·  No ads  ·  Works offline",
              font=font("inter_medium.ttf", 24), fill=ACCENT)

    # ── Right: the product itself, a pinned-list notification ─────────────────────────────
    cx0, cy0, cx1, cy1 = 596, 62, 972, 440
    rounded_card(img, (cx0, cy0, cx1, cy1), 30, CARD, CARD_LINE)

    # header: small app icon chip + name
    draw.ellipse([cx0 + 26, cy0 + 26, cx0 + 26 + 40, cy0 + 26 + 40], fill=(150, 128, 220))
    draw_mark(img, cx0 + 34, cy0 + 34, 24, (26, 18, 46, 255))
    draw.text((cx0 + 78, cy0 + 32), "pintask", font=font("inter_medium.ttf", 22),
              fill=(196, 190, 208))

    draw.text((cx0 + 26, cy0 + 84), "Today", font=font("hanken_grotesk_bold.ttf", 30),
              fill=(238, 236, 244))
    prog = "1 of 5 done"
    pw = draw.textlength(prog, font=font("inter_regular.ttf", 21))
    draw.text((cx1 - 26 - pw, cy0 + 92), prog, font=font("inter_regular.ttf", 21), fill=BODY)

    # Kept short on purpose: the row must clear its badge and the card edge at 1024px wide.
    rows = [
        ("Send review notes", False, "Today"),
        ("Pick up parcel", False, "Today"),
        ("Morning run", False, None),
        ("Read 20 pages", False, None),
        ("Water the plants", True, None),
    ]
    y = cy0 + 128
    row_font = font("inter_regular.ttf", 22)
    badge_font = font("inter_medium.ttf", 17)
    for text, done, badge in rows:
        bx = cx0 + 28
        if done:
            draw.rounded_rectangle([bx, y, bx + 26, y + 26], radius=8, fill=(178, 156, 240))
            draw.line([(bx + 6, y + 13), (bx + 11, y + 19), (bx + 20, y + 8)],
                      fill=(30, 20, 55), width=3, joint="curve")
        else:
            draw.rounded_rectangle([bx, y, bx + 26, y + 26], radius=8,
                                   outline=(126, 122, 138), width=2)

        # Reserve the badge's width first so a long row can never run under it.
        badge_w = (draw.textlength(badge, font=badge_font) + 22) if badge else 0
        text_limit = (cx1 - 26 - badge_w - 14) - (bx + 44)
        shown = text
        while draw.textlength(shown, font=row_font) > text_limit and len(shown) > 4:
            shown = shown[:-1]
        if shown != text:
            shown = shown[:-1] + "…"

        colour = (140, 136, 152) if done else (232, 230, 238)
        draw.text((bx + 44, y + 1), shown, font=row_font, fill=colour)
        if done:
            tw = draw.textlength(shown, font=row_font)
            draw.line([(bx + 44, y + 14), (bx + 44 + tw, y + 14)], fill=(140, 136, 152), width=2)

        if badge:
            draw.rounded_rectangle([cx1 - 26 - badge_w, y - 1, cx1 - 26, y + 27],
                                   radius=14, fill=ACCENT)
            draw.text((cx1 - 26 - badge_w + 11, y + 3), badge, font=badge_font,
                      fill=(255, 255, 255))
        y += 48

    out = pathlib.Path(sys.argv[1] if len(sys.argv) > 1 else "feature-graphic.png")
    # Play rejects alpha on the feature graphic.
    img.convert("RGB").save(out, "PNG")
    print(f"wrote {out} {Image.open(out).size} mode={Image.open(out).mode}")


if __name__ == "__main__":
    main()
