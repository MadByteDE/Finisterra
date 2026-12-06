package de.madbyte.finisterra.worldgen.density;

import net.minecraft.world.level.levelgen.densityfunction.DensityFunction;
import net.minecraft.world.level.levelgen.densityfunction.DensityFunctions;

/**
 * Pushes the terrain height away from the waterline, so that flat land lies neither flush with the water nor just below it;
 * left out where vanilla's swamps lie. Terrain only. Details: docs/agents/island-shape.md.
 */
public final class WaterlineGap {
	/** From this {@code worldgen_version} on. */
	public static final int SINCE_WORLDGEN_VERSION = 1;
	/** Surface y estimated from the offset ({@code 128 · offset + 128}) that the push turns at; the ground lies 2–3 blocks lower. */
	private static final float CENTER_Y = 62.0F;
	private static final float PUSH_BLOCKS = 2.0F;
	private static final float FADE_BLOCKS = 6.0F;
	/** Blocks around the center over which the push changes its direction. */
	private static final float TURN_BLOCKS = 0.05F;
	/** Erosion of vanilla's swamps and mangrove swamps; the push fades out from {@link #SWAMP_FADE_EROSION}. */
	private static final float SWAMP_EROSION = 0.55F;
	private static final float SWAMP_FADE_EROSION = 0.5F;

	private WaterlineGap() {
	}

	public static DensityFunction apply(DensityFunction offset, DensityFunction erosion) {
		DensityFunction blocksAboveCenter = DensityFunctions.add(DensityFunctions.constant(128.0F - CENTER_Y),
				DensityFunctions.mul(DensityFunctions.constant(128.0F), offset));
		DensityFunction direction = DensityFunctions.mul(DensityFunctions.constant(1.0F / TURN_BLOCKS), blocksAboveCenter).clamp(-1.0F, 1.0F);
		DensityFunction fade = DensityFunctions.max(DensityFunctions.constant(0.0F), DensityFunctions.add(DensityFunctions.constant(1.0F),
				DensityFunctions.mul(DensityFunctions.constant(-1.0F / FADE_BLOCKS), blocksAboveCenter.abs())));
		DensityFunction outsideSwamps = ramp(erosion, SWAMP_EROSION, SWAMP_FADE_EROSION).clamp(0.0F, 1.0F);
		DensityFunction blocks = DensityFunctions.mul(DensityFunctions.constant(PUSH_BLOCKS),
				DensityFunctions.mul(outsideSwamps, DensityFunctions.mul(direction, fade)));
		return DensityFunctions.add(offset, DensityFunctions.mul(DensityFunctions.constant(1.0F / 128.0F), blocks));
	}

	/** 0 at {@code zero}, 1 at {@code one}, linear beyond both. */
	private static DensityFunction ramp(DensityFunction input, float zero, float one) {
		float scale = 1.0F / (one - zero);
		return DensityFunctions.add(DensityFunctions.constant(-zero * scale), DensityFunctions.mul(DensityFunctions.constant(scale), input));
	}
}
