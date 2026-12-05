#!/usr/bin/env python3
"""Dump class list and javap signatures of the mapped Minecraft jar (for writing mixins without guessing)."""
import os
import re
import subprocess
import sys
import zipfile

OUT = sys.argv[1]
os.makedirs(OUT, exist_ok=True)

cands = []
for root in [os.path.expanduser("~/.gradle"), os.getcwd() + "/.gradle"]:
    for dp, dn, fn in os.walk(root):
        for f in fn:
            if f.endswith(".jar") and "minecraft" in f.lower() and "sources" not in f.lower():
                cands.append(os.path.join(dp, f))

jar = None
for c in sorted(cands, key=os.path.getsize, reverse=True):
    try:
        names = zipfile.ZipFile(c).namelist()
    except Exception:
        continue
    if "net/minecraft/entity/Entity.class" in names and "net/minecraft/client/gui/DrawContext.class" in names:
        jar = c
        classes = [n[:-6] for n in names if n.endswith(".class")]
        break

with open(os.path.join(OUT, "_jar.txt"), "w") as f:
    f.write(str(jar) + "\n" + "\n".join(cands) + "\n")
if not jar:
    sys.exit(0)

with open(os.path.join(OUT, "_classes.txt"), "w") as f:
    f.write("\n".join(sorted(c for c in classes if c.startswith("net/minecraft/"))))

patterns = [p.strip() for p in open("scripts/dump_patterns.txt") if p.strip() and not p.startswith("#")]
chosen = []
for c in classes:
    if any(re.fullmatch(p, c) for p in patterns):
        chosen.append(c)
chosen.sort()
with open(os.path.join(OUT, "signatures.txt"), "w") as f:
    for i in range(0, len(chosen), 40):
        batch = [c.replace("/", ".") for c in chosen[i : i + 40]]
        r = subprocess.run(["javap", "-p", "-cp", jar] + batch, capture_output=True, text=True)
        f.write(r.stdout)
        if r.returncode != 0:
            f.write("\n// ERR " + r.stderr[-500:] + "\n")

# bytecode for a few classes (to see exact argument order when mixing into private methods)
code_classes = [c for c in classes if c in ("net/minecraft/client/render/fog/FogRenderer", "net/minecraft/client/render/LightmapTextureManager")]
with open(os.path.join(OUT, "code.txt"), "w") as f:
    for c in code_classes:
        r = subprocess.run(["javap", "-p", "-c", "-cp", jar, c.replace("/", ".")], capture_output=True, text=True)
        f.write(r.stdout)
