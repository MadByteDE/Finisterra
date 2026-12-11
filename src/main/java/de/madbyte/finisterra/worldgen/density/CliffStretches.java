package de.madbyte.finisterra.worldgen.density;

import de.madbyte.finisterra.VersionCompat;
import de.madbyte.finisterra.worldgen.island.IslandShape;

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
	private static final float TALL_BONUS = 0.1F;
	/** Offset of surface y 64 and the span to y 96 (surface y ≈ 128 · offset + 128). */
	private static final float TALL_FROM = -64.0F / 128.0F;
	private static final float TALL_SPAN = 32.0F / 128.0F;
	/** How far towering terrain raises the threshold again, from surface y 112 over the span to y 144: it would stand as long, high walls. */
	private static final float TOWERING_PENALTY = 0.35F;
	private static final float TOWERING_FROM = -16.0F / 128.0F;
	private static final float TOWERING_SPAN = 32.0F / 128.0F;
	/** How far the detail noise moves the continentalness along a cliff stretch. */
	private static final float JITTER = 0.04F;
	/** Rise weights over which the shift fades out, so it ends with the land rise instead of at its border. */
	private static final float JITTER_FADE_START = 0.5F;
	private static final float JITTER_FADE_END = 1.0F;
	/** Bounds of the cliff's bound that mark land: above the sea floor in front of the wall, below the mark of mushroom islets. */
	private static final float LAND_FROM = (float) IslandShape.CLIFF_SEA_FLOOR + 0.001F;
	private static final float LAND_BELOW = (float) IslandShape.NO_CAP - 0.001F;

	private CliffStretches() {
	}

	/**
	 * 1 along cliff stretches, 0 where the coast is smoothed; the threshold falls where the inland terrain stands tall and
	 * rises again where it towers. Only
	 * from the coast band's seaward edge to the end of the land rise (rise weight -1 to 1), 0 elsewhere.
	 */
	public static DensityFunction share(DensityFunction noise, float threshold, Optional<DensityFunction> inlandOffset, DensityFunction rise) {
		DensityFunction bonus = inlandOffset.map(VersionCompat::cachePerColumn).map(offset -> DensityFunctions.add(
				DensityFunctions.mul(DensityFunctions.constant(TALL_BONUS), ramp(offset, TALL_FROM, TALL_SPAN)),
				DensityFunctions.mul(DensityFunctions.constant(-TOWERING_PENALTY), ramp(offset, TOWERING_FROM, TOWERING_SPAN))))
				.orElse(DensityFunctions.zero());
		DensityFunction shifted = DensityFunctions.add(noise, bonus);
		DensityFunction aroundCoast = DensityFunctions.rangeChoice(rise, -1.0F, 1.0F, ramp(shifted, threshold, SPAN), DensityFunctions.zero());
		return VersionCompat.cachePerColumn(aroundCoast);
	}

	/** The continentalness shift along cliff stretches, from the detail noise (0 … 1); fades out over the land rise's back half. */
	public static DensityFunction jitter(DensityFunction share, DensityFunction detail, DensityFunction rise) {
		DensityFunction centered = DensityFunctions.add(detail, DensityFunctions.constant(-0.5F));
		DensityFunction fade = ramp(rise, JITTER_FADE_END, JITTER_FADE_START - JITTER_FADE_END);
		DensityFunction scaled = DensityFunctions.mul(fade, DensityFunctions.mul(DensityFunctions.constant(2.0F * JITTER), centered));
		return DensityFunctions.mul(share, scaled);
	}

	/**
	 * The terrain along a cliff stretch from the cliff's bound ({@link IslandShape#cliffOffset}): behind the wall and on
	 * buttresses the land's own height without the coast, capped by the bound; elsewhere the profile, capped.
	 */
	public static DensityFunction wall(DensityFunction bound, DensityFunction profile, DensityFunction inland) {
		return DensityFunctions.rangeChoice(bound, LAND_FROM, LAND_BELOW, DensityFunctions.min(inland, bound), DensityFunctions.min(profile, bound));
	}

	/** 1 behind the wall and on buttresses, 0 in front of the wall and on mushroom islets. */
	public static DensityFunction behindWall(DensityFunction bound) {
		return DensityFunctions.rangeChoice(bound, LAND_FROM, LAND_BELOW, DensityFunctions.constant(1.0F), DensityFunctions.zero());
	}

	/** 0 at {@code from}, 1 at {@code from + span}, clamped; a negative span falls. */
	private static DensityFunction ramp(DensityFunction input, float from, float span) {
		DensityFunction scaled = DensityFunctions.mul(DensityFunctions.constant(1.0F / span), input);
		return DensityFunctions.add(DensityFunctions.constant(-from / span), scaled).clamp(0.0F, 1.0F);
	}
}
