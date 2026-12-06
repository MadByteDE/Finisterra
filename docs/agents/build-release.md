# Build, versions and packages

## Modules and versions

- One source tree `src/` (`main`, `test`) for every Minecraft version and loader, built with [Stonecutter](https://codeberg.org/stonecutter/stonecutter): each pair is a Gradle project `<mc>-<loader>` (`26.4-fabric`, `26.3-fabric`, `26.3-neoforge`, `1.21.1-fabric`, `1.21.1-neoforge`; folders `versions/`, build files `build.fabric.gradle.kts`, `build.neoforge.gradle.kts`, shared settings `gradle/shared.gradle.kts`).
- `src/` holds the active version 26.4 (`stonecutter.gradle.kts`; a pre-release passes its full version in `settings.gradle.kts`). Differences between versions, in this order of preference:
  - code only 1.21.1 needs lives in the package `de.madbyte.finisterra.legacy` (left out of the 26.x builds);
  - small API differences used by general code go into `VersionCompat` as helpers;
  - renamed classes go into the replacements in `stonecutter.gradle.kts` (the left side must not occur in the 26.x code);
  - inline Stonecutter comments (`//? if >=26.1 {`, `//? if fabric {`) only where nothing else works, e.g. a different abstract method of a vanilla class. `>=26.1` means all 26.x versions, `>26.3` only 26.4 (also its pre-releases); three-way blocks use `//?} else if >=26.1 {`.
- Versions of the mod and its dependencies: `stonecutter.properties.toml`.
- 26.x classes whose API 1.21.1 lacks are listed in `modernOnly` in both build files and left out of the 1.21.1 builds (so far `CaveAquiferExclusion`, `ColumnSampler` and `WindowSampler` in `worldgen/density`).
- Loader packages `de.madbyte.finisterra.fabric` and `.neoforge`: entry points and registration; each build excludes the other loader's package and mod metadata (`fabric.mod.json`, `META-INF/neoforge.mods.toml`).
- Jars: `versions/<mc>-<loader>/build/libs/finisterra-<loader>-<mc>-<version>-<commit>.jar` (`-dirty` with uncommitted changes, no commit id before the first commit). The license texts and the additional terms ship in every jar with the suffix `_finisterra`.
- Tests run in the Fabric projects (JUnit, plain Minecraft classes). `worldgen/WorldStabilityTest` pins a fingerprint per Minecraft version of the island shape, coastal profile, biome layout (placements, shares, cave spots, climate on a grid), stronghold, spawn candidates and structure planner, for two seeds and two settings, built from vanilla's biome list on a synthetic terrain (vanilla's own terrain is not covered). Until 1.0.0 the values are re-recorded with every intended worldgen change (the failure message shows the new ones); from 1.0.0 on a change there means existing worlds change: terrain and layout go behind `worldgen_version`, a change of the structure planner alone is noted under "Compatibility" (see AGENTS.md).
- Dev runs: `./gradlew :26.4-fabric:runServer` (folder `run/`), older versions in `run/<mc>/<loader>` (`run/26.3/fabric`, `run/26.3/neoforge`, `run/1.21.1/<loader>`). Client: `runClient`.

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
