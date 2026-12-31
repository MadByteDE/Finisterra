package de.madbyte.finisterra.worldgen.biome;

/** Vanilla's five temperature levels. Neighbouring cells lie at most {@link #MAX_STEP} apart, so frozen land never touches warm land. */
final class TemperatureLevels {
	/** As in vanilla's overworld biome builder. */
	private static final float[] BOUNDS = {-1.0F, -0.45F, -0.15F, 0.2F, 0.55F, 1.0F};
	static final int COUNT = BOUNDS.length - 1;
	static final int MAX_STEP = 2;
	/** Of its temperature range a box needs in a level to count (or all of it, if narrower). */
	private static final float MIN_OVERLAP = 0.05F;

	private TemperatureLevels() {
	}

	/** In the temperature field, from 0 (coldest) to 1. */
	static double position(int level) {
		return (BOUNDS[level] + BOUNDS[level + 1]) / 4.0 + 0.5;
	}

	/**
	 * The box narrowed to each level, null for those it does not reach. A narrow box on a bound or beyond the vanilla range keeps its
	 * range at the level it overlaps most.
	 */
	static TargetBox[] byLevel(TargetBox box) {
		ClimateRange temperature = box.climate().temperature();
		TargetBox[] byLevel = new TargetBox[COUNT];
		int widest = 0;
		float widestOverlap = Float.NEGATIVE_INFINITY;
		boolean any = false;
		for (int level = 0; level < COUNT; level++) {
			float min = Math.max(temperature.min(), BOUNDS[level]);
			float max = Math.min(temperature.max(), BOUNDS[level + 1]);
			if (max > min && max - min >= Math.min(MIN_OVERLAP, temperature.width())) {
				byLevel[level] = new TargetBox(box.region(), box.climate().with(ClimateParameter.TEMPERATURE, new ClimateRange(min, max)));
				any = true;
			}
			if (max - min > widestOverlap) {
				widest = level;
				widestOverlap = max - min;
			}
		}
		if (!any) {
			byLevel[widest] = box;
		}
		return byLevel;
	}
}
