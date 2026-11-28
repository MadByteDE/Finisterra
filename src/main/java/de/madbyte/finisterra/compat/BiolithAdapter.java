package de.madbyte.finisterra.compat;

import com.mojang.datafixers.util.Pair;

import de.madbyte.finisterra.Finisterra;
import de.madbyte.finisterra.worldgen.BiomeRegion;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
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
 * The overworld biomes of Biolith mods as biome regions. Biolith adds them only to vanilla's multi-noise biome source:
 * placements as entries of their own, replacements as a share of the biome they replace, picked by Biolith's own noise.
 * On the island the cells pick instead, so the n-th replacement of every biome goes to region n, a copy of vanilla's list
 * with the placements added; the shares do not matter. Sub-biomes are left out. Biolith has no API to read its requests,
 * so its internal fields are read by name; if they change, the regions are left out with a warning.
 */
final class BiolithAdapter {
	private static final String PLACEMENT = "com.terraformersmc.biolith.impl.biome.DimensionBiomePlacement";
	private static final String COORDINATOR = "com.terraformersmc.biolith.impl.biome.BiomeCoordinator";
	private static final String REGION = "biolith:overworld_";
	private static final Comparator<ResourceKey<Biome>> BY_ID = Comparator.comparing(ResourceKey::toString);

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
		Map<ResourceKey<Biome>, List<Holder<Biome>>> replaced = new TreeMap<>(BY_ID);
		requests.replaced().forEach((target, replacements) -> replacements.stream().sorted(BY_ID)
				.forEach(key -> BiomeMods.holder(biomes, key).ifPresent(biome -> replaced.computeIfAbsent(target, ignored -> new ArrayList<>()).add(biome))));
		int count = Math.max(placed.isEmpty() ? 0 : 1, replaced.values().stream().mapToInt(List::size).max().orElse(0));
		List<BiomeRegion> regions = new ArrayList<>();
		for (int index = 0; index < count; index++) {
			List<Pair<Climate.ParameterPoint, Holder<Biome>>> entries = new ArrayList<>();
			for (Pair<Climate.ParameterPoint, Holder<Biome>> entry : vanilla.values()) {
				ResourceKey<Biome> key = entry.getSecond().unwrapKey().orElse(null);
				if (requests.removed().contains(key)) {
					continue;
				}
				List<Holder<Biome>> replacements = replaced.get(key);
				entries.add(replacements != null && replacements.size() > index ? Pair.of(entry.getFirst(), replacements.get(index)) : entry);
			}
			entries.addAll(placed);
			regions.add(new BiomeRegion(REGION + (index + 1), new Climate.ParameterList<>(entries)));
		}
		return regions;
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
			placed.sort(Comparator.comparing((Pair<Climate.ParameterPoint, ResourceKey<Biome>> entry) -> entry.getSecond(), BY_ID)
					.thenComparing(entry -> entry.getFirst().toString()));
			Map<ResourceKey<Biome>, List<ResourceKey<Biome>>> replaced = new TreeMap<>(BY_ID);
			for (Map.Entry<?, ?> target : ((Map<?, ?>) field(placement, "replacementRequests", overworld)).entrySet()) {
				Object set = target.getValue();
				for (Object request : (Collection<?>) field(set.getClass(), "requests", set)) {
					ResourceKey<Biome> biome = biome(request);
					if (!biome.equals(keep)) {
						replaced.computeIfAbsent(key(target.getKey()), ignored -> new ArrayList<>()).add(biome);
					}
				}
			}
			return new Requests(removed, placed, replaced);
		}

		private static Object field(Class<?> owner, String name, Object instance) throws ReflectiveOperationException {
			Field field = owner.getDeclaredField(name);
			field.setAccessible(true);
			return field.get(instance);
		}

		private static Object component(Object record, String name) throws ReflectiveOperationException {
			Method accessor = record.getClass().getDeclaredMethod(name);
			accessor.setAccessible(true);
			return accessor.invoke(record);
		}

		private static ResourceKey<Biome> biome(Object request) throws ReflectiveOperationException {
			return key(component(request, "biome"));
		}

		@SuppressWarnings("unchecked")
		private static ResourceKey<Biome> key(Object key) {
			return (ResourceKey<Biome>) key;
		}
	}
}
