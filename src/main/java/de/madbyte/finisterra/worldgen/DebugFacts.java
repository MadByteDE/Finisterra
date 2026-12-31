package de.madbyte.finisterra.worldgen;

import de.madbyte.finisterra.config.FiniteWorldSettings;
import de.madbyte.finisterra.world.WorldBounds;
import de.madbyte.finisterra.worldgen.biome.BiomeLayout;
import de.madbyte.finisterra.worldgen.biome.ClimateParameter;
import de.madbyte.finisterra.worldgen.biome.TerrainWindow;
import de.madbyte.finisterra.worldgen.island.IslandShape;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

import net.minecraft.world.level.biome.OverworldBiomeBuilder;
import net.minecraft.world.level.levelgen.NoiseRouterData;

/**
 * The island's lines for F3, as answers to what we ask when testing: where the shore is, what the cell wanted against
 * what generated, and where the terrain comes from in the vanilla world.
 */
final class DebugFacts {
	private static final String VANILLA_NAMESPACE = "minecraft:";

	private DebugFacts() {
	}

	/** @param biome the biome at the position, as the world chooses it */
	static Map<String, String> at(BiomeLayout layout, FiniteWorldSettings settings, int blockX, int blockZ, String biome) {
		BiomeLayout.CellLookup cell = layout.locate(blockX, blockZ);
		int seam = (int) new WorldBounds(settings.worldBlocks()).distanceToEdge(blockX, blockZ);
		TerrainWindow window = layout.window();
		Map<String, String> facts = new LinkedHashMap<>();
		facts.put("Shore", shore(layout.shape(), cell.coastPosition(), blockX, blockZ) + ", seam " + seam + " blocks away");
		facts.put("Cell", cellResult(layout.target(cell), biome));
		facts.put("Vanilla terrain", "at " + (blockX + window.x()) + " " + (blockZ + window.z()) + shifted(cell));
		return facts;
	}

	/** What vanilla's multi-noise source shows, for the climate by {@link ClimateParameter} ordinal. */
	static Map<String, String> builder(float[] climate) {
		OverworldBiomeBuilder builder = new OverworldBiomeBuilder();
		Map<String, String> facts = new LinkedHashMap<>();
		float peaksAndValleys = NoiseRouterData.peaksAndValleys(climate[ClimateParameter.WEIRDNESS.ordinal()]);
		facts.put("Peaks/Valleys", OverworldBiomeBuilder.getDebugStringForPeaksAndValleys(peaksAndValleys));
		facts.put("Continents", builder.getDebugStringForContinentalness(climate[ClimateParameter.CONTINENTALNESS.ordinal()]));
		facts.put("Erosion", builder.getDebugStringForErosion(climate[ClimateParameter.EROSION.ordinal()]));
		facts.put("Temperature", builder.getDebugStringForTemperature(climate[ClimateParameter.TEMPERATURE.ordinal()]));
		facts.put("Humidity", builder.getDebugStringForHumidity(climate[ClimateParameter.HUMIDITY.ordinal()]));
		return facts;
	}

	private static String shore(IslandShape shape, double coastPosition, int blockX, int blockZ) {
		String islet = shape.isletDepth(blockX, blockZ) > 0.0 ? ", mushroom islet" : "";
		if (coastPosition == Double.NEGATIVE_INFINITY) {
			return "open ocean" + islet;
		}
		if (coastPosition == Double.POSITIVE_INFINITY) {
			return "inland, out of the coast's reach";
		}
		if (coastPosition < 0.0) {
			return "sea floor off the coast" + islet;
		}
		long blocks = Math.round(shape.blocksBehindShore(coastPosition));
		return (blocks >= 0 ? "~" + blocks + " blocks inland" : "~" + -blocks + " blocks out") + islet;
	}

	/** The cell's target against the biome here; terrain biomes such as rivers, beaches and peaks differ on purpose. */
	private static String cellResult(Optional<String> target, String biome) {
		if (target.isEmpty()) {
			return "none (open sea or seam), here " + shortName(biome);
		}
		String verdict = target.get().equals(biome) ? " = " : " ≠ ";
		return "target " + shortName(target.get()) + verdict + "here " + shortName(biome);
	}

	/** Cell cores may shift the vanilla climate, so the terrain in them can differ from the vanilla one. */
	private static String shifted(BiomeLayout.CellLookup cell) {
		return cell.terrainStrength() > 0.0
				? String.format(Locale.ROOT, ", cell core %.0f %%", 100.0 * cell.terrainStrength())
				: ", outside cell cores";
	}

	private static String shortName(String biome) {
		return biome.startsWith(VANILLA_NAMESPACE) ? biome.substring(VANILLA_NAMESPACE.length()) : biome;
	}
}
