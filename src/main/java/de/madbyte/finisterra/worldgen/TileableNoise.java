package de.madbyte.finisterra.worldgen;

/**
 * Smooth 2D value noise between 0 and 1 that repeats every {@code period} blocks on both axes, so that it continues
 * seamlessly across the wrap seam. Values cluster around 0.5; the extremes are rare.
 */
public final class TileableNoise {
	private static final int OCTAVES = 2;

	private final long seed;
	/** Lattice cells per period in the first octave; the wavelength is adjusted so that a whole number fits. */
	private final int latticeCells;
	private final double period;

	public TileableNoise(long seed, double wavelength, double period) {
		this.seed = seed;
		this.latticeCells = Math.max(1, (int) Math.round(period / wavelength));
		this.period = period;
	}

	public double sample(double x, double z) {
		double sum = 0.0;
		double amplitude = 1.0;
		double totalAmplitude = 0.0;
		int cells = latticeCells;
		for (int octave = 0; octave < OCTAVES; octave++) {
			sum += amplitude * octave(octave, cells, x * cells / period, z * cells / period);
			totalAmplitude += amplitude;
			amplitude *= 0.5;
			cells *= 2;
		}
		return sum / totalAmplitude;
	}

	private double octave(int octave, int cells, double x, double z) {
		int x0 = (int) Math.floor(x);
		int z0 = (int) Math.floor(z);
		double fx = fade(x - x0);
		double fz = fade(z - z0);
		double top = Interpolation.lerp(fx, lattice(octave, cells, x0, z0), lattice(octave, cells, x0 + 1, z0));
		double bottom = Interpolation.lerp(fx, lattice(octave, cells, x0, z0 + 1), lattice(octave, cells, x0 + 1, z0 + 1));
		return Interpolation.lerp(fz, top, bottom);
	}

	/** Quintic fade: continuous slope and curvature at the lattice points, so no grid lines show. */
	private static double fade(double t) {
		return t * t * t * (t * (t * 6.0 - 15.0) + 10.0);
	}

	private double lattice(int octave, int cells, int x, int z) {
		long hash = seed + octave * 0x632BE59BD9B4E019L;
		hash ^= Math.floorMod(x, cells) * 0x9E3779B97F4A7C15L;
		hash ^= Math.floorMod(z, cells) * 0xC2B2AE3D27D4EB4FL;
		return (mix(hash) >>> 11) * 0x1.0p-53;
	}

	/** SplitMix64 finalizer. */
	private static long mix(long value) {
		long z = value;
		z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
		z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
		return z ^ (z >>> 31);
	}
}
