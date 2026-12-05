#!/usr/bin/env python3
"""Draws the four stages of 'Administration' (Steve-shaped, red shirt) pixel by pixel.

stage 0: an ordinary Steve in a red T-shirt
stage 1: still ordinary, only a little off (paler, tired eyes)
stage 2: distorted: uneven eyes, patchy skin, torn dark-red shirt
stage 3: something unknown: very dark red shirt, ashen skin, ONE human eye, the other one is a black socket
"""
import os
import sys

import numpy as np
from PIL import Image

OUT = sys.argv[1] if len(sys.argv) > 1 else "src/main/resources/assets/devadmins/textures/entity"
os.makedirs(OUT, exist_ok=True)


def mix(a, b, t):
    return tuple(int(a[i] * (1 - t) + b[i] * t) for i in range(3))


def shade(c, k):
    return tuple(max(0, min(255, int(v * k))) for v in c)


STAGES = {
    # stage 0 and 1: an ordinary Steve with a red T-shirt (1 is only slightly more tired)
    0: dict(skin=(204, 156, 118), hair=(60, 40, 28), shirt=(214, 26, 18), pants=(92, 94, 100), pupil=(100, 74, 176), ash=0.0),
    1: dict(skin=(196, 150, 114), hair=(58, 38, 26), shirt=(208, 24, 18), pants=(88, 90, 96), pupil=(92, 68, 168), ash=0.0),
    # stage 2: as in the reference frame: darker, heavier face, the same bright red shirt
    2: dict(skin=(150, 112, 84), hair=(46, 30, 22), shirt=(206, 22, 16), pants=(78, 80, 86), pupil=(100, 74, 176), ash=0.12),
    # stage 3: something unknown: very dark red shirt, ashen skin, one human eye
    3: dict(skin=(122, 108, 100), hair=(30, 22, 18), shirt=(74, 8, 8), pants=(34, 34, 40), pupil=(100, 74, 176), ash=0.6),
}

FACES = {
    0: ["HHHHHHHH",
        "HHhHHHhH",
        "HSSSSSSH",
        "SSSSSSSS",
        "SWBSSBWS",
        "SSDDDDSS",
        "SDDMMDDS",
        "SDDDDDDS"],
    1: ["HHHHHHHH",
        "HHhHHHhH",
        "HSSSSSSH",
        "SSSSSSSS",
        "SWBSSBWS",
        "SSDDDDSS",
        "SDDMMDDS",
        "SDDDDDDS"],
    2: ["HHHHHHHH",
        "HHhHHHhH",
        "HSSSSSSH",
        "SSSSSSSS",
        "SWBDDBWS",
        "SDDDDDDS",
        "DDDMMDDD",
        "SDDDDDDS"],
    3: ["HHhHHHHH",
        "HHHHhHHH",
        "HSSSSSSH",
        "SSSSSSSS",
        "SWBDDKKS",
        "SDDDDKRS",
        "DMMMMMMD",
        "SDKMMKDS"],
}


def build(stage, rng):
    cfg = STAGES[stage]
    skin, hair, shirt, pants, ash = cfg["skin"], cfg["hair"], cfg["shirt"], cfg["pants"], cfg["ash"]
    img = np.zeros((64, 64, 4), dtype=np.int32)

    def px(x, y, c):
        img[y, x] = (*c, 255)

    def rect(x, y, w, h, c):
        for yy in range(y, y + h):
            for xx in range(x, x + w):
                px(xx, yy, c)

    def noisy_rect(x, y, w, h, c, amp=7):
        for yy in range(y, y + h):
            for xx in range(x, x + w):
                k = 1.0 + rng.integers(-amp, amp + 1) / 100.0
                px(xx, yy, shade(c, k))

    # ---------------- head
    noisy_rect(0, 8, 32, 8, skin, 4)
    noisy_rect(8, 0, 16, 8, hair, 9)          # top
    noisy_rect(16, 0, 8, 8, hair, 9)          # bottom (under the chin: hair colour is fine, never seen)
    noisy_rect(24, 8, 8, 8, hair, 9)          # back
    for x0 in (0, 16):                         # sides: hair above and behind the ear
        noisy_rect(x0, 8, 8, 3, hair, 9)
        bx = x0 + (0 if x0 == 16 else 6)
        noisy_rect(bx, 8, 2, 5, hair, 9)
    cols = {
        "H": hair, "h": shade(hair, 1.35), "S": skin, "N": shade(skin, 0.86), "D": (92, 62, 42) if stage < 2 else (66, 44, 30),
        "M": shade(skin, 0.45), "e": shade(hair, 1.05), "u": shade(skin, 0.80),
        "W": (238, 238, 244), "B": cfg["pupil"], "K": (6, 6, 8), "R": (170, 18, 22),
    }
    for yy, row in enumerate(FACES[stage]):
        for xx, ch in enumerate(row):
            c = cols[ch]
            if ch == "S":
                c = shade(skin, 1.0 + rng.integers(-4, 5) / 100.0)
            px(8 + xx, 8 + yy, c)
    if stage >= 3:                               # patchy, greyish skin
        for _ in range(14):
            x, y = rng.integers(8, 16), rng.integers(11, 16)
            if (x, y) not in ((9, 12), (10, 12), (13, 12), (14, 12)):
                px(x, y, mix(skin, (96, 104, 100), 0.6))

    # ---------------- torso: shirt with collar, folds and hem
    for (x, y, w, h) in ((16, 20, 4, 12), (20, 20, 8, 12), (28, 20, 4, 12), (32, 20, 8, 12)):
        noisy_rect(x, y, w, h, shirt, 5)
    noisy_rect(20, 16, 8, 4, shade(shirt, 0.8), 4)   # top
    noisy_rect(28, 16, 8, 4, shade(shirt, 0.7), 4)   # bottom
    for x in (16, 17, 28, 29):                         # darker sides
        for y in range(20, 32):
            px(x, y, shade(shirt, 0.82))
    for y in (30, 31):                                 # hem
        for x in range(20, 28):
            px(x, y, shade(shirt, 0.78))
    for x in (22, 25):                                 # folds
        for y in range(24, 29):
            px(x, y, shade(shirt, 0.9))
    # collar: skin-coloured V neck with a darker trim
    trim = shade(shirt, 0.62)
    rect(22, 20, 4, 1, skin)
    rect(23, 21, 2, 1, skin)
    px(21, 20, trim); px(26, 20, trim)
    px(22, 21, trim); px(25, 21, trim)
    px(23, 22, trim); px(24, 22, trim)
    for x in range(20, 28):                            # back collar line
        px(x + 12, 20, trim)
    if stage >= 3:                                     # tears and stains
        for _ in range(18):
            x, y = rng.integers(20, 28), rng.integers(23, 32)
            px(x, y, shade(shirt, 0.45))
        for y in range(24, 31):
            px(21, y, (14, 2, 4))

    # ---------------- arms: red sleeve, skin below, cuff line
    for ax, ay in ((40, 16), (32, 48)):
        noisy_rect(ax, ay, 16, 16, skin, 5)
        noisy_rect(ax + 4, ay, 8, 4, shade(shirt, 0.8), 4)       # top of the arm
        noisy_rect(ax, ay + 4, 16, 5, shirt, 5)                  # sleeve
        for x in range(ax, ax + 16):
            px(x, ay + 8, shade(shirt, 0.66))                    # cuff
        if stage >= 3:
            for _ in range(5):
                x, y = rng.integers(ax, ax + 16), rng.integers(ay + 9, ay + 16)
                px(x, y, mix(skin, (70, 76, 74), 0.55))

    # ---------------- legs: trousers, knee shade, shoes
    for lx, ly in ((0, 16), (16, 48)):
        noisy_rect(lx, ly, 16, 16, pants, 5)
        for x in range(lx, lx + 16):
            px(x, ly + 8, shade(pants, 0.86))
        noisy_rect(lx, ly + 12, 16, 4, shade(pants, 0.55), 5)

    # ash tint for the later stages
    if ash > 0:
        rgb = img[:, :, :3].astype(float)
        grey = rgb.mean(axis=2, keepdims=True)
        # desaturate only skin-coloured regions (head + arm skin), not the shirt
        for (x0, y0, x1, y1) in ((0, 8, 32, 16),):
            rgb[y0:y1, x0:x1] = rgb[y0:y1, x0:x1] * (1 - ash * 0.5) + grey[y0:y1, x0:x1] * ash * 0.5
        img[:, :, :3] = np.clip(rgb, 0, 255).astype(np.int32)
        # the face map keeps its own colours: redraw the eyes so they stay bright
        for yy, row in enumerate(FACES[stage]):
            for xx, ch in enumerate(row):
                if ch in "WBKR":
                    px(8 + xx, 8 + yy, cols[ch])

    return np.clip(img, 0, 255).astype("uint8")


for st in range(4):
    rng = np.random.default_rng(900 + st)
    name = "administration" if st == 0 else f"administration_{st}"
    Image.fromarray(build(st, rng), "RGBA").save(os.path.join(OUT, name + ".png"))
    print("wrote", name)
