package de.madbyte.finisterra.worldgen;

import com.mojang.datafixers.util.Pair;

import de.madbyte.finisterra.config.BiomeRule;
import de.madbyte.finisterra.config.DefaultBiomeRules;
import de.madbyte.finisterra.config.FiniteWorldSettings;
import de.madbyte.finisterra.worldgen.biome.BiomeTarget;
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
import java.util.function.Function;

import net.minecraft.world.level.biome.Climate;

/** Reads cell targets from a multi-noise parameter list and hands the climate of disabled biomes to enabled ones. */
final class BiomeParameters {
	/** Biomes that only exist as thin lines (valleys, coast bands); they cannot fill a cell. */
	static final Set<String> LINEAR_BIOMES = Set.of("minecraft:river", "minecraft:frozen_river", "minecraft:beach", "minecraft:snowy_beach",
			"minecraft:stony_shore");
	/** Vanilla's inland begins above this; below lie its coast, oceans and mushroom islands. */
	private static final float COAST_CONTINENTALNESS = -0.11F;
	/** How much more a terrain mismatch counts than a climate mismatch when substituting a disabled biome. */
	private static final double TERRAIN_SUBSTITUTE_WEIGHT = 100.0;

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
	static <T> Set<String> withoutCells(Climate.ParameterList<T> parameters, Function<T, String> idOf, Set<String> linear) {
		Map<String, Boolean> coastal = new HashMap<>();
		long coast = Climate.quantizeCoord(COAST_CONTINENTALNESS);
		parameters.values().stream().filter(entry -> isAtSurface(entry.getFirst())).forEach(entry ->
				coastal.merge(idOf.apply(entry.getSecond()), entry.getFirst().continentalness().max() <= coast, Boolean::logicalAnd));
		Set<String> without = new HashSet<>(linear);
		coastal.forEach((biome, atCoast) -> {
			if (atCoast) {
				without.add(biome);
			}
		});
		return without;
	}

	/**
	 * Targets of the enabled surface biomes with cells, ordered by tier and priority. Their boxes are merged where possible
	 * and sorted by terrain variety.
	 */
	static <T> List<BiomeTarget> cellTargets(Climate.ParameterList<T> parameters, Function<T, String> idOf, FiniteWorldSettings settings,
			Set<String> withoutCells) {
		Map<String, List<ClimateBox>> boxes = new LinkedHashMap<>();
		for (Pair<Climate.ParameterPoint, T> entry : parameters.values()) {
			String biome = idOf.apply(entry.getSecond());
			if (isAtSurface(entry.getFirst()) && !withoutCells.contains(biome) && settings.ruleFor(biome).enabled()) {
				boxes.computeIfAbsent(biome, key -> new ArrayList<>()).add(boxOf(entry.getFirst()));
			}
		}
		List<BiomeTarget> targets = new ArrayList<>();
		boxes.forEach((biome, own) -> {
			BiomeRule rule = settings.ruleFor(biome);
			List<TargetBox> merged = merged(own).stream()
					.sorted(Comparator.comparingDouble(ClimateBox::terrainFreedom).reversed())
					.map(box -> new TargetBox(TargetBox.VANILLA_REGION, box))
					.toList();
			targets.add(new BiomeTarget(biome, merged, rule.weight(), rule.tier()));
		});
		targets.sort(Comparator.comparing(BiomeTarget::tier).thenComparingInt(target -> DefaultBiomeRules.priority(target.biome())));
		return targets;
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

	/** Whether an enabled biome forms land: a surface entry inland of the coast, other than the excluded biomes. */
	static <T> boolean hasEnabledLandBiome(Climate.ParameterList<T> parameters, Function<T, String> idOf, FiniteWorldSettings settings,
			Set<String> excluded) {
		long coast = Climate.quantizeCoord(COAST_CONTINENTALNESS);
		return parameters.values().stream().anyMatch(entry -> {
			String biome = idOf.apply(entry.getSecond());
			return isAtSurface(entry.getFirst()) && entry.getFirst().continentalness().max() > coast && !excluded.contains(biome)
					&& settings.ruleFor(biome).enabled();
		});
	}

	/**
	 * The parameter list with the climate of every disabled biome handed to the closest enabled surface biome, instead of
	 * gaps that the lookup would fill with whatever lies nearest. A disabled cave biome keeps its depth.
	 *
	 * @param noSubstitutes biomes that never take over (linear biomes)
	 */
	static <T> Climate.ParameterList<T> withoutDisabledBiomes(Climate.ParameterList<T> parameters, Function<T, String> idOf,
			FiniteWorldSettings settings, Set<String> noSubstitutes) {
		List<Pair<Climate.ParameterPoint, T>> result = new ArrayList<>();
		List<Pair<Climate.ParameterPoint, T>> disabled = new ArrayList<>();
		for (Pair<Climate.ParameterPoint, T> entry : parameters.values()) {
			(settings.ruleFor(idOf.apply(entry.getSecond())).enabled() ? result : disabled).add(entry);
		}
		if (disabled.isEmpty()) {
			return parameters;
		}
		List<Pair<ClimateBox, T>> substitutes = result.stream()
				.filter(entry -> isAtSurface(entry.getFirst()) && !noSubstitutes.contains(idOf.apply(entry.getSecond())))
				.map(entry -> Pair.of(boxOf(entry.getFirst()), entry.getSecond()))
				.toList();
		if (!substitutes.isEmpty()) {
			disabled.forEach(entry -> result.add(Pair.of(entry.getFirst(), closest(substitutes, boxOf(entry.getFirst())))));
		}
		return new Climate.ParameterList<>(result);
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
