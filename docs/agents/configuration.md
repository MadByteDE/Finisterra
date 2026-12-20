# Configuration and commands

## Settings

`FiniteWorldSettings` lives in the overworld's biome source (`FiniteBiomeSource.CODEC`, field `settings`) and is fixed when the world is created.

- **Codec rules** (`SettingsCodecs`): a missing field takes the default (for fields added after 1.0.0: the old behavior, e.g. `rock_formations` off); every field is always written; every biome gets an explicit rule (`withExplicitRules`).
- `CODEC` joins two map codecs (`IslandFields`, `WorldFields`), as a record codec takes at most 16 fields. Both write into one flat object; new fields go into either group, never into a nested object.
- **`worldgen_version`**: which terrain changes a world has, so saved worlds keep their terrain. Missing = 0; new worlds get `CURRENT_WORLDGEN_VERSION`. A terrain or layout change for new worlds raises it and checks `worldgenVersion >= <constant>`. Not in the screen; the config file never writes it and is always read as the current version.

| Version | Since | Change |
|---|---|---|
| 0 | 1.0.0 | worlds without the field |
| 1 | 1.1.0 | `WaterlineGap`, temperature cost of cave spots (`CaveSpots`), grouped cell filling (`BiomePlacer`) |
| 2 | 1.2.0 | less inland water at every level (`InlandWater`) |

- **Default biome rules** (`DefaultBiomeRules`): tiers and weights for vanilla and known mod biomes. Biome tags `#finisterra:weight/<n>` and `#finisterra:tier/<tier>` win over them (`compat/BiomeRuleTags`; highest weight, first tier in the order required, standard, random). `mixin/RegistryDataLoaderMixin` reads them when the worldgen registries load; on 1.21.1 tags are bound later, so `legacy/BiomeTagFiles` reads the tag files itself. Tags only change new worlds.

## Settings screen (`client`, needs YACL)

- "Customize": `WorldCreationUiStateMixin` adds `FiniteWorldPresetEditor` to vanilla's editor map (NeoForge: `FinisterraNeoForgeClient`). Without YACL the button stays greyed out. Saving writes the settings into the world being created (`FiniteWorldPreset.withSettings`). `CreateWorldScreenMixin` keeps the finite preset on "Re-Create" and drops the stored biome regions and windswept list there (`FiniteWorldPreset.withInstalledBiomeMods`), so biome mods installed since the old world join the new one, as vanilla adds their data packs; the other settings, `worldgen_version` included, stay.
- Options read `Drafts.source` and write to `Drafts.target`; both are the saved draft, except while exporting (target) or applying a profile (source).
- **Export** ("Save as default", `ServerConfig.export`): writes the pending values to `settings.json` (old file as `.bak`), only what differs from the defaults (`keepChangesOnly`), so later default changes still reach players. An automatic cell size stays automatic.
- **Island preview** (`IslandPreview`): the whole world above the description of every option (`ScreenOptions.description`). Drawn with plain rectangles (one per run of a colour in a row), as the texture APIs differ between versions, in screen pixels: each picture pixel covers a whole number of them, so the map stays sharp. Two stages on a background thread: the outline (`IslandPicture`) once the values have rested 250 ms, if the geometry or the coast seed changed; the biomes and relief after 750 ms, if any setting or the seed changed (`PreviewWorld`: the finite noise settings and a random state built from the world being created, one climate sample per pixel for the biome (looked up at depth 0, the ground: some mod biomes, e.g. chalk cliffs of Regions Unexplored, fill the air high above it) and the height from the layout's surface curve; `SurfaceColors`: a colour per biome tag, looked up once per biome, the sea tinted halfway towards the water colour of its ocean biome, shaded in four steps towards the north-west light). The outline decides what is sea, as the ocean biomes begin some way off the shore. A picture is shown only if it belongs to the latest outline; an outline does not replace the biomes of the same outline, and a biome request that a newer one replaced while it waited for a thread is skipped. 26.4 takes about 0.4 s for the biomes, 1.21.1 about 0.6 s (island 64). YACL scrolls an image that does not fit above its text, so each description draws the map only as large as the room its text leaves (`DescriptionPane`: the bottom of YACL's clipping, found with `containsPointInScissor`; at least 64 pixels, where YACL still scrolls). The coast seed comes from the world seed as the terrain derives it (`ClimateFunction.coastSeed`); an empty seed field gets a random seed, so the world matches the picture. The picture shows the seed at its bottom edge (left out where it does not fit), and `WorldTabMixin` writes it into vanilla's seed field, which vanilla fills only when it builds the tab. `PreviewWorld.picture` draws it for the screen and for `PreviewExport`, a dev-only aid for measurements: with the system property `finisterra.devTools` (set only by the Loom and ModDev run configurations) the server renders the islands listed in `finisterra-preview-jobs.json` in its folder at start (settings as in `settings.json`, also with `profile`), as PNG and raw data (outline, estimated height, biome per pixel).
- **Save as profile** (`Profiles.save`, a button in the "Save" section opens a screen with the name and the switch): writes the pending values with the typed name to `config/finisterra/profiles/<name>.json`, only what differs from the starting values. It joins the profile list at once (`ProfileOption` cycles through a list of its own, as YACL's is fixed).
- Level names (off, far fewer … far more) are shared under `finisterra.screen.level.<name>`; a setting's own key wins (`ScreenOptions.valueText`, e.g. `inland_water.fewest` "Far less", needed in every language as English is the fallback).
- Tabs:
  - **World:** profile (see "Profiles"), island size, margin, roundness, outline deformation (shown as twice the stored value, 0–100 %), coast ruggedness (field `headland_reach`), cell size (leftmost = automatic), biome variety, climate layout, inland water, mountains, rock formations, wrapping, beach spawn, save (as default or as profile).
  - **Biomes** (`BiomeOptions`): single-biome island (cycling list, "Choose …" opens a searchable list), then one collapsed group per mod (`BiomeTableModel`) with a summary (enabled / all, share of the island, red without a land biome), a group toggle and a tick box per biome (tooltip: climate ranges).
  - **Biome weighting:** tier (biomes with cells, caves) and weight (biomes with cells). The weight slider moves over fixed steps containing every default weight. The word beside it estimates frequency: island cells (≈ half of (island size / cell size)²) · weight / summed weight, bounds 0.2, 0.6, 1.5, 4; guaranteed tiers at least "normal".
  - **Structures:** the guarantee as a whole (`guarantee_structures`), then a tick box per set of `#finisterra:guaranteed` (`unguaranteed_structures`), greyed out while the guarantee is off.
  - **About** (`AboutTab`): logo, version, author attribution (same wording as README and the mod metadata description), credits, license. `Content` implements YACL's tab interface itself (`TabExt` on 26.x, `Tab` on 1.21.1) instead of extending vanilla's `GridLayoutTab`, whose constructor differs between versions; `createTab` returns `Content`, so the compiler bridges to the return type of the YACL it was built with. A newer YACL that changes this API leaves the screen blank (YACL 3.9.12 on 26.3 broke 1.0.0–1.2.0), so the jars require at least the YACL version they are built against (`breaks` in `fabric.mod.json`, `versionRange` in `neoforge.mods.toml`, both from `deps.yacl`).

## Config file

All files lie in `config/finisterra/` (`ServerConfig.folder`). A `config/finisterra.json` from before 1.3.0 and its `.bak` are moved into it once; the old `finisterra-defaults.json` is deleted.

- **Singleplayer:** choosing the finite preset (`WorldCreationUiState.setWorldType`) applies `settings.json` (`ServerConfig.loadIfPresent`, writes nothing). "Customize" replaces its values.
- **Dedicated server:** for `level-type=finisterra:finite_island`, `WorldDimensionDataMixin` gives the overworld the settings of the file (`ServerConfig.load`). Without a file it writes the defaults with a rule per biome (cell size left out, so it follows the island size). Existing worlds never read the file.
- **Field `profile`** (an id, also `custom:<name>`): the file starts from that profile applied to the defaults, its other fields go over it (`SettingsOverlay`, also used by `Profile.apply`). Biome rules equal to the defaults are skipped there, so a written file with a rule per biome keeps the profile's choice. An unknown id is a correction. The biome list and mod climates are read only when a profile is named (`Profiles.resolver`): they collect the biome regions, which takes about half a second with large biome mods. The screen's export writes no `profile`.
- **Reference file** `defaults.json`: written on every start, every field at its default plus one example biome rule; never read.
- **Corrections** (`ConfigCorrections`, before decoding): numbers are clamped to their range; an unreadable value or biome rule takes its default alone; unknown names are ignored. Each correction is logged and shown in `/finisterra info`. A file that is no JSON gives the defaults.

## Profiles (`Profile`, `Profiles`, `ProfileOption`)

- A profile is a JSON file in the data pack registry `finisterra:profile` (`data/<namespace>/finisterra/profile/<name>.json`), not synced, so vanilla clients can join. Registered in the loader packages (Fabric `DynamicRegistries`, NeoForge `NewDatapackRegistryEvent`, 1.21.1 `DataPackRegistryEvent.NewRegistry`). Ours ship this way; players' own lie in `config/finisterra/profiles/` (id `custom:<name>`).
- Fields, all optional and read leniently, so a broken profile never blocks world loading; a value of the wrong type is logged (`SettingsCodecs.loggingErrors`):
  - `name`, `description`: text components, kept as JSON until displayed.
  - `climates` (`ProfileClimate`): snow, cold, temperate, warm; `warm_humid` and `warm_dry` sort only mod biomes. Neutral biomes, mod biomes without a climate and all oceans (`#minecraft:is_ocean`) always stay: otherwise a temperate island lost its warm and cold seas, whose climate went to mushroom fields and forest under water. Only `disable_biomes` turns an ocean off; since only oceans replace oceans (worldgen version 3), *No snow and ice*, *Tropical island* and *Wasteland* turn off the frozen oceans that way, which cold oceans replace. Missing keeps every climate, an empty list none (wasteland picks its biomes only by `enable_biomes`).
  - `enable_biomes`, `disable_biomes`: ids or biome tags (`#…`); disable wins. `InstalledBiomes.resolve` logs an entry that matches nothing if biomes of its namespace exist (likely a typo); entries of mods not installed stay quiet.
  - `settings`: fields of `settings.json`; biome rules merge field by field, `worldgen_version` is ignored.
- `Profile.apply` starts from the starting values (`settings.json` or defaults), not from the screen, so a profile leaves nothing behind when switching; only the changes by hand come along (`Profiles.withChanges`: what differs from the values of the profile picked last, biome rules field by field, laid over the starting values before the new profile).
- Screen: a cycling list of the profiles at the top of the world tab; "custom settings" is shown but not in the list. Picking a profile sets every option through `SettingsScreen.setOptions`. It stays picked after changes by hand and reads "(modified)" while the pending values differ from it; "custom settings" only stands for starting values that equal no profile.

## Commands (`command`)

`/finisterra`; output through `ServerTexts` with the prefix of `ChatMessages`, follow-up lines indented without it.

- `info` (`InfoReport`): island size and roundness, wrapping (click to switch), biomes guaranteed and placed (click runs `biomes`; the hover names the mods of the used biome regions), structure sets and added starts. Warnings last: ignored single biome, required biomes missing (one warning for both causes: no free cell, no fitting terrain), structure sets without biome or place, climate functions the terrain does not reach, no land biome, missing biome region mods, config corrections.
- `biomes` (`BiomeReport`): island biomes by `BiomeClimateGroup`, sorted by share, the largest three per group (one line of the chat at its default width), the rest on hover of "+n"; click suggests `/locate biome`.
- `wrapping [on|off]`: shows the wrap state; operators switch it (also sets the world border).

## Notices

- **On joining** (`Finisterra.onPlayerJoin`): operators and the singleplayer owner hear about required biomes without fitting terrain.
- **On start** (log only): climate functions the terrain does not reach, an ocean margin narrower than the view distance while wrapping is on.
