package de.madbyte.finisterra.worldgen.structure;

import de.madbyte.finisterra.worldgen.biome.BiomeLayout;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.function.Predicate;

/**
 * Decides where a guaranteed structure starts: every vanilla attempt on the island stays, and only if fewer than the
 * minimum of them would generate, more starts are added at candidate spots. Pure logic; checking whether a structure
 * really generates at a spot is up to the caller.
 */
public final class StructureGuarantee {
	/** The start chunk of a structure. */
	public record Spot(int chunkX, int chunkZ) {
		static Spot ofBlock(double x, double z) {
			return new Spot(Math.floorDiv((int) Math.floor(x), 16), Math.floorDiv((int) Math.floor(z), 16));
		}

		/** Block coordinates of the chunk's center. */
		int centerX() {
			return chunkX * 16 + 8;
		}

		int centerZ() {
			return chunkZ * 16 + 8;
		}

		/** Block coordinates of the chunk's corner, where jigsaw structures check their biome. */
		int cornerX() {
			return chunkX * 16;
		}

		int cornerZ() {
			return chunkZ * 16;
		}

		long distanceSquared(Spot other) {
			long dx = chunkX - other.chunkX;
			long dz = chunkZ - other.chunkZ;
			return dx * dx + dz * dz;
		}

		int chebyshevDistance(Spot other) {
			return Math.max(Math.abs(chunkX - other.chunkX), Math.abs(chunkZ - other.chunkZ));
		}
	}

	/** A spot where a start may be added. Lower tiers are tried first, e.g. the cores of fitting biome cells before samples. */
	public record Candidate(Spot spot, int tier) {
	}

	/**
	 * @param vanillaStarts    where vanilla would start the structure on the island
	 * @param candidates       spots for additional starts
	 * @param minSpacingChunks additional starts keep at least this distance to other starts of the structure
	 * @param exclusions       starts of other structures to keep away from (e.g. villages for pillager outposts)
	 * @param maxChecks        how many candidates may be checked at most, since each check can be expensive
	 */
	public record Request(List<Spot> vanillaStarts, List<Candidate> candidates, int minimum, int minSpacingChunks, List<Spot> exclusions,
			int exclusionRangeChunks, int maxChecks) {
	}

	/**
	 * @param starts    all starts, vanilla ones first; vanilla attempts that would not generate stay and fail as in vanilla
	 * @param added     how many of them were added
	 * @param satisfied whether at least the minimum of starts is known to generate
	 */
	public record Result(List<Spot> starts, int added, boolean satisfied) {
	}

	private StructureGuarantee() {
	}

	/**
	 * Keeps the vanilla starts outside exclusion zones and checks them until the minimum is known to generate. If it is
	 * not, starts are added, lowest tier first and farthest from the starts so far, within {@link Request#maxChecks()}.
	 *
	 * @param mightGenerate a quick filter (e.g. by biome) that costs no checks; vanilla attempts only go through it if there
	 *                      are more of them than checks, because a missed vanilla start would lead to an unnecessary added one
	 * @param generates     whether the structure would really generate at a spot
	 */
	public static Result plan(Request request, Predicate<Spot> mightGenerate, Predicate<Spot> generates, Random random) {
		List<Spot> starts = new ArrayList<>(request.vanillaStarts().stream().filter(spot -> !isExcluded(spot, request)).toList());
		// Added starts keep their distance only to starts that may generate: with a spacing larger than the world, a failed
		// vanilla attempt would otherwise block every spot.
		List<Spot> spacedFrom = new ArrayList<>(starts);
		int checks = 0;
		int valid = 0;
		boolean filterVanilla = starts.size() > request.maxChecks();
		for (int i = 0; i < starts.size() && valid < request.minimum() && checks < request.maxChecks(); i++) {
			if (filterVanilla && !mightGenerate.test(starts.get(i))) {
				continue;
			}
			checks++;
			if (generates.test(starts.get(i))) {
				valid++;
			} else {
				spacedFrom.remove(starts.get(i));
			}
		}
		int added = 0;
		for (List<Spot> tier : tiers(request.candidates(), random)) {
			FarthestFirst remaining = new FarthestFirst(tier, spacedFrom);
			while (valid < request.minimum() && !remaining.isEmpty() && checks < request.maxChecks()) {
				Spot next = remaining.next();
				if (isExcluded(next, request) || isTooClose(next, spacedFrom, request.minSpacingChunks()) || !mightGenerate.test(next)) {
					continue;
				}
				checks++;
				if (generates.test(next)) {
					starts.add(next);
					spacedFrom.add(next);
					remaining.keepAwayFrom(next);
					valid++;
					added++;
				}
			}
		}
		return new Result(List.copyOf(starts), added, valid >= request.minimum());
	}

	/**
	 * Keeps at most {@code maximum} starts, all known to generate and spread out: the first valid one in random order, then
	 * each time the valid one farthest from those kept. Starts the quick filter rejects are dropped without a check. If no
	 * start is found within {@code maxChecks}, all starts stay.
	 */
	public static List<Spot> limit(List<Spot> starts, int maximum, Predicate<Spot> mightGenerate, Predicate<Spot> generates, int maxChecks,
			Random random) {
		if (starts.size() <= maximum) {
			return starts;
		}
		List<Spot> shuffled = new ArrayList<>(starts);
		Collections.shuffle(shuffled, random);
		FarthestFirst remaining = new FarthestFirst(shuffled, List.of());
		List<Spot> kept = new ArrayList<>();
		int checks = 0;
		while (kept.size() < maximum && !remaining.isEmpty() && checks < maxChecks) {
			Spot next = remaining.next();
			if (!mightGenerate.test(next)) {
				continue;
			}
			checks++;
			if (generates.test(next)) {
				kept.add(next);
				remaining.keepAwayFrom(next);
			}
		}
		return kept.isEmpty() ? starts : List.copyOf(kept);
	}

	/** The feature points of the island cells whose target biome is one of the structure's biomes; their terrain is shifted until it is certain. */
	public static List<Candidate> cellCores(List<BiomeLayout.Placement> placements, Set<String> biomes, int tier) {
		return placements.stream()
				.filter(placement -> biomes.contains(placement.biome()))
				.map(placement -> new Candidate(Spot.ofBlock(placement.x(), placement.z()), tier))
				.distinct()
				.toList();
	}

	private static List<List<Spot>> tiers(List<Candidate> candidates, Random random) {
		List<Integer> tierNumbers = candidates.stream().map(Candidate::tier).distinct().sorted().toList();
		List<List<Spot>> tiers = new ArrayList<>();
		for (int tierNumber : tierNumbers) {
			List<Spot> tier = new ArrayList<>(candidates.stream().filter(candidate -> candidate.tier() == tierNumber).map(Candidate::spot).distinct()
					.toList());
			Collections.shuffle(tier, random);
			tiers.add(tier);
		}
		return tiers;
	}

	/**
	 * Takes spots one by one, each time the one farthest from the starts so far (the first one on ties, so without starts the
	 * first spot). Keeps each spot's distance to the nearest start, instead of comparing all pairs again.
	 */
	private static final class FarthestFirst {
		private final List<Spot> spots;
		private final long[] nearest;
		private final boolean[] taken;
		private int left;

		FarthestFirst(List<Spot> spots, List<Spot> starts) {
			this.spots = spots;
			this.nearest = new long[spots.size()];
			this.taken = new boolean[spots.size()];
			this.left = spots.size();
			Arrays.fill(nearest, Long.MAX_VALUE);
			starts.forEach(this::keepAwayFrom);
		}

		boolean isEmpty() {
			return left == 0;
		}

		Spot next() {
			int best = -1;
			for (int i = 0; i < spots.size(); i++) {
				if (!taken[i] && (best < 0 || nearest[i] > nearest[best])) {
					best = i;
				}
			}
			taken[best] = true;
			left--;
			return spots.get(best);
		}

		void keepAwayFrom(Spot start) {
			for (int i = 0; i < spots.size(); i++) {
				nearest[i] = Math.min(nearest[i], spots.get(i).distanceSquared(start));
			}
		}
	}

	private static boolean isExcluded(Spot spot, Request request) {
		return request.exclusions().stream().anyMatch(exclusion -> exclusion.chebyshevDistance(spot) <= request.exclusionRangeChunks());
	}

	private static boolean isTooClose(Spot spot, List<Spot> starts, int minSpacingChunks) {
		return starts.stream().anyMatch(start -> start.chebyshevDistance(spot) < minSpacingChunks);
	}
}
