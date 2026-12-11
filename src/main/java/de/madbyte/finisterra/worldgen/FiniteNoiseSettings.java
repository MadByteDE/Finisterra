package de.madbyte.finisterra.worldgen;

import de.madbyte.finisterra.VersionCompat;
import de.madbyte.finisterra.config.CoastalCliffs;
import de.madbyte.finisterra.worldgen.biome.ClimateParameter;
import de.madbyte.finisterra.worldgen.biome.LayoutProvider;
import de.madbyte.finisterra.worldgen.density.ClimateFunction;
import de.madbyte.finisterra.worldgen.density.ClimateTransform.Role;
import de.madbyte.finisterra.worldgen.density.CaveRoof;
import de.madbyte.finisterra.worldgen.density.CliffStretches;
import de.madbyte.finisterra.worldgen.density.FactorFloors;
import de.madbyte.finisterra.worldgen.density.DensityKeys;
import de.madbyte.finisterra.worldgen.density.OffsetProbe;
import de.madbyte.finisterra.worldgen.density.VanillaTerrain;
import de.madbyte.finisterra.worldgen.density.WaterlineGap;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.UnaryOperator;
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
	/**
	 * Raises the continentalness ranges of cave biomes against the land bias, so dripstone caves (vanilla: 0.8 and up) do
	 * not fill the cave layer. Less than the bias: vanilla's cave shares below land only count land, while the island maps
	 * vanilla's whole range, ocean values included, onto land.
	 */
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
		CoastalCliffs cliffs = layouts.geometry().coastalCliffs();
		@Nullable DensityFunction cliff = null;
		@Nullable DensityFunction cliffBound = null;
		if (cliffs != CoastalCliffs.OFF) {
			DensityFunction noise = climates.ofColumn(Role.CLIFF);
			DensityFunction share = CliffStretches.share(noise, cliffs.threshold(),
					offsetReference(router).map(offset -> inland.rewrite(body(offset))), rise);
			// Along cliff stretches the face juts out and recedes, and the coastal lowland gives way to the erosion without the coast.
			DensityFunction detail = climates.ofColumn(Role.CLIFF_DETAIL);
			DensityFunction jitter = CliffStretches.jitter(share, detail, rise);
			cliffBound = climates.ofColumn(Role.CLIFF_OFFSET);
			// Behind the wall the land's own continentalness, so the plateau gets the biomes of the land instead of a shore.
			DensityFunction land = DensityFunctions.mul(share, CliffStretches.behindWall(cliffBound));
			Replacement profileContinentalness = climates.continentalness(Role.PROFILE);
			Replacement inlandContinentalness = climates.continentalness(Role.INLAND);
			Replacement profileErosion = climates.erosion(Role.PROFILE);
			Replacement inlandErosion = climates.erosion(Role.INLAND);
			rule.replace(DensityKeys.CONTINENTS, original -> DensityFunctions.lerp(land,
					DensityFunctions.add(profileContinentalness.create(original), jitter), inlandContinentalness.create(original)));
			rule.replace(DensityKeys.EROSION, original -> DensityFunctions.lerp(share, profileErosion.create(original), inlandErosion.create(original)));
			cliff = share;
		}
		RiseBlend blend = riseBlend(rise, cliff, cliffBound, rule, shore, inland);
		RiseBlend factorBlend = riseBlend(rise, cliff, null, rule, shore, inland);
		boolean waterlineGap = worldgenVersion >= WaterlineGap.SINCE_WORLDGEN_VERSION;
		rule.replace(DensityKeys.OFFSET, original -> {
			DensityFunction blended = blend.of(original, UnaryOperator.identity());
			return waterlineGap ? WaterlineGap.apply(blended, rule.rewrite(router.erosion())) : blended;
		});
		// The shore's factor gets its floor before the blend: the profile's continentalness leaves the floor early in the rise.
		DensityFunction shoreContinents = shore.rewrite(continents);
		rule.replace(DensityKeys.FACTOR, original -> {
			DensityFunction blended = factorBlend.of(original, factor -> FactorFloors.coast(factor, shoreContinents));
			DensityFunction withPeakFloor = FactorFloors.peaks(blended, rule.rewrite(router.erosion()));
			return FactorFloors.coast(withPeakFloor, rule.rewrite(continents));
		});
		// Temperature and humidity feed the biome lookup with hard cell borders; vanilla's terrain does not read them.
		return VersionCompat.withRewrittenFunctions(vanilla, rule::rewrite,
				temperature -> new ClimateFunction(temperature, ClimateParameter.TEMPERATURE, layouts, terrain),
				vegetation -> new ClimateFunction(vegetation, ClimateParameter.HUMIDITY, layouts, terrain),
				finalDensity -> CaveRoof.apply(finalDensity, router.depth()),
				exclusion -> VersionCompat.withDryCaveSpots(exclusion, layouts, terrain));
	}

	/** The reference to vanilla's offset that the router's depth reaches (surface y ≈ 128 · offset + 128). */
	private static Optional<DensityFunctions.HolderHolder> offsetReference(NoiseRouter router) {
		List<DensityFunctions.HolderHolder> found = new ArrayList<>();
		VersionCompat.rewriteReferences(router.depth(), reference -> {
			reference.function().unwrapKey().filter(DensityKeys.OFFSET::contains).ifPresent(key -> found.add(reference));
			return null;
		});
		return found.stream().findFirst();
	}

	/** Over the land rise between its shoreline and inland values; elsewhere as the rule for the whole router has it. */
	private static RiseBlend riseBlend(DensityFunction rise, @Nullable DensityFunction cliff, @Nullable DensityFunction cliffBound,
			ReplaceReferences rule, ReplaceReferences shore, ReplaceReferences inland) {
		return (original, atShore) -> {
			DensityFunction body = body(original);
			DensityFunction atShoreline = atShore.apply(shore.rewrite(body));
			DensityFunction atInland = inland.rewrite(body);
			DensityFunction profile = rule.rewrite(body);
			DensityFunction smoothed = DensityFunctions.lerp(rise, atShoreline, atInland);
			// Along cliff stretches a wall: the land keeps its own height up to the shore, then drops to the sea floor.
			DensityFunction steep = cliffBound == null ? profile : CliffStretches.wall(cliffBound, profile, atInland);
			DensityFunction overRise = cliff == null ? smoothed : DensityFunctions.lerp(cliff, smoothed, steep);
			DensityFunction blended = DensityFunctions.rangeChoice(rise, 0.0F, 1.0F, overRise, profile);
			if (cliff == null || cliffBound == null) {
				return VersionCompat.cachePerColumn(blended);
			}
			// Seawards (rise -1) too: the wall line moves past the shoreline, and the mountain's foot would stand in front of it.
			DensityFunction seaward = DensityFunctions.lerp(cliff, profile, steep);
			return VersionCompat.cachePerColumn(DensityFunctions.rangeChoice(rise, -1.0F, 0.0F, seaward, blended));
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
		Set<ClimateParameter> missing = EnumSet.noneOf(ClimateParameter.class);
		replaced.forEach((parameter, keys) -> {
			if (keys.stream().noneMatch(reached::contains)) {
				missing.add(parameter);
			}
		});
		return missing;
	}

	/**
	 * The other vanilla functions the island looks for by name (land rise, surface probe, cave roof) that the final density
	 * does not reach; a function renamed by a Minecraft update would be skipped without an error.
	 */
	public static List<String> missingTerrainFunctions(NoiseGeneratorSettings vanilla) {
		Set<ResourceKey<DensityFunction>> reached = reachedFunctions(vanilla);
		return Stream.of(DensityKeys.OFFSET, DensityKeys.FACTOR, DensityKeys.JAGGEDNESS, DensityKeys.SLOPED_CHEESE, Set.of(DensityKeys.ENTRANCES))
				.filter(keys -> keys.stream().noneMatch(reached::contains))
				.map(keys -> keys.stream().map(key -> key.identifier().toString()).sorted().findFirst().orElseThrow())
				.toList();
	}

	private static Set<ResourceKey<DensityFunction>> reachedFunctions(NoiseGeneratorSettings vanilla) {
		Set<ResourceKey<DensityFunction>> reached = new HashSet<>();
		VersionCompat.rewriteReferences(vanilla.noiseRouter().finalDensity(), reference -> {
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
			return VersionCompat.cachePerColumn(new ClimateFunction(input, parameter, role, layouts, terrain));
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
				replacement = VersionCompat.replacedReference(replacements.get(key.get()).create(reference));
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
