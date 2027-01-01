package de.madbyte.finisterra.worldgen.biome;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Set;
import java.util.function.DoubleBinaryOperator;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;

class HollowSpotTest {
	/** Two craters, one with its middle at 105, -43 and one 400 blocks to the west: each of two biomes gets one, a third none. */
	@Test
	void spotsLieInTheMiddleOfHollows() {
		List<HollowSpot> spots = HollowSpot.place(List.of("test:a", "test:b", "test:c"), 512.0, craters(60.0, 0.0), 1);

		assertEquals(Set.of(105L, -295L), spots.stream().map(spot -> 5 * Math.round(spot.x() / 5.0)).collect(Collectors.toSet()));
		assertEquals(2, spots.stream().map(HollowSpot::biome).distinct().count());
		HollowSpot spot = spots.getFirst();
		assertEquals(-43.0, spot.z(), 4.0);
		assertTrue(spot.contains(spot.x() + 20.0, spot.z(), 65.0));
		assertFalse(spot.contains(spot.x() + 20.0, spot.z(), 70.0), "too high for the distance");
	}

	@Test
	void hollowsAreHighAndMostlyEnclosed() {
		assertEquals(1, HollowSpot.place(List.of("test:a"), 512.0, craters(60.0, 0.25), 1).size());
		assertTrue(HollowSpot.place(List.of("test:a"), 512.0, craters(60.0, 0.5), 1).isEmpty(), "half open");
		assertTrue(HollowSpot.place(List.of("test:a"), 512.0, craters(10.0, 0.0), 1).isEmpty(), "too low");
	}

	/** Flat up to 12 blocks from the middle, then rising up to a rim 40 blocks away and falling outside; no rim in the open share. */
	private static DoubleBinaryOperator craters(double floor, double openShare) {
		return (x, z) -> {
			double dx = x < -95.0 ? x + 295.0 : x - 105.0;
			double distance = Math.hypot(dx, z + 43.0);
			if (Math.abs(Math.atan2(z + 43.0, dx)) < Math.PI * openShare) {
				return floor - 0.1 * distance;
			}
			return distance < 40.0 ? floor + Math.max(0.0, distance - 12.0) : floor + 28.0 - 0.1 * (distance - 40.0);
		};
	}
}
