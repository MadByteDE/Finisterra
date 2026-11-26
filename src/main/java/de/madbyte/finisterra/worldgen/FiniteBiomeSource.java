package de.madbyte.finisterra.worldgen;

import com.google.common.base.Suppliers;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import de.madbyte.finisterra.Finisterra;
import de.madbyte.finisterra.config.FiniteWorldSettings;
import de.madbyte.finisterra.config.SettingsCodecs;
import de.madbyte.finisterra.worldgen.biome.BiomeLayout;
import de.madbyte.finisterra.worldgen.biome.BiomeTarget;
import de.madbyte.finisterra.worldgen.biome.ClimateParameter;
import de.madbyte.finisterra.worldgen.biome.LayoutProvider;
import de.madbyte.finisterra.worldgen.island.IslandGeometry;

import java.util.HashSet;
import java.util.List;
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
	private final Supplier<Climate.ParameterList<Holder<Biome>>> enabledParameters;
	private final LayoutProvider layouts;

	public FiniteBiomeSource(FiniteWorldSettings settings, Holder<MultiNoiseBiomeSourceParameterList> parameters) {
		this.settings = settings;
		this.parameters = parameters;
		this.biomeSettings = Suppliers.memoize(this::withLandBiome);
		this.enabledParameters = Suppliers.memoize(() -> BiomeParameters.withoutDisabledBiomes(vanillaParameters(), FiniteBiomeSource::idOf,
				biomeSettings.get(), BiomeParameters.LINEAR_BIOMES));
		BiomeLayout.Config config = new BiomeLayout.Config(settings.biomeCellChunks() * 16, settings.climateLayout(), settings.mountains(),
				settings.inlandWater());
		this.layouts = new LayoutProvider(IslandGeometry.of(settings), config, this::cellTargets, this::surfaceBiomeAt);
	}

	public static Optional<FiniteWorldSettings> settingsOf(ChunkGenerator generator) {
		return generator.getBiomeSource() instanceof FiniteBiomeSource source ? Optional.of(source.settings) : Optional.empty();
	}

	public FiniteWorldSettings settings() {
		return settings;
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
		Set<String> linear = new HashSet<>(BiomeParameters.LINEAR_BIOMES);
		vanillaParameters().values().stream()
				.map(entry -> entry.getSecond())
				.filter(biome -> biome.is(BiomeTags.IS_BEACH) || biome.is(BiomeTags.IS_RIVER))
				.forEach(biome -> linear.add(idOf(biome)));
		Set<String> withoutCells = BiomeParameters.withoutCells(vanillaParameters(), FiniteBiomeSource::idOf, linear);
		return BiomeParameters.cellTargets(vanillaParameters(), FiniteBiomeSource::idOf, biomeSettings.get(), withoutCells);
	}

	/** The same lookup as in the world, at the surface. */
	private String surfaceBiomeAt(int region, float[] climate) {
		Climate.TargetPoint target = Climate.target(climate[ClimateParameter.TEMPERATURE.ordinal()], climate[ClimateParameter.HUMIDITY.ordinal()],
				climate[ClimateParameter.CONTINENTALNESS.ordinal()], climate[ClimateParameter.EROSION.ordinal()], 0.0F,
				climate[ClimateParameter.WEIRDNESS.ordinal()]);
		return idOf(enabledParameters.get().findValue(target));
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
		return (quartX, quartY, quartZ) -> biomeAt(layout, quartX, quartZ, sampler.sample(quartX, quartY, quartZ));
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
			return biomeAt(layout, quartX, quartZ, point);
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
		return biomeAt(layouts.current().orElse(null), quartX, quartZ, sampler.sample(quartX, quartY, quartZ));
	}
	*///?}

	/**
	 * The biome for the terrain's climate as biomes are chosen with it: the terrain shift of cell cores in steps
	 * ({@link BiomeLayout#biomeShiftCorrection}) and ocean biomes off the coast.
	 */
	private Holder<Biome> biomeAt(@Nullable BiomeLayout layout, int quartX, int quartZ, Climate.TargetPoint point) {
		if (layout == null) {
			return enabledParameters.get().findValue(point);
		}
		int blockX = QuartPos.toBlock(quartX);
		int blockZ = QuartPos.toBlock(quartZ);
		BiomeLayout.CellLookup cell = layout.locate(blockX, blockZ);
		float continentalness = Climate.unquantizeCoord(point.continentalness())
				+ layout.biomeShiftCorrection(ClimateParameter.CONTINENTALNESS, cell);
		float erosion = Climate.unquantizeCoord(point.erosion()) + layout.biomeShiftCorrection(ClimateParameter.EROSION, cell);
		float weirdness = Climate.unquantizeCoord(point.weirdness()) + layout.biomeShiftCorrection(ClimateParameter.WEIRDNESS, cell);
		float biomeContinentalness = layout.shape().biomeContinentalness(continentalness, blockX, blockZ);
		Climate.TargetPoint biomePoint = new Climate.TargetPoint(point.temperature(), point.humidity(), Climate.quantizeCoord(biomeContinentalness),
				Climate.quantizeCoord(erosion), point.depth(), Climate.quantizeCoord(weirdness));
		return enabledParameters.get().findValue(biomePoint);
	}
}
