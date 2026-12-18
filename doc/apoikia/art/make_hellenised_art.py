#!/usr/bin/env python3
"""Draw the hellenised looks of the native settlements and the native hoplite.

Run from the repository root:  python3 doc/apoikia/art/make_hellenised_art.py

It reads the original pixel art in data/default/resources/images and writes
the Greek variants beside it:
  settlements/<kind>-greek1..3.png   (kind: indian_camp, indian_village, inca_city, aztec_city)
  units/nativeHoplite/*.png
"""
import os
from PIL import Image, ImageDraw

BASE = "data/default/resources/images/"
S = BASE + "settlements/"
U = BASE + "units/"

MARBLE = (236, 230, 214, 255)
MARBLE_SH = (190, 182, 166, 255)
MARBLE_DK = (150, 142, 128, 255)
TILE = (186, 82, 52, 255)
TILE_DK = (140, 58, 38, 255)
TILE_LT = (214, 112, 74, 255)
BRONZE = (196, 150, 58, 255)
BRONZE_DK = (130, 92, 30, 255)
BRONZE_LT = (232, 196, 96, 255)
RED = (176, 34, 30, 255)
RED_DK = (120, 20, 20, 255)
WOOD = (110, 76, 40, 255)
WOOL = (238, 232, 214, 255)
WOOL_SH = (196, 186, 164, 255)
OLIVE = (92, 112, 52, 255)
OLIVE_LT = (132, 150, 78, 255)
STONE = (168, 160, 146, 255)
STONE_DK = (120, 114, 104, 255)
GATE = (70, 50, 34, 255)


def px(d, x, y, c):
    d.point((x, y), fill=c)


def rect(d, x0, y0, x1, y1, c):
    d.rectangle((x0, y0, x1, y1), fill=c)


# ---------------------------------------------------------------- buildings

def temple(d, x, y, cols=4, w=22):
    """A small temple, with its front-left corner at x, y (the base line)."""
    h = 9
    rect(d, x, y - 1, x + w, y, MARBLE_SH)                    # steps
    rect(d, x + 1, y - 2, x + w - 1, y - 2, MARBLE)
    top = y - 2 - h
    step = (w - 2) / (cols - 1)
    for i in range(cols):
        cx = int(x + 1 + i * step)
        rect(d, cx, top, cx + 1, y - 3, MARBLE)
        px(d, cx + 1, top + 2, MARBLE_SH)
        for j in range(top + 1, y - 3, 2):
            px(d, cx + 1, j, MARBLE_SH)
    rect(d, x, top - 2, x + w, top - 1, MARBLE)               # architrave
    rect(d, x, top - 3, x + w, top - 3, MARBLE_SH)
    for k in range(0, 6):                                     # pediment
        rect(d, x + k * 2 + 1, top - 4 - k // 2 * 0 - (k if k < 3 else 5 - k) // 1 * 0,
             x + w - k * 2 - 1, top - 4, TILE if k % 2 == 0 else TILE_LT)
    d.polygon([(x - 1, top - 3), (x + w // 2, top - 9), (x + w + 1, top - 3)],
              fill=TILE)
    d.line([(x - 1, top - 3), (x + w // 2, top - 9)], fill=TILE_LT)
    d.line([(x + w // 2, top - 9), (x + w + 1, top - 3)], fill=TILE_DK)
    d.polygon([(x + 4, top - 3), (x + w // 2, top - 7), (x + w - 4, top - 3)],
              fill=MARBLE)
    rect(d, x + w // 2 - 1, top - 1, x + w // 2 + 1, y - 3, MARBLE_DK)  # door


def shrine(d, x, y):
    """A little shrine: two columns, lintel and an altar before it."""
    rect(d, x, y - 1, x + 9, y, MARBLE_SH)
    rect(d, x + 1, y - 7, x + 2, y - 2, MARBLE)
    rect(d, x + 7, y - 7, x + 8, y - 2, MARBLE)
    rect(d, x, y - 9, x + 9, y - 8, MARBLE)
    d.polygon([(x - 1, y - 9), (x + 4, y - 13), (x + 10, y - 9)], fill=TILE)
    px(d, x + 4, y - 12, TILE_LT)
    rect(d, x + 4, y - 5, x + 5, y - 2, MARBLE_DK)
    altar = (x + 3, y + 1, x + 7, y + 3)
    rect(d, *altar, MARBLE)
    rect(d, x + 3, y + 3, x + 7, y + 3, MARBLE_SH)
    px(d, x + 5, y, RED)


def stoa(d, x, y, w=30):
    """A long colonnade with a tiled roof."""
    rect(d, x, y - 1, x + w, y, MARBLE_SH)
    for cx in range(x + 1, x + w, 4):
        rect(d, cx, y - 8, cx + 1, y - 2, MARBLE)
        px(d, cx + 1, y - 5, MARBLE_SH)
    rect(d, x, y - 10, x + w, y - 9, MARBLE)
    rect(d, x - 1, y - 14, x + w + 1, y - 11, TILE)
    rect(d, x - 1, y - 14, x + w + 1, y - 14, TILE_LT)
    rect(d, x - 1, y - 11, x + w + 1, y - 11, TILE_DK)
    rect(d, x + 1, y - 8, x + w - 1, y - 3, (96, 84, 70, 255))
    for cx in range(x + 1, x + w, 4):
        rect(d, cx, y - 8, cx + 1, y - 2, MARBLE)


def house(d, x, y, w=10):
    """A whitewashed house with a tiled roof."""
    rect(d, x, y - 6, x + w, y, WOOL)
    rect(d, x, y - 6, x + w, y - 6, WOOL_SH)
    rect(d, x + w, y - 6, x + w, y, WOOL_SH)
    rect(d, x + 2, y - 4, x + 3, y, GATE)
    d.polygon([(x - 1, y - 6), (x + w // 2, y - 11), (x + w + 1, y - 6)],
              fill=TILE)
    d.line([(x - 1, y - 6), (x + w // 2, y - 11)], fill=TILE_LT)
    d.line([(x + w // 2, y - 11), (x + w + 1, y - 6)], fill=TILE_DK)


def wall(d, x0, y0, x1, y1, tower=True):
    d.line([(x0, y0), (x1, y1)], fill=STONE_DK, width=3)
    d.line([(x0, y0 - 1), (x1, y1 - 1)], fill=STONE, width=1)
    if tower:
        for (x, y) in ((x0, y0), (x1, y1)):
            rect(d, x - 2, y - 8, x + 2, y + 1, STONE)
            rect(d, x - 2, y - 8, x - 2, y + 1, STONE_DK)
            for k in (-2, 0, 2):
                px(d, x + k, y - 9, STONE_DK)


def gate(d, x, y):
    rect(d, x - 5, y - 8, x + 5, y + 1, STONE)
    rect(d, x - 2, y - 5, x + 2, y + 1, GATE)
    d.line([(x - 3, y - 5), (x + 3, y - 5)], fill=GATE)
    for k in (-5, -3, -1, 1, 3, 5):
        px(d, x + k, y - 9, STONE_DK)


def olive(d, x, y):
    rect(d, x, y - 4, x, y, WOOD)
    d.ellipse((x - 3, y - 9, x + 3, y - 3), fill=OLIVE)
    px(d, x - 1, y - 7, OLIVE_LT)
    px(d, x + 1, y - 6, OLIVE_LT)


def whitewash(im, amount):
    """Tint the huts towards lime-wash, keeping the transparent edge."""
    px_ = im.load()
    for yy in range(im.height):
        for xx in range(im.width):
            r, g, b, a = px_[xx, yy]
            if a == 0:
                continue
            k = amount
            px_[xx, yy] = (int(r + (236 - r) * k), int(g + (228 - g) * k),
                           int(b + (208 - b) * k), a)


def settlement(name, level):
    im = Image.open(S + name + ".png").convert("RGBA")
    w, h = im.size
    # Work on a larger canvas so buildings can stand clear of the old edge
    d = ImageDraw.Draw(im)
    cx = w // 2
    if level == 1:
        whitewash(im, 0.10)
        shrine(d, cx - 5, h - 14)
        olive(d, cx + 14, h - 13)
        olive(d, cx - 20, h - 16)
    elif level == 2:
        whitewash(im, 0.30)
        temple(d, cx - 11, h - 12, cols=4, w=22)
        house(d, cx - 36, h - 14)
        shrine(d, cx + 16, h - 15)
        olive(d, cx - 22, h - 10)
    else:
        whitewash(im, 0.40)
        wall(d, 12, h - 26, cx - 8, h - 9, tower=True)
        wall(d, cx + 8, h - 9, w - 13, h - 26, tower=True)
        stoa(d, cx - 36, h - 26, w=26)
        temple(d, cx - 6, h - 20, cols=4, w=22)
        house(d, cx - 30, h - 12)
        house(d, cx + 20, h - 12, w=9)
        gate(d, cx, h - 4)
        olive(d, cx + 34, h - 8)
    return im


# ------------------------------------------------------------------ hoplites

def lum(c):
    return (c[0] * 3 + c[1] * 4 + c[2]) / 8.0


def recolour(im, box, shades, skin_ok=False):
    """Recolour the pixels in a box by their brightness, to a metal."""
    px_ = im.load()
    x0, y0, x1, y1 = box
    for yy in range(y0, y1):
        for xx in range(x0, x1):
            r, g, b, a = px_[xx, yy]
            if a == 0:
                continue
            l = lum((r, g, b))
            if not skin_ok and r > 150 and g > 90 and b < 120 and r - b > 60:
                continue                                   # leave bare skin
            k = min(len(shades) - 1, int(l / 256.0 * len(shades) * 1.4))
            px_[xx, yy] = shades[k][:3] + (a,)


METAL = [(88, 60, 22, 255), (130, 92, 30, 255), (170, 124, 44, 255),
         (206, 160, 62, 255), (238, 204, 108, 255)]


def helmet(d, x, y):
    """A Corinthian helmet with a red crest; x, y is the top left of the head."""
    rect(d, x + 1, y - 4, x + 6, y - 3, RED)                   # crest
    rect(d, x + 2, y - 5, x + 5, y - 5, RED_DK)
    px(d, x + 6, y - 2, RED_DK)
    px(d, x, y - 3, RED_DK)
    d.rectangle((x, y - 2, x + 7, y + 3), fill=BRONZE)         # dome
    rect(d, x + 1, y - 2, x + 6, y - 2, BRONZE_LT)
    rect(d, x + 1, y + 1, x + 2, y + 1, (30, 22, 14, 255))     # eye slits
    rect(d, x + 5, y + 1, x + 6, y + 1, (30, 22, 14, 255))
    rect(d, x + 3, y + 2, x + 4, y + 5, BRONZE_DK)             # nose guard
    rect(d, x, y + 3, x, y + 5, BRONZE_DK)                     # cheek pieces
    rect(d, x + 7, y + 3, x + 7, y + 5, BRONZE_DK)


def skirt(d, x0, x1, y0, y1):
    """A short pleated chiton below a belt."""
    rect(d, x0, y0, x1, y0, RED_DK)
    rect(d, x0 - 1, y0 + 1, x1 + 1, y1, WOOL)
    for xx in range(x0, x1 + 1, 3):
        rect(d, xx, y0 + 2, xx, y1 - 1, WOOL_SH)
    rect(d, x0 - 1, y1, x1 + 1, y1, WOOL_SH)


def cuirass(d, x0, x1, y0, y1):
    rect(d, x0, y0, x1, y1, BRONZE)
    rect(d, x0, y0, x1, y0, BRONZE_LT)
    rect(d, x0, y1, x1, y1, BRONZE_DK)
    rect(d, x0, y0, x0, y1, BRONZE_LT)
    rect(d, x1, y0, x1, y1, BRONZE_DK)
    mid = (x0 + x1) // 2
    d.line([(mid, y0 + 1), (mid, y1 - 1)], fill=BRONZE_DK)
    d.arc((x0 + 1, y0 + 2, mid, y0 + 6), 0, 180, fill=BRONZE_DK)
    d.arc((mid, y0 + 2, x1 - 1, y0 + 6), 0, 180, fill=BRONZE_DK)


def shield(d, cx, cy, r=6):
    d.ellipse((cx - r, cy - r, cx + r, cy + r), fill=BRONZE_DK)
    d.ellipse((cx - r + 1, cy - r + 1, cx + r - 1, cy + r - 1), fill=BRONZE)
    d.ellipse((cx - r + 2, cy - r + 2, cx + r - 2, cy + r - 2), fill=RED)
    d.ellipse((cx - 1, cy - 1, cx + 1, cy + 1), fill=BRONZE_LT)
    px(d, cx - r + 2, cy - r + 3, BRONZE_LT)
    px(d, cx - r + 3, cy - r + 2, BRONZE_LT)


def spear(d, x_foot, y_foot, x_tip, y_tip):
    d.line([(x_foot, y_foot), (x_tip, y_tip)], fill=WOOD, width=1)
    px(d, x_tip, y_tip - 1, (210, 210, 220, 255))
    px(d, x_tip, y_tip - 2, (236, 236, 244, 255))
    px(d, x_tip, y_tip - 3, (210, 210, 220, 255))
    px(d, x_tip - 1, y_tip - 2, (170, 170, 180, 255))
    px(d, x_tip + 1, y_tip - 2, (170, 170, 180, 255))


def clear_head(im, x0, y0, x1, y1):
    """Hair and feathers off, so the helmet sits on the head."""
    px_ = im.load()
    for yy in range(y0, y1):
        for xx in range(x0, x1):
            r, g, b, a = px_[xx, yy]
            if a and (r + g + b) < 300:
                px_[xx, yy] = (176, 120, 80, a)


def foot_hoplite():
    im = Image.open(U + "civilian/brave.png").convert("RGBA")
    big = Image.new("RGBA", (27, 61), (0, 0, 0, 0))
    big.paste(im, (1, 0), im)
    im = big
    clear_head(im, 4, 0, 20, 7)
    recolour(im, (0, 42, 27, 58), METAL)                      # greaves
    d = ImageDraw.Draw(im)
    cuirass(d, 7, 17, 10, 22)
    skirt(d, 7, 16, 28, 40)
    helmet(d, 8, 3)
    shield(d, 5, 27, 6)
    spear(d, 24, 59, 25, 6)
    return im


def mounted_hoplite(raised):
    im = Image.open(U + "mountedBrave/brave.png").convert("RGBA")
    clear_head(im, 14, 0, 30, 7)
    d = ImageDraw.Draw(im)
    cuirass(d, 17, 27, 11, 22)
    skirt(d, 17, 26, 30, 35)
    helmet(d, 18, 3)
    shield(d, 13, 28, 5)
    if raised:
        spear(d, 34, 38, 46, 3)
        im2 = Image.new("RGBA", (55, 79), (0, 0, 0, 0))
        im2.paste(im, (0, 0), im)
        return im2
    spear(d, 33, 40, 40, 3)
    return im


def main():
    os.makedirs(U + "nativeHoplite", exist_ok=True)
    for name, kind in (("indian_camp", "camp"), ("indian_village", "village"),
                       ("inca_city", "inca"),
                       ("aztec_city", "aztec")):
        for level in (1, 2, 3):
            settlement(name, level).save(S + "%s-greek%d.png" % (name, level))
    foot_hoplite().save(U + "nativeHoplite/hoplite.png")
    foot_hoplite().save(U + "nativeHoplite/armedHoplite.png")
    mounted_hoplite(False).save(U + "nativeHoplite/mountedHoplite.png")
    mounted_hoplite(True).save(U + "nativeHoplite/hoplitePhalanx.png")


if __name__ == "__main__":
    main()
