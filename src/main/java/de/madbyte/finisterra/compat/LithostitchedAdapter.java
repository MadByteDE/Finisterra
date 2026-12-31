package de.madbyte.finisterra.compat;

import static de.madbyte.finisterra.compat.BiomeMods.biomeKey;
import static de.madbyte.finisterra.compat.BiomeMods.component;
import static de.madbyte.finisterra.compat.BiomeMods.field;

import com.mojang.datafixers.util.Either;
import com.mojang.datafixers.util.Pair;

import de.madbyte.finisterra.Finisterra;
import de.madbyte.finisterra.worldgen.BiomeRegion;
import de.madbyte.finisterra.worldgen.biome.CaveSpots;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiConsumer;

import net.minecraft.core.Holder;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.HolderSet;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.InclusiveRange;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.dimension.LevelStem;

import org.jspecify.annotations.Nullable;

/**
 * The overworld biomes of Lithostitched mods and data packs as biome regions, read from its biome injectors, as the island
 * keeps out of Lithostitched's own biome source. They are read by name; if that fails, they are left out with a warning.
 * Details: docs/agents/mod-compat.md.
 */
final class LithostitchedAdapter {
	private static final String EVENT = "dev.worldgen.lithostitched.api.event.AddBiomeInjectorsEvent";
	private static final ResourceKey<Registry<Object>> INJECTORS = ResourceKey.createRegistryKey(Identifier.parse("lithostitched:biome_injector"));
	private static final String REGION = "lithostitched:overworld_";
	private static final String LAYOUT = "lithostitched:layout/";
	private static final String PLACEMENT = "lithostitched:placement/";
	/** Placed by functions that end above y 0 and keep water out, which no condition on the climate tells. */
	private static final Set<String> AT_THE_BOTTOM = Set.of("regions_unexplored:inferno");
	/** From this {@code worldgen_version} on, open-ended conditions end at vanilla's limit; before, its biome search overflowed with them. */
	private static final int LIMITED_SINCE_WORLDGEN_VERSION = 4;
	private static final float VANILLA_LIMIT = 2.0F;
	private static final Climate.Parameter FULL_RANGE = Climate.Parameter.span(-1.0F, 1.0F);
	/** Injectors already warned about; the regions are built for every biome source. */
	private static final Set<String> LEFT_OUT = ConcurrentHashMap.newKeySet();

	private LithostitchedAdapter() {
	}

	static List<BiomeRegion> regions(HolderGetter<Biome> biomes, Climate.ParameterList<Holder<Biome>> vanilla, @Nullable RegistryAccess registries,
			int worldgenVersion) {
		if (registries == null) {
			Finisterra.LOGGER.warn("Leaving out the biomes of Lithostitched mods: they were asked for before the world's registries were known");
			return List.of();
		}
		float climateLimit = worldgenVersion >= LIMITED_SINCE_WORLDGEN_VERSION ? VANILLA_LIMIT : Float.MAX_VALUE;
		List<Pair<Climate.ParameterPoint, Holder<Biome>>> placed = new ArrayList<>();
		Map<ResourceKey<Biome>, List<ResourceKey<Biome>>> replaced = new HashMap<>();
		List<BiomeRegion> ownRegions = new ArrayList<>();
		try {
			for (Map.Entry<String, Object> entry : injectors(registries).entrySet()) {
				Object injector = entry.getValue();
				if (!LevelStem.OVERWORLD.equals(component(injector, "dimension"))) {
					continue;
				}
				switch (injector.getClass().getSimpleName()) {
					case "ReplacePartially", "ReplaceFully" -> {
						HolderSet<?> targets = (HolderSet<?>) component(injector, "targets");
						((Holder<?>) component(injector, "replacement")).unwrapKey().ifPresent(replacement -> targets.forEach(target -> target.unwrapKey()
								.ifPresent(key -> replaced.computeIfAbsent(biomeKey(key), ignored -> new ArrayList<>()).add(biomeKey(replacement)))));
					}
					case "AddPoints" -> placed.addAll(entries(biomes, component(injector, "points")));
					case "DispatchAlternateLayout" -> {
						List<Pair<Climate.ParameterPoint, Holder<Biome>>> layout = entries(biomes, component(injector, "points"));
						if (!layout.isEmpty()) {
							ownRegions.add(new BiomeRegion(LAYOUT + entry.getKey().replace(':', '/'), new Climate.ParameterList<>(layout)));
						}
					}
					case "ForcePlacement" -> {
						Object parameters = component(injector, "parameters");
						Climate.ParameterPoint point = climatePoint(parameters, climateLimit, AT_THE_BOTTOM.contains(entry.getKey()));
						Optional<Holder<Biome>> biome = ours(biomes, component(injector, "biome"));
						if (hasClimateOnly(parameters)) {
							biome.ifPresent(ours -> placed.add(Pair.of(point, ours)));
						} else if (worldgenVersion < CaveSpots.PATCHES_SINCE_WORLDGEN_VERSION) {
							leaveOut(entry.getKey(), "it places by density functions, which this world was created without");
						} else if (Climate.unquantizeCoord(point.depth().min()) >= CaveSpots.CAVE_DEPTH) {
							// A region without surface biomes, which only cave spots use: they stand in for the function's patches.
							biome.ifPresent(ours -> ownRegions.add(new BiomeRegion(PLACEMENT + entry.getKey().replace(':', '/'),
									new Climate.ParameterList<>(List.of(Pair.of(point, ours))))));
						} else {
							leaveOut(entry.getKey(), "it places at the surface by density functions");
						}
					}
					default -> leaveOut(entry.getKey(), "its type is unknown");
				}
			}
		} catch (ReflectiveOperationException | RuntimeException e) {
			Finisterra.LOGGER.warn("Leaving out the biomes of Lithostitched mods: their biome injectors could not be read", e);
			return List.of();
		}
		Map<ResourceKey<Biome>, List<Holder<Biome>>> replacements = BiomeMods.sortedReplacements(biomes, replaced);
		List<BiomeRegion> regions = new ArrayList<>(BiomeMods.replacementRegions(REGION, vanilla, Set.of(), placed, replacements));
		regions.addAll(ownRegions);
		return regions;
	}

	private static void leaveOut(String injector, String reason) {
		if (LEFT_OUT.add(injector)) {
			Finisterra.LOGGER.warn("Leaving out the Lithostitched biome injector {}: {}", injector, reason);
		}
	}

	/** The injectors of data packs and of mods by id, in their order; like Lithostitched, a data pack's wins over a mod's. */
	private static Map<String, Object> injectors(RegistryAccess registries) throws ReflectiveOperationException {
		Map<String, Object> injectors = new TreeMap<>();
		registries.lookup(INJECTORS).ifPresent(lookup -> lookup.listElements()
				.forEach(injector -> injectors.put(injector.key().identifier().toString(), injector.value())));
		Class<?> eventType = Class.forName(EVENT);
		Object event = eventType.getField("EVENT").get(null);
		Object invoker = event.getClass().getMethod("invoker").invoke(event);
		BiConsumer<Object, Object> collect = (id, injector) -> injectors.putIfAbsent(id.toString(), injector);
		for (Method method : eventType.getMethods()) {
			if (method.getName().equals("addInjectors")) {
				method.invoke(invoker, registries, collect);
			}
		}
		return injectors;
	}

	private static Map<?, ?> conditions(Object parameters) throws ReflectiveOperationException {
		return (Map<?, ?>) field(parameters.getClass(), "parameters", parameters);
	}

	private static boolean hasClimateOnly(Object parameters) throws ReflectiveOperationException {
		return conditions(parameters).keySet().stream().allMatch(condition -> ((Either<?, ?>) condition).left().isPresent());
	}

	/** Lithostitched's conditions on climate parameters as a climate point, the full range for parameters without one. */
	private static Climate.ParameterPoint climatePoint(Object parameters, float limit, boolean atTheBottom) throws ReflectiveOperationException {
		Map<String, Climate.Parameter> spans = new HashMap<>();
		for (Map.Entry<?, ?> condition : conditions(parameters).entrySet()) {
			Optional<?> climate = ((Either<?, ?>) condition.getKey()).left();
			if (climate.isEmpty()) {
				continue;
			}
			InclusiveRange<?> range = (InclusiveRange<?>) condition.getValue();
			float min = Math.clamp(((Number) range.minInclusive()).floatValue(), -limit, limit);
			float max = Math.clamp(((Number) range.maxInclusive()).floatValue(), -limit, limit);
			spans.put(((Enum<?>) climate.get()).name(), Climate.Parameter.span(min, max));
		}
		if (atTheBottom) {
			spans.put("DEPTH", Climate.Parameter.span(CaveSpots.BOTTOM_DEPTH, VANILLA_LIMIT));
		}
		return new Climate.ParameterPoint(spans.getOrDefault("TEMPERATURE", FULL_RANGE), spans.getOrDefault("HUMIDITY", FULL_RANGE),
				spans.getOrDefault("CONTINENTALNESS", FULL_RANGE), spans.getOrDefault("EROSION", FULL_RANGE), spans.getOrDefault("DEPTH", FULL_RANGE),
				spans.getOrDefault("WEIRDNESS", FULL_RANGE), 0L);
	}

	private static List<Pair<Climate.ParameterPoint, Holder<Biome>>> entries(HolderGetter<Biome> biomes, Object points) {
		List<Pair<Climate.ParameterPoint, Holder<Biome>>> entries = new ArrayList<>();
		for (Pair<Climate.ParameterPoint, ?> entry : ((Climate.ParameterList<?>) points).values()) {
			ours(biomes, entry.getSecond()).ifPresent(biome -> entries.add(Pair.of(entry.getFirst(), biome)));
		}
		return entries;
	}

	/** The world's holder for a biome Lithostitched holds from the registries it was given. */
	private static Optional<Holder<Biome>> ours(HolderGetter<Biome> biomes, Object holder) {
		return ((Holder<?>) holder).unwrapKey().flatMap(key -> BiomeMods.holder(biomes, biomeKey(key)));
	}
}
