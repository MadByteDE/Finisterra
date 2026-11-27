package de.madbyte.finisterra.worldgen;

import de.madbyte.finisterra.VersionCompat;
import de.madbyte.finisterra.worldgen.biome.ClimateParameter;
import de.madbyte.finisterra.worldgen.biome.LayoutProvider;
import de.madbyte.finisterra.worldgen.density.ClimateFunction;
import de.madbyte.finisterra.worldgen.density.ClimateTransform.Role;
import de.madbyte.finisterra.worldgen.density.CoastalFactorFloor;
import de.madbyte.finisterra.worldgen.density.DensityKeys;
import de.madbyte.finisterra.worldgen.density.OffsetProbe;
import de.madbyte.finisterra.worldgen.density.PeakFactorFloor;
import de.madbyte.finisterra.worldgen.density.VanillaTerrain;

import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.UnaryOperator;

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
	/**
	 * Raises the continentalness ranges of cave biomes against the land bias, so dripstone caves (vanilla: 0.8 and up) do
	 * not fill the cave layer. Less than the bias: vanilla's cave shares below land only count land, while the island maps
	 * vanilla's whole range, ocean values included, onto land.
	 */
	public static final float CAVE_CONTINENTALNESS_SHIFT = 0.25F;

	private FiniteNoiseSettings() {
	}

	public static NoiseGeneratorSettings apply(NoiseGeneratorSettings vanilla, LayoutProvider layouts) {
		NoiseRouter router = vanilla.noiseRouter();
		DensityFunction continents = router.continents();
		VanillaTerrain terrain = new VanillaTerrain(Map.of(
				ClimateParameter.TEMPERATURE, router.temperature(),
				ClimateParameter.HUMIDITY, router.vegetation(),
				ClimateParameter.CONTINENTALNESS, withLandBias(continents),
				ClimateParameter.EROSION, router.erosion(),
				ClimateParameter.WEIRDNESS, router.ridges()),
				OffsetProbe.of(router.finalDensity()));
		ReplaceReferences rule = new ReplaceReferences();
		rule.replace(DensityKeys.CONTINENTS, original -> climate(withLandBias(original), ClimateParameter.CONTINENTALNESS, Role.PROFILE, layouts, terrain));
		rule.replace(DensityKeys.EROSION, original -> climate(original, ClimateParameter.EROSION, Role.PROFILE, layouts, terrain));
		rule.replace(Set.of(DensityKeys.RIDGES), original -> climate(original, ClimateParameter.WEIRDNESS, Role.PROFILE, layouts, terrain));
		// Height and factor at the shoreline and inland, for the land rise; the shore keeps the profile's erosion.
		ReplaceReferences shore = new ReplaceReferences();
		shore.replace(DensityKeys.CONTINENTS, original -> climate(withLandBias(original), ClimateParameter.CONTINENTALNESS, Role.SHORE, layouts, terrain));
		shore.replace(DensityKeys.EROSION, rule::rewrite);
		shore.replace(Set.of(DensityKeys.RIDGES), rule::rewrite);
		ReplaceReferences inland = new ReplaceReferences();
		inland.replace(DensityKeys.CONTINENTS, original -> climate(withLandBias(original), ClimateParameter.CONTINENTALNESS, Role.INLAND, layouts, terrain));
		inland.replace(DensityKeys.EROSION, original -> climate(original, ClimateParameter.EROSION, Role.INLAND, layouts, terrain));
		inland.replace(Set.of(DensityKeys.RIDGES), rule::rewrite);
		DensityFunction rise = climate(withLandBias(continents), ClimateParameter.CONTINENTALNESS, Role.RISE, layouts, terrain);
		RiseBlend blend = (original, atShore) -> VersionCompat.cachePerColumn(DensityFunctions.rangeChoice(rise, 0.0F, 1.0F,
				DensityFunctions.lerp(rise, atShore.apply(shore.rewrite(body(original))), inland.rewrite(body(original))), rule.rewrite(body(original))));
		rule.replace(DensityKeys.OFFSET, original -> blend.of(original, UnaryOperator.identity()));
		// The shore's factor gets its floor before the blend: the profile's continentalness leaves the floor early in the rise.
		DensityFunction shoreContinents = shore.rewrite(continents);
		rule.replace(DensityKeys.FACTOR, original -> CoastalFactorFloor.apply(PeakFactorFloor.apply(
				blend.of(original, factor -> CoastalFactorFloor.apply(factor, shoreContinents)), rule.rewrite(router.erosion())), rule.rewrite(continents)));
		// Temperature and humidity feed the biome lookup with hard cell borders; vanilla's terrain does not read them.
		return VersionCompat.withRewrittenFunctions(vanilla, rule::rewrite,
				temperature -> new ClimateFunction(temperature, ClimateParameter.TEMPERATURE, layouts, terrain),
				vegetation -> new ClimateFunction(vegetation, ClimateParameter.HUMIDITY, layouts, terrain),
				// CaveRoof is off until the user has checked it in game at the end of the rebuild; turned on by
				// finalDensity -> CaveRoof.apply(finalDensity, router.depth()).
				UnaryOperator.identity(),
				exclusion -> VersionCompat.withDryCaveSpots(exclusion, layouts, terrain));
	}

	/**
	 * Climate parameters whose vanilla functions the final density does not reach, so that the island and the biome layout
	 * miss them; for example when a mod replaced the terrain.
	 */
	public static Set<ClimateParameter> unreplacedClimate(NoiseGeneratorSettings vanilla) {
		Set<ResourceKey<DensityFunction>> reached = new HashSet<>();
		VersionCompat.rewriteReferences(vanilla.noiseRouter().finalDensity(), reference -> {
			reference.function().unwrapKey().ifPresent(reached::add);
			return null;
		});
		Map<ClimateParameter, Set<ResourceKey<DensityFunction>>> replaced = Map.of(ClimateParameter.CONTINENTALNESS, DensityKeys.CONTINENTS,
				ClimateParameter.EROSION, DensityKeys.EROSION, ClimateParameter.WEIRDNESS, Set.of(DensityKeys.RIDGES));
		Set<ClimateParameter> missing = EnumSet.noneOf(ClimateParameter.class);
		replaced.forEach((parameter, keys) -> {
			if (keys.stream().noneMatch(reached::contains)) {
				missing.add(parameter);
			}
		});
		return missing;
	}

	private static DensityFunction withLandBias(DensityFunction continentalness) {
		return DensityFunctions.add(continentalness, DensityFunctions.constant(LAND_BIAS));
	}

	/** Shared by all users of the reference, one value per column. */
	private static DensityFunction climate(DensityFunction input, ClimateParameter parameter, Role role, LayoutProvider layouts,
			VanillaTerrain terrain) {
		return VersionCompat.cachePerColumn(new ClimateFunction(input, parameter, role, layouts, terrain));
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

		void replace(Set<ResourceKey<DensityFunction>> keys, Replacement replacement) {
			keys.forEach(key -> replacements.put(key, replacement));
		}

		DensityFunction rewrite(DensityFunction function) {
			return VersionCompat.rewriteReferences(function, this::replacement);
		}

		private @Nullable DensityFunction replacement(DensityFunctions.HolderHolder reference) {
			Optional<ResourceKey<DensityFunction>> key = reference.function().unwrapKey().filter(replacements::containsKey);
			if (key.isEmpty()) {
				return null;
			}
			// Not computeIfAbsent: a replacement may rewrite its own children with this rule.
			DensityFunction replacement = created.get(key.get());
			if (replacement == null) {
				replacement = replacements.get(key.get()).create(reference);
				created.put(key.get(), replacement);
			}
			return replacement;
		}
	}

	/**
	 * The terrain's height or factor blended over the land rise between its values at the shoreline and inland, instead of
	 * following the profile's continentalness: the rise is short, and vanilla's height jumps at low erosion within a narrow
	 * band of continentalness, so a coastal mountain broke off as a wall above a flat strip.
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
