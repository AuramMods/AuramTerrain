# Iris redwood geometry

AuramTerrain adapts two public-domain recipes from [IrisDimensions Overworld 4024](https://github.com/IrisDimensions/overworld/releases/download/4024/overworld.zip). The ZIP has SHA-256 `e3001b2d516a16c916becd1d056c53d300799b58589494cef821987be30c3fa1`. The original [public-domain dedication](IrisDimensions-license.md) accompanies the geometry.

- `procedural/trees/tundra/young-redwood.json` supplies eight young trees and eight poles.
- `procedural/trees/tundra/coast-redwood.json` supplies five single-leader and three forked trees.

The adaptation drops the root arms, decorations and autumn themes, changes the taper and height ranges and lifts the main crown. Iris grows and joins the branches offline. A six-neighbor flood from the timber assigns leaf distances and drops unsupported foliage. The resource stores only shapes. Biomes O' Plenty supplies the actual timber and leaves.

## Rebuilding

Run from the AuramTerrain source root with JDK 17 on PATH and Python 3.12. Set `IRIS`, `GSON` and `FASTUTIL` to local paths for AuramIris 5.2.0, Gson 2.10 and fastutil 8.5.9 jars. The tested AuramIris release jar has SHA-256 `166fe6b8006fcd33902d240f082cf98937a2369260287479f55b6dc451dcfdb8`. The tools use the engine's package-private part API only during the bake.

```sh
python3 tools/redwoods/bake.py overworld.zip "$IRIS:$GSON:$FASTUTIL" redwoods.irw.gz
```

The decompressed output is 41,689 bytes with SHA-256 `08997115675dc5f629827131e93a400ad064097a5cf61e9dc0211d0cce381258`. Gzip headers can vary by platform. The bundled file lives in `src/main/resources/art/arcane/auramterrain/redwood/`. Run `RedwoodShapesTest` after replacing it.

## IRW1

Gzip wraps four ASCII bytes `IRW1` and 24 shapes in the order above. Each starts with a big-endian unsigned 16-bit voxel count. Each voxel has three unsigned bytes, timber first.

1. The high nibble stores X+8 and the low nibble Z+8.
2. Y starts at zero immediately above the soil.
3. Values 1–6 give the distance to supporting timber. Values 7, 8 and 9 denote timber along X, Y and Z.

The position hash selects a variant within the native size and one of eight orientations. Mirror X before turning. Odd quarter turns exchange X and Z timber axes.
