#!/usr/bin/env python3
"""Resolve current Fabric versions for Minecraft 1.21.11 and write them into gradle.properties."""
import json
import re
import sys
import urllib.request

MC = "1.21.11"


def get(url):
    with urllib.request.urlopen(url, timeout=60) as r:
        return r.read().decode("utf-8")


yarn = json.loads(get(f"https://meta.fabricmc.net/v2/versions/yarn/{MC}"))[0]["version"]
loaders = json.loads(get("https://meta.fabricmc.net/v2/versions/loader"))
loader = next(l["version"] for l in loaders if l.get("stable"))
meta = get("https://maven.fabricmc.net/net/fabricmc/fabric-api/fabric-api/maven-metadata.xml")
apis = [v for v in re.findall(r"<version>([^<]+)</version>", meta) if v.endswith("+" + MC)]
fabric = apis[-1]

props = {}
lines = open("gradle.properties", encoding="utf-8").read().splitlines()
out = []
for line in lines:
    if line.startswith("yarn_mappings="):
        line = "yarn_mappings=" + yarn
    elif line.startswith("loader_version="):
        line = "loader_version=" + loader
    elif line.startswith("fabric_version="):
        line = "fabric_version=" + fabric
    out.append(line)
open("gradle.properties", "w", encoding="utf-8").write("\n".join(out) + "\n")
print("yarn", yarn, "loader", loader, "fabric-api", fabric)
