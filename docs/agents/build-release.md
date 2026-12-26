# Build, versions and packages

## Modules and versions

- One source tree `src/` (`main`, `test`) for every Minecraft version and loader, built with [Stonecutter](https://codeberg.org/stonecutter/stonecutter): each pair is a Gradle project `<mc>-<loader>` (`26.4-fabric`, `26.4-neoforge`, `26.3-fabric`, `26.3-neoforge`, `1.21.1-fabric`, `1.21.1-neoforge`; folders `versions/`, build files `gradle/build.fabric.gradle.kts`, `gradle/build.neoforge.gradle.kts`, shared settings `gradle/shared.gradle.kts`). Projects and jars are named after the release, not its updates: `26.4-*` builds against 26.4.1 (`settings.gradle.kts`, table `26.4.1` in `gradle/stonecutter.properties.toml`), and its jar covers 26.4 and 26.4.1 (`mod.mc_compat`).
- `src/` holds the active version 26.4 (`stonecutter.gradle.kts`; a pre-release passes its full version in `settings.gradle.kts`). Differences between versions, in this order of preference:
  - code only 1.21.1 needs lives in the package `de.madbyte.finisterra.legacy` (left out of the 26.x builds);
  - small API differences used by general code go into `VersionCompat` as helpers, those of density functions and the noise router into `worldgen/density/DensityCompat`;
  - renamed classes go into the replacements in `stonecutter.gradle.kts` (the left side must not occur in the 26.x code);
  - inline Stonecutter comments (`//? if >=26.1 {`, `//? if fabric {`) only where nothing else works, e.g. a different abstract method of a vanilla class. `>=26.1` means all 26.x versions, `>26.3` only 26.4 (also its pre-releases); three-way blocks use `//?} else if >=26.1 {`.
- Versions of the mod and its dependencies: `gradle/stonecutter.properties.toml`. Only the Loom version (`loomx.loom_version`) stays in `gradle.properties`: loom-back-compat reads it before the root build script loads the toml, which the IDE sync (Buildship) needs.
- Loader ranges stay wide on purpose (user 2026-12-23: modpacks pin Fabric API and NeoForge, do not break them): Fabric API `*`, NeoForge the whole line (`mod.neo_compat`), Fabric Loader `>=0.19.3` for Quilt. We build against the newest builds; the oldest ones tested in game are 1.21.1: Fabric API 0.104.0 (YACL needs it), NeoForge 21.1.1 (needs Java 21, its Mixin cannot read Java 25 classes in dev runs); 26.3: Fabric API 0.160.6, NeoForge 26.3.0.76; 26.4: Fabric API 0.169.3, NeoForge 26.4.0.25-beta (only betas so far; the dev server also ran on 26.4.0.0-beta, but betas sort below 26.4, so `[26.4,)` leaves it out). Earlier Fabric API builds of a line target snapshots and crash on the release by themselves. Code that uses new loader API must still compile against these builds.
- 26.x classes whose API 1.21.1 lacks are listed in `modernOnly` in both build files and left out of the 1.21.1 builds (so far `CaveAquiferExclusion`, `ColumnSampler` and `WindowSampler` in `worldgen/density`).
- Loader packages `de.madbyte.finisterra.fabric` and `.neoforge`: entry points and registration; each build excludes the other loader's package and mod metadata (`fabric.mod.json`, `META-INF/neoforge.mods.toml`).
- Jars: `versions/<mc>-<loader>/build/libs/finisterra-<loader>-<mc>-<version>-<commit>.jar` only for a clean build on the tag `v<version>`; every other build is `finisterra-<loader>-<mc>-<last release>-snapshot-<commit>.jar` (`-dirty` with uncommitted changes), with the mod version `<last release>-snapshot-<commit>` in game (About tab, mod list), so test jars between releases are never taken for a release (user 2026-12-16). The version must start with a digit: NeoForge (FML 4 and 12) rejects the jar otherwise ("Illegal version number specified"), which broke the NeoForge test jars named `snapshot-<commit>` (2026-12-18). `build-release.sh` stops unless the tree is clean and at the tag. The license texts and the additional terms ship in every jar with the suffix `_finisterra`.
- Tests run in the Fabric projects (JUnit, plain Minecraft classes). `worldgen/WorldStabilityTest` pins a fingerprint per Minecraft version of the island shape, coastal profile, biome layout (placements, shares, cave spots, climate on a grid), stronghold, spawn candidates and structure planner, for two seeds and six settings (one line per settings, both seeds in it; a released worldgen version is one entry in `RELEASED`), built from vanilla's biome list on a synthetic terrain (vanilla's own terrain is not covered). Two settings are the current ones (defaults and a small island); their values are re-recorded with every intended change for new worlds until that worldgen version is released (the failure message shows the new ones). The others are released worlds as they decode now and never change: `1.0 default`, `1.0 small` (1.0.x, `worldgen_version` 0, missing fields off; on 26.3 and 1.21.1 the values of 1.0.1) and `1.1 default`, `1.1 small` (1.1.0, `worldgen_version` 1). A change there means existing worlds change: terrain and layout go behind `worldgen_version`, a change of the structure planner alone is noted under "Compatibility" (see AGENTS.md).
- Dev runs: `./gradlew :26.4-fabric:runServer` (folder `run/`), older versions in `run/<mc>/<loader>` (`run/26.3/fabric`, `run/26.3/neoforge`, `run/1.21.1/<loader>`); NeoForge 26.4 in `run/neoforge`. Client: `runClient`.

## Packages

All under `de.madbyte.finisterra`:

| Package | Content |
|---|---|
| (root) | `Finisterra` (common entry), `ServerTexts`, `ChatMessages`, `VersionCompat` |
| `config` | settings record, codecs, biome rules and their defaults, server config and its corrections (see `configuration.md`) |
| `command` | `/finisterra` (see `configuration.md`) |
| `worldgen` | biome source, parameter list adapter, noise settings rewrite, seam filter, strongholds, coastal spawn, noise and interpolation helpers |
| `worldgen.biome` | biome layout, pure logic (see `biome-layout.md`) |
| `worldgen.island` | island shape, pure logic (see `island-shape.md`) |
| `worldgen.density` | runtime density functions and column transforms |
| `worldgen.structure` | structure guarantee and woodland mansion foundations (see `structures.md`) |
| `world` | world bounds, world border, nether portal exits (see `wrap.md`) |
| `wrap` | wrapping, seam curtain, chunk preloading (see `wrap.md`) |
| `platform` | what the common code needs from the loader (wrap state, mod names, config folder) |
| `compat` | support for other mods, `OptionalMixins` (see `mod-compat.md`) |
| `mixin` | mixins for all versions (`finisterra.mixins.json`) |
| `legacy`, `legacy.mixin` | 1.21.1 only (`finisterra.legacy.mixins.json`, left out of the 26.x jars) |
| `client`, `client.mixin`, `client.screen` | settings screen with YACL, preset editor, world creation mixins (`finisterra.client.mixins.json`, see `configuration.md`) |
| `fabric`, `neoforge` | loader entry points and `Platform` implementations, NeoForge's client entry point (only in their loader's jar) |
