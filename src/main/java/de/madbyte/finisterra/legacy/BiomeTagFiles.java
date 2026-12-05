package de.madbyte.finisterra.legacy;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.tags.TagLoader;

/** The biome tags of the data packs, read from their files: 1.21.1 binds them only after the dimensions are created. */
public final class BiomeTagFiles {
	private BiomeTagFiles() {
	}

	public static Map<String, List<String>> read(ResourceManager resources) {
		Map<String, List<String>> tags = new HashMap<>();
		new TagLoader<ResourceLocation>(Optional::of, Registries.tagsDirPath(Registries.BIOME)).loadAndBuild(resources)
				.forEach((tag, biomes) -> tags.put(tag.toString(), biomes.stream().map(ResourceLocation::toString).toList()));
		return tags;
	}
}
