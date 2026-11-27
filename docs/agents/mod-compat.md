# Other mods

Rule (AGENTS.md): support through TerraBlender and through tags other mods opt into; no fixes for other mods' bugs. Mixins into other mods go through `compat/OptionalMixins` (the mixin config's plugin), which applies a mixin only when its target class exists, so Mixin does not warn at every start without the mod.

- **Lithostitched:** would wrap the finite biome source in its injector biome source, which drops the island and wrapping; the tag `data/lithostitched/tags/worldgen/biome_source/cannot_inject_into.json` keeps it out. Biomes added by its injectors (e.g. Regions Unexplored on 26.3) therefore do not appear on the island. Checked 2026-11-27 (26.3 Fabric, Lithostitched 2.0.6, island 64): normal island.
- **Chunksmith** (`ChunksmithWorldEnterMixin`, `@Pseudo`, every injection `require = 0`): its pre-generation on entering a world covers the world plus 8 chunks as a square around 0, 0 instead of a large circle centered on the spawn. It starts only with a client, so a dedicated server run does not show it.
- **Create:** contraption entities are in `#finisterra:no_wrap`, see `wrap.md`.
