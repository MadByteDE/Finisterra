# Finisterra compatibility

Finisterra keeps the vanilla terrain generator and only reshapes its climate into an island, so most mods work as usual. This page lists what was checked and what to look out for. Not listed means not checked; reports are welcome on the [issue tracker](https://github.com/MadByteDE/Finisterra/issues).

## Mods

| Mod | Status |
|---|---|
| **Biome mods** using TerraBlender (e.g. Biomes O' Plenty, Nyctophobia, Oh The Biomes We've Gone, Ars Elemental, Regions Unexplored before 0.6) | Supported. The biome weights replace TerraBlender's region weights. |
| **Biome mods** using Biolith (e.g. Terrestria, Promenade) | Supported. Biomes that replace a vanilla biome take its place and terrain; the biome weights replace Biolith's shares. Biolith's sub-biomes do not appear. |
| **Terralith** and other projects of Stardust Labs | Not supported. The license of Stardust Labs does not allow their works to be used in AI-assisted projects such as this one ([license](https://github.com/Stardust-Labs-MC/Terralith)), so Finisterra is neither tested nor tuned with them. |
| **Biome mods** using Lithostitched (e.g. Regions Unexplored from 0.6) | Supported from Finisterra 1.1.0. Biomes that replace a vanilla biome take its place and terrain; the biome weights replace Lithostitched's regions. Cave biomes it places by noise of their own (Regions Unexplored's prismachasm, redstone caves and inferno) get places of their own below the island from Finisterra 1.4.0. |
| **Biome Replacer** | Incompatible: no effect on the island. Use the biome tab instead. |
| **Tectonic** and other mods that replace the overworld terrain | Not supported; `/finisterra info` warns about them. |
| **Distant Horizons, Voxy, Bobby** and similar | Work, but show open ocean beyond the margin, so crossing an edge looks like a jump. Distant Horizons: set `generationMaxChunkRadius` in `config/DistantHorizons.toml` to half the world size plus the margin in chunks (default 84, see `/finisterra info`), 0 for other worlds; its mode `FEATURES` leaves out distant structures and rocks. Voxy: pre-generate, then `/voxy import world`. |
| **Turbo for Distant Horizons** | Incompatible: its distant terrain lacks the island. Set `enabled = false` or exclude `minecraft:overworld` in `config/dhturbo-common.toml`. |
| **Fast Noise** | Works on 1.21.1; incompatible on 26.3 (the island's terrain is missing), not checked on 26.4. |
| **C2ME** | Works. |
| **FerriteCore** | Works. |
| **ModernFix** | Works from Finisterra 1.0.1. Before, `/locate` could miss guaranteed structures; set `mixin.perf.cache_strongholds=false` in `config/modernfix-mixins.properties`. |
| **Map, minimap and locator mods** (e.g. JourneyMap, Nature's Compass, Explorer's Compass) | Work, but do not know about wrapping: maps end at the edge, and distances may be the long way round. |
| **Structure mods** (e.g. YUNG's, Towns & Towers, Repurposed Structures, ChoiceTheorem's Overhauled Village, Moog's Voyager Structures) | Work, but are only guaranteed if a data pack adds their structure sets to `#finisterra:guaranteed` (see below). Strongholds are the exception: from Finisterra 1.3.2, those of mods such as YUNG's Better Strongholds always start on the island. |
| **Structure mods that replace a vanilla structure** with a set of their own (e.g. Dungeons and Taverns' Woodland Mansion and Ocean Monument Replacement) | Work, but the replacement is only guaranteed if a data pack adds its set (see below). Such mods leave an empty placeholder in the vanilla set; up to Finisterra 1.2.0, the guarantee placed that placeholder, so `/locate` found the structure where nothing was built. |
| **Sparse Structures** | Works, but not recommended: it spreads structures out, while Finisterra tries to bring as many places as possible onto one island. |
| **Village Spawn Point, Biome Spawn Point** | Work and replace the spawn on a beach (Biome Spawn Point only once biomes are set in its config). |
| **Chunk pre-generators** ([Chunksmith](https://modrinth.com/mod/chunksmith), Chunky, …) | Work; Chunksmith is recommended for singleplayer. See [Pre-generating the world](#pre-generating-the-world). |
| **Random teleport** plugins | Use a radius within the island. |

A world keeps the TerraBlender, Biolith and Lithostitched biome mods it was created with: mods installed later do not change it. If one of them is missing, the log, `/finisterra info` and a message on joining warn that new chunks will not match the existing ones. Mods that add their biomes to vanilla's own biome list are read anew on every start: adding or removing one changes the biomes of new chunks without a warning.

## Pre-generating the world

In singleplayer, the easiest way is [Chunksmith](https://modrinth.com/mod/chunksmith): when you first enter a new world, it pre-generates the whole world and 8 chunks beyond its edge, nothing to set up.

For other pre-generators: the world is a square centred on 0/0; `/finisterra info` shows its size in chunks. With Chunky:

```
/chunky center 0 0
/chunky shape square
/chunky radius <half the world size in blocks>
/chunky start
```

Do not use `/chunky worldborder`: on 26.x with wrapping on, Finisterra keeps a safety border well beyond the world, and Chunky would pre-generate several times the area, almost all of it ocean.

## For mod and data pack authors

- **Guaranteed structures:** Finisterra guarantees only vanilla structures. To make sure a structure set from a mod appears at least once on the island, add it to the tag `data/finisterra/tags/worldgen/structure_set/guaranteed.json`, either in the mod itself or in a data pack (players can put one into the world's `datapacks` folder before the world generates). Use `"required": false`, so the tag still loads without the mod:

  ```json
  {
    "values": [
      { "id": "examplemod:example_village", "required": false }
    ]
  }
  ```

  To replace a vanilla structure, put the new one into the vanilla structure set: it is then guaranteed as before. A set that only holds an empty placeholder (a single jigsaw block) counts as not generated.

  Players can still leave a set out of the guarantee in the settings. Sets with a large spacing, such as ocean monuments, can also go into `#finisterra:limited_by_world_size` (at most one per 64 chunks of world size).
- **Entities that must not wrap:** entities that a mod positions itself every tick (e.g. contraptions) belong in the entity type tag `#finisterra:no_wrap`.
- **Biomes:** Finisterra places the biomes of vanilla's parameter list, of TerraBlender regions, of Biolith (placements and replacements of vanilla biomes) and of Lithostitched's biome injectors. Biomes added any other way do not appear.
- **Volcanoes:** biomes with "volcano" in their id only appear in hollows between mountains. A volcano biome of another name can join them with the biome tag `#finisterra:volcanoes`. Players who set such a biome to "required" get it like any other biome.
- **Default biome rules:** a mod or data pack can set the default weight and tier of a biome with the biome tags `#finisterra:weight/<n>` (n from 1 to 100) and `#finisterra:tier/required`, `#finisterra:tier/standard` or `#finisterra:tier/random`, e.g. in `data/finisterra/tags/worldgen/biome/weight/20.json` (again with `"required": false`). They win over Finisterra's own defaults; if a biome is in several, the highest weight and the first tier in that order count. They apply to new worlds only: a world stores its rules, and players can still change them in the settings.
