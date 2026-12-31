package de.madbyte.finisterra.worldgen;

public final class Interpolation {
	private Interpolation() {
	}

	/** Clamps the input to 0..1. */
	public static double smoothstep(double t) {
		double clamped = Math.clamp(t, 0.0, 1.0);
		return clamped * clamped * (3.0 - 2.0 * clamped);
	}

	public static double lerp(double t, double from, double to) {
		return from + t * (to - from);
	}
}
