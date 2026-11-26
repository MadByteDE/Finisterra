package de.madbyte.finisterra.worldgen;

import de.madbyte.finisterra.VersionCompat;
import de.madbyte.finisterra.worldgen.density.CoastalFactorFloor;
import de.madbyte.finisterra.worldgen.density.DensityKeys;
import de.madbyte.finisterra.worldgen.density.IslandFunction;
import de.madbyte.finisterra.worldgen.density.IslandTransform;
import de.madbyte.finisterra.worldgen.island.IslandProvider;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.densityfunction.DensityFunction;
import net.minecraft.world.level.levelgen.densityfunction.DensityFunctions;

import org.jspecify.annotations.Nullable;

/**
 * Derives the noise settings of a finite world from the vanilla ones: every reference to the climate functions is
 * replaced, so terrain, aquifers and biomes all see the island.
 */
public final class FiniteNoiseSettings {
	/** Shifts continentalness towards land, so that the island is mostly land. */
	private static final float LAND_BIAS = 0.4F;

	private FiniteNoiseSettings() {
	}

	public static NoiseGeneratorSettings apply(NoiseGeneratorSettings vanilla, IslandProvider island) {
		ReplaceReferences rule = new ReplaceReferences();
		rule.replace(DensityKeys.CONTINENTS, original -> VersionCompat.cachePerColumn(new IslandFunction(
				DensityFunctions.add(original, DensityFunctions.constant(LAND_BIAS)), island, IslandTransform.CONTINENTALNESS)));
		rule.replace(DensityKeys.EROSION, original -> VersionCompat.cachePerColumn(new IslandFunction(original, island, IslandTransform.EROSION)));
		DensityFunction continents = vanilla.noiseRouter().continents();
		rule.replace(DensityKeys.FACTOR, original -> CoastalFactorFloor.apply(rule.rewrite(body(original)), rule.rewrite(continents)));
		return VersionCompat.withRewrittenFunctions(vanilla, rule::rewrite);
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

	@FunctionalInterface
	private interface Replacement {
		DensityFunction create(DensityFunctions.HolderHolder original);
	}
}
