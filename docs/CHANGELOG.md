# Changelog

## 1.4.0 (unreleased)

### Added

- **Sea climate:** a new setting makes the sea cold, temperate, warm or mixed, with patches of different ocean biomes, instead of only following the coasts.
- **Oceans of biome mods**, such as Regions Unexplored's rocky reef and hyacinth deeps, now cover parts of the sea in new worlds.
- **Caves of Regions Unexplored** (with Lithostitched): prismachasm, redstone caves and inferno now appear below the island in new worlds.
- **Weight of cave biomes:** a slider in the biome tab sets how much of a cave biome is added below the island.
- **Colourful island**, a new profile: rare land biomes are about as common as forests and plains, and an island has more different biomes, best seen with biome mods.

### Changed

- **Biomes follow the terrain** in new worlds: they more often end at rivers and at the foot of mountains, so the banks of a river mostly differ and some single mountains have a biome of their own.
- **Plains and other bare biomes** are a little less common in new worlds, also those of Biomes O' Plenty and Regions Unexplored, which together could leave much of an island empty.
- **Flowers, wetlands and some rare biomes** are a little more common in new worlds, such as sunflower plains, lavender fields and bogs, so forests cover less of the island.
- **Gentler coasts** in new worlds: the sea floor falls off evenly from the shore to the deep sea, without steps and plates under water, and fewer high edges stand right at the water. Bays and river mouths follow the island's shape, and straight cliffs no longer form where a bay was filled up with land.
- **Swamps** lie lower in new worlds and have about as much water as in vanilla; mangrove swamps are a little wetter too.
- **Cave entrances** are a little narrower near the surface in new worlds, so fewer wide holes open into large caves.
- **Island preview:** the sea shows the ocean biome that lies there, and water right at the shore looks like the ocean beside it.
- **Profiles** use the sea climate for more varied seas, e.g. a warm sea around the tropical island. Castaway no longer has snowy biomes.
- **Disabled oceans** are replaced by oceans of the same depth in new worlds, so shallow water no longer turns into a deep ocean biome.
- **Volcanoes** of Biomes O' Plenty now lie in hollows between mountains in new worlds, surrounded by volcanic plains; islands without a suitable hollow have none. Profiles and `settings.json` can choose other biomes for hollows (`hollow_biomes`).

### Fixed

- **Rocks in the sea** keep away from ocean monuments, which could cut them off and leave the upper part floating.
- **NeoForge on 26.x:** biomes of Lithostitched mods and data packs, and default biome rules set by tags, now work in new worlds; they were left out before.

### Compatibility

- Existing worlds keep their sea and their biomes; new worlds get `worldgen_version` 5.
- In chunks not generated yet, existing worlds have no rocks near ocean monuments.

## 1.3.2

### Changed

- **Default weights for more biome mods:** Oh The Biomes We've Gone, Ars Nouveau, Ars Elemental, Integrated Dynamics and the 1.21.1 versions of Regions Unexplored and Biomes O' Plenty had biomes without a weight of their own, so rare ones showed up as often as common ones. In new worlds they are now rarer, on the surface and in caves.
- **Island preview:** biomes of mods show the hue of their own grass and leaves instead of plain green, snowy biomes and beaches are white, and frozen rivers look icy.
- **Rocks and arches in the badlands** have coloured layers like the hills around them instead of plain terracotta.

### Fixed

- **Crash when creating a world** if windswept biomes are required, or the only land biomes switched on, and the island lacks the rugged terrain they need.
- **Regions Unexplored:** in new worlds, its biomes no longer appear in places they do not fit.
- **Strongholds of mods** such as YUNG's Better Strongholds now start on the island; before, most worlds had none, so the End was out of reach.
- **Oceans:** with every ocean switched off, new worlds keep all of them instead of filling the sea with mushroom fields.
- **Beaches and land:** in new worlds, land no longer turns into ocean when beaches, all of vanilla's land biomes or all but the windswept biomes are switched off.
- **Woodland mansions** also avoid steep slopes with mods that create hidden test worlds, such as Supplementaries.
- **Profiles:** after Castaway, the next profile you pick no longer shows as modified and no longer keeps Castaway's structure settings.

### Compatibility

- Existing worlds keep their biomes; new worlds get `worldgen_version` 4.
- Existing worlds with YUNG's Better Strongholds get a stronghold too, if the chunks at its place have not been generated yet.
- Existing worlds get the new rocks of the badlands only in chunks that have not been generated yet.

## 1.3.1

### Changed

- **Customize** opens faster the first time, most noticeably with many biome mods.
- **Biome descriptions** in the settings screen show the biome's weather and its grass, leaf and water colours instead of raw climate values, also for biomes from mods.
- **Biome under the mouse:** rest the mouse on the island preview to see the biome there, with its weather and colours; click it to switch it on or off and set its tier and weight.
- **Biome tab:** each biome's tier and weight sit right below its switch in the mod's group; the separate biome weighting tab is gone.
- **Descriptions** of profiles, biome groups and biomes start with what is particular to them, before the general text.
- **Island preview** stays in place while a long description scrolls below it, and it is the same, larger size for every option.

### Fixed

- **Fabric on 1.21.1** also starts with older Fabric API versions, as found in many modpacks.
- **Island preview colours** now match meadows, pale gardens, dappled forests, cherry groves and a few Terrestria and Regions Unexplored biomes; biome descriptions show their pink or red leaves too, and the mycelium of mushroom fields.
- **Re-Create World** now brings in biome mods installed since the old world was made; before, their biomes were missing from the settings screen and the island.
- **Leashed happy ghasts** no longer stay behind at the world edge while you ride another happy ghast.
- **Leashes across the world edge** hold now: chains of leashed animals, such as happy ghasts tied to each other, come along, and a leashed animal no longer wraps back alone when it drifts over the edge.
- **Mobs at the world edge** no longer flip back and forth across it: they land a block away from the edge.

## 1.3.0

### Added

- **Island preview:** a live map of the island with its biomes and relief, above every option; **Roll the dice** draws another seed; the map shows the seed, and it goes into the seed field.
- **Profiles:** presets at the top of the World tab, from *Temperate island* to *Castaway*. They set the biomes, some also the island; your own changes stay when you switch, marked "(modified)".
- **Your own profiles:** **Save as profile** stores your settings in `config/finisterra/profiles/`. Data packs and mods can add profiles too.
- **Profiles on servers:** `"profile"` in `settings.json` starts from a profile.
- **More levels:** `fewest` and `most` for biome variety and inland water, `most` for rock formations.
- **Tiny islands:** island size from 32 chunks; *Castaway* now starts on one. Very small islands have no room for every biome and structure.
- **More in the screen:** outline deformation and the structure guarantee.
- **Island facts on F3:** how far the shore is, which biome the area was meant to get, and where its terrain comes from.

### Changed

- **Coast ruggedness:** the headland slider now sets how deep bays cut in and how far headlands reach between them, on every island shape.
- **Outline deformation:** shown as 0–100 %; new worlds start at 30 % and keep their size whatever the seed.
- **Config folder:** all files now lie in `config/finisterra/`; an existing `finisterra.json` is moved there once.
- **New icon and logo:** a real island, drawn from the new preview.
- **Windswept biomes:** new worlds have them only in their own areas, which are hillier now; no more flat windswept land between other biomes. This includes the windswept biomes of biome mods.
- **Faster world start:** planning the guaranteed structures of a new world takes a fraction of the time.
- **Shorter `/finisterra info` and `biomes`:** the three largest biomes per climate, the rest on hover; the mods behind the biomes show on hover of the biome line.
- **Author attribution** now also stands in the mod's description in mod lists.
- **License terms:** forks now only have to state that they are a modified version of Finisterra by MadByte and that Finisterra was written with the help of AI, also in their mod metadata.

### Fixed

- **Disabled oceans:** new worlds no longer fill the open sea with mushroom fields or forest where a warm or cold ocean is switched off.
- **Structures that were never built:** with mods that replace a vanilla structure, the guarantee no longer adds starts where only an empty placeholder stood, which `/locate` then found.
- **Loading with conflicting mods:** the Nether portal exit and the bonus chest give way when another mod changes the same spot, instead of stopping the game from loading.
- **Blank settings screen with YACL 3.9.12 on 26.3:** the screen works again; Finisterra now asks for at least the YACL version it was built with.

### Compatibility

- Existing worlds keep their island; new worlds get `worldgen_version` 3.

## 1.2.0

### Added

- **Your own defaults:** **Save as default** in the settings screen (formerly *Save as config*) stores your settings, and every new finite world starts with them, in singleplayer too. If you saved a config before, new worlds now start with it.
- **Reference file:** `config/finisterra-defaults.json` lists every setting at its default, to copy from.

### Fixed

- **Memory filling up on Minecraft 1.21.1:** generating chunks no longer keeps old terrain data in memory, which could fill the game's memory within minutes (above all with ModernFix).
- **Chunks stopped loading near the world edge:** only the landing area on the opposite side loads ahead, bit by bit as you approach the edge, instead of your whole view at once, which held up loading around you for seconds, above all on Minecraft 1.21.1.
- **Lag spikes of several seconds:** a mob or item drifting across the world edge no longer makes the server wait for chunks still being generated.
- **Too much inland water:** new worlds have fewer and narrower rivers and lakes at every `inland_water` level; `normal` now lies between the old `normal` and `less`.

### Compatibility

- Worlds created with 1.1.0 keep their rivers and lakes (`worldgen_version` 1); new worlds get `worldgen_version` 2.

## 1.1.0

### Added

- **Minecraft 26.4** on Fabric and NeoForge, besides 26.3 and 1.21.1.
- **Rock formations:** groups of rocks in the sea, mostly near the coast, with arches in warm seas; on land a few rocks on bare ground, and sandstone rocks and hoodoos in deserts. Rocks in the badlands hold gold. Option `rock_formations` (off, fewer, normal, more), normal for new worlds; existing worlds stay without them.
- **Treasure at sea:** some of the rock groups in the open sea have a buried treasure; treasure maps and dolphins lead there.
- **Ice caves (Minecraft 26.4):** required in new worlds, under cold land where possible.
- **Biome mods using Lithostitched** (e.g. Regions Unexplored): their biomes now appear on the island, those of Regions Unexplored about as often as in normal worlds.
- **Biome rules from mods and data packs:** biome tags can set the default weight and tier of a biome for new worlds.
- **Swamp huts in mangrove swamps:** in finite islands they also appear in mangrove swamps, which vanilla leaves without them; small islands often have mangroves but no swamp. Mangrove roots can grow into a hut.
- **Headlands in the settings screen:** a slider for how far headlands reach out into the sea, so far only in the config file.

### Changed

- **Faster world start:** a finite world loads about a second faster.
- **Ocean margin:** new worlds start with a margin of 12 chunks, in the settings screen and in config files alike, instead of following the render distance.
- **Land at the water line:** in new worlds, flat land lies less often exactly at or one block below the water surface; swamps keep their flats.
- **Sea floor off the coast:** in new worlds, fewer steep plates and hills under water that reach up to or through the surface.
- **Biome areas:** in new worlds, the cells of a biome lie together more often, so the island has fewer but larger biome areas.
- **Ice spikes** are rarer in new worlds.

### Fixed

- **Slow generation on Minecraft 1.21.1:** worlds start in seconds instead of minutes, and chunks no longer stall for a while near villages and other large structures.
- **F3 in finite worlds:** the terrain values and the biome builder lines show the island's climate instead of that of a normal world.
- **Structures at the coast:** shipwrecks and ocean ruins no longer stand on land, villages and temples no longer under water.
- **Worlds from an older Minecraft version:** new chunks next to old ones keep the island's terrain, instead of vanilla blending them into straight-edged biome patches and trenches.
- **Hang on world creation:** a new world with several structures near the spawn could hang while preparing it.

### Compatibility

- Existing worlds keep their terrain; new worlds store a `worldgen_version`, so later terrain changes leave them as they are.
- Worlds created before Minecraft 26.4 get ice caves only where vanilla places them; so do biomes of mods installed after a world was created, which keeps the world's layout.
- Worlds created with a Lithostitched biome mod before this version stay without its biomes, which keeps their layout.
- Existing worlds: a structure at the coast not generated yet may be left out or appear at another place; swamp huts may appear in mangrove swamps not generated yet.

## 1.0.1

### Changed

- **Biomes O' Plenty's volcano** only appears where the terrain happens to fit, no longer as a large field of lava lakes. Existing worlds stay as they are.
- **Terrestria and Promenade:** their biomes appear about as often as in normal worlds, the common forests more, the rare ones less. Existing worlds keep their weights.

### Removed

- **`/finisterra devmode`:** spectator mode does the job better.

### Fixed

- **Guaranteed structures with ModernFix:** `/locate`, explorer maps and exclusion zones could use the starts of another guaranteed set (e.g. jungle temples those of desert temples), as ModernFix's stronghold cache mixed them up.
- **Weight slider:** it now has a step at 7, the default weight of several Biomes O' Plenty biomes, so moving it no longer skips that value.
- **Bonus chest:** no longer stands on water when players start on a beach.
- **Worlds without structures:** no longer plan the guaranteed structures, so they load a little faster.
- **Woodland mansions:** no longer sink into a slope and cut the hill away.
- **Mod names:** biomes of mods whose data uses another name than the mod itself are listed under a readable name instead of their raw id.

### Compatibility

- Existing worlds: a woodland mansion not generated yet may appear at another place.

## 1.0.0

The first public release, for Minecraft 26.3 and 1.21.1, each on Fabric (and Quilt) and NeoForge.

### Added

- **Finite island world type:** one island of 48 to 512 chunks, with a natural outline, gentle coasts and small islands offshore, surrounded by an ocean margin.
- **Wrapping:** crossing an edge brings players, vehicles, mounts, passengers and leashed mobs to the opposite side; a faint curtain of particles shows where the edge is. Switch it with `/finisterra wrapping`.
- **Island settings:** size, roundness, outline deformation, headlands, ocean margin, biome size and variety, climate layout, inland water and mountains.
- **Biome control:** the biomes most important for play appear at least once by default, others as room allows, each on terrain that suits it. Every biome can be switched off, weighted or made required; profiles such as *Frost island* or *Wasteland*; a single-biome island picked from a searchable list.
- **Guaranteed structures:** every vanilla structure set of the overworld appears at least once if one of its biomes is enabled; each set can be left out. Mods and data packs can add their sets through `#finisterra:guaranteed`.
- **Spawn on a beach,** away from steep slopes.
- **Nether and stronghold within the world:** Nether portals lead back onto the island, and the single stronghold lies inside the world.
- **Biome mods:** Biomes O' Plenty and other TerraBlender mods, and Biolith mods such as Terrestria and Promenade.
- **Settings screen** with [YACL](https://modrinth.com/mod/yacl), and `config/finisterra.json` for dedicated servers, with corrections of invalid values.
- **Commands:** `/finisterra info`, `/finisterra biomes`, `/finisterra wrapping` and `/finisterra devmode`.
- **Vanilla clients** can join servers and wrap around the world.
