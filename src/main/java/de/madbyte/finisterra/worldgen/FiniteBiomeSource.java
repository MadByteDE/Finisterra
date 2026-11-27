package de.madbyte.finisterra.worldgen;

import com.google.common.base.Suppliers;
import com.mojang.datafixers.util.Pair;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import de.madbyte.finisterra.Finisterra;
import de.madbyte.finisterra.config.BiomeCatalog;
import de.madbyte.finisterra.config.BiomeKind;
import de.madbyte.finisterra.config.FiniteWorldSettings;
import de.madbyte.finisterra.config.SettingsCodecs;
import de.madbyte.finisterra.worldgen.biome.BiomeLayout;
import de.madbyte.finisterra.worldgen.biome.BiomeTarget;
import de.madbyte.finisterra.worldgen.biome.CaveSpots;
import de.madbyte.finisterra.worldgen.biome.CaveTarget;
import de.madbyte.finisterra.worldgen.biome.ClimateParameter;
import de.madbyte.finisterra.worldgen.biome.LayoutProvider;
import de.madbyte.finisterra.worldgen.island.IslandGeometry;
import de.madbyte.finisterra.worldgen.structure.MansionFoundation;
import de.madbyte.finisterra.worldgen.structure.StructureGuaranteePlanner;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Supplier;
import java.util.stream.Stream;

import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.biome.MultiNoiseBiomeSourceParameterList;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.Structure;

import org.jspecify.annotations.Nullable;

//? if >=26.1 {
import net.minecraft.world.level.biome.BiomeResolver;
import net.minecraft.world.level.levelgen.densityfunction.DensityBuffer;
import net.minecraft.world.level.levelgen.densityfunction.DensitySampler;
import net.minecraft.world.level.levelgen.densityfunction.DensityVolume;
//?}

/**
 * Overworld biome source of a finite world. It carries the {@link FiniteWorldSettings}, which makes them part of the
 * saved world, and the world's layout, which the terrain shares; biomes come from vanilla's multi-noise parameter list
 * with the climate the layout gives.
 */
public final class FiniteBiomeSource extends BiomeSource {
	public static final Identifier ID = Finisterra.id("finite_island");
	public static final MapCodec<FiniteBiomeSource> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
			// Every biome gets an explicit rule, so saved worlds never depend on default rules.
			SettingsCodecs.fieldWithDefault(FiniteWorldSettings.CODEC, "settings", FiniteWorldSettings.DEFAULT)
					.forGetter(source -> source.settings.withExplicitRules(source.biomeIds())),
			MultiNoiseBiomeSourceParameterList.CODEC.fieldOf("parameters").forGetter(source -> source.parameters)
	).apply(instance, instance.stable(FiniteBiomeSource::new)));

	private final FiniteWorldSettings settings;
	private final Holder<MultiNoiseBiomeSourceParameterList> parameters;
	// Lazy: the parameter list may not be bound yet while the world preset is decoded.
	/** The settings the biomes follow, see {@link #withLandBiome}. */
	private final Supplier<FiniteWorldSettings> biomeSettings;
	/** Vanilla's parameter list with the cave biomes shifted against the land bias. */
	private final Supplier<Climate.ParameterList<Holder<Biome>>> islandParameters;
	private final Supplier<Climate.ParameterList<Holder<Biome>>> enabledParameters;
	private final LayoutProvider layouts;
	/** Set by the structure guarantee when no mansion fits on flat ground, see {@link MansionFoundation}. */
	private volatile boolean steepMansionsAllowed;
	/** The structures of sets with a woodland mansion, see {@link MansionFoundation#mansionSetStructures}. */
	private volatile Set<Structure> mansionStructures = Set.of();

	public FiniteBiomeSource(FiniteWorldSettings settings, Holder<MultiNoiseBiomeSourceParameterList> parameters) {
		this.settings = settings;
		this.parameters = parameters;
		this.biomeSettings = Suppliers.memoize(this::withLandBiome);
		this.islandParameters = Suppliers.memoize(() -> BiomeParameters.withCaveContinentalnessShift(vanillaParameters(), FiniteBiomeSource::idOf,
				FiniteNoiseSettings.CAVE_CONTINENTALNESS_SHIFT));
		this.enabledParameters = Suppliers.memoize(() -> BiomeParameters.withoutDisabledBiomes(islandParameters.get(), FiniteBiomeSource::idOf,
				biomeSettings.get(), BiomeParameters.LINEAR_BIOMES));
		// Natural deep dark is often scattered or too deep for the start of an ancient city, so a guarantee gets a spot.
		BiomeLayout.Config config = new BiomeLayout.Config(settings.biomeCellChunks() * 16, settings.climateLayout(), settings.mountains(),
				settings.inlandWater(), settings.guarantees(StructureGuaranteePlanner.ANCIENT_CITIES));
		this.layouts = new LayoutProvider(IslandGeometry.of(settings), config, this::cellTargets, this::caveTargets, this::biomeAt);
	}

	public static Optional<FiniteWorldSettings> settingsOf(ChunkGenerator generator) {
		return generator.getBiomeSource() instanceof FiniteBiomeSource source ? Optional.of(source.settings) : Optional.empty();
	}

	public FiniteWorldSettings settings() {
		return settings;
	}

	/** The same biomes with other settings, for a world about to be created. */
	public FiniteBiomeSource withSettings(FiniteWorldSettings newSettings) {
		return new FiniteBiomeSource(newSettings, parameters);
	}

	public LayoutProvider layouts() {
		return layouts;
	}

	private Climate.ParameterList<Holder<Biome>> vanillaParameters() {
		return parameters.value().parameters();
	}

	/** All biomes of the parameter list, disabled ones included. */
	public List<String> biomeIds() {
		return vanillaParameters().values().stream().map(entry -> idOf(entry.getSecond())).distinct().toList();
	}

	/** Whether no land biome is enabled, so that the world uses every biome. */
	public boolean usesAllBiomes() {
		return biomeSettings.get() != settings;
	}

	/** If no land biome is enabled, the world uses every biome instead of an island without land biomes. */
	private FiniteWorldSettings withLandBiome() {
		if (BiomeParameters.hasEnabledLandBiome(vanillaParameters(), FiniteBiomeSource::idOf, settings, BiomeParameters.LINEAR_BIOMES)) {
			return settings;
		}
		Finisterra.LOGGER.warn("No land biome is enabled; the world uses all biomes");
		return settings.withAllBiomesEnabled();
	}

	/** Read when the layout is created, when the biome tags are bound. */
	private List<BiomeTarget> cellTargets() {
		return BiomeParameters.cellTargets(islandParameters.get(), FiniteBiomeSource::idOf, biomeSettings.get(), withoutCells());
	}

	private Set<String> linearBiomes() {
		Set<String> linear = new HashSet<>(BiomeParameters.LINEAR_BIOMES);
		vanillaParameters().values().stream()
				.map(entry -> entry.getSecond())
				.filter(biome -> biome.is(BiomeTags.IS_BEACH) || biome.is(BiomeTags.IS_RIVER))
				.forEach(biome -> linear.add(idOf(biome)));
		return linear;
	}

	private Set<String> withoutCells() {
		return BiomeParameters.withoutCells(islandParameters.get(), FiniteBiomeSource::idOf, linearBiomes());
	}

	/** For the settings screen; caves have no entry at the surface, oceans are tagged as such. */
	public BiomeCatalog biomeCatalog() {
		Set<String> linear = linearBiomes();
		Map<String, BiomeKind> kinds = new HashMap<>();
		Set<String> atSurface = new HashSet<>();
		Map<String, List<Climate.ParameterPoint>> climates = new HashMap<>();
		for (Pair<Climate.ParameterPoint, Holder<Biome>> entry : vanillaParameters().values()) {
			String biome = idOf(entry.getSecond());
			climates.computeIfAbsent(biome, key -> new ArrayList<>()).add(entry.getFirst());
			if (BiomeParameters.isAtSurface(entry.getFirst())) {
				atSurface.add(biome);
			}
			BiomeKind kind = linear.contains(biome) ? BiomeKind.LINEAR : entry.getSecond().is(BiomeTags.IS_OCEAN) ? BiomeKind.OCEAN : BiomeKind.SURFACE;
			kinds.put(biome, kind);
		}
		kinds.replaceAll((biome, kind) -> atSurface.contains(biome) ? kind : BiomeKind.CAVE);
		return new BiomeCatalog(biomeIds(), kinds, withoutCells(), climates);
	}

	private List<CaveTarget> caveTargets() {
		return BiomeParameters.caveTargets(islandParameters.get(), FiniteBiomeSource::idOf, biomeSettings.get());
	}

	/** The same lookup as in the world. */
	private String biomeAt(int region, float[] climate, float depth) {
		return idOf(find(climate, depth));
	}

	private Holder<Biome> find(float[] climate, float depth) {
		return enabledParameters.get().findValue(Climate.target(climate[ClimateParameter.TEMPERATURE.ordinal()],
				climate[ClimateParameter.HUMIDITY.ordinal()], climate[ClimateParameter.CONTINENTALNESS.ordinal()],
				climate[ClimateParameter.EROSION.ordinal()], depth, climate[ClimateParameter.WEIRDNESS.ordinal()]));
	}

	/** Whether the structure may only generate above a low foundation, see {@link MansionFoundation}. */
	public boolean needsLowFoundation(Structure structure) {
		return !steepMansionsAllowed && mansionStructures.contains(structure);
	}

	public void setMansionStructures(Set<Structure> structures) {
		mansionStructures = structures;
	}

	public void allowSteepMansions() {
		steepMansionsAllowed = true;
	}

	private static String idOf(Holder<Biome> biome) {
		return biome.unwrapKey().orElseThrow(() -> new IllegalStateException("Biome without registry key: " + biome)).identifier().toString();
	}

	@Override
	protected MapCodec<? extends BiomeSource> codec() {
		return CODEC;
	}

	@Override
	protected Stream<Holder<Biome>> collectPossibleBiomes() {
		return enabledParameters.get().values().stream().map(entry -> entry.getSecond()).distinct();
	}

	//? if >=26.1 {
	@Override
	public BiomeResolver createResolver(Climate.Sampler sampler) {
		BiomeLayout layout = layouts.current().orElse(null);
		return (quartX, quartY, quartZ) -> biomeAt(layout, quartX, quartY, quartZ, sampler.sample(quartX, quartY, quartZ));
	}

	/** Samples the climate of the whole chunk as one volume, like vanilla's multi-noise source. */
	@Override
	public BiomeResolver createResolverForChunk(Climate.Sampler sampler, int minQuartX, int minQuartY, int minQuartZ,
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
		return biomeAt(layouts.current().orElse(null), quartX, quartY, quartZ, sampler.sample(quartX, quartY, quartZ));
	}
	*///?}

	/**
	 * The biome for the terrain's climate as biomes are chosen with it: the terrain shift of cell cores in steps
	 * ({@link BiomeLayout#biomeShiftCorrection}), ocean biomes off the coast and the cave spots below the surface.
	 */
	private Holder<Biome> biomeAt(@Nullable BiomeLayout layout, int quartX, int quartY, int quartZ, Climate.TargetPoint point) {
		if (layout == null) {
			return enabledParameters.get().findValue(point);
		}
		int blockX = QuartPos.toBlock(quartX);
		int blockZ = QuartPos.toBlock(quartZ);
		BiomeLayout.CellLookup cell = layout.locate(blockX, blockZ);
		float[] climate = new float[ClimateParameter.COUNT];
		long[] quantized = {point.temperature(), point.humidity(), point.continentalness(), point.erosion(), point.weirdness()};
		for (ClimateParameter parameter : ClimateParameter.values()) {
			float correction = parameter.shapesTerrain() ? layout.biomeShiftCorrection(parameter, cell) : 0.0F;
			climate[parameter.ordinal()] = Climate.unquantizeCoord(quantized[parameter.ordinal()]) + correction;
		}
		int continentalness = ClimateParameter.CONTINENTALNESS.ordinal();
		climate[continentalness] = layout.shape().biomeContinentalness(climate[continentalness], blockX, blockZ);
		float depth = Climate.unquantizeCoord(point.depth());
		CaveSpots.Spot spot = layout.caveSpots().spotAt(blockX, blockZ);
		if (spot != null) {
			depth = CaveSpots.apply(spot, climate, depth, QuartPos.toBlock(quartY));
		}
		return find(climate, depth);
	}
}
