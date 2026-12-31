package de.madbyte.finisterra.worldgen;

import com.mojang.datafixers.util.Pair;

import de.madbyte.finisterra.worldgen.biome.BiomeLayout;
import de.madbyte.finisterra.worldgen.biome.TargetBox;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import net.minecraft.core.Holder;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Climate;

/**
 * The oceans that mods bring in regions of their own, which cells alone would hardly ever take into the sea. They get
 * patches of the sea instead, see {@link BiomeLayout#oceanRegion}.
 *
 * @param biomes       the oceans that vanilla's region lacks
 * @param oceanRegions vanilla's region and those with such oceans
 */
record ModOceans(BiomeRegions regions, Set<Holder<Biome>> biomes, List<Integer> oceanRegions) {
	/** From this {@code worldgen_version} on. */
	private static final int SINCE_WORLDGEN_VERSION = 5;

	/** Reads biome tags, which are bound once a layout exists. */
	static ModOceans of(BiomeRegions regions) {
		if (regions.settings().worldgenVersion() < SINCE_WORLDGEN_VERSION) {
			return new ModOceans(regions, Set.of(), List.of());
		}
		List<Climate.ParameterList<Holder<Biome>>> byRegion = regions.byRegion();
		Set<Holder<Biome>> biomes = regions.entries().map(Pair::getSecond).filter(biome -> biome.is(BiomeTags.IS_OCEAN)).collect(Collectors.toSet());
		byRegion.get(TargetBox.VANILLA_REGION).values().forEach(entry -> biomes.remove(entry.getSecond()));
		List<Integer> oceanRegions = new ArrayList<>(List.of(TargetBox.VANILLA_REGION));
		for (int region = 1; region < byRegion.size(); region++) {
			if (byRegion.get(region).values().stream().anyMatch(entry -> biomes.contains(entry.getSecond()))) {
				oceanRegions.add(region);
			}
		}
		return new ModOceans(regions, biomes, oceanRegions);
	}

	/** Vanilla's ocean for the one found, or that of a mod in the patches of its region; anything but an ocean stays. */
	Holder<Biome> replace(Holder<Biome> found, BiomeLayout layout, List<Climate.ParameterList<Holder<Biome>>> lists, LookupClimate lookup,
			int blockX, int blockZ) {
		if (biomes.isEmpty() || !found.is(BiomeTags.IS_OCEAN)) {
			return found;
		}
		int region = layout.oceanRegion(oceanRegions, blockX, blockZ);
		if (region != TargetBox.VANILLA_REGION) {
			Holder<Biome> modOcean = regions.find(lists, region, lookup.climate(), lookup.depth());
			if (biomes.contains(modOcean)) {
				return modOcean;
			}
		}
		if (lookup.region() == TargetBox.VANILLA_REGION) {
			return found;
		}
		Holder<Biome> vanilla = regions.find(lists, TargetBox.VANILLA_REGION, lookup.climate(), lookup.depth());
		return vanilla.is(BiomeTags.IS_OCEAN) ? vanilla : found;
	}
}
