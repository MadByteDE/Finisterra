package de.madbyte.finisterra.worldgen.density;

import net.minecraft.world.level.levelgen.densityfunction.DensityFunction;
import net.minecraft.world.level.levelgen.densityfunction.DensityFunctions;

/**
 * Keeps the terrain factor at the coast from getting so small that the 3D noise builds floating rocks and needles:
 * {@code max(factor, floor)} at low continentalness. Terrain only. Details: docs/agents/island-shape.md.
 */
public final class CoastalFactorFloor {
	private static final float MIN_FACTOR = 3.0F;
	/** Vanilla's near-inland range ends at 0.03; the factor rises behind it. */
	private static final float FULL_BELOW = 0.03F;
	private static final float NONE_ABOVE = 0.08F;

	private CoastalFactorFloor() {
	}

	public static DensityFunction apply(DensityFunction factor, DensityFunction continentalness) {
		float scale = 1.0F / (FULL_BELOW - NONE_ABOVE);
		DensityFunction share = DensityFunctions.add(DensityFunctions.constant(-NONE_ABOVE * scale),
				DensityFunctions.mul(DensityFunctions.constant(scale), continentalness)).clamp(0.0F, 1.0F);
		return DensityFunctions.max(factor, DensityFunctions.mul(DensityFunctions.constant(MIN_FACTOR), share));
	}
}
