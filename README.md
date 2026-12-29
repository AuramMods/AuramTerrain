# AuramTerrain

AuramTerrain owns world generation, parallel sampling, structures, chunk readiness, portal preparation, Living Horizon, Voxy landing delivery and Distant Horizons priority.

Install `AuramTerrain-<version>.jar` on both sides with AuramCore 1.0.435 or later and AuramAtlas 1.x. Older releases of Core already include this functionality. Core forwards Cubism floor messages and binds the original Worldgen section of auram-common.toml. The `auram.worldgen.*` overrides still apply. Keep the two `art.arcane.auram.util` contracts here for Photon binary compatibility. Core keeps region storage, importers and its separate runtime hooks.

Build for Minecraft 1.20.1 and Forge 47.4.10 with Java 17 and `./gradlew clean build --no-daemon`. Publish the reobfuscated `AuramTerrain-<version>.jar` from `build/libs`, not a development or slim jar. Set `mod_version` in `gradle.properties` for later releases.

## Auram Iris Overworld

**Normal remains the default.** For a new **Auram Iris** world, install **AuramIris 5.2.2 and AuramTerrain 1.0.5** together on the client and server, then choose **Auram Iris**. Keep the rest of the Auram pack installed. On a dedicated server, set an unused `level-name` and `level-type=irisworldgen:auram` before first startup. The preset selects `irisworldgen:iris` for the Overworld only. Changing the setting does not migrate an existing save. Updated generation rules can affect new chunks in existing Iris worlds.

The three Iris habitats use vanilla Minecraft 1.20.1 spawn and feature baselines with Iris climate, colors and objects. The pack also includes [Terralith 2.5.4](https://modrinth.com/datapack/terralith) by Stardust Labs. The Iris biome files have no required Terralith features or additions to Terralith structure tags.

### Climate and column compatibility

Fresh Iris worlds save habitat version 1. At the start of `ChunkGenerator.createState`, AuramTerrain passes the seed to the Iris generator's `LongFunction<BiomeSource>` callback. AuramIris wraps the live source after TerraBlender and Blueprint initialization. When the source changes, Terrain installs it and a new lazy feature sort together before structure filtering. This lets structure checks and decoration see the same set of possible biomes. Older Terrain releases lack this step. An older Iris adapter without the callback retains its existing source and feature order.

AuramIris selects Temperate Plains, Osaka Violet Forest and Calcite Peaks only in parts of dry plains, forest and stony peaks, respectively. Modded winners and deep biomes stay with the underlying source. Rules that name a particular vanilla biome can still miss the new IDs.

AuramTerrain uses Iris ground, water depth and wet channels to adjust climate inputs. It requires the v1 `LongBinaryOperator` callback at signed block X and Z. From low to high, the packed value contains three signed 16-bit heights (ground, water, top), an 8-bit role and version byte 1. Water and top both equal `max(62, ground)`. The role is 1 for wet channels and 0 elsewhere. Missing callbacks and invalid columns raise errors. The separate `IntBinaryOperator` ground query serves preliminary surface heights.

Each horizontal cache miss reads one packed column. The 16-entry per-thread cache reuses the result across heights.

### Biomes O' Plenty redwood pilot

Only the registered `biomesoplenty:trees_redwood_forest` selector in the Iris Overworld can trigger the pilot. Biomes O' Plenty chooses the tree size and runs its placement filters, including sapling survival. At a surviving origin in `biomesoplenty:redwood_forest`, AuramTerrain checks support, clearance, biome and write bounds for a shape built from Biomes O' Plenty blocks. See the [shape sources, license and rebuild instructions](src/main/resources/art/arcane/auramterrain/redwood/redwoods.md).

If the site fails validation before any writes, the selected native tree gets one attempt. Errors propagate without retry. A successful replacement skips the native tree's random draws, so later placements may differ. Sapling growth bypasses this hook.

For comparisons, use fresh worlds with the same seed. Both JVM options default to false.

- `-Dauram.iris.nativeRedwoods=true` bypasses custom tree placement and leaves climate adjustments active.
- `-Dauram.iris.redwoodProbe=true` prints JVM-wide counts to standard output at shutdown. `placed` counts custom successes. `delegated` counts calls to native placement regardless of success. Neither verifies saved trees.
