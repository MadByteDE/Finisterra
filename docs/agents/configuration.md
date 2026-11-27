# Configuration and commands

## Settings

`FiniteWorldSettings` is stored in the overworld's biome source (`FiniteBiomeSource.CODEC`, field `settings`) and fixed when the world is created. Codec rules (`SettingsCodecs`): missing fields take the default, every field is always written, and every biome gets an explicit rule (`withExplicitRules`) so saved worlds never depend on default rules.

## Server config (`config`, `mixin/WorldDimensionDataMixin`)

- A dedicated server creates a new world from `level-type`. For `finisterra:finite_island`, `WorldDimensionDataMixin` (on `DedicatedServerProperties$WorldDimensionData.create`) replaces the overworld generator with one whose biome source has the settings of `config/finisterra.json` (`ServerConfig.load`). Existing worlds never read the file; it overrides a world preset changed by a datapack.
- No file: the defaults are written with a rule for every biome of the parameter list, sorted by id, so admins see all they can change. `biome_cell_size_chunks` is left out, so the cell size follows the island size until an admin sets it.
- **Corrections** (`ConfigCorrections`, before decoding): numbers outside their range are clamped (island size, margin, roundness, deformation, headland reach, cell size, biome weights); a value or biome rule that still cannot be read is removed, so it alone takes its default instead of the whole file; unknown names are reported and ignored. Each correction goes to the log and to `/finisterra info` (as a warning with the list on hover). An unreadable file (no JSON) gives the default settings and an error in the log.

## Commands (`command`)

`/finisterra`, registered by the loader packages (Fabric `CommandRegistrationCallback`, NeoForge `RegisterCommandsEvent`). All output goes through `ServerTexts` (English fallback for vanilla clients) with the prefix of `ChatMessages`; lines after the first continue it without the prefix, indented by a space.

- `info` (`InfoReport`): island size and roundness (details on hover), wrapping (click suggests switching it); biomes guaranteed and placed (click runs `biomes`); structure sets guaranteed and starts added (from the outcomes the planner leaves in `StructureGuaranteeAccess`). Warnings last: required biomes that did not fit or found no terrain, structure sets without an enabled biome or without a place, climate functions the terrain does not reach (`FiniteNoiseSettings.unreplacedClimate`, e.g. another mod replaced the terrain), no land biome enabled, config corrections.
- `biomes` (`BiomeReport`): the biomes of the island by `BiomeClimateGroup` (vanilla biomes by name, others "Other"), sorted by estimated share; as many per line as fit into the chat's default width (estimated glyph widths, `ChatLines.width`), the rest on hover of "+n". Click puts `/locate biome` into the chat field.
- `wrapping [on|off]`: shows the wrap state; operators switch it (`WorldWrap.setByOperator`, also sets the world border).
- `devmode on|off` (operators): unbreakable elytra, two stacks of rockets, night vision and dolphin's grace; the items carry a custom data mark, so `off` removes them again.

## Notices

- **On joining** (`Finisterra.onPlayerJoin`; Fabric `ServerPlayConnectionEvents.JOIN`, NeoForge `PlayerLoggedInEvent`): players who decide on the world (operators, or the owner of a singleplayer world even without cheats) are told about required biomes without fitting terrain on the island.
- **On start** (log only): climate functions the terrain does not reach, an ocean margin narrower than the view distance while wrapping is on.
