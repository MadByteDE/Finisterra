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
 * Decides where a guaranteed structure starts: every vanilla attempt stays, and more starts are added only if fewer than the minimum
 * would generate. Pure logic; the caller checks whether a structure generates at a spot.
 */
public final class StructureGuarantee {
	public record Spot(int chunkX, int chunkZ) {
		static Spot ofBlock(double x, double z) {
			return new Spot(Math.floorDiv((int) Math.floor(x), 16), Math.floorDiv((int) Math.floor(z), 16));
		}

		int centerX() {
			return chunkX * 16 + 8;
		}

		int centerZ() {
			return chunkZ * 16 + 8;
		}

		/** Where jigsaw structures check their biome. */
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

	/** Lower tiers are tried first, e.g. the cores of fitting biome cells before samples. */
	public record Candidate(Spot spot, int tier) {
	}

	/**
	 * @param vanillaStarts        where vanilla would start the structure on the island
	 * @param candidates           spots for additional starts
	 * @param minimum              starts that must generate
	 * @param minSpacingChunks     distance of additional starts to the others
	 * @param exclusions           starts of other structures to keep away from, e.g. villages for outposts
	 * @param exclusionRangeChunks distance to those
	 * @param maxChecks            limit of the checks, which can be expensive
	 */
	public record Request(List<Spot> vanillaStarts, List<Candidate> candidates, int minimum, int minSpacingChunks, List<Spot> exclusions,
			int exclusionRangeChunks, int maxChecks) {
	}

	/**
	 * @param starts    vanilla ones first; those that would not generate stay and fail as in vanilla
	 * @param added     how many of them were added
	 * @param satisfied whether the minimum is known to generate
	 */
	public record Result(List<Spot> starts, int added, boolean satisfied) {
	}

	private StructureGuarantee() {
	}

	/**
	 * Checks the vanilla starts until the minimum is known to generate; if it is not, adds starts, lowest tier first and farthest from the
	 * others.
	 *
	 * @param request       starts, candidates and limits
	 * @param mightGenerate a quick filter that costs no checks; vanilla attempts only go through it if there are more than checks
	 * @param generates     whether the structure would really generate at a spot
	 * @param random        order of the checks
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
	 * Drops starts until at most the maximum is left, all known to generate and spread out. All stay if none is found within the checks.
	 *
	 * @param starts        the starts to choose from
	 * @param maximum       how many may stay
	 * @param mightGenerate a quick filter; starts it rejects are dropped without a check
	 * @param generates     whether the structure would really generate at a spot
	 * @param maxChecks     limit of the checks, which can be expensive
	 * @param random        picks the first start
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

	/** The feature points of cells whose target is one of the biomes: their terrain is shifted until the biome is certain. */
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
	 * Takes the spot farthest from the starts so far, the first one on ties. Keeps each spot's distance to the nearest start instead of
	 * comparing all pairs again.
	 */
	private static final class FarthestFirst {
		private final List<Spot> spots;
		/** Squared, -1 for spots taken already. */
		private final long[] nearest;
		private int left;

		FarthestFirst(List<Spot> spots, List<Spot> starts) {
			this.spots = spots;
			this.nearest = new long[spots.size()];
			this.left = spots.size();
			Arrays.fill(nearest, Long.MAX_VALUE);
			starts.forEach(this::keepAwayFrom);
		}

		boolean isEmpty() {
			return left == 0;
		}

		Spot next() {
			int best = 0;
			for (int i = 1; i < spots.size(); i++) {
				if (nearest[i] > nearest[best]) {
					best = i;
				}
			}
			nearest[best] = -1;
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
