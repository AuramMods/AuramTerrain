"""Rebuild the bundled redwoods using the 4024 pack and the AuramIris 5.2.0 core."""
import gzip
import hashlib
import json
import os
from pathlib import Path
import struct
import subprocess
import sys
import tempfile
import zipfile


def recipe(pack, name):
    # Preserve part order. Iris uses each part's position in its draw sequence.
    large = name in ("spire", "fork")
    source = "coast" if large else "young"
    tree = json.loads(pack.read(f"procedural/trees/tundra/{source}-redwood.json"))
    del tree["themes"]
    tree.pop("decorations", None)
    tree.update(leafDecay=True, rootExtension=0)
    stem = tree["parts"][0]["stem"]
    children = tree["parts"][0]["children"]
    del children[0]  # Omit root arms that would cross paths or dig into banks.
    crown = children[0]["branches"]
    if large:
        tree.update(seed=71601 if name == "spire" else 71602, variants=5 if name == "spire" else 3)
        stem.update(length=[45, 57], radius=[1.22, 1.41], lean=[0, 1.8], sway=0.5,
                    taper=[[0, 1.48], [0.1, 1.1], [0.48, 0.91], [0.76, 0.58], [1, 0.28]])
        count = [31, 39] if name == "spire" else [29, 35]
        start, needles, lengths = 0.47, 2.4, [[0, 9], [0.55, 5.8], [1, 1.35]]
        children[1]["branches"].update(count=[2, 4], along={"from": 0.26, "to": 0.435})
        if name == "spire":
            del children[2]
        else:
            leader = children[2]["branches"]
            leader.update(count=1, along={"from": 0.6, "to": 0.67})
            leader["part"]["stem"]["length"] = [15, 17]
            leader["part"]["children"][0]["branches"]["count"] = [13, 15]
    elif name == "pole":
        tree.update(seed=71606, variants=8)
        stem.update(length=[27, 38], radius=[0.83, 0.99], lean=[0, 1.4], sway=0.5,
                    taper=[[0, 1.34], [0.11, 1.18], [0.38, 1], [1, 0.36]])
        count, start, needles, lengths = [23, 31], 0.43, 2.1, [[0, 7.4], [0.6, 4.2], [1, 1]]
    else:
        tree.update(seed=71605, variants=8)
        stem.update(length=[16, 27], radius=0.5, lean=[0, 1], sway=0.28, taper=[[0, 1], [1, 0.35]])
        count, start, needles, lengths = [17, 23], 0.39, 1.95, [[0, 5.6], [0.6, 3.2], [1, 1]]

    crown.update(count=count, along={"from": start, "to": 0.98})
    crown["part"]["stem"]["length"] = lengths
    for fan in crown["part"]["children"]:
        fan["blob"]["radius"] = [[0, needles], [1, 1.2]]
        if name != "young":
            fan["blob"].update(height=1.8 if "at" in fan else 1.35, depth=1)
    return json.dumps(tree)


def encode(grid):
    # Flood out from timber to assign vanilla leaf distances. Unsupported leaves are omitted.
    timber, leaves = {}, set()
    for line in grid.splitlines():
        x, y, z, role = line.split()
        point = int(x), int(y), int(z)
        if role == "leaf":
            leaves.add(point)
        else:
            timber[point] = {"X": 7, "Y": 8, "Z": 9}[role]
    cells = timber.copy()
    frontier = set(timber)
    for distance in range(1, 7):
        reached = set()
        for x, y, z in frontier:
            for p in ((x+1, y, z), (x-1, y, z), (x, y+1, z), (x, y-1, z), (x, y, z+1), (x, y, z-1)):
                if p in leaves:
                    reached.add(p)
        leaves -= reached
        cells.update(dict.fromkeys(reached, distance))
        frontier = reached

    result = bytearray(struct.pack(">H", len(cells)))
    for x, y, z in sorted(cells, key=lambda p: (p not in timber, p[1], p[0], p[2])):
        if max(abs(x), abs(z)) > 6 or not 0 <= y < 59:
            raise ValueError(f"Unexpected redwood extent at {(x, y, z)}")
        result.extend(((x + 8) * 16 + z + 8, y, cells[x, y, z]))
    return result


def bake(source, classpath, output):
    with zipfile.ZipFile(source) as pack:
        inputs = "\n".join(recipe(pack, name) for name in ("young", "pole", "spire", "fork"))
    with tempfile.TemporaryDirectory() as classes:
        subprocess.run(["javac", "-proc:none", "-cp", classpath, "-d", classes,
                        Path(__file__).with_name("GrowRedwoods.java")], check=True)
        grids = subprocess.run(["java", "-cp", classes + os.pathsep + classpath,
                                "art.arcane.iris.generation.procedural.part.GrowRedwoods"],
                               input=inputs, text=True, stdout=subprocess.PIPE, check=True).stdout
    data = b"IRW1" + b"".join(encode(grid) for grid in grids.strip().split("\n\n"))
    Path(output).write_bytes(gzip.compress(data, compresslevel=9, mtime=0))
    print("IRW1", len(data), "bytes, SHA-256", hashlib.sha256(data).hexdigest())


if __name__ == "__main__":
    bake(*sys.argv[1:])
