# AuramTerrain

AuramTerrain owns world generation, parallel sampling, structures, chunk readiness, portal preparation, Living Horizon, Voxy landing delivery and Distant Horizons priority.

Install `AuramTerrain-1.0.0.jar` on both sides with AuramCore 1.0.435 or later and AuramAtlas 1.x. Older releases of Core already include this functionality. Core forwards Cubism floor messages and binds the original Worldgen section of auram-common.toml. The `auram.worldgen.*` overrides still apply. Keep the two `art.arcane.auram.util` contracts here for Photon binary compatibility. Core keeps region storage, importers and its separate runtime hooks.

Build for Minecraft 1.20.1 and Forge 47.4.10 with Java 17 and `./gradlew clean build --no-daemon`. Publish the reobfuscated `AuramTerrain-<version>.jar` from `build/libs`, not a development or slim jar. Set `mod_version` in `gradle.properties` for later releases.
