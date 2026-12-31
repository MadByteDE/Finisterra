package de.madbyte.finisterra.worldgen.biome;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.madbyte.finisterra.config.BiomeTier;
import de.madbyte.finisterra.config.BiomeVariety;
import de.madbyte.finisterra.config.ClimateLayout;
import de.madbyte.finisterra.config.FiniteWorldSettings;
import de.madbyte.finisterra.config.InlandWater;
import de.madbyte.finisterra.config.Mountains;
import de.madbyte.finisterra.config.SeaClimate;
import de.madbyte.finisterra.worldgen.island.IslandGeometry;
import de.madbyte.finisterra.worldgen.island.IslandShape;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

class BiomeLayoutTest {
	private static final IslandShape ISLAND = IslandGeometry.of(FiniteWorldSettings.DEFAULT).withCoastSeed(3);
	private static final BiomeLayout.Config CONFIG = new BiomeLayout.Config(128, ClimateLayout.RANDOM, SeaClimate.AUTOMATIC, Mountains.NORMAL,
			InlandWater.NORMAL, BiomeVariety.MORE, false, FiniteWorldSettings.CURRENT_WORLDGEN_VERSION);
	/** Smooth hills of every terrain type and climate. */
	private static final TerrainModel TERRAIN = new TerrainModel((parameter, x, z) -> (float) (0.6 * Math.sin(x / (300.0 + 70 * parameter.ordinal()))
			* Math.cos(z / (260.0 + 50 * parameter.ordinal()))), SurfaceHeight.FLAT);

	@Test
	void everyRequiredBiomeWithFittingTerrainGetsACell() {
		List<BiomeTarget> targets = gridTargets();
		BiomeLayout layout = BiomeLayout.create(ISLAND, CONFIG, targets, List.of(), TERRAIN, BiomeLayoutTest::nearestTarget, 1);

		targets.stream().filter(target -> target.tier() == BiomeTier.REQUIRED)
				.forEach(target -> assertTrue(layout.cellCounts().containsKey(target.biome()), target.biome() + " has no cell"));
		assertEquals(0, layout.statistics().unplaced());
	}

	@Test
	void theSameSeedGivesTheSameLayout() {
		List<BiomeTarget> targets = gridTargets();
		BiomeLayout first = BiomeLayout.create(ISLAND, CONFIG, targets, List.of(), TERRAIN, BiomeLayoutTest::nearestTarget, 5);
		BiomeLayout second = BiomeLayout.create(ISLAND, CONFIG, targets, List.of(), TERRAIN, BiomeLayoutTest::nearestTarget, 5);

		assertEquals(first.placements(), second.placements());
	}

	/** Windswept biomes take only cells whose terrain lies in erosion band 5, which this terrain without erosion never reaches. */
	@Test
	void windsweptBiomesWithoutTheirTerrainGetNoCell() {
		ClimateBox box = new ClimateBox(ClimateRange.FULL, ClimateRange.FULL, new ClimateRange(-0.1F, 1.0F), ClimateRange.SHATTERED_EROSION,
				ClimateRange.FULL);
		List<TargetBox> boxes = List.of(new TargetBox(TargetBox.VANILLA_REGION, box));
		List<BiomeTarget> targets = List.of(new BiomeTarget("test:required", boxes, 10, BiomeTier.REQUIRED),
				new BiomeTarget("test:standard", boxes, 10, BiomeTier.STANDARD));
		TerrainModel lowland = new TerrainModel((parameter, x, z) -> parameter == ClimateParameter.EROSION ? 0.0F : TERRAIN.climate().sample(parameter, x, z),
				SurfaceHeight.FLAT);
		BiomeLayout layout = BiomeLayout.create(ISLAND, CONFIG, targets, List.of(), lowland, BiomeLayoutTest::nearestTarget, 1);

		assertTrue(layout.cellCounts().isEmpty());
	}

	/** The open ocean at the seam has the neutral climate of deep ocean. */
	@Test
	void theSeamIsNeutral() {
		BiomeLayout layout = BiomeLayout.create(ISLAND, CONFIG, gridTargets(), List.of(), TERRAIN, BiomeLayoutTest::nearestTarget, 1);
		double edge = ISLAND.geometry().halfSize() - 1.0;

		assertEquals(0.0F, layout.climate(ClimateParameter.TEMPERATURE, 0.7F, layout.locate(edge, 100.0)), 1.0E-6F);
	}

	/** The sea has no line where the world wraps, neither in its climate nor between the oceans of vanilla and of mods. */
	@Test
	void theSeaContinuesAcrossTheSeam() {
		BiomeLayout.Config config = new BiomeLayout.Config(128, ClimateLayout.RANDOM, SeaClimate.MIXED, Mountains.NORMAL, InlandWater.NORMAL,
				BiomeVariety.MORE, false, FiniteWorldSettings.CURRENT_WORLDGEN_VERSION);
		BiomeLayout layout = BiomeLayout.create(ISLAND, config, gridTargets(), List.of(), TERRAIN, BiomeLayoutTest::nearestTarget, 1);
		double edge = ISLAND.geometry().halfSize();
		for (double z = -edge; z < edge; z += 40.0) {
			assertEquals(layout.climate(ClimateParameter.TEMPERATURE, 0.0F, layout.locate(-edge, z)),
					layout.climate(ClimateParameter.TEMPERATURE, 0.0F, layout.locate(edge, z)), 1.0E-6F);
			assertEquals(layout.oceanRegion(List.of(0, 1), -edge, z), layout.oceanRegion(List.of(0, 1), edge, z));
		}
	}

	@Test
	void moreCaveWeightOnlyAddsSpots() {
		List<Double> usual = caveSpots(10);
		List<Double> more = caveSpots(40);

		assertTrue(more.size() > usual.size());
		assertEquals(usual, more.subList(0, usual.size()));
	}

	/** The x of the spots of a cave biome that the terrain never forms by itself. */
	private static List<Double> caveSpots(int weight) {
		ClimateBox box = new ClimateBox(ClimateRange.FULL, ClimateRange.FULL, ClimateRange.FULL, ClimateRange.FULL, ClimateRange.FULL);
		CaveTarget cave = new CaveTarget("test:cave", List.of(new TargetBox(1, box)), BiomeTier.STANDARD, weight, false, true);
		BiomeLookup lookup = (region, climate, depth) -> region == 1 ? cave.biome() : nearestTarget(region, climate, depth);
		return BiomeLayout.create(ISLAND, CONFIG, gridTargets(), List.of(cave), TERRAIN, lookup, 1).caveSpots().spots().stream()
				.map(CaveSpots.Spot::x).toList();
	}

	/** Targets in a 3 × 3 grid of temperature and erosion, the middle erosion row required. */
	private static List<BiomeTarget> gridTargets() {
		List<BiomeTarget> targets = new ArrayList<>();
		float[] bounds = {-1.0F, -0.2F, 0.2F, 1.0F};
		for (int t = 0; t < 3; t++) {
			for (int e = 0; e < 3; e++) {
				ClimateBox box = new ClimateBox(new ClimateRange(bounds[t], bounds[t + 1]), ClimateRange.FULL, new ClimateRange(-0.1F, 1.0F),
						new ClimateRange(bounds[e], bounds[e + 1]), ClimateRange.FULL);
				BiomeTier tier = e == 1 ? BiomeTier.REQUIRED : BiomeTier.STANDARD;
				targets.add(new BiomeTarget("test:biome_" + t + "_" + e, List.of(new TargetBox(TargetBox.VANILLA_REGION, box)), 10, tier));
			}
		}
		return targets;
	}

	private static String nearestTarget(int region, float[] climate, float depth) {
		return "test:biome_" + band(climate[ClimateParameter.TEMPERATURE.ordinal()]) + "_" + band(climate[ClimateParameter.EROSION.ordinal()]);
	}

	private static int band(float value) {
		return value < -0.2F ? 0 : value < 0.2F ? 1 : 2;
	}
}
