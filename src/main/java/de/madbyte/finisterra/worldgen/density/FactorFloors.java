package de.madbyte.finisterra.worldgen.density;

import net.minecraft.world.level.levelgen.densityfunction.DensityFunction;
import net.minecraft.world.level.levelgen.densityfunction.DensityFunctions;

/**
 * Lower bounds of the terrain factor, where vanilla's small factor lets the 3D noise build floating rocks and needles or tear the land
 * into pillars. Details: docs/agents/island-shape.md.
 */
public final class FactorFloors {
	public static final int SEA_SINCE_WORLDGEN_VERSION = 1;
	private static final float COAST_MIN_FACTOR = 3.0F;
	private static final float COAST_FULL_BELOW = 0.03F;
	private static final float COAST_NONE_ABOVE = 0.08F;
	private static final float PEAK_MIN_FACTOR = 4.5F;
	private static final float PEAK_NONE_BELOW = 0.03F;
	private static final float PEAK_FULL_FROM = 0.05F;
	private static final float PEAK_FULL_TO = 0.55F;
	private static final float PEAK_NONE_ABOVE = 0.6F;
	/** The peak floor inside a windswept cell, about 1.5 times vanilla's 1.37: two thirds of vanilla's ruggedness. */
	private static final float WINDSWEPT_MIN_FACTOR = 2.0F;
	private static final float SEA_MIN_FACTOR = 8.0F;
	/** Seawards of the shore's shallows, faded out before the mushroom islets' climb from -1.02 to -1.1. */
	private static final float SEA_NONE_ABOVE = -0.17F;
	private static final float SEA_FULL_FROM = -0.20F;
	private static final float SEA_FULL_TO = -0.85F;
	private static final float SEA_NONE_BELOW = -0.95F;
	/** With the gentle shore, from the shoreline on: 8 still left plates 4 to 8 blocks high on the sea floor. */
	private static final float SMOOTH_SEA_MIN_FACTOR = 32.0F;
	private static final float SMOOTH_SEA_NONE_ABOVE = -0.16F;
	private static final float SMOOTH_SEA_FULL_FROM = -0.185F;

	private FactorFloors() {
	}

	/** Vanilla uses 0.6 in erosion band 5 with positive weirdness, which the island's whole coast runs through. */
	public static DensityFunction coast(DensityFunction factor, DensityFunction continentalness) {
		return floor(factor, COAST_MIN_FACTOR, ramp(continentalness, COAST_NONE_ABOVE, COAST_FULL_BELOW).clamp(0.0F, 1.0F));
	}

	/** Where vanilla drops the factor, peaks and valleys reach far and steps cut hills off as walls. */
	public static DensityFunction peaks(DensityFunction factor, DensityFunction erosion) {
		return floor(factor, PEAK_MIN_FACTOR, peakShare(erosion));
	}

	/** Lowered inside windswept cells ({@code windswept} 0 to 1). */
	public static DensityFunction peaks(DensityFunction factor, DensityFunction erosion, DensityFunction windswept) {
		DensityFunction lowering = DensityFunctions.mul(DensityFunctions.constant(WINDSWEPT_MIN_FACTOR - PEAK_MIN_FACTOR), windswept);
		DensityFunction minFactor = DensityFunctions.add(DensityFunctions.constant(PEAK_MIN_FACTOR), lowering);
		return DensityFunctions.max(factor, DensityFunctions.mul(minFactor, peakShare(erosion)));
	}

	private static DensityFunction peakShare(DensityFunction erosion) {
		DensityFunction share = DensityFunctions.min(ramp(erosion, PEAK_NONE_BELOW, PEAK_FULL_FROM), ramp(erosion, PEAK_NONE_ABOVE, PEAK_FULL_TO));
		return share.clamp(0.0F, 1.0F);
	}

	/** Vanilla's factor of 3.95 lets the 3D noise raise the shelf into steep plates up to the water line. */
	public static DensityFunction sea(DensityFunction factor, DensityFunction continentalness, boolean smooth) {
		DensityFunction offShore = smooth
				? ramp(continentalness, SMOOTH_SEA_NONE_ABOVE, SMOOTH_SEA_FULL_FROM)
				: ramp(continentalness, SEA_NONE_ABOVE, SEA_FULL_FROM);
		DensityFunction share = DensityFunctions.min(offShore, ramp(continentalness, SEA_NONE_BELOW, SEA_FULL_TO));
		return floor(factor, smooth ? SMOOTH_SEA_MIN_FACTOR : SEA_MIN_FACTOR, share.clamp(0.0F, 1.0F));
	}

	private static DensityFunction floor(DensityFunction factor, float minFactor, DensityFunction share) {
		return DensityFunctions.max(factor, DensityFunctions.mul(DensityFunctions.constant(minFactor), share));
	}

	/** 0 at {@code zero}, 1 at {@code one}, not clamped. */
	static DensityFunction ramp(DensityFunction input, float zero, float one) {
		float scale = 1.0F / (one - zero);
		return DensityFunctions.add(DensityFunctions.constant(-zero * scale), DensityFunctions.mul(DensityFunctions.constant(scale), input));
	}
}
