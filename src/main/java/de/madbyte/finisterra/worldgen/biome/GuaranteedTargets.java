package de.madbyte.finisterra.worldgen.biome;

import de.madbyte.finisterra.config.BiomeTier;
import de.madbyte.finisterra.config.DefaultBiomeRules;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

/** Which targets get a cell for sure. */
final class GuaranteedTargets {
	/** Island cells per guaranteed biome, so that biomes also repeat and form larger areas. */
	private static final double CELLS_PER_GUARANTEED_BIOME = 1.5;

	private GuaranteedTargets() {
	}

	/**
	 * All required targets, then standard ones in priority order while the island keeps {@link #CELLS_PER_GUARANTEED_BIOME}
	 * cells per guaranteed biome. Standard targets without a default priority (mod biomes) share the remaining slots by a
	 * weighted draw, so each world shows a different selection.
	 *
	 * @param targets ordered by tier and priority
	 */
	static List<BiomeTarget> choose(List<BiomeTarget> targets, int islandCells, Random random) {
		int slots = (int) (islandCells / CELLS_PER_GUARANTEED_BIOME);
		List<BiomeTarget> guaranteed = new ArrayList<>();
		List<BiomeTarget> unprioritized = new ArrayList<>();
		for (BiomeTarget target : targets) {
			if (target.tier() == BiomeTier.STANDARD && !DefaultBiomeRules.hasPriority(target.biome())) {
				unprioritized.add(target);
			} else if (target.tier() == BiomeTier.REQUIRED ? guaranteed.size() < islandCells
					: target.tier() == BiomeTier.STANDARD && guaranteed.size() < slots) {
				guaranteed.add(target);
			}
		}
		int room = Math.max(0, slots - guaranteed.size());
		if (unprioritized.size() <= room) {
			guaranteed.addAll(unprioritized);
		} else if (room > 0) {
			guaranteed.addAll(weightedDraw(unprioritized, room, random));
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
