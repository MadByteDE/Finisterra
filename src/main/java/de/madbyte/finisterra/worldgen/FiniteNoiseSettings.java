package de.madbyte.finisterra.worldgen;

import de.madbyte.finisterra.worldgen.biome.ClimateParameter;
import de.madbyte.finisterra.worldgen.biome.LayoutProvider;
import de.madbyte.finisterra.worldgen.biome.WindsweptBiomes;
import de.madbyte.finisterra.worldgen.density.ClimateFunction;
import de.madbyte.finisterra.worldgen.density.ClimateTransform.Role;
import de.madbyte.finisterra.worldgen.density.CaveRoof;
import de.madbyte.finisterra.worldgen.density.FactorFloors;
import de.madbyte.finisterra.worldgen.density.DensityCompat;
import de.madbyte.finisterra.worldgen.density.DensityKeys;
import de.madbyte.finisterra.worldgen.density.OffsetProbe;
import de.madbyte.finisterra.worldgen.density.VanillaTerrain;
import de.madbyte.finisterra.worldgen.density.WaterlineGap;

import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.UnaryOperator;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.NoiseRouter;
import net.minecraft.world.level.levelgen.densityfunction.DensityFunction;
import net.minecraft.world.level.levelgen.densityfunction.DensityFunctions;

import org.jspecify.annotations.Nullable;

/**
 * Derives the noise settings of a finite world from the vanilla ones: every reference to the climate functions is
 * replaced, so terrain, aquifers and biomes all see the island and the biome layout.
 */
public final class FiniteNoiseSettings {
	/** Shifts continentalness towards land, so that the island is mostly land. */
	private static final float LAND_BIAS = 0.4F;
	/** Raises the continentalness ranges of cave biomes against the land bias, see docs/agents/biome-layout.md. */
	public static final float CAVE_CONTINENTALNESS_SHIFT = 0.25F;

	private FiniteNoiseSettings() {
	}

	public static NoiseGeneratorSettings apply(NoiseGeneratorSettings vanilla, LayoutProvider layouts, int worldgenVersion) {
		NoiseRouter router = vanilla.noiseRouter();
		DensityFunction continents = router.continents();
		VanillaTerrain terrain = new VanillaTerrain(Map.of(
				ClimateParameter.TEMPERATURE, router.temperature(),
				ClimateParameter.HUMIDITY, router.vegetation(),
				ClimateParameter.CONTINENTALNESS, withLandBias(continents),
				ClimateParameter.EROSION, router.erosion(),
				ClimateParameter.WEIRDNESS, router.ridges()),
				OffsetProbe.of(router.finalDensity()));
		Climates climates = new Climates(layouts, terrain);
		// The rule for the whole router: the island's profile, plus the land rise for height and factor (added below).
		ReplaceReferences rule = ReplaceReferences.of(climates.continentalness(Role.PROFILE), climates.erosion(Role.PROFILE),
				climates.weirdness(Role.PROFILE));
		// Height and factor at the shoreline and inland, for the land rise; the shore keeps the profile's erosion.
		ReplaceReferences shore = ReplaceReferences.of(climates.continentalness(Role.SHORE), rule::rewrite, rule::rewrite);
		ReplaceReferences inland = ReplaceReferences.of(climates.continentalness(Role.INLAND), climates.erosion(Role.INLAND), rule::rewrite);
		DensityFunction rise = climates.ofColumn(Role.RISE);
		RiseBlend blend = riseBlend(rise, rule, shore, inland);
		boolean waterlineGap = worldgenVersion >= WaterlineGap.SINCE_WORLDGEN_VERSION;
		boolean seaFloor = worldgenVersion >= FactorFloors.SEA_SINCE_WORLDGEN_VERSION;
		DensityFunction windswept = worldgenVersion >= WindsweptBiomes.SINCE_WORLDGEN_VERSION ? climates.ofColumn(Role.WINDSWEPT) : null;
		rule.replace(DensityKeys.OFFSET, original -> {
			DensityFunction blended = blend.of(original, UnaryOperator.identity());
			return waterlineGap ? WaterlineGap.apply(blended, rule.rewrite(router.erosion())) : blended;
		});
		// The shore's factor gets its floor before the blend: the profile's continentalness leaves the floor early in the rise.
		DensityFunction shoreContinents = shore.rewrite(continents);
		rule.replace(DensityKeys.FACTOR, original -> {
			DensityFunction blended = blend.of(original, factor -> FactorFloors.coast(factor, shoreContinents));
			DensityFunction erosion = rule.rewrite(router.erosion());
			DensityFunction withPeakFloor = windswept == null ? FactorFloors.peaks(blended, erosion) : FactorFloors.peaks(blended, erosion, windswept);
			DensityFunction withCoastFloor = FactorFloors.coast(withPeakFloor, rule.rewrite(continents));
			return seaFloor ? FactorFloors.sea(withCoastFloor, rule.rewrite(continents)) : withCoastFloor;
		});
		// Temperature and humidity feed the biome lookup with hard cell borders; vanilla's terrain does not read them.
		return DensityCompat.withRewrittenFunctions(vanilla, rule::rewrite,
				temperature -> new ClimateFunction(temperature, ClimateParameter.TEMPERATURE, layouts, terrain),
				vegetation -> new ClimateFunction(vegetation, ClimateParameter.HUMIDITY, layouts, terrain),
				finalDensity -> CaveRoof.apply(finalDensity, router.depth()),
				exclusion -> DensityCompat.withDryCaveSpots(exclusion, layouts, terrain));
	}

	/** Over the land rise between its shoreline and inland values; elsewhere as the rule for the whole router has it. */
	private static RiseBlend riseBlend(DensityFunction rise, ReplaceReferences rule, ReplaceReferences shore, ReplaceReferences inland) {
		return (original, atShore) -> {
			DensityFunction body = body(original);
			DensityFunction atShoreline = atShore.apply(shore.rewrite(body));
			DensityFunction atInland = inland.rewrite(body);
			DensityFunction overRise = DensityFunctions.lerp(rise, atShoreline, atInland);
			return DensityCompat.cachePerColumn(DensityFunctions.rangeChoice(rise, 0.0F, 1.0F, overRise, rule.rewrite(body)));
		};
	}

	/**
	 * Climate parameters whose vanilla functions the final density does not reach, so that the island and the biome layout
	 * miss them; for example when a mod replaced the terrain.
	 */
	public static Set<ClimateParameter> unreplacedClimate(NoiseGeneratorSettings vanilla) {
		Set<ResourceKey<DensityFunction>> reached = reachedFunctions(vanilla);
		Map<ClimateParameter, Set<ResourceKey<DensityFunction>>> replaced = Map.of(ClimateParameter.CONTINENTALNESS, DensityKeys.CONTINENTS,
				ClimateParameter.EROSION, DensityKeys.EROSION, ClimateParameter.WEIRDNESS, Set.of(DensityKeys.RIDGES));
		return replaced.entrySet().stream()
				.filter(entry -> Collections.disjoint(entry.getValue(), reached))
				.map(Map.Entry::getKey)
				.collect(Collectors.toCollection(TreeSet::new));
	}

	/**
	 * The other vanilla functions the island looks for by name (land rise, surface probe, cave roof) that the final density
	 * does not reach; a function renamed by a Minecraft update would be skipped without an error.
	 */
	public static List<String> missingTerrainFunctions(NoiseGeneratorSettings vanilla) {
		Set<ResourceKey<DensityFunction>> reached = reachedFunctions(vanilla);
		return Stream.of(DensityKeys.OFFSET, DensityKeys.FACTOR, DensityKeys.JAGGEDNESS, DensityKeys.SLOPED_CHEESE, Set.of(DensityKeys.ENTRANCES))
				.filter(keys -> Collections.disjoint(keys, reached))
				.map(keys -> keys.stream().map(key -> key.identifier().toString()).sorted().findFirst().orElseThrow())
				.toList();
	}

	private static Set<ResourceKey<DensityFunction>> reachedFunctions(NoiseGeneratorSettings vanilla) {
		Set<ResourceKey<DensityFunction>> reached = new HashSet<>();
		DensityCompat.rewriteReferences(vanilla.noiseRouter().finalDensity(), reference -> {
			reference.function().unwrapKey().ifPresent(reached::add);
			return null;
		});
		return reached;
	}

	private static DensityFunction withLandBias(DensityFunction continentalness) {
		return DensityFunctions.add(continentalness, DensityFunctions.constant(LAND_BIAS));
	}

	/** The island's climate functions; each is shared by all users of the reference it replaces, one value per column. */
	private record Climates(LayoutProvider layouts, VanillaTerrain terrain) {
		DensityFunction of(DensityFunction input, ClimateParameter parameter, Role role) {
			return DensityCompat.cachePerColumn(new ClimateFunction(input, parameter, role, layouts, terrain));
		}

		/** A role that ignores its input: reads no vanilla noise, which it would sample again at the window, past vanilla's caches. */
		DensityFunction ofColumn(Role role) {
			return of(DensityFunctions.zero(), ClimateParameter.CONTINENTALNESS, role);
		}

		Replacement continentalness(Role role) {
			return original -> of(withLandBias(original), ClimateParameter.CONTINENTALNESS, role);
		}

		Replacement erosion(Role role) {
			return original -> of(original, ClimateParameter.EROSION, role);
		}

		Replacement weirdness(Role role) {
			return original -> of(original, ClimateParameter.WEIRDNESS, role);
		}
	}

	/** The function behind a registry reference. */
	private static DensityFunction body(DensityFunctions.HolderHolder reference) {
		return reference.function().value();
	}

	/**
	 * Vanilla functions reach the climate functions through registry references, so matching the reference catches every
	 * use, including nested ones. Each replacement is created once and reused, so all users share one cache.
	 */
	private static final class ReplaceReferences {
		private final Map<ResourceKey<DensityFunction>, Replacement> replacements = new HashMap<>();
		private final Map<ResourceKey<DensityFunction>, DensityFunction> created = new HashMap<>();

		/** Replaces the references to continentalness, erosion and weirdness. */
		static ReplaceReferences of(Replacement continentalness, Replacement erosion, Replacement weirdness) {
			ReplaceReferences rule = new ReplaceReferences();
			rule.replace(DensityKeys.CONTINENTS, continentalness);
			rule.replace(DensityKeys.EROSION, erosion);
			rule.replace(Set.of(DensityKeys.RIDGES), weirdness);
			return rule;
		}

		void replace(Set<ResourceKey<DensityFunction>> keys, Replacement replacement) {
			keys.forEach(key -> replacements.put(key, replacement));
		}

		DensityFunction rewrite(DensityFunction function) {
			return DensityCompat.rewriteReferences(function, this::replacement);
		}

		private @Nullable DensityFunction replacement(DensityFunctions.HolderHolder reference) {
			Optional<ResourceKey<DensityFunction>> key = reference.function().unwrapKey().filter(replacements::containsKey);
			if (key.isEmpty()) {
				return null;
			}
			// Not computeIfAbsent: a replacement may rewrite its own children with this rule.
			DensityFunction replacement = created.get(key.get());
			if (replacement == null) {
				replacement = DensityCompat.replacedReference(replacements.get(key.get()).create(reference));
				created.put(key.get(), replacement);
			}
			return replacement;
		}
	}

	/**
	 * The terrain's height or factor blended over the land rise between its values at the shoreline and inland, instead of
	 * following the profile's continentalness, so coastal mountains do not break off as walls. Details: docs/agents/island-shape.md.
	 */
	@FunctionalInterface
	private interface RiseBlend {
		DensityFunction of(DensityFunctions.HolderHolder original, UnaryOperator<DensityFunction> atShore);
	}

	@FunctionalInterface
	private interface Replacement {
		DensityFunction create(DensityFunctions.HolderHolder original);
	}
}
