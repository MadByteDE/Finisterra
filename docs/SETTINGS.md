# Finisterra settings

All settings except wrapping are fixed when the world is created and stored with it. In singleplayer, set them with **Customize** in the "Create World" screen (needs [YACL](https://modrinth.com/mod/yacl)); on a dedicated server, in `config/finisterra/settings.json`.

## Settings screen

- **World:** a profile; the island's size and shape (ocean margin, roundness, outline deformation, coast ruggedness) with **Roll the dice** for a new seed; terrain and biomes (biome size and variety, climate, inland water, mountains, rock formations); wrapping and the spawn on a beach. A map of the island with its biomes stands above every description; click a biome on it to change its settings.
- **Biomes:** a single-biome island, then per mod a group with a switch, tier and weight for every biome.
- **Structures:** which structures the guarantee covers. Unlike vanilla, swamp huts also appear in mangrove swamps.

The ocean margin defaults to 12 chunks; with a larger render distance, land on the opposite side can come into view (most distance mods draw far terrain anyway).

**Your own defaults:** **Save as default** writes the settings to `config/finisterra/settings.json`; an existing file is kept as `settings.json.bak`. Every new finite world then starts with them, in singleplayer as on a dedicated server, also without YACL. Only settings that differ from the Finisterra defaults are saved, so the others follow updates of the mod; to go back to the defaults, press **Reset** and save again. Every start of a finite world also writes `config/finisterra/defaults.json`, a reference with every setting at its default and one biome rule as an example; it is never read.

**Profiles:** the switch at the top of the World tab sets all settings to a preset: *Standard*, *No snow and ice*, *Temperate island*, *Tropical island*, *Frost island*, *Wasteland*, *Castaway* or *Colourful island*. Each profile picks the biomes by climate, and some also shape the island, e.g. a jagged coast with many sea rocks for the tropical island or high mountains for the frost island. A profile starts from your own defaults, so switching between profiles leaves nothing behind. Settings you change yourself stay when you switch, unless the new profile sets them, and the switch shows the profile with *(modified)*. The biomes a profile leaves out can still be enabled by hand, e.g. dark forests on a tropical island for a woodland mansion.

**Your own profiles:** **Save as profile** stores your settings under a name in `config/finisterra/profiles/` and adds them to the list at once; an older profile of that name is kept as `.bak`. Only settings that differ from your defaults are saved. Profiles of data packs and mods appear in the list as well (see [Custom profiles](#custom-profiles)).

## Dedicated server

1. In `server.properties`, set:

   ```properties
   level-type=finisterra\:finite_island
   ```

2. Start the server once. It creates `config/finisterra/settings.json` with the defaults and an entry for every biome.
3. Edit the file, then delete the world folder. The file is only read when a new world is created.

The file keeps its values when the mod is updated; delete it to get new defaults. `config/finisterra/defaults.json` always lists every setting at the defaults of the installed version, to copy from. Missing settings take the defaults, so a short file is enough. Numbers outside their range are set to the nearest allowed value, and other invalid entries fall back to their default; the server log and `/finisterra info` list every correction.

Example:

```json
{
  "island_size_chunks": 64,
  "climate_layout": "north_south",
  "mountains": "more",
  "biomes": {
    "minecraft:mushroom_fields": { "enabled": false },
    "minecraft:cherry_grove": { "tier": "required", "weight": 30 }
  }
}
```

To start from a profile, add e.g. `"profile": "finisterra:frost"`. The server then begins with the profile, and the other settings in the file go on top of it; an unknown profile is listed as a correction.

## All settings

| Setting | Default | Range | Description |
|---|---|---|---|
| `profile` | | profile id | Starts from a profile: `finisterra:<name>`, your own as `custom:<name>`. |
| `island_size_chunks` | 96 | 32–512 | Width and length of the island, without the ocean margin. Very small islands have no room for every biome and structure. |
| `ocean_margin_chunks` | 12 | 2–64 | Open ocean between the island and the edge; at least the render distance keeps wrapping invisible. |
| `island_roundness` | 75 | 0–100 | 0 is a square, 100 a circle (about a fifth less land). |
| `outline_deformation` | 15 | 0–50 | How far bays and headlands deform the shape, in percent of the island's half-width; the screen shows twice the value (0–100 %). |
| `headland_reach` | 100 | 0–200 | Coast ruggedness in percent: how deep bays cut in and how far headlands reach out between them. |
| `biome_cell_size_chunks` | automatic | 4–16 | Every cell gets one biome; smaller cells mean more, but smaller, biomes. Leave it out for automatic (4 up to 64 chunks, 6 at 96, 8 at 128, up to 10 at 512). |
| `biome_variety` | `normal` | `fewest`, `fewer`, `normal`, `more`, `most` | How many biomes the island shows. `fewer` gives each biome more room and leaves more standard biomes out; required biomes always stay. |
| `climate_layout` | `random` | `random`, `north_south`, `west_east`, `cold_center`, `warm_center`, `cold_heights`, `warm_heights` | Where the island is cold and where warm; `cold_heights` makes high ground cold and lowlands warm, `warm_heights` the reverse. |
| `sea_climate` | `automatic` | `automatic`, `cold`, `temperate`, `warm`, `mixed` | How warm the sea is, which decides its biomes, those of mods included. `automatic` follows the nearest coast and turns temperate farther out; the others spread patches of different warmth over the whole sea. |
| `inland_water` | `normal` | `fewest`, `less`, `normal`, `more`, `most` | How much of the island lakes and rivers take; `most` keeps vanilla's lakes and rivers as they are. |
| `mountains` | `normal` | `fewest`, `fewer`, `normal`, `more`, `most` | How much of the island is mountains and how high they rise. With `more` or `most`, lowland biomes such as swamps (and with them witch huts) may be missing; with `fewest`, hill biomes such as cherry groves, especially on small islands. |
| `wrapping` | true | | Initial wrapping state; switch it later with `/finisterra wrapping`. |
| `coastal_spawn` | true | | Players start on a beach; `false` leaves the spawn to vanilla and other mods. |
| `rock_formations` | `normal` | `off`, `fewer`, `normal`, `more`, `most` | Groups of rocks in the sea, mostly near the coast, with arches in warm seas and, very rarely, on tropical land, in the badlands or in the desert; some rocks on bare ground (stony shores, windswept gravelly hills, badlands, deserts). `fewer` keeps about half of them, `more` adds up to three quarters (the places of `normal` stay). Worlds from before 1.1.0 have none. |
| `guarantee_structures` | true | | Makes sure the important structures appear at least once, if one of their biomes is enabled (`/finisterra info` lists the ones missing). Without buried treasure, shipwrecks contain no treasure maps. |
| `unguaranteed_structures` | `[]` | list | Structure sets left out of the guarantee, e.g. `minecraft:woodland_mansions`. |
| `single_biome` | `""` | biome id | Makes all land one biome, e.g. `minecraft:cherry_grove`. Rivers, beaches, oceans, mushroom fields and caves stay as they are; structures of the other biomes cannot appear. |
| `hollow_biomes` | BOP's volcano | biome id → biome id | Biomes that only lie in hollows between mountains, at most one place each, with the biome around it (`""` for none), e.g. `{"biomesoplenty:volcano": "biomesoplenty:volcanic_plains"}`. A hollow has to suit the climate of the biome; without one the island does not have it. `{}` turns hollows off; these biomes then lie where their climate is. Required biomes keep their normal places. Not on the settings screen; worlds from before 1.4.0 have none. |
| `biomes` | | | Per biome: `enabled`, `tier` (`required`, `standard`, `random`), `weight` (1–100, share relative to the other biomes). |

## Custom profiles

A profile is a JSON file:

- **Your own:** `config/finisterra/profiles/<name>.json`, id `custom:<name>`. **Save as profile** writes one.
- **From data packs and mods:** `data/<namespace>/finisterra/profile/<name>.json`, id `<namespace>:<name>`.

All fields are optional:

| Field | Description |
|---|---|
| `name`, `description` | Text shown in the screen: a string or a text component. |
| `climates` | Keeps only biomes of these climates: `snow`, `cold`, `temperate`, `warm`. `warm_humid` and `warm_dry` sort mod biomes only. Rivers, oceans, caves and other biomes without a climate always stay; for the sea, set `sea_climate`. An empty list keeps none, to pick biomes only with `enable_biomes`. |
| `enable_biomes`, `disable_biomes` | Biome ids or tags (`#…`), also outside the climates; disabling wins. |
| `land_weight` | One weight (1–100) for every land biome that is not random, biomes of mods included, so all are about equally common. Caves and oceans keep theirs. |
| `settings` | Any setting from the table above; biome rules merge field by field. |

Example:

```json
{
  "name": "Misty isle",
  "description": "Cool forests on a rugged island.",
  "climates": ["cold", "temperate"],
  "disable_biomes": ["#minecraft:is_badlands"],
  "settings": {
    "island_size_chunks": 64,
    "headland_reach": 150,
    "mountains": "more"
  }
}
```

## Biomes

- **Tiers:** *Required* biomes get a place on the best-suited terrain the island has; only if none suits them at all are they missing, and `/finisterra info` says so. *Standard* biomes are drawn by weight for the room the island has, *Random* ones only by a chance of their weight. Neither is forced onto terrain that does not suit it.
- **Rivers, beaches and deep oceans** form on their own; they can only be disabled. If every ocean is disabled, the world uses all of them.
- **Weights** set a biome's share relative to the others; mountain biomes and variants such as flower forests may stay below their share. For cave biomes, the weight sets how much of them is added below the island in new worlds: 10 is the usual amount, more adds places, less leaves at least one if the cave is missing.
- **Mod biomes** default to weight 10 and *Standard*. Biomes O' Plenty, Terrestria, Promenade, Regions Unexplored, Oh The Biomes We've Gone, Ars Nouveau, Ars Elemental and Integrated Dynamics have defaults by how common their biomes are in normal worlds; the rarest (e.g. Origin Valley) and the Volcano are *Random* with weight 1. Mods and data packs can set defaults of their own with biome tags (see [COMPATIBILITY.md](COMPATIBILITY.md#for-mod-and-data-pack-authors)).
- A **disabled biome** is replaced by the enabled biome with the most similar climate.
- **Small islands** have room for fewer biomes: the required ones first, then as many standard biomes as fit.

## Commands

| Command | Description |
|---|---|
| `/finisterra info` | Island, wrapping, guarantees, biome mods and warnings (missing biomes, structures or mods, replaced terrain, config corrections). |
| `/finisterra biomes` | Estimated share of the island per biome; click a biome to locate it. |
| `/finisterra wrapping [on\|off]` | Shows or (operators) switches wrapping. |
