package de.madbyte.finisterra.worldgen.density;

import de.madbyte.finisterra.VersionCompat;

import java.util.Optional;

import net.minecraft.world.level.levelgen.densityfunction.DensityFunction;
import net.minecraft.world.level.levelgen.densityfunction.DensityFunctions;

/**
 * Stretches of coast that keep vanilla's cliffs instead of the island's smoothing (land rise blend, coastal lowland), and the
 * fine noise that lets their faces jut out and recede. Details: docs/agents/island-shape.md.
 */
public final class CliffStretches {
	/** Span of the cliff noise over which a stretch fades in; narrower spans end stretches in walls across the coast. */
	private static final float SPAN = 0.15F;
	/** How far terrain that stands tall behind the coast lowers the threshold. */
	private static final float TALL_BONUS = 0.3F;
	/** Offset of surface y 64 and the span to y 96 (surface y ≈ 128 · offset + 128). */
	private static final float TALL_FROM = -64.0F / 128.0F;
	private static final float TALL_SPAN = 32.0F / 128.0F;
	/** How far the detail noise moves the continentalness along a cliff stretch. */
	private static final float JITTER = 0.04F;

	private CliffStretches() {
	}

	/** 1 along cliff stretches, 0 where the coast is smoothed; the threshold falls where the inland terrain stands tall. */
	public static DensityFunction share(DensityFunction noise, float threshold, Optional<DensityFunction> inlandOffset) {
		DensityFunction tall = inlandOffset.map(offset -> ramp(offset, TALL_FROM, TALL_SPAN)).orElse(DensityFunctions.zero());
		DensityFunction shifted = DensityFunctions.add(noise, DensityFunctions.mul(DensityFunctions.constant(TALL_BONUS), tall));
		return VersionCompat.cachePerColumn(ramp(shifted, threshold, SPAN));
	}

	/** The continentalness shift along cliff stretches, from the detail noise (0 … 1). */
	public static DensityFunction jitter(DensityFunction share, DensityFunction detail) {
		DensityFunction centered = DensityFunctions.add(detail, DensityFunctions.constant(-0.5F));
		return DensityFunctions.mul(share, DensityFunctions.mul(DensityFunctions.constant(2.0F * JITTER), centered));
	}

	/** 0 at {@code from}, 1 at {@code from + span}, clamped. */
	private static DensityFunction ramp(DensityFunction input, float from, float span) {
		DensityFunction scaled = DensityFunctions.mul(DensityFunctions.constant(1.0F / span), input);
		return DensityFunctions.add(DensityFunctions.constant(-from / span), scaled).clamp(0.0F, 1.0F);
	}
}
