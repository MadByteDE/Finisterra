package de.madbyte.finisterra.worldgen;

public final class Interpolation {
	private Interpolation() {
	}

	/** Smooth ramp from 0 to 1; the input is clamped to 0..1 first. */
	public static double smoothstep(double t) {
		double clamped = Math.clamp(t, 0.0, 1.0);
		return clamped * clamped * (3.0 - 2.0 * clamped);
	}

	public static double lerp(double t, double from, double to) {
		return from + t * (to - from);
	}
}
