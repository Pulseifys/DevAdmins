#!/usr/bin/env python3
"""Procedurally generates entity skins and an 'old, low-contrast' block texture set.
Everything is generated from scratch (no Mojang assets are copied)."""
import os
import numpy as np
from PIL import Image

ROOT = "src/main/resources"
rng = np.random.default_rng(1337)


def save(arr, path):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    Image.fromarray(arr.astype("uint8"), "RGBA").save(path)


# ------------------------------------------------------------------ entity skins
def skin(body, dark, accent, eyes, mouth=None, glitch=False):
    img = np.zeros((64, 64, 4), dtype=np.uint8)

    def rect(x, y, w, h, col):
        img[y:y + h, x:x + w] = (*col, 255)

    # head: faces laid out per vanilla skin format
    rect(0, 8, 32, 8, body)       # head sides/front/back band
    rect(8, 0, 16, 8, dark)       # head top / bottom
    rect(8, 8, 8, 8, body)        # face
    # face details (x 8..15, y 8..15)
    rect(9, 11, 2, 1, eyes)
    rect(13, 11, 2, 1, eyes)
    img[10, 9:11] = (*dark, 255)
    img[10, 13:15] = (*dark, 255)
    if mouth:
        rect(10, 14, 4, 1, mouth)
    # body, arms, legs
    rect(16, 16, 24, 16, dark)    # torso band
    rect(20, 20, 8, 12, dark)
    rect(16, 20, 4, 12, accent)   # side stripes
    rect(28, 20, 4, 12, accent)
    rect(40, 16, 16, 16, body)    # right arm
    rect(0, 16, 16, 16, dark)     # right leg
    rect(16, 48, 16, 16, dark)    # left leg
    rect(32, 48, 16, 16, body)    # left arm
    rect(20, 16, 8, 4, dark)
    if glitch:
        for _ in range(60):
            x, y = rng.integers(0, 64), rng.integers(8, 64)
            w = rng.integers(2, 7)
            col = (0, 255, 200) if rng.random() < 0.5 else (255, 0, 120)
            img[y:y + 1, x:x + w] = (*col, 255)
    # subtle noise
    noise = rng.integers(-6, 7, size=(64, 64, 1))
    mask = img[:, :, 3:4] > 0
    img[:, :, :3] = np.clip(img[:, :, :3].astype(int) + noise * mask, 0, 255)
    return img


save(skin((14, 14, 16), (6, 6, 8), (28, 0, 0), (235, 235, 235), (60, 0, 0)),
     f"{ROOT}/assets/devadmins/textures/entity/administration.png")
save(skin((38, 44, 52), (12, 16, 24), (0, 70, 80), (120, 255, 190), (0, 40, 30), glitch=True),
     f"{ROOT}/assets/devadmins/textures/entity/dev.png")


# ------------------------------------------------------------------ block textures
def noisy(base, var=14, speck=None, n=0):
    a = np.zeros((16, 16, 4), dtype=int)
    a[:, :, :3] = np.array(base)
    a[:, :, :3] += rng.integers(-var, var + 1, size=(16, 16, 1))
    a[:, :, 3] = 255
    if speck is not None:
        for _ in range(n):
            x, y = rng.integers(0, 16, 2)
            a[y, x, :3] = speck
    return np.clip(a, 0, 255)


def put(name, arr):
    save(arr, f"{ROOT}/resourcepacks/oldworld/assets/minecraft/textures/block/{name}.png")


put("stone", noisy((118, 118, 118), 10, (96, 96, 96), 30))
put("dirt", noisy((112, 80, 56), 14, (84, 60, 40), 34))
put("cobblestone", np.clip(noisy((108, 108, 108), 18, (70, 70, 70), 40), 0, 255))
put("sand", noisy((200, 190, 140), 8, (176, 166, 120), 24))
put("gravel", noisy((128, 124, 122), 22, (92, 88, 86), 50))
put("bedrock", noisy((58, 58, 58), 22, (20, 20, 20), 60))
put("netherrack", noisy((112, 52, 52), 16, (80, 30, 30), 40))

pl = noisy((158, 130, 82), 8)
for y in (3, 7, 11, 15):
    pl[y, :, :3] = (110, 88, 52)
put("oak_planks", pl)

lg = noisy((92, 72, 44), 10)
for x in (2, 6, 10, 13):
    lg[:, x, :3] = (62, 48, 30)
put("oak_log", lg)
lt = noisy((150, 122, 78), 8)
yy, xx = np.mgrid[0:16, 0:16]
rings = ((np.hypot(yy - 7.5, xx - 7.5)) % 4 < 1.2)
lt[rings, :3] = (112, 88, 52)
put("oak_log_top", lt)

gt = noisy((140, 140, 140), 12, (110, 110, 110), 30)  # tinted by biome colour in game
put("grass_block_top", gt)

so = np.zeros((16, 16, 4), dtype=int)
for x in range(16):
    h = rng.integers(2, 5)
    so[:h, x] = (140, 140, 140, 255)
put("grass_block_side_overlay", so)
sd = noisy((112, 80, 56), 14, (84, 60, 40), 34)
put("grass_block_side", sd)

lv = noisy((110, 110, 110), 22, (70, 70, 70), 40)
hole = rng.random((16, 16)) < 0.18
lv[hole, 3] = 0
put("oak_leaves", lv)

for ore, col in (("coal_ore", (30, 30, 30)), ("iron_ore", (196, 150, 120)), ("gold_ore", (230, 200, 70)),
                 ("diamond_ore", (90, 220, 220))):
    o = noisy((118, 118, 118), 10, (96, 96, 96), 30)
    for _ in range(9):
        x, y = rng.integers(1, 14, 2)
        o[y:y + 2, x:x + 2, :3] = col
    put(ore, o)

with open(f"{ROOT}/resourcepacks/oldworld/pack.mcmeta", "w") as f:
    f.write('{\n  "pack": {\n    "description": "DevAdmins: old, washed-out block textures",\n'
            '    "min_format": 75,\n    "max_format": 75\n  }\n}\n')
print("textures done")
