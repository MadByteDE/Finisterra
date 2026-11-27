package de.madbyte.finisterra.world;

import de.madbyte.finisterra.worldgen.island.IslandShape;

/**
 * Where a nether portal leads in a finite overworld. Vanilla would lead most of the nether into the ocean margin or beyond
 * the edge. With wrapping, the scaled position is wrapped; then it moves towards the island center until it lies on land
 * that the coast leaves alone.
 */
public final class NetherPortalExit {
	private static final double STEP_BLOCKS = 16.0;

	private NetherPortalExit() {
	}

	public static WorldBounds.Position inOverworld(IslandShape shape, boolean wrapping, double scaledX, double scaledZ) {
		WorldBounds bounds = new WorldBounds(2 * shape.geometry().halfSize());
		double x = wrapping ? bounds.wrap(scaledX) : bounds.clampInside(scaledX, 0.0);
		double z = wrapping ? bounds.wrap(scaledZ) : bounds.clampInside(scaledZ, 0.0);
		double distance = Math.hypot(x, z);
		// Along the ray to the center, which is always land clear of the coast.
		for (double along = distance; along > 0.0; along -= STEP_BLOCKS) {
			double scale = along / distance;
			if (shape.isClearOfCoast(x * scale, z * scale)) {
				return new WorldBounds.Position(x * scale, z * scale);
			}
		}
		return new WorldBounds.Position(0.0, 0.0);
	}
}
