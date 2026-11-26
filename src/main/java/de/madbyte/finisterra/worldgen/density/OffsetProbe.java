package de.madbyte.finisterra.worldgen.density;

import de.madbyte.finisterra.VersionCompat;
import de.madbyte.finisterra.worldgen.biome.ClimateParameter;
import de.madbyte.finisterra.worldgen.biome.SurfaceHeight;

import java.util.Optional;
import java.util.Set;

import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.levelgen.densityfunction.DensityFunction;
import net.minecraft.world.level.levelgen.densityfunction.DensityFunctions;

import org.jspecify.annotations.Nullable;

/**
 * The surface height of the terrain from vanilla's offset plus its jaggedness, the surface at jagged peaks (surface y ≈
 * 128 · (offset + jaggedness) + 128), with {@link ProbeInput}s in place of the climate functions.
 */
public final class OffsetProbe {
	private static final float SEA_SURFACE = 63.0F;

	/** A compiled probe function, sampled at a block of the probe inputs. */
	@FunctionalInterface
	public interface BlockSampler {
		float sample(int blockX, int blockZ);
	}

	private OffsetProbe() {
	}

	/** The probe function of the terrain the final density builds; zero if it has no vanilla offset. */
	public static DensityFunction of(DensityFunction finalDensity) {
		DensityFunction offset = find(finalDensity, DensityKeys.OFFSET);
		if (offset == null) {
			return DensityFunctions.zero();
		}
		DensityFunction jaggedness = find(finalDensity, DensityKeys.JAGGEDNESS);
		DensityFunction surface = jaggedness == null ? offset : DensityFunctions.add(offset, jaggedness);
		return VersionCompat.rewriteReferences(surface, OffsetProbe::input);
	}

	public static SurfaceHeight height(BlockSampler probe) {
		return (continentalness, erosion, weirdness) -> 128.0F * probe.sample(ProbeInput.blockX(continentalness),
				ProbeInput.blockZ(erosion, weirdness)) + 128.0F - SEA_SURFACE;
	}

	private static @Nullable DensityFunction input(DensityFunctions.HolderHolder reference) {
		Optional<ResourceKey<DensityFunction>> key = reference.function().unwrapKey();
		if (key.isEmpty()) {
			return null;
		}
		if (DensityKeys.CONTINENTS.contains(key.get())) {
			return new ProbeInput(ClimateParameter.CONTINENTALNESS);
		}
		if (DensityKeys.EROSION.contains(key.get())) {
			return new ProbeInput(ClimateParameter.EROSION);
		}
		return key.get().equals(DensityKeys.RIDGES) ? new ProbeInput(ClimateParameter.WEIRDNESS) : null;
	}

	/** The first reference with one of the keys; the search does not look inside it or any later reference. */
	private static @Nullable DensityFunction find(DensityFunction function, Set<ResourceKey<DensityFunction>> keys) {
		DensityFunction[] found = new DensityFunction[1];
		VersionCompat.rewriteReferences(function, reference -> {
			if (found[0] == null && reference.function().unwrapKey().filter(keys::contains).isPresent()) {
				found[0] = reference;
			}
			return found[0] != null ? reference : null;
		});
		return found[0];
	}
}
