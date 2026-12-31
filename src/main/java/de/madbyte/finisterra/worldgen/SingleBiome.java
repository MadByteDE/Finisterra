package de.madbyte.finisterra.worldgen;

import com.mojang.datafixers.util.Pair;

import de.madbyte.finisterra.Finisterra;
import de.madbyte.finisterra.config.BiomeClimateGroup;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import net.minecraft.core.Holder;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Climate;

/**
 * A single biome that takes over the land. The layout keeps all biomes; the world replaces them by the handover.
 *
 * @param biome    empty if the settings name none or no land biome with cells
 * @param handover what the biomes of the layout become in the world
 */
record SingleBiome(Optional<Holder<Biome>> biome, Map<String, Holder<Biome>> handover) {
	private static final SingleBiome NONE = new SingleBiome(Optional.empty(), Map.of());
	/** Plain and frozen or snowy variant. */
	private static final List<String> RIVERS = List.of("minecraft:river", "minecraft:frozen_river");
	private static final List<String> BEACHES = List.of("minecraft:beach", "minecraft:snowy_beach");

	/** Reads biome tags unless the id is empty. */
	static SingleBiome of(BiomeRegions regions, String id) {
		if (id.isEmpty()) {
			return NONE;
		}
		Optional<Holder<Biome>> biome = regions.cellBiomes().contains(id) ? holderOf(regions, id) : Optional.empty();
		if (biome.isEmpty()) {
			Finisterra.LOGGER.warn("Single biome {} is no land biome with cells of its own; the island keeps all its biomes", id);
			return NONE;
		}
		return new SingleBiome(biome, handover(regions, biome.get()));
	}

	/** Land biomes with cells become the single biome, rivers and beaches the frozen or snowy one if it snows there. Oceans keep their temperatures. */
	private static Map<String, Holder<Biome>> handover(BiomeRegions regions, Holder<Biome> single) {
		Map<String, Holder<Biome>> handedOver = new HashMap<>();
		regions.cellBiomes().forEach(biome -> handedOver.put(biome, single));
		boolean snowy = single.value().getBaseTemperature() < BiomeClimateGroup.SNOW_BELOW;
		for (List<String> pair : List.of(RIVERS, BEACHES)) {
			String target = pair.get(snowy ? 1 : 0);
			if (regions.settings().ruleFor(target).enabled()) {
				holderOf(regions, target).ifPresent(holder -> pair.forEach(biome -> handedOver.put(biome, holder)));
			}
		}
		return handedOver;
	}

	private static Optional<Holder<Biome>> holderOf(BiomeRegions regions, String id) {
		return regions.entries().map(Pair::getSecond).filter(holder -> BiomeRegions.idOf(holder).equals(id)).findFirst();
	}

	String inWorld(String layoutBiome) {
		Holder<Biome> replacement = handover.get(layoutBiome);
		return replacement != null ? BiomeRegions.idOf(replacement) : layoutBiome;
	}

	List<Climate.ParameterList<Holder<Biome>>> inWorld(List<Climate.ParameterList<Holder<Biome>>> lists) {
		return handover.isEmpty() ? lists : BiomeParameters.withBiomesHandedTo(lists, BiomeRegions::idOf, handover);
	}
}
