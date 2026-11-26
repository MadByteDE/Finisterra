package de.madbyte.finisterra.worldgen.island;

import java.util.Optional;

import org.jspecify.annotations.Nullable;

/**
 * The island of one world: the geometry from the settings, seeded once the terrain is compiled with the world seed.
 * The terrain and the biome source share it, so both see the same coast.
 */
public final class IslandProvider {
	private final IslandGeometry geometry;
	private volatile @Nullable Seeded current;

	private record Seeded(long seed, IslandShape shape) {
	}

	public IslandProvider(IslandGeometry geometry) {
		this.geometry = geometry;
	}

	public IslandGeometry geometry() {
		return geometry;
	}

	/** The island with the coast of this seed; the same instance for every function compiled with it. */
	public IslandShape forSeed(long coastSeed) {
		Seeded seeded = current;
		if (seeded == null || seeded.seed() != coastSeed) {
			seeded = new Seeded(coastSeed, geometry.withCoastSeed(coastSeed));
			current = seeded;
		}
		return seeded.shape();
	}

	/** The island last seeded, empty before the terrain is compiled. */
	public Optional<IslandShape> current() {
		Seeded seeded = current;
		return seeded == null ? Optional.empty() : Optional.of(seeded.shape());
	}
}
