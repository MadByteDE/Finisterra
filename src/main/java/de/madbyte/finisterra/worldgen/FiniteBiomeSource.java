package de.madbyte.finisterra.worldgen;

import com.google.common.base.Suppliers;
import com.mojang.datafixers.util.Pair;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import de.madbyte.finisterra.Finisterra;
import de.madbyte.finisterra.config.FiniteWorldSettings;
import de.madbyte.finisterra.config.SettingsCodecs;
import de.madbyte.finisterra.worldgen.biome.BiomeLayout;
import de.madbyte.finisterra.worldgen.biome.BiomeLookup;
import de.madbyte.finisterra.worldgen.biome.CaveSpots;
import de.madbyte.finisterra.worldgen.biome.LayoutProvider;
import de.madbyte.finisterra.worldgen.biome.TargetBox;
import de.madbyte.finisterra.worldgen.biome.WindsweptBiomes;
import de.madbyte.finisterra.worldgen.island.IslandGeometry;
import de.madbyte.finisterra.worldgen.structure.MansionFoundation;
import de.madbyte.finisterra.worldgen.structure.StructureGuaranteePlanner;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
//? if >26.3
import java.util.function.BiConsumer;
import java.util.function.Supplier;
import java.util.stream.Stream;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.QuartPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.RegistryOps;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.biome.MultiNoiseBiomeSourceParameterList;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.Structure;

import org.jspecify.annotations.Nullable;

//? if >=26.1 {
import net.minecraft.world.level.biome.NoiseBiomeResolver;
import net.minecraft.world.level.levelgen.densityfunction.DensityBuffer;
import net.minecraft.world.level.levelgen.densityfunction.DensitySampler;
import net.minecraft.world.level.levelgen.densityfunction.DensityVolume;
//?}

/**
 * Overworld biome source of a finite world. It stores the settings with the world and holds the layout, which the terrain shares;
 * biomes come from vanilla's parameter list with the climate the layout gives.
 */
public final class FiniteBiomeSource extends BiomeSource {
	public static final Identifier ID = Finisterra.id("finite_island");
	public static final MapCodec<FiniteBiomeSource> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
			// Every biome gets an explicit rule, so saved worlds never depend on default rules; biomes added later keep none.
			SettingsCodecs.fieldWithDefault(FiniteWorldSettings.CODEC, "settings", FiniteWorldSettings.DEFAULT)
					.forGetter(source -> source.settings.withExplicitRules(source.regions.biomeIdsWithRules())),
			MultiNoiseBiomeSourceParameterList.CODEC.fieldOf("parameters").forGetter(source -> source.regions.parameters()),
			// Fixed on creation, so that biome mods installed later leave the world as it is; missing means all loaded ones.
			Codec.STRING.listOf().optionalFieldOf("biome_regions").forGetter(source -> Optional.of(source.regions.ids())),
			// Fixed on creation like the regions; missing means vanilla's for a saved world, see WindsweptBiomes.
			Codec.STRING.listOf().optionalFieldOf("windswept_biomes").forGetter(source -> Optional.of(source.regions.windsweptBiomes())),
			RegistryOps.retrieveGetter(Registries.BIOME)
	).apply(instance, instance.stable(FiniteBiomeSource::decoded)));

	private final FiniteWorldSettings settings;
	private final BiomeRegions regions;
	// Lazy like the regions, and apart from them: these read biome tags, which are bound later.
	private final Supplier<SingleBiome> singleBiome;
	private final Supplier<ModOceans> modOceans;
	/** See {@link BiomeRegions#hollowBiomes}; none on a single-biome island. */
	private final Supplier<Map<String, Holder<Biome>>> hollowBiomes;
	/** After a single biome takes over the land; the layout keeps the lists before that. */
	private final Supplier<List<Climate.ParameterList<Holder<Biome>>>> worldParameters;
	/** By the biomes an island leaves out; one entry per world in practice. */
	private final Map<Set<String>, IslandParameters> islandParameters = new ConcurrentHashMap<>();
	/** Whether windswept biomes hand their climate to others outside their cells, see {@link WindsweptBiomes}. */
	private final boolean windsweptInCellsOnly;
	private final LayoutProvider layouts;
	/** Set by the structure guarantee when no mansion fits on flat ground, see {@link MansionFoundation}. */
	private volatile boolean steepMansionsAllowed;
	private volatile Set<Structure> mansionStructures = Set.of();

	private FiniteBiomeSource(FiniteWorldSettings settings, BiomeRegions regions) {
		this.settings = settings;
		this.regions = regions;
		this.singleBiome = Suppliers.memoize(() -> SingleBiome.of(regions, settings.singleBiome()));
		this.hollowBiomes = Suppliers.memoize(() -> singleBiome().isPresent() ? Map.of() : regions.hollowBiomes());
		this.modOceans = Suppliers.memoize(() -> ModOceans.of(regions));
		this.worldParameters = Suppliers.memoize(() -> singleBiome.get().inWorld(regions.enabled()));
		this.windsweptInCellsOnly = settings.worldgenVersion() >= WindsweptBiomes.SINCE_WORLDGEN_VERSION;
		Supplier<List<Climate.ParameterList<Holder<Biome>>>> enabledOutsideWindswept = Suppliers.memoize(
				() -> windsweptInCellsOnly ? regions.without(Set.copyOf(regions.windsweptBiomes())) : regions.enabled());
		// Natural deep dark is often scattered or too deep for the start of an ancient city, so a guarantee gets a spot.
		BiomeLayout.Config config = new BiomeLayout.Config(settings.biomeCellChunks() * 16, settings.climateLayout(), settings.seaClimate(),
				settings.mountains(), settings.inlandWater(), settings.biomeVariety(), settings.guarantees(StructureGuaranteePlanner.ANCIENT_CITIES),
				settings.worldgenVersion());
		this.layouts = new LayoutProvider(IslandGeometry.of(settings), config, regions::cellTargets, regions::caveTargets, new BiomeLookup() {
			@Override
			public String biomeAt(int region, float[] climate, float depth) {
				return BiomeRegions.idOf(regions.find(regions.enabled(), region, climate, depth));
			}

			@Override
			public String biomeOutsideWindswept(int region, float[] climate) {
				return BiomeRegions.idOf(regions.find(enabledOutsideWindswept.get(), region, climate, 0.0F));
			}
		});
	}

	private static FiniteBiomeSource decoded(FiniteWorldSettings settings, Holder<MultiNoiseBiomeSourceParameterList> parameters,
			Optional<List<String>> storedRegions, Optional<List<String>> storedWindswept, HolderGetter<Biome> biomes) {
		return new FiniteBiomeSource(settings, new BiomeRegions(settings, parameters, storedRegions, storedWindswept, biomes));
	}

	/** Empty if the overworld is no finite world. */
	public static Optional<FiniteBiomeSource> of(MinecraftServer server) {
		return server.overworld().getChunkSource().getGenerator().getBiomeSource() instanceof FiniteBiomeSource source
				? Optional.of(source)
				: Optional.empty();
	}

	public static Optional<FiniteWorldSettings> settingsOf(ChunkGenerator generator) {
		return generator.getBiomeSource() instanceof FiniteBiomeSource source ? Optional.of(source.settings) : Optional.empty();
	}

	public FiniteWorldSettings settings() {
		return settings;
	}

	/** For a world about to be created. */
	public FiniteBiomeSource withSettings(FiniteWorldSettings newSettings) {
		return new FiniteBiomeSource(newSettings, regions.withSettings(newSettings));
	}

	/** For "Re-Create": the biome mods installed now, as in any new world. */
	public Optional<FiniteBiomeSource> withInstalledBiomeMods() {
		return regions.isStored() ? Optional.of(new FiniteBiomeSource(settings, regions.asNewWorld())) : Optional.empty();
	}

	public LayoutProvider layouts() {
		return layouts;
	}

	public BiomeRegions regions() {
		return regions;
	}

	public Optional<Holder<Biome>> singleBiome() {
		return singleBiome.get().biome();
	}

	/** Whether the single biome is no land biome with cells, so that the island keeps its biomes. */
	public boolean singleBiomeIgnored() {
		return !settings.singleBiome().isEmpty() && singleBiome().isEmpty();
	}

	/** Differs from the layout with a single biome. */
	public String biomeInWorld(String layoutBiome) {
		return singleBiome.get().inWorld(layoutBiome);
	}

	/** The biomes an island leaves out hand their climate to others; {@code outsideWindswept} applies outside the windswept cells. */
	private record IslandParameters(List<Climate.ParameterList<Holder<Biome>>> all, List<Climate.ParameterList<Holder<Biome>>> outsideWindswept) {
	}

	private IslandParameters islandParameters(Set<String> leftOut) {
		List<Climate.ParameterList<Holder<Biome>>> all = leftOut.isEmpty() ? worldParameters.get() : worldParametersWithout(leftOut);
		if (!windsweptInCellsOnly) {
			return new IslandParameters(all, all);
		}
		Set<String> withoutWindswept = new HashSet<>(leftOut);
		withoutWindswept.addAll(regions.windsweptBiomes());
		return new IslandParameters(all, worldParametersWithout(withoutWindswept));
	}

	private List<Climate.ParameterList<Holder<Biome>>> worldParametersWithout(Set<String> biomes) {
		return singleBiome.get().inWorld(regions.without(biomes));
	}

	/** See {@link MansionFoundation}. */
	public boolean needsLowFoundation(Structure structure) {
		return !steepMansionsAllowed && mansionStructures.contains(structure);
	}

	public void setMansionStructures(Set<Structure> structures) {
		mansionStructures = structures;
	}

	public void allowSteepMansions() {
		steepMansionsAllowed = true;
	}

	@Override
	protected MapCodec<? extends BiomeSource> codec() {
		return CODEC;
	}

	@Override
	protected Stream<Holder<Biome>> collectPossibleBiomes() {
		return BiomeParameters.entries(worldParameters.get()).map(Pair::getSecond)
				.filter(biome -> !regions.placeholders().contains(BiomeRegions.idOf(biome)))
				.distinct();
	}

	//? if >=26.1 {
	@Override
	public NoiseBiomeResolver createResolver(Climate.Sampler sampler) {
		BiomeLayout layout = layouts.current().orElse(null);
		return (quartX, quartY, quartZ) -> biomeAt(layout, quartX, quartY, quartZ, sampler.sample(quartX, quartY, quartZ));
	}

	/** Samples the whole chunk as one volume, like vanilla's multi-noise source. */
	@Override
	public NoiseBiomeResolver createResolverForChunk(Climate.Sampler sampler, int minQuartX, int minQuartY, int minQuartZ,
			int quartSizeX, int quartSizeY, int quartSizeZ) {
		BiomeLayout layout = layouts.current().orElse(null);
		DensityVolume volume = new DensityVolume(quartSizeX, quartSizeY, quartSizeZ, QuartPos.toBlock(minQuartX), QuartPos.toBlock(minQuartY),
				QuartPos.toBlock(minQuartZ), 4, 4, 4);
		DensityBuffer[] values = Stream.of(sampler.temperature(), sampler.humidity(), sampler.continentalness(), sampler.erosion(),
				sampler.depth(), sampler.weirdness()).map(bound -> sample(bound, volume)).toArray(DensityBuffer[]::new);
		return (quartX, quartY, quartZ) -> {
			int i = volume.indexUnchecked(quartX - minQuartX, quartY - minQuartY, quartZ - minQuartZ);
			Climate.TargetPoint point = Climate.target(values[0].get(i), values[1].get(i), values[2].get(i), values[3].get(i),
					values[4].get(i), values[5].get(i));
			return biomeAt(layout, quartX, quartY, quartZ, point);
		};
	}

	private static DensityBuffer sample(DensitySampler.Bound bound, DensityVolume volume) {
		DensityBuffer buffer = DensityBuffer.createUnpooled(volume.size());
		bound.sampleVolume(buffer, volume);
		return buffer;
	}
	//?} else {
	/*@Override
	public Holder<Biome> getNoiseBiome(int quartX, int quartY, int quartZ, Climate.Sampler sampler) {
		return biomeAt(quartX, quartY, quartZ, sampler.sample(quartX, quartY, quartZ));
	}
	*///?}

	/** For callers that already sampled the climate. */
	public Holder<Biome> biomeAt(int quartX, int quartY, int quartZ, Climate.TargetPoint point) {
		return biomeAt(layouts.current().orElse(null), quartX, quartY, quartZ, point);
	}

	/** Biomes are not chosen with the terrain's climate as it is, see {@link LookupClimate}. */
	private Holder<Biome> biomeAt(@Nullable BiomeLayout layout, int quartX, int quartY, int quartZ, Climate.TargetPoint point) {
		if (layout == null) {
			return regions.find(worldParameters.get(), TargetBox.VANILLA_REGION, point);
		}
		LookupClimate lookup = LookupClimate.at(layout, quartX, quartY, quartZ, point);
		int blockX = QuartPos.toBlock(quartX);
		int blockZ = QuartPos.toBlock(quartZ);
		Holder<Biome> hollowBiome = lookup.depth() < CaveSpots.CAVE_DEPTH ? hollowBiomeAt(layout, blockX, blockZ, point) : null;
		if (hollowBiome != null) {
			return hollowBiome;
		}
		IslandParameters parameters = islandParameters.computeIfAbsent(layout.statistics().leftOut(), this::islandParameters);
		Holder<Biome> biome = regions.find(parameters.all(), lookup.region(), lookup.climate(), lookup.depth());
		if (windsweptInCellsOnly && !lookup.windsweptCell() && regions.isWindswept(biome)) {
			return regions.find(parameters.outsideWindswept(), lookup.region(), lookup.climate(), lookup.depth());
		}
		return modOceans.get().replace(biome, layout, parameters.all(), lookup, blockX, blockZ);
	}

	/** Null outside the hollows, and around them if the biome for that is missing. */
	private @Nullable Holder<Biome> hollowBiomeAt(BiomeLayout layout, int blockX, int blockZ, Climate.TargetPoint point) {
		String biome = layout.hollowBiomeAt(blockX, blockZ, () -> groundHeight(layout, point));
		return biome == null ? null : hollowBiomes.get().get(biome);
	}

	/** Estimated from the terrain's climate, above the sea in blocks. */
	static float groundHeight(BiomeLayout layout, Climate.TargetPoint point) {
		return layout.surface().blocks(Climate.unquantizeCoord(point.continentalness()), Climate.unquantizeCoord(point.erosion()),
				Climate.unquantizeCoord(point.weirdness()));
	}

	//? if >26.3 {
	@Override
	public void addDebugInfo(BiConsumer<String, String> addFact, BlockPos feetPos, Climate.Sampler sampler) {
		builderFacts(feetPos, sampler).forEach((label, value) -> addFact.accept("(BB) " + label, value));
		islandFacts(feetPos, sampler).forEach((label, value) -> addFact.accept("Finisterra " + label, value));
	}
	//?} else {
	/*@Override
	public void addDebugInfo(List<String> result, BlockPos feetPos, Climate.Sampler sampler) {
		StringBuilder line = new StringBuilder("Biome builder");
		builderFacts(feetPos, sampler).forEach((label, value) -> line.append(' ').append(label).append(": ").append(value));
		result.add(line.toString());
		islandFacts(feetPos, sampler).forEach((label, value) -> result.add("Finisterra " + label + ": " + value));
	}
	*///?}

	/** None before the layout exists. */
	private Map<String, String> islandFacts(BlockPos feetPos, Climate.Sampler sampler) {
		return layouts.current().map(layout -> {
			int quartX = QuartPos.fromBlock(feetPos.getX());
			int quartY = QuartPos.fromBlock(feetPos.getY());
			int quartZ = QuartPos.fromBlock(feetPos.getZ());
			String biome = BiomeRegions.idOf(biomeAt(layout, quartX, quartY, quartZ, sampler.sample(quartX, quartY, quartZ)));
			return DebugFacts.at(layout, settings, feetPos.getX(), feetPos.getZ(), biome);
		}).orElse(Map.of());
	}

	/** As vanilla's multi-noise source, but with the climate the island chooses biomes with. */
	private Map<String, String> builderFacts(BlockPos feetPos, Climate.Sampler sampler) {
		int quartX = QuartPos.fromBlock(feetPos.getX());
		int quartY = QuartPos.fromBlock(feetPos.getY());
		int quartZ = QuartPos.fromBlock(feetPos.getZ());
		Climate.TargetPoint point = sampler.sample(quartX, quartY, quartZ);
		float[] climate = layouts.current().map(layout -> LookupClimate.at(layout, quartX, quartY, quartZ, point).climate())
				.orElseGet(() -> LookupClimate.unquantized(point));
		return DebugFacts.builder(climate);
	}
}
