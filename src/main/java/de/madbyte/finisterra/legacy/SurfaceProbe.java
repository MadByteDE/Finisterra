package de.madbyte.finisterra.legacy;

import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.RandomState;

/**
 * The height above the terrain or the sea at a column on 1.21.1, read from the final density without a noise chunk:
 * {@code getBaseHeight} builds one per column, which wraps the whole router and costs about 5 ms each.
 */
public final class SurfaceProbe {
	private static final int STEP = 16;

	private SurfaceProbe() {
	}

	public static int height(RandomState state, int x, int z, int minY, int maxY, int seaLevel) {
		DensityFunction density = state.router().finalDensity();
		int air = maxY;
		for (int solid = maxY - 1; solid >= minY; solid -= STEP) {
			if (isSolid(density, x, solid, z)) {
				// Narrows the step down to the top solid block.
				while (air - solid > 1) {
					int middle = (solid + air) >>> 1;
					if (isSolid(density, x, middle, z)) {
						solid = middle;
					} else {
						air = middle;
					}
				}
				return Math.max(solid + 1, seaLevel);
			}
			air = solid;
		}
		return seaLevel;
	}

	private static boolean isSolid(DensityFunction density, int x, int y, int z) {
		return density.compute(new DensityFunction.SinglePointContext(x, y, z)) > 0.0;
	}
}
