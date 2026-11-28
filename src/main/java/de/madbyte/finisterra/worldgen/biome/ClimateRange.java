package de.madbyte.finisterra.worldgen.biome;

/** A range of one climate parameter in which the multi-noise lookup selects a biome. */
public record ClimateRange(float min, float max) {
	public static final ClimateRange FULL = new ClimateRange(-2.0F, 2.0F);
	/** Vanilla's erosion band 5, with windswept and shattered terrain. */
	public static final ClimateRange SHATTERED_EROSION = new ClimateRange(0.45F, 0.55F);
	/** Neighbouring biomes share their bounds, so a value exactly on one could select the neighbour. */
	private static final float CLAMP_INSET = 0.02F;
	/** Shifted values keep more distance, so that their surroundings mostly end up inside as well. */
	private static final float SHIFT_INSET = 0.05F;

	public float clamp(float value) {
		float inset = Math.min(CLAMP_INSET, width() / 4.0F);
		return Math.clamp(value, min + inset, max - inset);
	}

	/** Offset that moves the value into the range. */
	public float shiftInto(float value) {
		return Math.clamp(value, shiftMin(), shiftMax()) - value;
	}

	public float shiftMin() {
		return min + Math.min(SHIFT_INSET, width() / 4.0F);
	}

	public float shiftMax() {
		return max - Math.min(SHIFT_INSET, width() / 4.0F);
	}

	public float center() {
		return (min + max) / 2.0F;
	}

	public float width() {
		return max - min;
	}

	public boolean contains(float value) {
		return value >= min && value <= max;
	}

	public boolean overlaps(ClimateRange other) {
		return min < other.max && other.min < max;
	}

	/** How far a value lies outside, 0 inside. */
	public float distance(float value) {
		return Math.max(0.0F, Math.max(min - value, value - max));
	}
}
