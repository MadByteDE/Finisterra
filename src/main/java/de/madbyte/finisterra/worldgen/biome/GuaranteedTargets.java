package de.madbyte.finisterra.worldgen.biome;

import de.madbyte.finisterra.config.BiomeTier;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

/** Which targets get a cell for sure, and so which standard biomes the island shows at all. */
final class GuaranteedTargets {
	/** Island cells per biome, so that small islands show fewer but larger biomes instead of one cell of each. */
	private static final double CELLS_PER_BIOME = 2.0;

	private GuaranteedTargets() {
	}

	/**
	 * All required targets, then standard ones by a weighted draw while the island keeps {@link #CELLS_PER_BIOME} cells per
	 * biome, so each world shows a different selection. Standard targets left out of the draw stay off the island.
	 *
	 * @param targets ordered by tier and priority
	 */
	static List<BiomeTarget> choose(List<BiomeTarget> targets, int islandCells, Random random) {
		int slots = (int) (islandCells / CELLS_PER_BIOME);
		List<BiomeTarget> guaranteed = new ArrayList<>();
		List<BiomeTarget> standard = new ArrayList<>();
		for (BiomeTarget target : targets) {
			if (target.tier() == BiomeTier.REQUIRED && guaranteed.size() < islandCells) {
				guaranteed.add(target);
			} else if (target.tier() == BiomeTier.STANDARD) {
				standard.add(target);
			}
		}
		int room = Math.max(0, slots - guaranteed.size());
		if (standard.size() <= room) {
			guaranteed.addAll(standard);
		} else if (room > 0) {
			guaranteed.addAll(weightedDraw(standard, room, random));
		}
		return guaranteed;
	}

	/** Weighted sampling without replacement (key u^(1/weight)); the drawn targets keep their order. */
	private static List<BiomeTarget> weightedDraw(List<BiomeTarget> targets, int count, Random random) {
		double[] keys = targets.stream().mapToDouble(target -> Math.pow(random.nextDouble(), 1.0 / Math.max(1, target.weight()))).toArray();
		double[] sorted = keys.clone();
		Arrays.sort(sorted);
		double threshold = sorted[sorted.length - count];
		List<BiomeTarget> drawn = new ArrayList<>();
		for (int i = 0; i < targets.size() && drawn.size() < count; i++) {
			if (keys[i] >= threshold) {
				drawn.add(targets.get(i));
			}
		}
		return drawn;
	}
}
