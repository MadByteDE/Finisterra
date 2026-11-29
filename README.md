# Finisterra

![Minecraft 26.3 | 1.21.1](https://img.shields.io/badge/Minecraft-26.3%20%7C%201.21.1-62B47A)
![Fabric](https://img.shields.io/badge/loader-Fabric-DBD0B4)
![NeoForge](https://img.shields.io/badge/loader-NeoForge-D7742F)
![Quilt](https://img.shields.io/badge/loader-Quilt-8B5CF6)
![License LGPL-3.0-only](https://img.shields.io/badge/license-LGPL--3.0--only-blue)
<!-- After publishing, with the real slug/ID:
[![Modrinth](https://img.shields.io/modrinth/dt/finisterra?logo=modrinth&label=Modrinth)](https://modrinth.com/mod/finisterra)
[![CurseForge](https://img.shields.io/curseforge/dt/PROJECT_ID?logo=curseforge&label=CurseForge)](https://www.curseforge.com/minecraft/mc-mods/finisterra)
[![Release](https://img.shields.io/github/v/release/MadByteDE/Finisterra)](https://github.com/MadByteDE/Finisterra/releases)
-->

Finisterra is a highly configurable world type for Minecraft 26.3 and 1.21.1 (Fabric and NeoForge). It generates a finite island world: one island with everything that matters in a normal world, from the key biomes to the important structures, surrounded by ocean. The world wraps around, so sailing off one edge brings you back on the other. No more endless worlds where the next village is always one more hour away.

> Finisterra is a project by MadByte: the concept, design and every decision about the world and how it plays come from the author, who tested each version in game. An AI language model helped write the code and documentation.

> Version 1.0.0 is a complete rewrite of an earlier version that was never published. The project itself is older than this repository, whose history starts with the rewrite.

![A Finisterra island from above, with open ocean all around](docs/images/overview_island.jpg)

## Features

- **A real island:** 48 to 512 chunks across, surrounded by open ocean, with a natural outline, gentle coasts and small islands offshore.
- **Wrapping:** cross an edge and you reappear on the opposite side, with your boat, mount and items. A faint curtain of particles shows where the edge is. Can be switched off at any time.
- **Island worldgen:**
  - more and higher or fewer and lower mountains
  - climate at random or by layout, e.g. cold north and warm south
  - more or fewer lakes and rivers
  - more or fewer biomes
  - biome control: switch off, weight or require every biome, pick a profile such as *Frost island* or *Wasteland*, or turn the whole island into a single biome
- **The biomes that matter:** by default, the biomes most important for play (e.g. jungle, badlands, cherry grove, mushroom fields, deep dark) appear at least once, many others as room allows, each where the terrain suits it.
- **Guaranteed structures:** all the important Minecraft structures appear at least once, even on small islands.
- **Biome mods:** Biomes O' Plenty and other TerraBlender mods, as well as Biolith mods such as Terrestria and Promenade, add their biomes to the island.
- **Spawn on a beach:** players start at the coast, as if washed ashore.
- **Nether and stronghold within the world:** Nether portals lead back onto the island, and the single stronghold lies inside the world, under land or the sea.

## Requirements

- Minecraft 26.3 or 1.21.1
- Fabric (or Quilt) with Fabric API, or NeoForge
- Optional, for the settings screen: [YetAnotherConfigLib (YACL)](https://modrinth.com/mod/yacl). Without it, the settings come from `config/finisterra.json`.

There is one jar per loader and Minecraft version. A world generates the same on both loaders; between 26.3 and 1.21.1, the same seed gives a different biome layout.

The mod is required on the server; on the client only for the settings screen. Players without the mod can join and wrap around the world.

## Usage

### Singleplayer

1. Create a new world and set **World Type** to **Finite Island**.
2. Click **Customize** to change the island, climate, biomes and structures.

### Dedicated server

1. In `server.properties`, set `level-type=finisterra\:finite_island`.
2. Start the server once. It creates `config/finisterra.json` with the defaults.
3. Edit the file, then delete the world folder. The file is only read when a new world is created.

All settings, the server config and the commands (`/finisterra info`, `/finisterra biomes`, `/finisterra wrapping`): [SETTINGS.md](SETTINGS.md).

## Compatibility

- **Biome mods:** Biomes O' Plenty, Nyctophobia and other TerraBlender mods are supported, and so are Biolith mods such as Terrestria and Promenade. Biome mods that add their biomes through Lithostitched (e.g. Regions Unexplored) do not appear on the island.
- **Structure mods** work; their structures are not guaranteed unless a data pack adds them.
- **Pre-generating:** [Chunksmith](https://modrinth.com/mod/chunksmith) pre-generates exactly the world when you first enter it, without any setup; Chunky works with a square radius.
- **Distant Horizons** and other LOD mods work, but show open ocean beyond the edge.
- **Not compatible:** Tectonic and other mods that replace the overworld terrain, Turbo for Distant Horizons, Fast Noise on 26.3.
- **Not supported:** Terralith and other projects of Stardust Labs, whose license does not allow their works to be used in AI-assisted projects such as this one.

Full list, pre-generating the world and notes for mod authors: [COMPATIBILITY.md](COMPATIBILITY.md).

## Limitations

- You cannot see across the edge, and the world briefly reloads when you cross it.
- A required biome whose terrain the island lacks gets the best spot there is; if none fits, it is missing, and `/finisterra info` says so.
- A guaranteed structure needs one of its biomes enabled (`/finisterra info` lists missing ones). Without buried treasure, shipwrecks contain no treasure maps.
- The Nether and the End are vanilla, and the Nether is not limited in size.

## Building

Requires a Java 25 JDK. `./build-release.sh` builds and tests the mod and puts the jars into `dist/`.

## Credits

Inspired by [this video](https://www.youtube.com/watch?v=mv8Cb-jixf0) by Thomatron. Thank you!

## License

Finisterra is licensed under the [GNU Lesser General Public License v3.0 only](COPYING.LESSER) (LGPL-3.0-only), which builds on the [GNU General Public License v3.0](COPYING), with [additional terms](ADDITIONAL-TERMS.md) under its section 7: modified versions must keep the author attribution, be clearly marked as modified and use a different name.
