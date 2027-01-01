package de.madbyte.finisterra.worldgen.biome;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.madbyte.finisterra.config.BiomeTier;

import java.util.List;
import java.util.Map;
import java.util.function.DoubleBinaryOperator;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;

class HollowSpotTest {
	private static final List<BiomeTarget> BIOMES = List.of(biome("frozen", -1.0F, -0.45F), biome("warm", 0.2F, 0.55F), biome("hot", 0.55F, 1.0F));

	/** Two craters, a temperate one with its middle at 105, -43 and a frozen one 400 blocks to the west; the hot biome gets none. */
	@Test
	void biomesGetTheMiddleOfAHollowInTheirClimate() {
		List<HollowSpot> spots = place(craters(60.0, 0.0));

		assertEquals(Map.of("frozen", -295L, "warm", 105L),
				spots.stream().collect(Collectors.toMap(HollowSpot::biome, spot -> 5 * Math.round(spot.x() / 5.0))));
		HollowSpot spot = spots.getFirst();
		assertEquals(-43.0, spot.z(), 4.0);
		assertEquals(spot.biome(), spot.biomeAt(spot.x() + 20.0, spot.z(), 65.0, 0.0));
		assertEquals("around", spot.biomeAt(spot.x() + 20.0, spot.z(), 70.0, 0.0), "too high for the distance");
		assertNull(spot.biomeAt(spot.x() + 57.0, spot.z(), 60.0, 0.0));
	}

	@Test
	void hollowsAreHighAndMostlyEnclosed() {
		assertEquals(2, place(craters(60.0, 0.25)).size());
		assertTrue(place(craters(60.0, 0.5)).isEmpty(), "half open");
		assertTrue(place(craters(10.0, 0.0)).isEmpty(), "too low");
	}

	private static List<HollowSpot> place(DoubleBinaryOperator height) {
		return HollowSpot.place(BIOMES, 512.0, height, (x, z) -> x < -95.0 ? -0.7 : 0.0, 1);
	}

	private static BiomeTarget biome(String id, float coldest, float warmest) {
		ClimateBox climate = ClimateBox.UNCONSTRAINED.with(ClimateParameter.TEMPERATURE, new ClimateRange(coldest, warmest));
		return new BiomeTarget(id, List.of(new TargetBox(TargetBox.VANILLA_REGION, climate)), 10, BiomeTier.RANDOM, false, "around");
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
