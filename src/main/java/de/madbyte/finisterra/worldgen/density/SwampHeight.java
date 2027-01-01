package de.madbyte.finisterra.worldgen.density;

import net.minecraft.world.level.levelgen.densityfunction.DensityFunction;
import net.minecraft.world.level.levelgen.densityfunction.DensityFunctions;

/**
 * Keeps swamps at vanilla's height: the land bias moves them far inland, where vanilla's offset lies up to 5 blocks higher and has hills
 * between them. Details: docs/agents/island-shape.md.
 */
public final class SwampHeight {
	/** From this {@code worldgen_version} on. */
	public static final int SINCE_WORLDGEN_VERSION = 5;
	/** Vanilla's offset raises swamps from here on. */
	private static final float MAX_CONTINENTALNESS = 0.25F;

	private SwampHeight() {
	}

	/** {@code offset} with its references to the climate not replaced yet. */
	public static DensityFunction apply(DensityFunction offset, DensityFunction erosion) {
		DensityFunction inSwamps = FactorFloors.ramp(erosion, WaterlineGap.SWAMP_FADE_EROSION, WaterlineGap.SWAMP_EROSION).clamp(0.0F, 1.0F);
		return DensityCompat.rewriteReferences(offset, reference -> DensityKeys.isOneOf(reference, DensityKeys.CONTINENTS)
				? limited(reference, inSwamps) : DensityCompat.keepRegistryReference(reference));
	}

	private static DensityFunction limited(DensityFunction continentalness, DensityFunction share) {
		DensityFunction aboveLimit = DensityFunctions.max(DensityFunctions.constant(0.0F),
				DensityFunctions.add(continentalness, DensityFunctions.constant(-MAX_CONTINENTALNESS)));
		return DensityFunctions.add(continentalness, DensityFunctions.mul(DensityFunctions.constant(-1.0F), DensityFunctions.mul(share, aboveLimit)));
	}
}
