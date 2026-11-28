# Configuration and commands

## Settings

`FiniteWorldSettings` is stored in the overworld's biome source (`FiniteBiomeSource.CODEC`, field `settings`) and fixed when the world is created. Codec rules (`SettingsCodecs`): missing fields take the default, every field is always written, and every biome gets an explicit rule (`withExplicitRules`) so saved worlds never depend on default rules. A record codec takes at most 16 fields, so `CODEC` combines two map codecs (`IslandFields`: size, margin, outline, cell size; `WorldFields`: the rest); both write into the same flat JSON object, so the split is invisible in saved worlds and `config/finisterra.json`. New fields go into either group (or a third), never as a nested object.

## Settings screen (`client`, needs YACL)

- "Customize" on the world creation screen: `WorldCreationUiStateMixin` adds `FiniteWorldPresetEditor` to vanilla's immutable editor map (NeoForge looks the editor up in its own map, `FinisterraNeoForgeClient` registers it there; on NeoForge 1.21.1 the mixin may find nothing). Without YACL (optional dependency, `recommends` on Fabric) the button stays greyed out and the defaults apply. Saving writes the settings into the world being created (`FiniteWorldPreset.withSettings`). `CreateWorldScreenMixin`: "Re-Create" keeps the finite preset, which vanilla would replace by "Default".
- `SettingsScreen` builds the tabs; the options read the saved `SettingsDraft` and write to `Drafts.target`. Export switches the target to a copy, writes every pending value into it and saves that as the server config (`ServerConfig.export`, the old file as `finisterra.json.bak`; an automatic cell size stays automatic).
  - **World:** island size (steps of 16), margin (a new world starts at the client's render distance, at least 12 chunks for the mushroom islets, applied on the first opening of the screen even without saving; config files and servers keep 16), roundness, cell size (leftmost position automatic, shows the size it resolves to), biome variety, climate layout, inland water, mountains (a slider over the values), wrapping, spawn on a beach, export. Outline deformation and headland reach are config only.
  - **Biomes** (`BiomeOptions`): the single-biome island (a cycling list: off, then the land biomes with cells by name; "Choose …" opens a second YACL screen with these as buttons and its search field, a click sets the cycling option and returns), a profile (`BiomeProfile`: standard, no snow, temperate, tropical, frost, wasteland; neutral biomes and those of other mods always stay on), then one collapsed group per mod (`BiomeTableModel`: vanilla first, then by mod name; sections by `BiomeKind`, biomes by name) with a summary (enabled / all, share of the island their weights ask for, red when no land biome is on), a toggle for the whole group, and a tick box per biome whose tooltip shows its climate ranges.
  - **Biome weighting:** tier for biomes with cells and caves, weight for biomes with cells. The weight slider moves over fixed steps that include every default weight; a weight between them stays until the slider moves. The word next to it estimates how often the biome appears: cells it asks for = estimated island cells (half of (island size / cell size)²) · weight / summed weight; bounds 0.2, 0.6, 1.5, 4 between very rare … very common, guaranteed tiers at least "normal".
  - **Structures:** a tick box per set of `#finisterra:guaranteed`, named by its id (`unguaranteed_structures`); the guarantee as a whole stays on when saved from the screen.
  - **About** (`AboutTab`, vanilla widgets): logo, version, the author attribution (worded as in the README and `ADDITIONAL-TERMS.md`), credits, license.

## Server config (`config`, `mixin/WorldDimensionDataMixin`)

- A dedicated server creates a new world from `level-type`. For `finisterra:finite_island`, `WorldDimensionDataMixin` (on `DedicatedServerProperties$WorldDimensionData.create`) replaces the overworld generator with one whose biome source has the settings of `config/finisterra.json` (`ServerConfig.load`). Existing worlds never read the file; it overrides a world preset changed by a datapack.
- No file: the defaults are written with a rule for every biome of the parameter list, sorted by id, so admins see all they can change. `biome_cell_size_chunks` is left out, so the cell size follows the island size until an admin sets it.
- **Corrections** (`ConfigCorrections`, before decoding): numbers outside their range are clamped (island size, margin, roundness, deformation, headland reach, cell size, biome weights); a value or biome rule that still cannot be read is removed, so it alone takes its default instead of the whole file; unknown names are reported and ignored. Each correction goes to the log and to `/finisterra info` (as a warning with the list on hover). An unreadable file (no JSON) gives the default settings and an error in the log.

## Commands (`command`)

`/finisterra`, registered by the loader packages (Fabric `CommandRegistrationCallback`, NeoForge `RegisterCommandsEvent`). All output goes through `ServerTexts` (English fallback for vanilla clients) with the prefix of `ChatMessages`; lines after the first continue it without the prefix, indented by a space.

- `info` (`InfoReport`): island size and roundness (details on hover), wrapping (click suggests switching it); biomes guaranteed and placed (click runs `biomes`); structure sets guaranteed and starts added (from the outcomes the planner leaves in `StructureGuaranteeAccess`). With a single biome, the biome line names it. Warnings last: an ignored single biome, required biomes that did not fit or found no terrain, structure sets without an enabled biome or without a place, climate functions the terrain does not reach (`FiniteNoiseSettings.unreplacedClimate`, e.g. another mod replaced the terrain), no land biome enabled, config corrections.
- `biomes` (`BiomeReport`): the biomes of the island by `BiomeClimateGroup` (vanilla biomes by name, others "Other"), sorted by estimated share; as many per line as fit into the chat's default width (estimated glyph widths, `ChatLines.width`), the rest on hover of "+n". Click puts `/locate biome` into the chat field.
- `wrapping [on|off]`: shows the wrap state; operators switch it (`WorldWrap.setByOperator`, also sets the world border).
- `devmode on|off` (operators): unbreakable elytra, two stacks of rockets, night vision and dolphin's grace; the items carry a custom data mark, so `off` removes them again.

## Notices

- **On joining** (`Finisterra.onPlayerJoin`; Fabric `ServerPlayConnectionEvents.JOIN`, NeoForge `PlayerLoggedInEvent`): players who decide on the world (operators, or the owner of a singleplayer world even without cheats) are told about required biomes without fitting terrain on the island.
- **On start** (log only): climate functions the terrain does not reach, an ocean margin narrower than the view distance while wrapping is on.
