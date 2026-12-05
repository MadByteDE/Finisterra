package de.madbyte.finisterra.compat;

import static de.madbyte.finisterra.compat.ModInternals.biomeKey;
import static de.madbyte.finisterra.compat.ModInternals.component;
import static de.madbyte.finisterra.compat.ModInternals.field;

import com.mojang.datafixers.util.Pair;

import de.madbyte.finisterra.Finisterra;
import de.madbyte.finisterra.worldgen.BiomeRegion;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

import net.minecraft.core.Holder;
import net.minecraft.core.HolderGetter;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Climate;

/**
 * The overworld biomes of Biolith mods as biome regions, see {@link BiomeMods#replacementRegions}. Biolith has no API to
 * read its requests, so its internal fields are read by name; if they change, the regions are left out with a warning.
 * Details: docs/agents/mod-compat.md.
 */
final class BiolithAdapter {
	private static final String PLACEMENT = "com.terraformersmc.biolith.impl.biome.DimensionBiomePlacement";
	private static final String COORDINATOR = "com.terraformersmc.biolith.impl.biome.BiomeCoordinator";
	private static final String REGION = "biolith:overworld_";

	private BiolithAdapter() {
	}

	static List<BiomeRegion> regions(HolderGetter<Biome> biomes, Climate.ParameterList<Holder<Biome>> vanilla) {
		Requests requests;
		try {
			requests = Requests.read();
		} catch (ReflectiveOperationException | RuntimeException e) {
			Finisterra.LOGGER.warn("Leaving out the biomes of Biolith mods: their overworld placements could not be read", e);
			return List.of();
		}
		List<Pair<Climate.ParameterPoint, Holder<Biome>>> placed = new ArrayList<>();
		requests.placed().forEach(entry -> BiomeMods.holder(biomes, entry.getSecond()).ifPresent(biome -> placed.add(entry.mapSecond(key -> biome))));
		return BiomeMods.replacementRegions(REGION, vanilla, requests.removed(), placed, BiomeMods.sortedReplacements(biomes, requests.replaced()));
	}

	/** Biolith's overworld requests, from mods and data packs; its placeholder for "keep the biome" left out. */
	private record Requests(Set<ResourceKey<Biome>> removed, List<Pair<Climate.ParameterPoint, ResourceKey<Biome>>> placed,
			Map<ResourceKey<Biome>, List<ResourceKey<Biome>>> replaced) {
		static Requests read() throws ReflectiveOperationException {
			Class<?> placement = Class.forName(PLACEMENT);
			Object overworld = Class.forName(COORDINATOR).getField("OVERWORLD").get(null);
			Object keep = placement.getField("VANILLA_PLACEHOLDER").get(null);
			Set<ResourceKey<Biome>> removed = new HashSet<>();
			for (Object request : (Collection<?>) field(placement, "removalRequests", overworld)) {
				removed.add(biome(request));
			}
			List<Pair<Climate.ParameterPoint, ResourceKey<Biome>>> placed = new ArrayList<>();
			for (Object request : (Collection<?>) field(placement, "placementRequests", overworld)) {
				placed.add(Pair.of((Climate.ParameterPoint) component(request, "hypercube"), biome(request)));
			}
			placed.sort(Comparator.comparing((Pair<Climate.ParameterPoint, ResourceKey<Biome>> entry) -> entry.getSecond(), BiomeMods.BY_ID)
					.thenComparing(entry -> entry.getFirst().toString()));
			Map<ResourceKey<Biome>, List<ResourceKey<Biome>>> replaced = new TreeMap<>(BiomeMods.BY_ID);
			for (Map.Entry<?, ?> target : ((Map<?, ?>) field(placement, "replacementRequests", overworld)).entrySet()) {
				Object set = target.getValue();
				for (Object request : (Collection<?>) field(set.getClass(), "requests", set)) {
					ResourceKey<Biome> biome = biome(request);
					if (!biome.equals(keep)) {
						replaced.computeIfAbsent(biomeKey(target.getKey()), ignored -> new ArrayList<>()).add(biome);
					}
				}
			}
			return new Requests(removed, placed, replaced);
		}

		private static ResourceKey<Biome> biome(Object request) throws ReflectiveOperationException {
			return biomeKey(component(request, "biome"));
		}
	}
}
