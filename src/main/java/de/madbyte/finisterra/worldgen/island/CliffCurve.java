package de.madbyte.finisterra.worldgen.island;

import de.madbyte.finisterra.config.CoastalCliffs;
import de.madbyte.finisterra.worldgen.Interpolation;

/**
 * Along cliff stretches the upper bound of the terrain over the blocks behind the shoreline, as a surface y: a face rising
 * from the water line to a top of limited height, then a slope; it never adds land, so the face stays behind the shoreline.
 * Details: docs/agents/island-shape.md.
 */
final class CliffCurve {
	private static final double WATER_Y = 62.0;
	/** The land rises on behind the face's top, as a slope. */
	private static final double RISE_BEHIND = 0.5;
	/** Blocks the face moves back and forth along the fine coast noise. */
	private static final double SHIFT_BLOCKS = 4.0;
	/** Blocks the bound climbs by the rise's end, quadratically, so the land there goes on unchanged instead of ending in a wall. */
	private static final double LAND_CLIMB = 256.0;

	private CliffCurve() {
	}

	/**
	 * @param blocks     distance behind the shoreline
	 * @param detail     the coast's fine noise, 0 to 1: moves the face and sets its top
	 * @param riseBlocks length of the land rise
	 */
	static double surfaceY(double blocks, double detail, CoastalCliffs cliffs, double riseBlocks) {
		double shifted = blocks + SHIFT_BLOCKS * (2.0 * detail - 1.0);
		double top = Interpolation.lerp(detail, cliffs.minTopY(), cliffs.maxTopY());
		double face = WATER_Y + cliffs.faceFall() * shifted;
		double behind = top + RISE_BEHIND * (shifted - (top - WATER_Y) / cliffs.faceFall());
		double share = blocks / riseBlocks;
		return Math.min(face, behind) + LAND_CLIMB * share * share;
	}
}
