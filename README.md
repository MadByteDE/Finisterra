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

Finisterra is a world type for Minecraft 26.3 and 1.21.1 (Fabric and NeoForge) that generates a finite island world: one island of 48 to 512 chunks, surrounded by ocean, that wraps around at its edges. The important biomes and structures are guaranteed, and the island, its climate and its biomes are configurable. Biome mods that use TerraBlender or Biolith add their biomes to the island. The Nether and the End stay vanilla.

> Finisterra is a project by MadByte: the concept, design and every decision about the world and how it plays come from the author, who tested each version in game. An AI language model helped write the code and documentation.

> Version 1.0.0 is a complete rewrite of an earlier version that was never published.

![A Finisterra island from above, with open ocean all around](docs/images/overview_island.jpg)

## Usage

- Requires Fabric (or Quilt) with Fabric API, or NeoForge. [YetAnotherConfigLib (YACL)](https://modrinth.com/mod/yacl) is optional, for the settings screen.
- Required on the server only; players without the mod can join.
- **Singleplayer:** set **World Type** to **Finite Island**, then **Customize**.
- **Dedicated server:** `level-type=finisterra\:finite_island` in `server.properties`; settings in `config/finisterra.json`, read when a new world is created.

## Documentation

| File | Content |
|---|---|
| [SETTINGS.md](SETTINGS.md) | All settings, the server config and the commands |
| [COMPATIBILITY.md](COMPATIBILITY.md) | Other mods, pre-generating the world, notes for mod and data pack authors |
| [CHANGELOG.md](CHANGELOG.md) | Changes per version |
| [CONTRIBUTING.md](CONTRIBUTING.md) | Bug reports and pull requests |
| [AGENTS.md](AGENTS.md) | Development reference: architecture, rules, detailed docs in `docs/agents/` |

## Building

Requires a Java 25 JDK. One source tree builds every Minecraft version and loader with [Stonecutter](https://codeberg.org/stonecutter/stonecutter) (projects such as `26.3-fabric` or `1.21.1-neoforge`):

- `./gradlew build` builds all jars and runs the tests.
- `./gradlew :26.3-fabric:runClient` (or `runServer`, other projects) starts a dev run.
- `./build-release.sh` builds the release jars with their checksums into `dist/`.

## Credits

Inspired by [this video](https://www.youtube.com/watch?v=mv8Cb-jixf0) by Thomatron. Thank you!

## License

Finisterra is licensed under the [GNU Lesser General Public License v3.0 only](COPYING.LESSER) (LGPL-3.0-only), which builds on the [GNU General Public License v3.0](COPYING), with [additional terms](ADDITIONAL-TERMS.md) under its section 7: modified versions must keep the author attribution, be clearly marked as modified and use a different name.
