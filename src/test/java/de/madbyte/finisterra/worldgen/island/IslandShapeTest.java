package de.madbyte.finisterra.worldgen.island;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.madbyte.finisterra.config.BiomeVariety;
import de.madbyte.finisterra.config.ClimateLayout;
import de.madbyte.finisterra.config.FiniteWorldSettings;
import de.madbyte.finisterra.config.InlandWater;
import de.madbyte.finisterra.config.Mountains;
import de.madbyte.finisterra.config.RockFrequency;
import de.madbyte.finisterra.config.SeaClimate;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

class IslandShapeTest {
	private static final float LAND = 0.3F;

	@Test
	void theOuterMarginIsUniformOpenOcean() {
		for (long seed = 0; seed < 20; seed++) {
			IslandShape shape = IslandGeometry.of(FiniteWorldSettings.DEFAULT).withCoastSeed(seed);
			int edge = shape.geometry().halfSize() - 1;
			for (int along = -edge; along <= edge; along += 64) {
				assertEquals(IslandShape.OPEN_OCEAN_CONTINENTALNESS, continentalness(shape, edge, along));
				assertEquals(IslandShape.OPEN_OCEAN_CONTINENTALNESS, continentalness(shape, along, -edge));
			}
		}
	}

	@Test
	void theCenterKeepsTheTerrain() {
		IslandShape shape = IslandGeometry.of(FiniteWorldSettings.DEFAULT).withCoastSeed(1);

		assertEquals(LAND, continentalness(shape, 0, 0));
	}

	/** Every ray from the center crosses the shoreline once, in the land part of the world. */
	@Test
	void everyRayReachesTheSea() {
		FiniteWorldSettings settings = new FiniteWorldSettings(48, 4, 0, 50, 200, FiniteWorldSettings.AUTOMATIC, ClimateLayout.RANDOM,
				SeaClimate.AUTOMATIC, Mountains.NORMAL, InlandWater.NORMAL, BiomeVariety.NORMAL, true, true, RockFrequency.NORMAL, true, List.of(), "",
				Map.of(), Map.of(), FiniteWorldSettings.CURRENT_WORLDGEN_VERSION);
		IslandShape shape = IslandGeometry.of(settings).withCoastSeed(7);
		int halfSize = shape.geometry().halfSize();
		for (int ray = 0; ray < 64; ray++) {
			double angle = 2.0 * Math.PI * ray / 64;
			double lastLand = 0.0;
			for (int distance = 0; distance < halfSize; distance += 4) {
				int x = (int) (Math.cos(angle) * distance);
				int z = (int) (Math.sin(angle) * distance);
				if (continentalness(shape, x, z) > IslandShape.SHORE_CONTINENTALNESS) {
					lastLand = Math.max(Math.abs(x), Math.abs(z));
				}
			}
			assertTrue(lastLand > 0.0 && lastLand < halfSize - settings.oceanMarginChunks() * 16, "ray " + ray + " ends at " + lastLand);
		}
	}

	/** Low terrain behind the shore keeps no strip of land at the shoreline: the floor seawards never rises above it. */
	@Test
	void depressionsAtTheShoreOpenIntoTheSea() {
		IslandShape shape = IslandGeometry.of(FiniteWorldSettings.DEFAULT).withCoastSeed(1);
		float depression = -0.4F;
		for (double position = -2.0; position < 0.5; position += 0.05) {
			assertTrue(shape.continentalness(depression, position) <= depression, "position " + position);
		}
	}

	/** The margin holds a mushroom islet with a flat top, unless mushroom fields are off. */
	@Test
	void mushroomIsletsRiseInTheMarginOnlyWithTheirBiome() {
		FiniteWorldSettings settings = FiniteWorldSettings.DEFAULT;
		FiniteWorldSettings without = new FiniteWorldSettings(settings.islandChunks(), settings.oceanMarginChunks(), settings.islandRoundness(),
				settings.outlineDeformation(), settings.headlandReach(), settings.biomeCellChunks(), settings.climateLayout(), settings.seaClimate(),
				settings.mountains(), settings.inlandWater(), settings.biomeVariety(), true, true, RockFrequency.NORMAL, true, List.of(), "", Map.of(),
				Map.of("minecraft:mushroom_fields", settings.ruleFor("minecraft:mushroom_fields").withEnabled(false)), settings.worldgenVersion());

		assertTrue(lowestContinentalness(IslandGeometry.of(settings).withCoastSeed(3)) <= -1.1F);
		assertEquals(IslandShape.OPEN_OCEAN_CONTINENTALNESS, lowestContinentalness(IslandGeometry.of(without).withCoastSeed(3)));
	}

	private static float lowestContinentalness(IslandShape shape) {
		int halfSize = shape.geometry().halfSize();
		float lowest = Float.MAX_VALUE;
		for (int x = -halfSize; x < halfSize; x += 4) {
			for (int z = -halfSize; z < halfSize; z += 4) {
				lowest = Math.min(lowest, continentalness(shape, x, z));
			}
		}
		return lowest;
	}

	private static float continentalness(IslandShape shape, int x, int z) {
		return shape.continentalness(LAND, shape.coastPosition(x, z), shape.isletDepth(x, z));
	}
}
