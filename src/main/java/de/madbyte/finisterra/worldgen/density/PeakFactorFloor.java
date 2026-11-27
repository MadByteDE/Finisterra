package de.madbyte.finisterra.worldgen.density;

import net.minecraft.world.level.levelgen.densityfunction.DensityFunction;
import net.minecraft.world.level.levelgen.densityfunction.DensityFunctions;

/**
 * Keeps the terrain factor on gentle peaks from getting so small that the 3D noise tears them into pillars and overhangs:
 * between erosion 0.05 and 0.4 vanilla drops the factor to 1.56 where peaks and valleys exceed 0.7, which the island's
 * normalized weirdness reaches over larger areas. The factor becomes {@code max(factor, floor)}, the floor
 * {@link #MIN_FACTOR} across that band, faded in from {@link #NONE_BELOW} and out by {@link #NONE_ABOVE}. Terrain only.
 */
public final class PeakFactorFloor {
	private static final float MIN_FACTOR = 4.5F;
	private static final float NONE_BELOW = 0.03F;
	private static final float FULL_FROM = 0.05F;
	private static final float FULL_TO = 0.4F;
	private static final float NONE_ABOVE = 0.45F;

	private PeakFactorFloor() {
	}

	public static DensityFunction apply(DensityFunction factor, DensityFunction erosion) {
		DensityFunction share = DensityFunctions.min(ramp(erosion, NONE_BELOW, FULL_FROM), ramp(erosion, NONE_ABOVE, FULL_TO)).clamp(0.0F, 1.0F);
		return DensityFunctions.max(factor, DensityFunctions.mul(DensityFunctions.constant(MIN_FACTOR), share));
	}

	/** 0 at {@code zero}, 1 at {@code one}, linear beyond both. */
	private static DensityFunction ramp(DensityFunction erosion, float zero, float one) {
		float scale = 1.0F / (one - zero);
		return DensityFunctions.add(DensityFunctions.constant(-zero * scale), DensityFunctions.mul(DensityFunctions.constant(scale), erosion));
	}
}
