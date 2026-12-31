# AuramTerrain

AuramTerrain owns world generation, parallel sampling, structures, chunk readiness, portal preparation, Living Horizon, Voxy landing delivery and Distant Horizons priority.

Install `AuramTerrain-<version>.jar` on both sides with AuramCore 1.0.435 or later and AuramAtlas 1.x. Older releases of Core already include this functionality. Core forwards Cubism floor messages and binds the original Worldgen section of auram-common.toml. The `auram.worldgen.*` overrides still apply. Keep the two `art.arcane.auram.util` contracts here for Photon binary compatibility. Core keeps region storage, importers and its separate runtime hooks.

Build for Minecraft 1.20.1 and Forge 47.4.10 with Java 17 and `./gradlew clean build --no-daemon`. Publish the reobfuscated `AuramTerrain-<version>.jar` from `build/libs`, not a development or slim jar. Set `mod_version` in `gradle.properties` for later releases.

## Auram Iris Overworld

**Normal remains the default.** To use Iris, install `AuramIris-5.3.3.jar` and `AuramTerrain-1.0.7.jar` together on the client and server. Replace older copies and keep the rest of Auram installed.

- **Single-player** — Choose **Create New World → World → Auram Iris**. The preset starts with **Bundled Overworld**.
- **Dedicated server** — Set an unused `level-name` and `level-type=irisworldgen:auram` in `server.properties` before first startup.

The preset uses `irisworldgen:iris` only for the Overworld. The full Iris engine generates terrain, caves and objects from the adapted IrisDimensions Overworld 4024 pack. The biome source samples the pack in three dimensions while preserving modded biome choices, Deep Dark, Lush Caves, Dripstone Caves and some vanilla regions. The Auram modpack also includes [Terralith 2.5.4](https://modrinth.com/datapack/terralith) by Stardust Labs.

In a private single-player Normal or Iris Overworld, the local owner can run `/iris studio`. Applying edits reloads the isolated preview and leaves the running world unchanged. See the [AuramIris Forge guide](https://github.com/AuramMods/AuramIris/blob/master/adapters/forge1201/README.md#edit-a-pack-in-iris-studio) for pairing, exports and known limitations.

### Saved worlds and the legacy pilot

New Iris worlds save `auram_pack` as `overworld` for the bundled pack or `studio-v2-<fingerprint>` for a selected Studio export. Back up the whole save before upgrading. Changing `level-type` does not convert an existing world. Updated generation rules can affect new chunks in existing Iris worlds.

Iris saves without `auram_pack` use the legacy pilot. Preserve `<save>/iris/packs/auram/` and the saved `habitat_version`. A missing or zero marker disables pilot habitats. Version 1 enables three habitats and version 2 enables nine. The generator rejects a nonzero pilot marker alongside `auram_pack`.

### Climate and column compatibility

At the start of `ChunkGenerator.createState`, AuramTerrain passes the seed to the Iris generator's `LongFunction<BiomeSource>`. If the source changes, Terrain installs it before structure filtering and sets up a new lazy feature sort using that source’s possible biomes.

For climate, Terrain calls `LongBinaryOperator` with signed block X and Z. The v1 value packs three signed 16-bit heights (ground, water, top), an 8-bit role and version byte 1, from low to high. Water and top both equal `max(62, ground)`. With the full pack, the generator sends role 0 for climate and retains authored water heights for generation and base queries. Only the pilot can send role 1 for a wet channel. Terrain rejects missing packed-column callbacks and invalid v1 values. A separate `IntBinaryOperator` supplies ground Y for preliminary surface queries.

Terrain caches 16 climate columns per thread for reuse across heights. On a miss, Terrain reads one packed column and checks the generator's `LongSupplier` revision before and after sampling. If a provisional hydrology read changes that revision, Terrain uses the result for this call and skips caching it.

### Biomes O' Plenty redwood pilot

Only the registered `biomesoplenty:trees_redwood_forest` selector in the Iris Overworld can trigger the pilot. Biomes O' Plenty chooses the tree size and runs its placement filters, including sapling survival. At a surviving origin in `biomesoplenty:redwood_forest`, AuramTerrain checks support, clearance, biome and write bounds for a shape built from Biomes O' Plenty blocks. See the [shape sources, license and rebuild instructions](src/main/resources/art/arcane/auramterrain/redwood/redwoods.md).

If the site fails validation before any writes, the selected native tree gets one attempt. Errors propagate without retry. A successful replacement skips the native tree's random draws, so later placements may differ. Sapling growth bypasses this hook.

For comparisons, use fresh worlds with the same seed. Both JVM options default to false.

- `-Dauram.iris.nativeRedwoods=true` bypasses custom tree placement and leaves climate adjustments active.
- `-Dauram.iris.redwoodProbe=true` prints JVM-wide counts to standard output at shutdown. `placed` counts custom successes. `delegated` counts calls to native placement regardless of success. Neither verifies saved trees.
