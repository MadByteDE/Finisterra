package de.madbyte.finisterra.worldgen.structure;

import de.madbyte.finisterra.VersionCompat;
import de.madbyte.finisterra.worldgen.structure.StructureGuarantee.Spot;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.IntBinaryOperator;
import java.util.function.Supplier;
import java.util.stream.Stream;

import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.world.level.biome.Biome;

/** The biomes in a chunk before a structure's generation is run, per column and shared by all sets, as the surface costs a whole noise column. */
final class ColumnBiomes {
	/** Besides the surface: sea level, caves, trial chambers and ancient cities. */
	private static final int[] SAMPLE_HEIGHTS = {63, 0, -32, -52};

	private final VersionCompat.BiomeAt biomes;
	private final IntBinaryOperator surfaceHeight;
	private final Supplier<List<Spot>> samples;
	private final Map<Long, List<Holder<Biome>>> belowSurface = new HashMap<>();
	private final Map<Long, Holder<Biome>> atSurface = new HashMap<>();
	/** Computed in parallel when the first surface is asked for. */
	private Map<Long, Integer> sampleSurfaces;

	/** {@code surfaceHeight} is called from several threads. */
	ColumnBiomes(VersionCompat.BiomeAt biomes, IntBinaryOperator surfaceHeight, Supplier<List<Spot>> samples) {
		this.biomes = biomes;
		this.surfaceHeight = surfaceHeight;
		this.samples = samples;
	}

	/** Tests the chunk center and, for jigsaw structures, near the corner; can miss starts near biome borders. */
	boolean has(Spot spot, Set<Holder<Biome>> wanted) {
		return has(spot.centerX(), spot.centerZ(), wanted) || has(spot.cornerX(), spot.cornerZ(), wanted);
	}

	/** Structures may start below the surface. */
	private boolean has(int blockX, int blockZ, Set<Holder<Biome>> wanted) {
		long column = VersionCompat.pack(blockX, blockZ);
		if (belowSurface.computeIfAbsent(column, key -> biomesBelowSurface(blockX, blockZ)).stream().anyMatch(wanted::contains)) {
			return true;
		}
		// Surface structures on hills start well above sea level, where the biome can differ from the one below.
		return wanted.contains(atSurface.computeIfAbsent(column, key -> surfaceBiome(blockX, blockZ)));
	}

	private List<Holder<Biome>> biomesBelowSurface(int blockX, int blockZ) {
		List<Holder<Biome>> found = new ArrayList<>(SAMPLE_HEIGHTS.length);
		for (int height : SAMPLE_HEIGHTS) {
			found.add(biomeAt(blockX, height, blockZ));
		}
		return found;
	}

	private Holder<Biome> surfaceBiome(int blockX, int blockZ) {
		Integer sampled = sampleSurfaces().get(VersionCompat.pack(blockX, blockZ));
		int surface = sampled != null ? sampled : surfaceHeight.applyAsInt(blockX, blockZ);
		return biomeAt(blockX, surface, blockZ);
	}

	/** Both columns of every sample; a set without a fitting biome reads them all. */
	private Map<Long, Integer> sampleSurfaces() {
		if (sampleSurfaces == null) {
			List<int[]> columns = samples.get().stream()
					.flatMap(spot -> Stream.of(new int[] {spot.centerX(), spot.centerZ()}, new int[] {spot.cornerX(), spot.cornerZ()}))
					.toList();
			List<Integer> heights = Parallel.map(columns, column -> surfaceHeight.applyAsInt(column[0], column[1]));
			sampleSurfaces = new HashMap<>();
			for (int i = 0; i < columns.size(); i++) {
				sampleSurfaces.put(VersionCompat.pack(columns.get(i)[0], columns.get(i)[1]), heights.get(i));
			}
		}
		return sampleSurfaces;
	}

	private Holder<Biome> biomeAt(int blockX, int blockY, int blockZ) {
		return biomes.at(QuartPos.fromBlock(blockX), QuartPos.fromBlock(blockY), QuartPos.fromBlock(blockZ));
	}
}
