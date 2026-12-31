# AGENTS.md: Finisterra

Internal development reference for the mod. It applies to everyone working on this project (humans and AI agents alike). It holds the rules that almost every task needs; details on individual areas go into `docs/agents/` as the areas are built. Changes per version: `docs/CHANGELOG.md`.

## Where to find what

| Task | File |
|---|---|
| Modules, Stonecutter, packages, jars, dev runs | `docs/agents/build-release.md` |
| Router rewrite, island shape, coast, mushroom islets, cave roof, canyons | `docs/agents/island-shape.md` |
| Biome cells, targets, placement, climate, cave spots | `docs/agents/biome-layout.md` |
| Wrap, world border, seam, strongholds, portals, spawn | `docs/agents/wrap.md` |
| Structure guarantee, woodland mansions, rock formations | `docs/agents/structures.md` |
| Settings codec, server config, corrections, commands, chat notices | `docs/agents/configuration.md` |
| Other mods: TerraBlender, Lithostitched, Chunksmith, optional mixins | `docs/agents/mod-compat.md` |
| New Minecraft version: steps, spots that break silently, world compatibility | `docs/agents/version-updates.md` |

## Context

Mod for Minecraft 26.4, 26.3 and 1.21.1 on Fabric and NeoForge (one jar per version and loader). Generates a **finite island world** in the overworld:
- adjustable island size (32–512 chunks, default 96), base shape a deformed superellipse, plus an ocean margin (default 12 chunks) on each side
- **wraps**: whoever crosses the border at one edge comes out on the opposite side
- configurable biomes: by default the biomes important for play appear at least once; single biomes can be disabled or weighted
- important structures are guaranteed at least once

Basic decisions:
- **Wrapping via ocean margin + teleport.** The margin is at least as wide as the render distance; no visual tiling.
- **Overworld only.** The Nether and the End stay vanilla.
- **Singleplayer and dedicated server.** Settings in the "Create World" screen or via a config file, fixed **once when the world is created** and stored with the world.
- User's goal: small island worlds should feel like real islands with many biomes, play value first.
- **Biome mods:** supported through TerraBlender. No support for every biome mod "by hook or by crook": do not fix bugs of other mods and do not substantially change how they work. Compatibility so that installed content does not fail at our own limits is welcome, as long as the other mod or a data pack opts in (e.g. structure sets join `#finisterra:guaranteed` themselves; Finisterra guarantees only vanilla sets). Vanilla terrain may be adjusted where it looks bad on the island.
- **No content of Stardust Labs** (Terralith and their other projects): their license does not allow using their works in AI-assisted projects. Do not install, test, read, measure or tune against them, and do not name them in code. The public docs say plainly that Terralith is not supported for this reason.

Package `de.madbyte.finisterra`, author `MadByte`, mod ID `finisterra`, Java 25 (1.21.1 builds target Java 21); dependency versions in `gradle/stonecutter.properties.toml`.

## Core idea of the worldgen

The vanilla terrain (`NoiseBasedChunkGenerator`, `final`) is kept. Only the **climate inputs** of the noise router (continentalness, erosion, temperature, vegetation, weirdness) are replaced, via finite noise settings and an overworld BiomeSource that stores the world's settings. The island comes from a pure-logic island shape (outline, coastal profile), the biome distribution from a pure-logic biome layout (wrapping cells with target biomes). The codec still stores `minecraft:overworld`, never a runtime function.

## Do not change without asking

- **Worlds keep working from the first public release (1.0.0) on:** every world created with a released version must still load, and what is generated stays as it is. Terrain and biome layout (island shape, coast, heights, biome cells, caves) stay the same for existing worlds, so new chunks meet old ones without seams; a change there only on purpose, behind a settings field `worldgen_version`. Structures, rocks and decoration may change in chunks not generated yet (the plan for them is not stored), listed under "Compatibility" in the CHANGELOG. New settings fields are such that existing worlds stay exactly the same (missing = old behavior, even when new worlds get another default); new random draws come after all existing ones. A stability test pins the generation of 1.0.0. Worlds upgraded to a newer Minecraft version must load and keep their surface (outline, cell biomes, wrap); vanilla's own changes are accepted (e.g. cave biomes), and biomes added after a world was created (new vanilla biomes, mods installed later) must not move its layout (details in `docs/agents/version-updates.md`).
- **Settings codecs:** missing fields count as the default (for fields added after 1.0.0: the old behavior), everything is always written, and every biome gets an explicit rule.
- **Texts from the server** always through our server-text helper (English fallback for vanilla clients), never `Component.translatable` directly; chat messages with the prefix `[Finisterra] `.
- **Vanilla clients** can join servers: register nothing in synchronized registries; no custom network packets.
- **Mixin fields:** `@Unique` fields are `null` until initialized (field initializers do not take effect).
- Density rewrite passes: replacements without `computeIfAbsent`, so a replacement can rewrite its children; our own passes must not follow references outside the branches they work on.

## Modules

- One source tree `src/` for all Minecraft versions and loaders, built with Stonecutter (projects `26.4-fabric`, `26.4-neoforge`, `26.3-fabric`, `26.3-neoforge`, `1.21.1-fabric`, `1.21.1-neoforge`). `src/` holds 26.4; 1.21.1-only code goes into the package `legacy`, small API differences into `VersionCompat` (density functions: `worldgen/density/DensityCompat`), inline Stonecutter blocks only where nothing else works. Plan the code so that all versions fit from the start (no 26.x-only shortcuts that 1.21.1 cannot follow). The previous version stays a full target for a while after the newest one is released; 26.3 is dropped with 2.0.0 (`docs/agents/version-updates.md`).
- Everything outside the loader packages (`fabric`, `neoforge`) works against plain Minecraft, no Fabric or NeoForge API; all JUnit tests (they run in the Fabric projects). No access widener/transformer.
- The newest Minecraft version gets all features, 1.21.1 selected ones; options a version lacks are greyed out with a hint, not hidden.

## Code guidelines

- Code, identifiers, comments and everything else in the repo in English (public docs and the internal docs `AGENTS.md` and `docs/agents/`). Quotes from in-game texts and user statements may stay as they are.
- Detailed docs in `docs/agents/` (keep them up to date when mechanisms change); AGENTS.md only points to them.
- Readability before brevity: small classes, meaningful names, `record` for data, immutable objects.
- Lines at most 160 characters (tab = 4), wrapped by hand: extract a well-named local variable or helper, or break before `.`/`&&`/arguments with two extra tabs. Mixin target descriptors stay on one line. Formatting basics in `.editorconfig`.
- Comments say what the code does not: why, pitfalls, the meaning of numbers. None where the name already says it, one line if possible (class comments one or two); background, measurements and rationale go into `docs/agents/`. Comments name other mods only where code is specific to them.
  - Records and public methods: as soon as one parameter needs an explanation, describe all of them with `@param`, a few words on one line each; none where all names speak for themselves.
  - `@return` only for special cases (when it is empty or `false`). Private and package-private methods: at most a short sentence, no `@param` blocks.
- Keep pure logic free of Minecraft dependencies and test it with JUnit; keep the test suite lean.
- Mixins sparingly and minimal; prefer events.
- Client code only in `client` packages, never referenced from server code; loader-specific code only in the loader packages.
- Lean solutions: avoid large code additions; keep the settings screen simple.
- Check internal class names in the generated Minecraft sources before changes (`.gradle/loom-cache/minecraftMaven/.../*-sources.jar`).
- Translations: `en_us`, `de_de`.

## Verification

- `./gradlew build` green.
- In game: ocean all around the island, cross the edge by boat/flight, `/locate biome`, F3.
- Server with `level-type=finisterra:finite_island` and `config/finisterra/settings.json`.

## Release

- The first public release was 1.0.0; an earlier, unpublished line up to 2.0.0 is not carried over and not listed. Version in `gradle/stonecutter.properties.toml`; changes per version in `docs/CHANGELOG.md`, changes to existing worlds under "Compatibility". Worldgen tuning and fixes are PATCH, new features MINOR.
- Every release commit `chore(release): x.y.z` gets the annotated tag `vx.y.z` before `build-release.sh` runs (jar names and snapshot builds: `docs/agents/build-release.md`).
- License LGPL-3.0-only with the additional terms in `ADDITIONAL-TERMS.md`. The AI disclosure reads the same everywhere (README, mod pages, release notes, the "About" tab, the mod metadata description in `fabric.mod.json` and `neoforge.mods.toml`): "AI disclosure: This project uses AI to write code and documentation." The "About" tab and the mod metadata also name MadByte as author; the metadata links the repository as source. `ADDITIONAL-TERMS.md` asks forks for their own notice of origin.

## Commits

Conventional Commits `type(scope): description`, short body. Every self-contained change gets its own commit, even when several come right after one another; every commit builds on its own. Version, CHANGELOG and docs at the end as `chore(release): x.y.z`.
