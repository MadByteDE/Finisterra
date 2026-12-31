package de.madbyte.finisterra.worldgen;

import com.mojang.datafixers.util.Pair;

import de.madbyte.finisterra.config.BiomeRule;
import de.madbyte.finisterra.config.DefaultBiomeRules;
import de.madbyte.finisterra.config.FiniteWorldSettings;
import de.madbyte.finisterra.worldgen.biome.BiomeTarget;
import de.madbyte.finisterra.worldgen.biome.CaveSpots;
import de.madbyte.finisterra.worldgen.biome.CaveTarget;
import de.madbyte.finisterra.worldgen.biome.ClimateBox;
import de.madbyte.finisterra.worldgen.biome.ClimateParameter;
import de.madbyte.finisterra.worldgen.biome.ClimateRange;
import de.madbyte.finisterra.worldgen.biome.TargetBox;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import net.minecraft.world.level.biome.Climate;

/**
 * Reads cell targets from the multi-noise parameter lists of the biome regions (index 0 vanilla, then the regions of biome
 * mods) and hands the climate of disabled biomes to enabled ones.
 */
final class BiomeParameters {
	/** Biomes that only exist as thin lines (valleys, coast bands); they cannot fill a cell. */
	static final Set<String> LINEAR_BIOMES = Set.of("minecraft:river", "minecraft:frozen_river", "minecraft:beach", "minecraft:snowy_beach",
			"minecraft:stony_shore");
	/** Vanilla's inland begins above this; below lie its coast, oceans and mushroom islands. */
	private static final float COAST_CONTINENTALNESS = -0.11F;
	/** Vanilla's oceans lie between these; below lie its mushroom fields. */
	private static final float SEA_MIN_CONTINENTALNESS = -1.05F;
	private static final float SEA_MAX_CONTINENTALNESS = -0.19F;
	/** From this version on, a disabled ocean hands its climate only to another ocean, not to mushroom fields or land. */
	static final int SEA_SUBSTITUTES_SINCE_WORLDGEN_VERSION = 3;
	/**
	 * From this version on, land and sea never take over from each other: disabling every ocean disables none, only land takes
	 * over from land and beaches, and a region without enabled land uses that of the others.
	 */
	static final int SEA_AND_LAND_APART_SINCE_WORLDGEN_VERSION = 4;
	/** From this version on, a disabled ocean hands its climate to one of the same depth first, before the temperature counts. */
	private static final int SAME_DEPTH_SINCE_WORLDGEN_VERSION = 5;
	/** From this {@code worldgen_version} on, a cave biome of low weight gets fewer spots; before, weights had no effect on caves. */
	private static final int CAVE_WEIGHTS_SINCE_WORLDGEN_VERSION = 4;
	/** From this one on, a cave biome of a weight above the default gets more spots. */
	private static final int HIGH_CAVE_WEIGHTS_SINCE_WORLDGEN_VERSION = 5;
	/** How much more a terrain mismatch counts than a climate mismatch when substituting a disabled biome. */
	private static final double TERRAIN_SUBSTITUTE_WEIGHT = 100.0;
	/** Biomes listed only from this depth on form at the bottom of the world (deep dark at 1.1). */
	private static final float BOTTOM_DEPTH = 1.0F;
	private static final String VANILLA_NAMESPACE = "minecraft:";
	/** Vanilla's erosion bands 0 and 1, where its mountain biomes lie. */
	private static final float MOUNTAIN_EROSION_MAX = -0.375F;
	/** Share of the surface entries outside band 5 that must lie in the mountains for a mountain biome. */
	private static final double MOUNTAIN_SHARE = 0.75;
	/** Vanilla's full range, which a shift of the continentalness leaves as it is. */
	private static final long FULL_MIN = Climate.quantizeCoord(-1.0F);
	private static final long FULL_MAX = Climate.quantizeCoord(1.0F);

	private BiomeParameters() {
	}

	static boolean isAtSurface(Climate.ParameterPoint point) {
		return point.depth().min() <= 0 && point.depth().max() >= 0;
	}

	static ClimateBox boxOf(Climate.ParameterPoint point) {
		return new ClimateBox(rangeOf(point.temperature()), rangeOf(point.humidity()), rangeOf(point.continentalness()),
				rangeOf(point.erosion()), rangeOf(point.weirdness()));
	}

	private static ClimateRange rangeOf(Climate.Parameter parameter) {
		return new ClimateRange(Climate.unquantizeCoord(parameter.min()), Climate.unquantizeCoord(parameter.max()));
	}

	/**
	 * Biomes that form on their own and never get cells: linear biomes and those whose surface lies at the coast or under
	 * the sea (oceans, mushroom fields). A cell of their own would lower the land into a lake or bay.
	 */
	static <T> Set<String> withoutCells(List<Climate.ParameterList<T>> regions, Function<T, String> idOf, Set<String> linear) {
		long coast = Climate.quantizeCoord(COAST_CONTINENTALNESS);
		Set<String> without = new HashSet<>(linear);
		without.addAll(biomesWithWholeSurface(regions, idOf, point -> point.continentalness().max() <= coast));
		return without;
	}

	/** Biomes that cells can be assigned to: with a surface entry, and not among the biomes without cells. */
	static <T> Set<String> cellBiomes(List<Climate.ParameterList<T>> regions, Function<T, String> idOf, Set<String> withoutCells) {
		Set<String> biomes = surfaceBiomes(regions, idOf);
		biomes.removeAll(withoutCells);
		return biomes;
	}

	/** The parameter lists with the entries of the given biomes handed to other biomes, for single-biome islands. */
	static <T> List<Climate.ParameterList<T>> withBiomesHandedTo(List<Climate.ParameterList<T>> regions, Function<T, String> idOf,
			Map<String, T> handover) {
		return regions.stream().map(parameters -> new Climate.ParameterList<>(parameters.values().stream()
				.map(entry -> {
					T target = handover.get(idOf.apply(entry.getSecond()));
					return target != null ? Pair.of(entry.getFirst(), target) : entry;
				})
				.toList())).toList();
	}

	/**
	 * Targets of the enabled surface biomes with cells, ordered by tier and priority. Their boxes are merged where possible
	 * and sorted by terrain variety.
	 */
	static <T> List<BiomeTarget> cellTargets(List<Climate.ParameterList<T>> regions, Function<T, String> idOf, FiniteWorldSettings settings,
			Set<String> withoutCells, Set<String> windswept) {
		List<Set<String>> mountainBiomes = regions.stream().map(parameters -> mountainBiomes(parameters, idOf)).toList();
		Map<String, Map<Integer, List<Climate.ParameterPoint>>> points = byBiomeAndRegion(regions, idOf, (region, biome, point) -> {
			boolean outsideItsMountains = mountainBiomes.get(region).contains(biome) && !isInMountains(boxOf(point));
			return isAtSurface(point) && !withoutCells.contains(biome) && settings.ruleFor(biome).enabled() && !outsideItsMountains;
		});
		List<BiomeTarget> targets = new ArrayList<>();
		points.forEach((biome, byRegion) -> {
			BiomeRule rule = settings.ruleFor(biome);
			List<TargetBox> merged = targetBoxes(byRegion)
					.sorted(Comparator.comparingDouble((TargetBox box) -> box.climate().terrainFreedom()).reversed())
					.toList();
			targets.add(new BiomeTarget(biome, merged, rule.weight(), rule.tier(), windswept.contains(biome)));
		});
		targets.sort(Comparator.comparing(BiomeTarget::tier).thenComparingInt(target -> DefaultBiomeRules.priority(target.biome())));
		return targets;
	}

	/** The points of the entries that pass {@code include}, by biome in the order of the lists, then by region. */
	private static <T> Map<String, Map<Integer, List<Climate.ParameterPoint>>> byBiomeAndRegion(List<Climate.ParameterList<T>> regions,
			Function<T, String> idOf, EntryFilter include) {
		Map<String, Map<Integer, List<Climate.ParameterPoint>>> points = new LinkedHashMap<>();
		for (int region = 0; region < regions.size(); region++) {
			for (Pair<Climate.ParameterPoint, T> entry : regions.get(region).values()) {
				String biome = idOf.apply(entry.getSecond());
				if (include.test(region, biome, entry.getFirst())) {
					points.computeIfAbsent(biome, key -> new TreeMap<>()).computeIfAbsent(region, key -> new ArrayList<>()).add(entry.getFirst());
				}
			}
		}
		return points;
	}

	@FunctionalInterface
	private interface EntryFilter {
		boolean test(int region, String biome, Climate.ParameterPoint point);
	}

	/** A biome's points merged into boxes per region. */
	private static Stream<TargetBox> targetBoxes(Map<Integer, List<Climate.ParameterPoint>> byRegion) {
		return byRegion.entrySet().stream()
				.flatMap(region -> merged(region.getValue().stream().map(BiomeParameters::boxOf).toList()).stream()
						.map(box -> new TargetBox(region.getKey(), box)));
	}

	private static List<ClimateBox> merged(List<ClimateBox> boxes) {
		List<ClimateBox> result = new ArrayList<>(boxes);
		boolean mergedAny = true;
		while (mergedAny) {
			mergedAny = false;
			for (int i = 0; i < result.size() && !mergedAny; i++) {
				for (int j = i + 1; j < result.size(); j++) {
					Optional<ClimateBox> union = result.get(i).mergedWith(result.get(j));
					if (union.isPresent()) {
						result.set(i, union.get());
						result.remove(j);
						mergedAny = true;
						break;
					}
				}
			}
		}
		return result;
	}

	/** Targets of the enabled biomes without a surface entry (caves), ordered by tier and priority. */
	static <T> List<CaveTarget> caveTargets(List<Climate.ParameterList<T>> regions, Function<T, String> idOf, FiniteWorldSettings settings,
			Set<String> excluded) {
		Set<String> surface = surfaceBiomes(regions, idOf);
		Map<String, Map<Integer, List<Climate.ParameterPoint>>> points = byBiomeAndRegion(regions, idOf, (region, biome, point) -> true);
		List<CaveTarget> targets = new ArrayList<>();
		points.forEach((biome, byRegion) -> {
			BiomeRule rule = settings.ruleFor(biome);
			if (surface.contains(biome) || excluded.contains(biome) || !rule.enabled()) {
				return;
			}
			boolean bottom = byRegion.values().stream().flatMap(List::stream)
					.allMatch(point -> Climate.unquantizeCoord(point.depth().min()) >= BOTTOM_DEPTH);
			// Regions of cave biomes alone hold what a mod places by functions of its own, see LithostitchedAdapter.
			boolean patch = settings.worldgenVersion() >= CaveSpots.PATCHES_SINCE_WORLDGEN_VERSION && byRegion.keySet().stream().map(regions::get)
					.noneMatch(region -> region.values().stream().anyMatch(entry -> isAtSurface(entry.getFirst())));
			targets.add(new CaveTarget(biome, targetBoxes(byRegion).toList(), rule.tier(), caveWeight(rule, settings.worldgenVersion()), bottom, patch));
		});
		targets.sort(Comparator.comparing(CaveTarget::tier).thenComparingInt(target -> DefaultBiomeRules.priority(target.biome())));
		return targets;
	}

	private static int caveWeight(BiomeRule rule, int worldgenVersion) {
		if (worldgenVersion >= HIGH_CAVE_WEIGHTS_SINCE_WORLDGEN_VERSION) {
			return rule.weight();
		}
		return worldgenVersion >= CAVE_WEIGHTS_SINCE_WORLDGEN_VERSION
				? Math.min(rule.weight(), DefaultBiomeRules.DEFAULT_WEIGHT)
				: DefaultBiomeRules.DEFAULT_WEIGHT;
	}

	/**
	 * The parameter list with the continentalness range of every cave biome raised by {@code shift}, against the land bias;
	 * full ranges stay. Surface ranges ending at vanilla's top reach up by the same shift, so caves do not come up in valleys.
	 */
	static <T> List<Climate.ParameterList<T>> withCaveContinentalnessShift(List<Climate.ParameterList<T>> regions, Function<T, String> idOf,
			float shift) {
		Set<String> surface = surfaceBiomes(regions, idOf);
		return regions.stream().map(parameters -> withCaveContinentalnessShift(parameters, idOf, shift, surface)).toList();
	}

	private static <T> Climate.ParameterList<T> withCaveContinentalnessShift(Climate.ParameterList<T> parameters, Function<T, String> idOf,
			float shift, Set<String> surface) {
		long offset = Climate.quantizeCoord(shift);
		List<Pair<Climate.ParameterPoint, T>> shifted = new ArrayList<>();
		for (Pair<Climate.ParameterPoint, T> entry : parameters.values()) {
			Climate.ParameterPoint point = entry.getFirst();
			Climate.Parameter range = point.continentalness();
			Climate.Parameter moved;
			if (surface.contains(idOf.apply(entry.getSecond()))) {
				moved = range.max() >= FULL_MAX ? new Climate.Parameter(range.min(), range.max() + offset) : range;
			} else {
				moved = range.min() <= FULL_MIN && range.max() >= FULL_MAX ? range : new Climate.Parameter(range.min() + offset, range.max() + offset);
			}
			shifted.add(Pair.of(new Climate.ParameterPoint(point.temperature(), point.humidity(), moved, point.erosion(), point.depth(),
					point.weirdness(), point.offset()), entry.getSecond()));
		}
		return new Climate.ParameterList<>(shifted);
	}

	/** Whether an enabled biome forms land: a surface entry inland of the coast, other than the excluded biomes. */
	static <T> boolean hasEnabledLandBiome(List<Climate.ParameterList<T>> regions, Function<T, String> idOf, FiniteWorldSettings settings,
			Set<String> excluded) {
		long coast = Climate.quantizeCoord(COAST_CONTINENTALNESS);
		return entries(regions).anyMatch(entry -> {
			String biome = idOf.apply(entry.getSecond());
			return isAtSurface(entry.getFirst()) && entry.getFirst().continentalness().max() > coast && !excluded.contains(biome)
					&& settings.ruleFor(biome).enabled();
		});
	}

	/**
	 * The parameter lists with the climate of every disabled biome handed to the closest enabled surface biome, instead of
	 * gaps that the lookup would fill with whatever lies nearest; mountain biomes hand over their surface entries outside the
	 * mountains the same way. Details: docs/agents/biome-layout.md.
	 *
	 * @param noSubstitutes biomes that never take over (linear biomes, placeholders of biome mods)
	 */
	static <T> List<Climate.ParameterList<T>> withoutDisabledBiomes(List<Climate.ParameterList<T>> regions, Function<T, String> idOf,
			FiniteWorldSettings settings, Set<String> noSubstitutes) {
		Set<String> neededOceans = neededOceans(regions, idOf, settings);
		// Per region, the entries by whether they are handed over.
		List<Map<Boolean, List<Pair<Climate.ParameterPoint, T>>>> split = regions.stream().map(parameters -> {
			Set<String> mountainBiomes = mountainBiomes(parameters, idOf);
			return parameters.values().stream().collect(Collectors.partitioningBy(entry -> {
				String biome = idOf.apply(entry.getSecond());
				return !settings.ruleFor(biome).enabled() && !neededOceans.contains(biome)
						|| mountainBiomes.contains(biome) && isAtSurface(entry.getFirst()) && !isInMountains(boxOf(entry.getFirst()));
			}));
		}).toList();
		List<List<Pair<ClimateBox, T>>> substitutes = split.stream().map(entries -> entries.get(false).stream()
				.filter(entry -> isAtSurface(entry.getFirst()) && !noSubstitutes.contains(idOf.apply(entry.getSecond())))
				.map(entry -> Pair.of(boxOf(entry.getFirst()), entry.getSecond()))
				.toList()).toList();
		List<Pair<ClimateBox, T>> anySubstitutes = substitutes.stream().flatMap(List::stream).toList();
		boolean seaForSea = settings.worldgenVersion() >= SEA_SUBSTITUTES_SINCE_WORLDGEN_VERSION;
		boolean apart = settings.worldgenVersion() >= SEA_AND_LAND_APART_SINCE_WORLDGEN_VERSION;
		boolean sameDepth = settings.worldgenVersion() >= SAME_DEPTH_SINCE_WORLDGEN_VERSION;
		List<Climate.ParameterList<T>> result = new ArrayList<>();
		for (int region = 0; region < regions.size(); region++) {
			List<Pair<Climate.ParameterPoint, T>> handedOver = split.get(region).get(true);
			if (handedOver.isEmpty()) {
				result.add(regions.get(region));
				continue;
			}
			List<Pair<ClimateBox, T>> own = substitutes.get(region).isEmpty() ? anySubstitutes : substitutes.get(region);
			List<Pair<ClimateBox, T>> others = apart ? anySubstitutes : List.of();
			List<Pair<ClimateBox, T>> sea = seaForSea ? ofKind(BiomeParameters::isOcean, own, others) : own;
			List<Pair<ClimateBox, T>> land = apart ? ofKind(box -> !isSea(box), own, others) : own;
			result.add(withHandedOver(split.get(region).get(false), handedOver, box -> !isSea(box) ? land : sameDepth ? ofSameDepth(sea, box) : sea));
		}
		return result;
	}

	/** Every ocean if none is enabled, otherwise none; without this, mushroom fields or land would fill the sea. */
	private static <T> Set<String> neededOceans(List<Climate.ParameterList<T>> regions, Function<T, String> idOf, FiniteWorldSettings settings) {
		if (settings.worldgenVersion() < SEA_AND_LAND_APART_SINCE_WORLDGEN_VERSION) {
			return Set.of();
		}
		List<String> oceans = biomesWithWholeSurface(regions, idOf, point -> isOcean(boxOf(point)));
		return oceans.stream().anyMatch(ocean -> settings.ruleFor(ocean).enabled()) ? Set.of() : Set.copyOf(oceans);
	}

	/** In the sea, but not as far out as the mushroom fields. */
	private static boolean isOcean(ClimateBox box) {
		return isSea(box) && box.continentalness().min() >= SEA_MIN_CONTINENTALNESS;
	}

	private static boolean isSea(ClimateBox box) {
		return box.continentalness().max() <= SEA_MAX_CONTINENTALNESS;
	}

	/** The substitutes of one kind: the preferred ones, else the others; all preferred ones if neither has any. */
	private static <T> List<Pair<ClimateBox, T>> ofKind(Predicate<ClimateBox> kind, List<Pair<ClimateBox, T>> preferred,
			List<Pair<ClimateBox, T>> others) {
		return Stream.of(preferred, others)
				.map(candidates -> candidates.stream().filter(candidate -> kind.test(candidate.getFirst())).toList())
				.filter(candidates -> !candidates.isEmpty())
				.findFirst()
				.orElse(preferred);
	}

	/** Shallow oceans for a shallow one and deep oceans for a deep one, whatever their temperature; all if there are none. */
	private static <T> List<Pair<ClimateBox, T>> ofSameDepth(List<Pair<ClimateBox, T>> sea, ClimateBox box) {
		List<Pair<ClimateBox, T>> sameDepth = sea.stream()
				.filter(candidate -> candidate.getFirst().continentalness().overlaps(box.continentalness())).toList();
		return sameDepth.isEmpty() ? sea : sameDepth;
	}

	/** The kept entries, then those handed over, each with its closest substitute; without substitutes only the former. */
	private static <T> Climate.ParameterList<T> withHandedOver(List<Pair<Climate.ParameterPoint, T>> kept,
			List<Pair<Climate.ParameterPoint, T>> handedOver, Function<ClimateBox, List<Pair<ClimateBox, T>>> substitutesFor) {
		List<Pair<Climate.ParameterPoint, T>> result = new ArrayList<>(kept);
		handedOver.forEach(entry -> {
			ClimateBox box = boxOf(entry.getFirst());
			List<Pair<ClimateBox, T>> substitutes = substitutesFor.apply(box);
			if (!substitutes.isEmpty()) {
				result.add(Pair.of(entry.getFirst(), closest(substitutes, box)));
			}
		});
		return new Climate.ParameterList<>(result);
	}

	/** Mod biomes on land whose surface entries outside erosion band 5 lie mostly in the mountains, see docs/agents/biome-layout.md. */
	private static <T> Set<String> mountainBiomes(Climate.ParameterList<T> parameters, Function<T, String> idOf) {
		Map<String, List<ClimateBox>> surface = new HashMap<>();
		parameters.values().stream()
				.filter(entry -> isAtSurface(entry.getFirst()) && !idOf.apply(entry.getSecond()).startsWith(VANILLA_NAMESPACE))
				.forEach(entry -> surface.computeIfAbsent(idOf.apply(entry.getSecond()), key -> new ArrayList<>()).add(boxOf(entry.getFirst())));
		Set<String> mountainBiomes = new HashSet<>();
		surface.forEach((biome, boxes) -> {
			List<ClimateBox> outsideBand = boxes.stream().filter(box -> !isShattered(box)).toList();
			long inMountains = outsideBand.stream().filter(BiomeParameters::isInMountains).count();
			boolean onLand = boxes.stream().anyMatch(box -> box.continentalness().max() > COAST_CONTINENTALNESS);
			if (onLand && !outsideBand.isEmpty() && inMountains >= MOUNTAIN_SHARE * outsideBand.size()) {
				mountainBiomes.add(biome);
			}
		});
		return mountainBiomes;
	}

	private static boolean isInMountains(ClimateBox box) {
		return box.erosion().max() <= MOUNTAIN_EROSION_MAX;
	}

	/** Biomes whose surface lies wholly in erosion band 5, where vanilla puts its windswept biomes; sorted, for storing. */
	static <T> List<String> windsweptBiomes(List<Climate.ParameterList<T>> regions, Function<T, String> idOf) {
		return biomesWithWholeSurface(regions, idOf, point -> isShattered(boxOf(point)));
	}

	/** The biomes whose surface entries all meet the condition, sorted. */
	private static <T> List<String> biomesWithWholeSurface(List<Climate.ParameterList<T>> regions, Function<T, String> idOf,
			Predicate<Climate.ParameterPoint> condition) {
		Map<String, Boolean> whole = new TreeMap<>();
		entries(regions).filter(entry -> isAtSurface(entry.getFirst()))
				.forEach(entry -> whole.merge(idOf.apply(entry.getSecond()), condition.test(entry.getFirst()), Boolean::logicalAnd));
		return whole.entrySet().stream().filter(Map.Entry::getValue).map(Map.Entry::getKey).toList();
	}

	/** Mods list mountain biomes in erosion band 5 too, which is gentle on the island. */
	private static boolean isShattered(ClimateBox box) {
		ClimateRange band = ClimateRange.SHATTERED_EROSION;
		return box.erosion().min() >= band.min() && box.erosion().max() <= band.max();
	}

	static <T> Stream<Pair<Climate.ParameterPoint, T>> entries(List<Climate.ParameterList<T>> regions) {
		return regions.stream().flatMap(parameters -> parameters.values().stream());
	}

	private static <T> Set<String> surfaceBiomes(List<Climate.ParameterList<T>> regions, Function<T, String> idOf) {
		Set<String> surface = new HashSet<>();
		entries(regions).filter(entry -> isAtSurface(entry.getFirst())).forEach(entry -> surface.add(idOf.apply(entry.getSecond())));
		return surface;
	}

	/**
	 * By the gap between the boxes, then by the distance of their centers. Terrain-shaping parameters count much more, so
	 * the substitute fits the same terrain; only candidates sharing part of the temperature range take part, if any.
	 */
	private static <T> T closest(List<Pair<ClimateBox, T>> candidates, ClimateBox box) {
		List<Pair<ClimateBox, T>> sameTemperature = candidates.stream()
				.filter(candidate -> box.temperature().overlaps(candidate.getFirst().temperature()))
				.toList();
		List<Pair<ClimateBox, T>> pool = sameTemperature.isEmpty() ? candidates : sameTemperature;
		T closest = null;
		double closestGap = Double.MAX_VALUE;
		double closestCenterDistance = Double.MAX_VALUE;
		for (Pair<ClimateBox, T> candidate : pool) {
			double gap = 0.0;
			double centerDistance = 0.0;
			for (ClimateParameter parameter : ClimateParameter.values()) {
				ClimateRange own = box.get(parameter);
				ClimateRange other = candidate.getFirst().get(parameter);
				double weight = parameter.shapesTerrain() ? TERRAIN_SUBSTITUTE_WEIGHT : 1.0;
				double outside = Math.max(0.0, Math.max(own.min() - other.max(), other.min() - own.max()));
				gap += weight * outside * outside;
				double offset = own.center() - other.center();
				centerDistance += weight * offset * offset;
			}
			if (gap < closestGap || gap == closestGap && centerDistance < closestCenterDistance) {
				closest = candidate.getSecond();
				closestGap = gap;
				closestCenterDistance = centerDistance;
			}
		}
		return closest;
	}
}
