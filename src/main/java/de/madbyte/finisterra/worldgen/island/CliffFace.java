package de.madbyte.finisterra.worldgen.island;

import de.madbyte.finisterra.config.CoastalCliffs;
import de.madbyte.finisterra.worldgen.Interpolation;

/**
 * Along cliff stretches the bound of the terrain around the shoreline, as a surface y: behind a wall line a nearly level
 * plateau at the wall's top, then the land rises on; in front of it the sea floor, with buttresses here and there. Details:
 * docs/agents/island-shape.md.
 */
final class CliffFace {
	/** In front of the wall the sea floor near the coast (offset −0.625); no buttress below the wall reaches lower. */
	static final double SEA_FLOOR_Y = 48.0;
	/** Above this the bound no longer limits anything; below {@link IslandShape#NO_CAP}, which marks columns left alone. */
	static final double OPEN_Y = 300.0;
	/** Blocks the wall line moves back and forth along the fine and the coarse noise: small jags, coves and protruding sections. */
	private static final double FINE_SHIFT_BLOCKS = 4.0;
	private static final double COARSE_SHIFT_BLOCKS = 6.0;
	/** Depth of the level plateau behind the wall, along the coarse noise. */
	private static final double MIN_PLATEAU_BLOCKS = 16.0;
	private static final double MAX_PLATEAU_BLOCKS = 28.0;
	/** Blocks the bound rises per block behind the plateau, towards the land's own height. */
	private static final double RISE_BEHIND = 0.5;
	/** Blocks the bound climbs over the back half of the land rise, quadratically, so the land there goes on unchanged. */
	private static final double LAND_CLIMB = 256.0;
	/** Buttress strength from the buttress noise: none below the threshold, full over the span above it. */
	private static final double BUTTRESS_THRESHOLD = 0.5;
	private static final double BUTTRESS_SPAN = 0.2;
	/** How far a full buttress reaches out in front of the wall, and the heights of its head and foot. */
	private static final double BUTTRESS_REACH = 12.0;
	private static final double BUTTRESS_MIN_TOP_Y = 70.0;
	private static final double BUTTRESS_FOOT_Y = 58.0;
	/** Below the wall's top by at least this much, so a buttress stays a step in front of the wall. */
	private static final double BUTTRESS_TOP_GAP = 8.0;

	private CliffFace() {
	}

	/**
	 * @param blocks     distance behind the shoreline, negative seawards
	 * @param detail     the coast's fine noise, 0 to 1: moves the wall line, sets the wall's top
	 * @param coarse     the coarse cliff noise, 0 to 1: moves the wall line, sets the plateau's depth
	 * @param buttress   the buttress noise, 0 to 1
	 * @param riseBlocks length of the land rise
	 */
	static double surfaceY(double blocks, double detail, double coarse, double buttress, CoastalCliffs cliffs, double riseBlocks) {
		double behindWall = blocks + FINE_SHIFT_BLOCKS * (2.0 * detail - 1.0) + COARSE_SHIFT_BLOCKS * (2.0 * coarse - 1.0);
		double topY = Interpolation.lerp(detail, cliffs.minTopY(), cliffs.maxTopY());
		if (behindWall >= 0.0) {
			double plateau = Interpolation.lerp(coarse, MIN_PLATEAU_BLOCKS, MAX_PLATEAU_BLOCKS);
			double backHalf = Math.max(0.0, 2.0 * blocks / riseBlocks - 1.0);
			double y = topY + RISE_BEHIND * Math.max(0.0, behindWall - plateau) + LAND_CLIMB * backHalf * backHalf;
			return Math.min(OPEN_Y, y);
		}
		double strength = Math.clamp((buttress - BUTTRESS_THRESHOLD) / BUTTRESS_SPAN, 0.0, 1.0);
		double out = -behindWall / (BUTTRESS_REACH * strength);
		if (strength <= 0.0 || out >= 1.0) {
			return SEA_FLOOR_Y;
		}
		// Widest at the water, the head sloping down seawards.
		double headY = Math.min(Interpolation.lerp(strength, BUTTRESS_MIN_TOP_Y, topY - BUTTRESS_TOP_GAP), topY - BUTTRESS_TOP_GAP);
		return headY - (headY - BUTTRESS_FOOT_Y) * out * out;
	}
}
