# Minecraft version updates

What to check when a new Minecraft version comes in. Most API changes break the build or fail a mixin at load (`defaultRequire: 1`); this file lists the spots where a change can slip through silently or change existing worlds. Add every new spot of that kind here when it is built.

## Support window

The previous version stays a full target in the source tree (all features, built and tested with the others) until the new one is released and the most important mods have followed, about two to three weeks after the release; then it is dropped from the tree and keeps only its release branch for hotfixes. Releases of the new version wait for both loaders. The legacy version (now 1.21.1) is not affected.

## Steps

1. **Dependencies:** Fabric Loader and API, NeoForge, YACL, TerraBlender for the new version (`gradle/stonecutter.properties.toml`); without YACL the settings screen is greyed out, without TerraBlender its adapter stays off, both are no blockers for a test build.
2. **Project:** add `<mc>-fabric` and `<mc>-neoforge` (`settings.gradle.kts`, a table per loader in `gradle/stonecutter.properties.toml`, `mc_compat` ranges); `src/` moves to the newest version (`stonecutter active`), the version it replaces gets `//? if` branches or replacements in `stonecutter.gradle.kts`, or is dropped. Decide with the maintainer which versions stay supported.
3. **Build and load:** `./gradlew build`, then a dev server and a dev client per loader; a mixin whose target moved fails at load with its name.
4. **Silent spots:** go through the list below against the new sources (`.gradle/loom-cache/minecraftMaven/.../*-sources.jar`).
5. **World compatibility:** the stability test, and a world created with the previous version opened in the new one (see below).
6. **Docs:** README badge and requirements, `COMPATIBILITY.md`, `CHANGELOG.md`, the version lines in `AGENTS.md` and `build-release.md`.

## Silent spots

- **Positional record constructors and patterns.** A new component breaks the build; two components of the same type that swap places do not. `VanillaRecordsTest` pins the component names of these records and fails on any change; check every use before updating its list:
  - `DensityCompat.withRewrittenFunctions`: `NoiseRouter`, `NoiseGeneratorSettings`, `Aquifer.Config`, `SpawnTargetPoint`;
  - record patterns in `DensityCompat`: `RangeChoiceFunction` (two floats, two functions), `BinaryFunction`, `CacheFunction`;
  - `BiomeParameters`: `Climate.ParameterPoint` (seven parameters of one type);
  - `StructureGuaranteePlanner`: `StructureSet`;
  - `WindowSampler`, `FiniteBiomeSource`: `DensityVolume`.
- **Buffer order of density volumes** (26.4: x became the outer axis, z the middle one): samplers that walk a volume with a running index (`ColumnSampler`, `CaveAquiferExclusion`) must follow `DensitySampler.sampleVolumeNaive`; a wrong order mirrors the values inside each chunk. `DensityVolume` is a record built by position (`WindowSampler`, `FiniteBiomeSource`), pinned in `VanillaRecordsTest`.
- **Fields copied without a rewrite.** `withRewrittenFunctions` rewrites every density function the settings name. A new field holding density functions (in the router, the settings or the aquifer config) must go through `rewrite` too, otherwise it reads vanilla's climate (as the spawn target did before it was added). `debugFunctions` and the material rule are copied as they are.
- **Density function keys** (`DensityKeys`): the passes find vanilla's functions by registry name (`overworld/continents`, `erosion`, `ridges`, `offset`, `factor`, `jaggedness`, `sloped_cheese`, `caves/entrances`, and the large-biome variants). A renamed or restructured function is skipped without an error. At server start the log warns about climate functions the final density does not reach (`FiniteNoiseSettings.unreplacedClimate`, also in `/finisterra info`) and about the other functions above (`missingTerrainFunctions`); `CaveRoof` warns when it finds no cave choice or entrances that are no `min`. Check the dev server log, the new data (`data/minecraft/worldgen/density_function`) and `final_density` for new references.
- **Mixin method lists and injection targets:** `require` counts the matches of all methods of an injector together. `NoiseBasedChunkGeneratorMixin` therefore sets `require` to the number of `settings` reads in its methods (count them with `javap -c` on the new class), so a method that drops its read fails at load. A new method that reads the field is not caught: check that the list still covers every read that depends on density functions, and that the random state is still built from `generatorSettings()` (`ChunkMapMixin`).
- **Vanilla biomes:** a new biome needs a default rule and kind (`DefaultBiomeRules`, `BiomeKind`), a place in the profiles (`BiomeClimateGroup`, or the lists in `data/finisterra/finisterra/profile/`), translations, and a decision whether it is required. Worlds of the previous version have no rule for it; see "Biomes added after a world was created" below. A removed or renamed biome leaves a rule for a missing id.
- **Vanilla's climate parameter list and lookup:** changed ranges of existing biomes (26.4: dripstone and sulfur caves lost humidity 0.7–1) or a changed `Climate.Parameter` distance (26.4: the maximum became exclusive) move cave spots, substitutes and biome borders of existing worlds. `WorldStabilityTest` reads vanilla's list and catches the layout part; `ClimateRange` copies the distance in pure logic and should follow vanilla's.
- **Wrapper types around vanilla's terrain** (26.4: `interpolated` became `upscale`): passes that look through wrappers (`DensityCompat.withoutWrappers`) or expect a function at a fixed depth find nothing when vanilla adds or swaps one.
- **Structure sets:** `#finisterra:guaranteed` lists the vanilla sets by id; a new set needs a decision, a renamed one fails the tag (use `"required": false` for sets a version lacks). Placement classes are read in `StructurePlacementAccessor` and `VersionCompat.locateOffset`.
- **Data formats:** `data/finisterra/worldgen/world_preset/finite_island.json`, the tags, and the codecs of vanilla types inside `FiniteBiomeSource.CODEC`; a data pack format change may need new fields or paths.
- **Client screens:** `CreateWorldScreenMixin` and `WorldCreationUiStateMixin` use internals of world creation that change often; check "Customize", "Re-Create" and the preset button by hand.
- **Mod mixins** (`OptionalMixins`, e.g. Chunksmith): only applied when the mod is present, so a missing target shows up only with that mod installed.

## World compatibility

- A world created with the previous version and opened with the new one must load and keep its surface: outline, cell biomes and wrap (structures not generated yet may change, see AGENTS.md). Vanilla's own changes (terrain, biome ranges, cave biomes) are accepted and need no `worldgen_version`; as with other world generation mods, new chunks next to old ones are not promised to match underground.
- **Biomes added after a world was created** (new vanilla biomes, mods installed later) have no stored rule in that world and must not move its layout: they occur only where vanilla's climate places them, without cells or cave spots. `FiniteBiomeSource` takes the biomes of a saved world (one with stored `biome_regions`) that have no stored rule as added and keeps writing no rule for them. New worlds give them their normal default rule. The server config, which may leave biomes out, keeps taking the defaults.
- **Blending** (`BlenderMixin`): vanilla blends new chunks towards chunks of older versions (heights and biomes up to 7 chunks away, density up to 2), marked by a data fixer (26.4: `BlendingDataFix` gives every overworld chunk from before data version 5122 `blending_data`). Finite worlds keep their terrain across versions, so blending only bent new chunks off it (26.3 → 26.4, island 48, seed 1: biome patches with straight edges and a trench in about a fifth of the chunks next to old ones); `Blender.of` returns the empty blender in finite worlds. Vanilla still recomputes the per-block biomes of old chunks from their stored noise biomes (26.4: `MoveNoiseBiomesFix`), which only moves biome borders by a few blocks.
- `WorldStabilityTest` keeps one set of fingerprints per biome list; a new version keeps the newest set unless its vanilla biome list changed, and then the old worlds' layout must still be checked (see vanilla biomes above).
- In game: create a world with the previous version, open it with the new one, generate new chunks next to old ones and look for seams; `/finisterra info` and `/finisterra biomes` should read the same.
