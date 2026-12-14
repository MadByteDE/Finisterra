package de.madbyte.finisterra.worldgen.biome;

import de.madbyte.finisterra.Finisterra;
import de.madbyte.finisterra.worldgen.island.IslandGeometry;

import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.function.Supplier;

import org.jspecify.annotations.Nullable;

/**
 * The island and biome layout of one world, created once the terrain is compiled with the world seed. The terrain and
 * the biome source share it, so both see the same coast and cells.
 */
public final class LayoutProvider {
	private final IslandGeometry geometry;
	private final BiomeLayout.Config config;
	private final Supplier<List<BiomeTarget>> targets;
	private final Supplier<List<CaveTarget>> caves;
	private final BiomeLookup lookup;
	private volatile @Nullable Seeded current;

	private record Seeded(long seed, long coastSeed, BiomeLayout layout) {
	}

	/**
	 * @param targets the cell targets, read once the biomes are bound
	 * @param caves   the cave targets, read likewise
	 * @param lookup  the world's biome lookup
	 */
	public LayoutProvider(IslandGeometry geometry, BiomeLayout.Config config, Supplier<List<BiomeTarget>> targets, Supplier<List<CaveTarget>> caves,
			BiomeLookup lookup) {
		this.geometry = geometry;
		this.config = config;
		this.targets = targets;
		this.caves = caves;
		this.lookup = lookup;
	}

	/**
	 * The layout of a world, the same instance for every function compiled with its seeds.
	 *
	 * @param terrain the vanilla terrain of the world, only sampled when the layout is created
	 */
	public synchronized BiomeLayout layoutFor(long seed, long coastSeed, Supplier<TerrainModel> terrain) {
		Seeded seeded = current;
		if (seeded == null || seeded.seed() != seed || seeded.coastSeed() != coastSeed) {
			seeded = new Seeded(seed, coastSeed, create(seed, coastSeed, terrain.get()));
			current = seeded;
		}
		return seeded.layout();
	}

	/** The layout created last, empty before the terrain is compiled. */
	public Optional<BiomeLayout> current() {
		Seeded seeded = current;
		return seeded == null ? Optional.empty() : Optional.of(seeded.layout());
	}

	private BiomeLayout create(long seed, long coastSeed, TerrainModel terrain) {
		long start = System.nanoTime();
		List<BiomeTarget> cellTargets = targets.get();
		BiomeLayout layout = BiomeLayout.create(geometry.withCoastSeed(coastSeed), config, cellTargets, caves.get(), terrain, lookup, seed);
		BiomeLayout.Statistics statistics = layout.statistics();
		double meanShift = layout.placements().stream().mapToDouble(BiomeLayout.Placement::terrainShift).average().orElse(0.0);
		Finisterra.LOGGER.info("Biome layout: {} of {} cell biomes guaranteed, cell size {} blocks, mean terrain shift {}, terrain read at {} {}, {} ms",
				statistics.guaranteed(), cellTargets.size(), layout.cellSizeBlocks(), String.format(Locale.ROOT, "%.3f", meanShift),
				layout.window().x(), layout.window().z(), (System.nanoTime() - start) / 1_000_000);
		if (statistics.temperatureConflicts() > 0) {
			Finisterra.LOGGER.info("Biome layout: {} cells next to a much warmer or colder one", statistics.temperatureConflicts());
		}
		if (!statistics.unfittingGuarantees().isEmpty()) {
			Finisterra.LOGGER.info("Biome layout: guaranteed biomes without a cell, their terrain is too rare on the island: {}",
					statistics.unfittingGuarantees());
		}
		logCaveSpots(layout.caveSpots());
		if (statistics.unplaced() > 0) {
			Finisterra.LOGGER.warn("The island is too small for every required biome: {} have no cell", statistics.unplaced());
		}
		return layout;
	}

	private static void logCaveSpots(CaveSpots caves) {
		caves.naturalShares().forEach((cave, share) -> {
			List<String> spots = caves.spots().stream()
					.filter(spot -> spot.target().biome().equals(cave))
					.map(spot -> Math.round(spot.x()) + " " + Math.round(spot.z()))
					.toList();
			Finisterra.LOGGER.info("Cave biome {}: {} % of the land naturally, spots at {}", cave, String.format(Locale.ROOT, "%.1f", 100.0 * share),
					spots.isEmpty() ? "none" : spots);
		});
	}
}
