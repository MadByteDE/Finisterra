package de.madbyte.finisterra.worldgen.biome;

import de.madbyte.finisterra.config.BiomeTier;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;
import java.util.function.Predicate;

/** Which targets get a cell for sure, and so which standard biomes the island shows at all. */
final class GuaranteedTargets {
	/** Standard biomes every island shows at least, as far as two cells per biome allow, so small islands keep some variety. */
	private static final int MIN_STANDARD = 6;
	/** Fewest island cells per biome for {@link #MIN_STANDARD}, as with the highest biome variety. */
	private static final double MIN_CELLS_PER_BIOME = 2.0;
	/** Standard biomes up to this weight count as rare; one of them, chosen evenly, gets a place on every island that has room. */
	private static final int RARE_WEIGHT = 7;

	private GuaranteedTargets() {
	}

	/**
	 * All required targets, then standard ones by a weighted draw while the island keeps that many cells per biome, so small
	 * islands show fewer but larger biomes and each world a different selection. Only biomes whose terrain the island has take
	 * part, others only up to {@link #MIN_STANDARD}, so none is squeezed in; one place goes to a rare biome. Standard targets
	 * left out stay off the island.
	 *
	 * @param targets       ordered by tier and priority
	 * @param fitsNaturally whether the island has terrain for a target
	 */
	static List<BiomeTarget> choose(List<BiomeTarget> targets, int islandCells, double cellsPerBiome, Predicate<BiomeTarget> fitsNaturally,
			Random random) {
		List<BiomeTarget> guaranteed = new ArrayList<>();
		List<BiomeTarget> standard = new ArrayList<>();
		for (BiomeTarget target : targets) {
			if (target.tier() == BiomeTier.REQUIRED && guaranteed.size() < islandCells) {
				guaranteed.add(target);
			} else if (target.tier() == BiomeTier.STANDARD) {
				standard.add(target);
			}
		}
		int room = Math.max(0, (int) (islandCells / cellsPerBiome) - guaranteed.size());
		int roomAtMost = Math.max(0, (int) (islandCells / MIN_CELLS_PER_BIOME) - guaranteed.size());
		room = Math.max(room, Math.min(MIN_STANDARD, roomAtMost));
		List<BiomeTarget> natural = standard.stream().filter(fitsNaturally).toList();
		List<BiomeTarget> drawn = new ArrayList<>();
		List<BiomeTarget> rare = natural.stream().filter(target -> target.weight() <= RARE_WEIGHT).toList();
		if (natural.size() > room && room > 0 && !rare.isEmpty()) {
			drawn.add(rare.get(random.nextInt(rare.size())));
		}
		List<BiomeTarget> rest = natural.stream().filter(target -> !drawn.contains(target)).toList();
		int left = room - drawn.size();
		drawn.addAll(rest.size() <= left ? rest : weightedDraw(rest, left, random));
		// Biomes the island would have to squeeze in only make up the least variety.
		List<BiomeTarget> others = standard.stream().filter(target -> !natural.contains(target)).toList();
		int missing = Math.min(Math.min(MIN_STANDARD, room) - drawn.size(), others.size());
		drawn.addAll(others.size() <= missing ? others : weightedDraw(others, missing, random));
		standard.stream().filter(drawn::contains).forEach(guaranteed::add);
		return guaranteed;
	}

	/** Weighted sampling without replacement (key u^(1/weight)); the drawn targets keep their order. */
	private static List<BiomeTarget> weightedDraw(List<BiomeTarget> targets, int count, Random random) {
		if (count <= 0) {
			return List.of();
		}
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
