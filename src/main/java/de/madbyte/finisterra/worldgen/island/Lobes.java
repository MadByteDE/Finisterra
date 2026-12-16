package de.madbyte.finisterra.worldgen.island;

import de.madbyte.finisterra.worldgen.Interpolation;

import java.util.Arrays;
import java.util.Random;
import java.util.function.IntToDoubleFunction;

/**
 * Smooth dents of the outline as a function of the angle around the island center: a cosine series, normalized to 0..1
 * and read from a table, since it is needed for every column.
 *
 * @param depths {@link #depth} at {@link #TABLE_SAMPLES} even steps around the circle, the first repeated at the end
 */
record Lobes(double[] depths) {
	/** Indentations of natural coasts: many harmonics, so the outline gets bays of every size. */
	private static final int[] INDENTATION_HARMONICS = {2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14, 15, 16};
	/** The outline deformation: only long waves, so the base shape turns into a few broad lobes (2–5 gave humps at the corners). */
	private static final int[] OUTLINE_HARMONICS = {2, 3, 4, 5, 6, 7};
	/** Mushroom islets: an elongation from the second harmonic, bumps from the others. */
	private static final int[] ISLET_HARMONICS = {2, 3, 4};
	private static final int RANGE_SAMPLES = 720;
	/** Fine enough that the 16th harmonic gets over 100 steps per wave. */
	private static final int TABLE_SAMPLES = 2048;

	static Lobes indentations(long seed) {
		return create(new Random(seed), INDENTATION_HARMONICS, 0.3, 0.7, k -> Math.sqrt(k - 1));
	}

	static Lobes outline(long seed) {
		return create(new Random(seed), OUTLINE_HARMONICS, 0.5, 0.5, k -> k);
	}

	static Lobes islet(long seed) {
		return create(new Random(seed), ISLET_HARMONICS, 0.4, 0.6, k -> k - 1);
	}

	/** Amplitudes from {@code minShare} to {@code minShare + spread}, divided by the falloff of the harmonic. */
	private static Lobes create(Random random, int[] harmonics, double minShare, double spread, IntToDoubleFunction falloff) {
		double[] amplitudes = new double[harmonics.length];
		double[] phases = new double[harmonics.length];
		for (int i = 0; i < harmonics.length; i++) {
			amplitudes[i] = (minShare + spread * random.nextDouble()) / falloff.applyAsDouble(harmonics[i]);
			phases[i] = random.nextDouble() * 2.0 * Math.PI;
		}
		double min = Double.MAX_VALUE;
		double max = -Double.MAX_VALUE;
		for (int i = 0; i < RANGE_SAMPLES; i++) {
			double value = sum(harmonics, amplitudes, phases, 2.0 * Math.PI * i / RANGE_SAMPLES);
			min = Math.min(min, value);
			max = Math.max(max, value);
		}
		double[] depths = new double[TABLE_SAMPLES + 1];
		for (int i = 0; i <= TABLE_SAMPLES; i++) {
			double value = sum(harmonics, amplitudes, phases, 2.0 * Math.PI * i / TABLE_SAMPLES);
			depths[i] = Math.clamp((value - min) / (max - min), 0.0, 1.0);
		}
		return new Lobes(depths);
	}

	private static double sum(int[] harmonics, double[] amplitudes, double[] phases, double angle) {
		double sum = 0.0;
		for (int i = 0; i < harmonics.length; i++) {
			sum += amplitudes[i] * Math.cos(harmonics[i] * angle + phases[i]);
		}
		return sum;
	}

	/**
	 * The same dents raised to a power that brings their mean close to this one, so the mean outline and with it the
	 * island's area hardly depend on the seed; 0 and 1 stay where they are.
	 */
	Lobes withMeanDepth(double mean) {
		double exponent = Math.log(mean) / Math.log(Arrays.stream(depths).average().orElse(mean));
		return new Lobes(Arrays.stream(depths).map(depth -> Math.pow(depth, exponent)).toArray());
	}

	/** 0 where the outline stays, 1 at the deepest dent. */
	double depth(double angle) {
		double turns = angle / (2.0 * Math.PI);
		double position = (turns - Math.floor(turns)) * TABLE_SAMPLES;
		int index = Math.min((int) position, TABLE_SAMPLES - 1);
		return Interpolation.lerp(position - index, depths[index], depths[index + 1]);
	}
}
