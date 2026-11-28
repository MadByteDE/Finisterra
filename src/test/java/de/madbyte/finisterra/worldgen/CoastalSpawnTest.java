package de.madbyte.finisterra.worldgen;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;

class CoastalSpawnTest {
	private static final int SEA_LEVEL = 63;
	private static final CoastalSpawn.Point AT_CLIFF = new CoastalSpawn.Point(0, 0);
	private static final CoastalSpawn.Point GENTLE = new CoastalSpawn.Point(1000, 0);

	@Test
	void prefersABeachAwayFromACliff() {
		// A hillside rises 20 blocks inland of the first beach.
		CoastalSpawn.Surface surface = (x, z) -> x > 20 && x < 100 ? 100 : 65;
		assertEquals(Optional.of(GENTLE), CoastalSpawn.pick(List.of(AT_CLIFF, GENTLE), point -> true, surface, SEA_LEVEL));
	}
}
