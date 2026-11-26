package de.madbyte.finisterra.worldgen.island;

import de.madbyte.finisterra.worldgen.TileableNoise;

import java.util.Random;

/**
 * The noise that forms bays (high values) and headlands (low values) along the coast: warped and with finer detail, so
 * the shoreline has no regular waves.
 */
record CoastNoise(TileableNoise bays, TileableNoise detail, TileableNoise warpX, TileableNoise warpZ, double warpBlocks) {
	/** The warp shifts the noise by up to this share of the bay wavelength. */
	private static final double WARP_SHARE = 0.5;
	/** Wavelength of the fine detail relative to the bays, and its share of the noise. */
	private static final double DETAIL_WAVELENGTH_SHARE = 0.3;
	private static final double DETAIL_WEIGHT = 0.25;
	/** Mixing two noises narrows their spread; this restores roughly the spread of a single one. */
	private static final double CONTRAST = 1.4;

	static CoastNoise create(long seed, Random random, double wavelength, double period) {
		return new CoastNoise(
				new TileableNoise(seed, wavelength, period),
				new TileableNoise(random.nextLong(), wavelength * DETAIL_WAVELENGTH_SHARE, period),
				new TileableNoise(random.nextLong(), wavelength, period),
				new TileableNoise(random.nextLong(), wavelength, period),
				wavelength * WARP_SHARE);
	}

	double sample(double x, double z) {
		double warpedX = x + warpBlocks * 2.0 * (warpX.sample(x, z) - 0.5);
		double warpedZ = z + warpBlocks * 2.0 * (warpZ.sample(x, z) - 0.5);
		double mixed = (1.0 - DETAIL_WEIGHT) * bays.sample(warpedX, warpedZ) + DETAIL_WEIGHT * detail.sample(warpedX, warpedZ);
		return Math.clamp(0.5 + CONTRAST * (mixed - 0.5), 0.0, 1.0);
	}
}
