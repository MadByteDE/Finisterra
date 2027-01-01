package de.madbyte.finisterra.worldgen;

import static org.junit.jupiter.api.Assertions.assertEquals;

import de.madbyte.finisterra.VersionCompat;
import de.madbyte.finisterra.config.BiomeRule;
import de.madbyte.finisterra.config.BiomeTier;
import de.madbyte.finisterra.config.BiomeVariety;
import de.madbyte.finisterra.config.ClimateLayout;
import de.madbyte.finisterra.config.FiniteWorldSettings;
import de.madbyte.finisterra.config.InlandWater;
import de.madbyte.finisterra.config.Mountains;
import de.madbyte.finisterra.config.RockFrequency;
import de.madbyte.finisterra.config.SeaClimate;
import de.madbyte.finisterra.world.WorldBounds;
import de.madbyte.finisterra.worldgen.biome.BiomeLayout;
import de.madbyte.finisterra.worldgen.biome.CaveSpots;
import de.madbyte.finisterra.worldgen.biome.ClimateParameter;
import de.madbyte.finisterra.worldgen.biome.SurfaceHeight;
import de.madbyte.finisterra.worldgen.biome.TerrainModel;
import de.madbyte.finisterra.worldgen.island.IslandGeometry;
import de.madbyte.finisterra.worldgen.island.IslandShape;
import de.madbyte.finisterra.worldgen.structure.StructureGuarantee;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Function;

import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.biome.MultiNoiseBiomeSourceParameterList;

import org.junit.jupiter.api.Test;

/**
 * Worlds keep generating the same terrain once released (AGENTS.md). This pins the island shape, the coastal profile,
 * the biome layout with its cave spots and climate, the stronghold, the spawn candidates and the structure planner,
 * built from vanilla's biome list on a synthetic terrain. The entries with current settings follow intended changes until
 * their worldgen version is released; those of released versions (1.0, 1.1, 1.2, 1.3, 1.3.2) never change.
 */
class WorldStabilityTest {
	/** Per settings, for both {@link #SEEDS}; one set per Minecraft version: 1.21.1 lacks newer biomes, 26.4 measures climate distances differently. */
	//? if >26.3 {
	private static final Map<String, List<Long>> FINGERPRINTS = Map.ofEntries(
			Map.entry("default", List.of(-1956734895781632827L, -3584072361613880794L)),
			Map.entry("small", List.of(-1971422693864141178L, 6645694615366621527L)),
			Map.entry("1.0 default", List.of(105609233496216979L, -2045979313266959353L)),
			Map.entry("1.0 small", List.of(6170766382298939199L, -5039290700904054767L)),
			Map.entry("1.1 default", List.of(-9209953678953708745L, -529794020852331099L)),
			Map.entry("1.1 small", List.of(-6427398603684941829L, 94718703389619042L)),
			Map.entry("1.2 default", List.of(-2398732452004313819L, 6714942677333643002L)),
			Map.entry("1.2 small", List.of(8172977835367270464L, 5281266643410489257L)),
			Map.entry("1.3 default", List.of(4057828300255509559L, 3830859931007435523L)),
			Map.entry("1.3 small", List.of(1053374167115360958L, 6319986963111084661L)),
			Map.entry("1.3.2 default", List.of(4057828300255509559L, 3830859931007435523L)),
			Map.entry("1.3.2 small", List.of(1053374167115360958L, 6319986963111084661L)));
	//?} else if >=26.1 {
	/*private static final Map<String, List<Long>> FINGERPRINTS = Map.ofEntries(
			Map.entry("default", List.of(7777642521110145625L, -2992809002897575826L)),
			Map.entry("small", List.of(-1971422693864141178L, 5182578451969774029L)),
			Map.entry("1.0 default", List.of(105609233496216979L, -2045979313266959353L)),
			Map.entry("1.0 small", List.of(-7782066991618931269L, -5039290700904054767L)),
			Map.entry("1.1 default", List.of(-6420219434959204671L, -7659004517633729723L)),
			Map.entry("1.1 small", List.of(6572927215604540090L, 94718703389619042L)),
			Map.entry("1.2 default", List.of(5642071591627552078L, -6069342169636599369L)),
			Map.entry("1.2 small", List.of(8172977835367270464L, 5281266643410489257L)),
			Map.entry("1.3 default", List.of(4057828300255509559L, 6287642745418678030L)),
			Map.entry("1.3 small", List.of(1053374167115360958L, 1012804702997726651L)),
			Map.entry("1.3.2 default", List.of(4057828300255509559L, 6287642745418678030L)),
			Map.entry("1.3.2 small", List.of(1053374167115360958L, 1012804702997726651L)));
	*///?} else {
	/*private static final Map<String, List<Long>> FINGERPRINTS = Map.ofEntries(
			Map.entry("default", List.of(5283233043202486062L, 4356270678278378599L)),
			Map.entry("small", List.of(-8482467663922105346L, 1309727972006230140L)),
			Map.entry("1.0 default", List.of(752538273126325533L, -6763194927909363335L)),
			Map.entry("1.0 small", List.of(1070091366222748382L, 5488515049506172891L)),
			Map.entry("1.1 default", List.of(-7755299486010713957L, 5515710435563204036L)),
			Map.entry("1.1 small", List.of(8298815069195211319L, -3546815927810837137L)),
			Map.entry("1.2 default", List.of(-2635744701745931878L, -3268713489398046907L)),
			Map.entry("1.2 small", List.of(7032747082403506066L, 119622519120339355L)),
			Map.entry("1.3 default", List.of(-8956196961140293967L, -8034149735344742208L)),
			Map.entry("1.3 small", List.of(5756926592768660291L, 2371795948695069817L)),
			Map.entry("1.3.2 default", List.of(-8956196961140293967L, -8034149735344742208L)),
			Map.entry("1.3.2 small", List.of(5756926592768660291L, 2371795948695069817L)));
	*///?}
	private static final long[] SEEDS = {12345L, -5784341478279296692L};
	private static final FiniteWorldSettings SMALL = new FiniteWorldSettings(48, 16, 60, 40, 150, FiniteWorldSettings.AUTOMATIC,
			ClimateLayout.WARM_CENTER, SeaClimate.AUTOMATIC, Mountains.MORE, InlandWater.MORE, BiomeVariety.MORE, true, true, RockFrequency.NORMAL, true,
			List.of(), "", Map.of(), Map.of(), FiniteWorldSettings.CURRENT_WORLDGEN_VERSION);
	/**
	 * Worlds of 1.0.x as they decode now: missing fields keep the old behavior, and the rules they stored keep the weights of
	 * then. Their values on 26.3 and 1.21.1 are those of 1.0.1 and never change; on 26.4 vanilla measures climate distances
	 * differently.
	 */
	private static final Map<String, BiomeRule> RULES_BEFORE_1_4 = Map.of("minecraft:plains", new BiomeRule(true, BiomeTier.REQUIRED, 80),
			"minecraft:cherry_grove", new BiomeRule(true, BiomeTier.REQUIRED, 8), "minecraft:meadow", new BiomeRule(true, BiomeTier.STANDARD, 15),
			"minecraft:flower_forest", new BiomeRule(true, BiomeTier.STANDARD, 15),
			"minecraft:sunflower_plains", new BiomeRule(true, BiomeTier.RANDOM, 15));
	private static final Map<String, BiomeRule> RULES_1_0 = new TreeMap<>(RULES_BEFORE_1_4);

	static {
		RULES_1_0.put("minecraft:ice_spikes", new BiomeRule(true, BiomeTier.RANDOM, 5));
	}

	private static final FiniteWorldSettings DEFAULT_1_0 = new FiniteWorldSettings(96, 16, 75, 25, 100, FiniteWorldSettings.AUTOMATIC,
			ClimateLayout.RANDOM, SeaClimate.AUTOMATIC, Mountains.NORMAL, InlandWater.NORMAL, BiomeVariety.NORMAL, true, true, RockFrequency.OFF, true,
			List.of(), "", Map.of(), RULES_1_0, FiniteWorldSettings.FIRST_WORLDGEN_VERSION);
	private static final FiniteWorldSettings SMALL_1_0 = new FiniteWorldSettings(48, 16, 60, 40, 150, FiniteWorldSettings.AUTOMATIC,
			ClimateLayout.WARM_CENTER, SeaClimate.AUTOMATIC, Mountains.MORE, InlandWater.MORE, BiomeVariety.MORE, true, true, RockFrequency.OFF, true,
			List.of(), "", Map.of(), RULES_1_0, FiniteWorldSettings.FIRST_WORLDGEN_VERSION);
	/** Released worldgen versions after 1.0, by release: today's default and small settings with that version. */
	private static final Map<String, Released> RELEASED = Map.of("1.1", new Released(1, FiniteWorldSettings.LEGACY_OUTLINE_DEFORMATION),
			"1.2", new Released(2, FiniteWorldSettings.LEGACY_OUTLINE_DEFORMATION), "1.3", new Released(3, 15), "1.3.2", new Released(4, 15));
	private static final Map<String, FiniteWorldSettings> SETTINGS = settings();
	private static final Function<ResourceKey<Biome>, String> ID_OF = key -> key.identifier().toString();
	/** Hills of every terrain type and climate; the real terrain is vanilla's, which this test does not cover. */
	private static final TerrainModel TERRAIN = new TerrainModel(
			(parameter, x, z) -> (float) (0.9 * Math.sin(x / 173.0 + parameter.ordinal()) * Math.cos(z / 131.0 - parameter.ordinal())),
			SurfaceHeight.FLAT);

	@Test
	void worldsGenerateTheSame() {
		Map<String, List<Long>> fingerprints = new TreeMap<>();
		SETTINGS.forEach((name, settings) -> fingerprints.put(name, Arrays.stream(SEEDS).mapToObj(seed -> fingerprint(settings, seed)).toList()));
		assertEquals(new TreeMap<>(FINGERPRINTS), fingerprints);
	}

	/** If a default changes later, the released versions need their settings of then here instead of today's. */
	private static Map<String, FiniteWorldSettings> settings() {
		Map<String, FiniteWorldSettings> settings = new TreeMap<>(Map.of("default", FiniteWorldSettings.DEFAULT, "small", SMALL,
				"1.0 default", DEFAULT_1_0, "1.0 small", SMALL_1_0));
		RELEASED.forEach((release, released) -> {
			settings.put(release + " default", withWorldgenVersion(FiniteWorldSettings.DEFAULT, released.worldgenVersion(),
					released.defaultOutlineDeformation()));
			settings.put(release + " small", withWorldgenVersion(SMALL, released.worldgenVersion(), SMALL.outlineDeformation()));
		});
		return settings;
	}

	/** A release's worldgen version and the outline deformation its new worlds started with. */
	private record Released(int worldgenVersion, int defaultOutlineDeformation) {
	}

	private static FiniteWorldSettings withWorldgenVersion(FiniteWorldSettings s, int version, int outlineDeformation) {
		return new FiniteWorldSettings(s.islandChunks(), s.oceanMarginChunks(), s.islandRoundness(), outlineDeformation, s.headlandReach(),
				s.biomeCellChunks(), s.climateLayout(), s.seaClimate(), s.mountains(), s.inlandWater(), s.biomeVariety(), s.wrapping(), s.coastalSpawn(),
				s.rockFormations(), s.guaranteeStructures(), s.unguaranteedStructures(), s.singleBiome(), s.hollowBiomes(),
				RULES_BEFORE_1_4, version);
	}

	private static long fingerprint(FiniteWorldSettings settings, long seed) {
		List<Climate.ParameterList<ResourceKey<Biome>>> island = BiomeParameters.withCaveContinentalnessShift(List.of(overworld()), ID_OF,
				FiniteNoiseSettings.CAVE_CONTINENTALNESS_SHIFT);
		Set<String> withoutCells = BiomeParameters.withoutCells(island, ID_OF, BiomeParameters.LINEAR_BIOMES);
		List<Climate.ParameterList<ResourceKey<Biome>>> enabled = BiomeParameters.withoutDisabledBiomes(island, ID_OF, settings,
				BiomeParameters.LINEAR_BIOMES);
		IslandShape shape = IslandGeometry.of(settings).withCoastSeed(seed ^ 0x5DEECE66DL);
		BiomeLayout.Config config = new BiomeLayout.Config(settings.biomeCellChunks() * 16, settings.climateLayout(), settings.seaClimate(),
				settings.mountains(), settings.inlandWater(), settings.biomeVariety(), true, settings.worldgenVersion());
		BiomeLayout layout = BiomeLayout.create(shape, config, BiomeParameters.cellTargets(island, ID_OF, settings, withoutCells, Set.of()),
				BiomeParameters.caveTargets(island, ID_OF, settings, Set.of()), TERRAIN,
				(region, climate, depth) -> ID_OF.apply(enabled.get(region).findValue(target(climate, depth))), seed);

		long hash = 17;
		for (BiomeLayout.Placement placement : layout.placements()) {
			hash = mix(hash, placement.biome(), placement.region(), placement.x(), placement.z(), placement.terrainShift());
		}
		for (Map.Entry<String, Double> share : new TreeMap<>(layout.statistics().surfaceShares()).entrySet()) {
			hash = mix(hash, share.getKey(), share.getValue());
		}
		for (CaveSpots.Spot spot : layout.caveSpots().spots()) {
			hash = mix(hash, spot.target().biome(), spot.x(), spot.z(), Arrays.hashCode(spot.shift()), Arrays.hashCode(spot.phases()));
		}
		int half = settings.worldBlocks() / 2;
		for (int x = -half; x < half; x += 37) {
			for (int z = -half; z < half; z += 41) {
				double coast = shape.coastPosition(x, z);
				BiomeLayout.CellLookup cell = layout.locate(x, z);
				float continentalness = TERRAIN.climate().sample(ClimateParameter.CONTINENTALNESS, x, z);
				hash = mix(hash, coast, shape.isletDepth(x, z), shape.continentalness(continentalness, coast, shape.isletDepth(x, z)),
						shape.erosion(TERRAIN.climate().sample(ClimateParameter.EROSION, x, z), coast));
				for (ClimateParameter parameter : ClimateParameter.values()) {
					hash = mix(hash, layout.climate(parameter, TERRAIN.climate().sample(parameter, x, z), cell));
				}
				CaveSpots.Spot spot = layout.caveSpots().spotAt(x, z);
				hash = mix(hash, layout.region(cell), spot == null ? "" : spot.target().biome());
			}
		}

		ChunkPos stronghold = StrongholdRings.singleStart(new WorldBounds(settings.worldBlocks()), seed);
		hash = mix(hash, VersionCompat.chunkX(stronghold), VersionCompat.chunkZ(stronghold));
		for (CoastalSpawn.Point point : CoastalSpawn.candidates(shape, seed).subList(0, 64)) {
			hash = mix(hash, point.x(), point.z());
		}

		List<StructureGuarantee.Candidate> candidates = layout.placements().stream()
				.map(placement -> new StructureGuarantee.Candidate(new StructureGuarantee.Spot((int) placement.x() >> 4, (int) placement.z() >> 4), 0))
				.toList();
		StructureGuarantee.Request request = new StructureGuarantee.Request(List.of(), candidates, 4, 8, List.of(), 0, 64);
		StructureGuarantee.Result result = StructureGuarantee.plan(request, spot -> true, spot -> (spot.chunkX() + spot.chunkZ()) % 3 != 0,
				new Random(seed));
		for (StructureGuarantee.Spot spot : result.starts()) {
			hash = mix(hash, spot.chunkX(), spot.chunkZ());
		}
		return hash;
	}

	static Climate.ParameterList<ResourceKey<Biome>> overworld() {
		return MultiNoiseBiomeSourceParameterList.knownPresets().entrySet().stream()
				.filter(entry -> entry.getKey().toString().contains("overworld"))
				.findFirst()
				.orElseThrow()
				.getValue();
	}

	private static Climate.TargetPoint target(float[] climate, float depth) {
		return Climate.target(climate[ClimateParameter.TEMPERATURE.ordinal()], climate[ClimateParameter.HUMIDITY.ordinal()],
				climate[ClimateParameter.CONTINENTALNESS.ordinal()], climate[ClimateParameter.EROSION.ordinal()], depth,
				climate[ClimateParameter.WEIRDNESS.ordinal()]);
	}

	private static long mix(long hash, Object... values) {
		for (Object value : values) {
			hash = 31 * hash + value.hashCode();
		}
		return hash;
	}
}
