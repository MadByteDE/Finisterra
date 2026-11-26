package de.madbyte.finisterra.worldgen;

import com.google.common.base.Suppliers;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import de.madbyte.finisterra.Finisterra;
import de.madbyte.finisterra.config.FiniteWorldSettings;
import de.madbyte.finisterra.config.SettingsCodecs;
import de.madbyte.finisterra.worldgen.island.IslandGeometry;
import de.madbyte.finisterra.worldgen.island.IslandProvider;
import de.madbyte.finisterra.worldgen.island.IslandShape;

import java.util.Optional;
import java.util.function.Supplier;
import java.util.stream.Stream;

import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.biome.MultiNoiseBiomeSource;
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
 * saved world, and the world's island, which the terrain shares; biomes come from vanilla's multi-noise parameter list.
 */
public final class FiniteBiomeSource extends BiomeSource {
	public static final Identifier ID = Finisterra.id("finite_island");
	public static final MapCodec<FiniteBiomeSource> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
			SettingsCodecs.fieldWithDefault(FiniteWorldSettings.CODEC, "settings", FiniteWorldSettings.DEFAULT)
					.forGetter(FiniteBiomeSource::settings),
			MultiNoiseBiomeSourceParameterList.CODEC.fieldOf("parameters").forGetter(source -> source.parameters)
	).apply(instance, instance.stable(FiniteBiomeSource::new)));

	private final FiniteWorldSettings settings;
	private final Holder<MultiNoiseBiomeSourceParameterList> parameters;
	private final IslandProvider island;
	// Lazy: the parameter list may not be bound yet while the world preset is decoded.
	private final Supplier<MultiNoiseBiomeSource> vanilla;

	public FiniteBiomeSource(FiniteWorldSettings settings, Holder<MultiNoiseBiomeSourceParameterList> parameters) {
		this.settings = settings;
		this.parameters = parameters;
		this.island = new IslandProvider(IslandGeometry.of(settings));
		this.vanilla = Suppliers.memoize(() -> MultiNoiseBiomeSource.createFromPreset(parameters));
	}

	public static Optional<FiniteWorldSettings> settingsOf(ChunkGenerator generator) {
		return generator.getBiomeSource() instanceof FiniteBiomeSource source ? Optional.of(source.settings) : Optional.empty();
	}

	public FiniteWorldSettings settings() {
		return settings;
	}

	public IslandProvider island() {
		return island;
	}

	@Override
	protected MapCodec<? extends BiomeSource> codec() {
		return CODEC;
	}

	@Override
	protected Stream<Holder<Biome>> collectPossibleBiomes() {
		return vanilla.get().possibleBiomes().stream();
	}

	//? if >=26.1 {
	@Override
	public BiomeResolver createResolver(Climate.Sampler sampler) {
		IslandShape shape = island.current().orElse(null);
		return (quartX, quartY, quartZ) -> biomeAt(shape, quartX, quartZ, sampler.sample(quartX, quartY, quartZ));
	}

	/** Samples the climate of the whole chunk as one volume, like vanilla's multi-noise source. */
	@Override
	public BiomeResolver createResolverForChunk(Climate.Sampler sampler, int minQuartX, int minQuartY, int minQuartZ,
			int quartSizeX, int quartSizeY, int quartSizeZ) {
		IslandShape shape = island.current().orElse(null);
		DensityVolume volume = new DensityVolume(quartSizeX, quartSizeY, quartSizeZ, QuartPos.toBlock(minQuartX), QuartPos.toBlock(minQuartY),
				QuartPos.toBlock(minQuartZ), 4, 4, 4);
		DensityBuffer[] values = Stream.of(sampler.temperature(), sampler.humidity(), sampler.continentalness(), sampler.erosion(),
				sampler.depth(), sampler.weirdness()).map(bound -> sample(bound, volume)).toArray(DensityBuffer[]::new);
		return (quartX, quartY, quartZ) -> {
			int i = volume.indexUnchecked(quartX - minQuartX, quartY - minQuartY, quartZ - minQuartZ);
			Climate.TargetPoint point = Climate.target(values[0].get(i), values[1].get(i), values[2].get(i), values[3].get(i),
					values[4].get(i), values[5].get(i));
			return biomeAt(shape, quartX, quartZ, point);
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
		return biomeAt(island.current().orElse(null), quartX, quartZ, sampler.sample(quartX, quartY, quartZ));
	}
	*///?}

	/** The biome for the terrain's climate, with ocean biomes off the coast (see {@link IslandShape#biomeContinentalness}). */
	private Holder<Biome> biomeAt(@Nullable IslandShape shape, int quartX, int quartZ, Climate.TargetPoint point) {
		if (shape == null) {
			return vanilla.get().getNoiseBiome(point);
		}
		float continentalness = Climate.unquantizeCoord(point.continentalness());
		float biomeContinentalness = shape.biomeContinentalness(continentalness, QuartPos.toBlock(quartX), QuartPos.toBlock(quartZ));
		Climate.TargetPoint biomePoint = biomeContinentalness == continentalness ? point : new Climate.TargetPoint(point.temperature(),
				point.humidity(), Climate.quantizeCoord(biomeContinentalness), point.erosion(), point.depth(), point.weirdness());
		return vanilla.get().getNoiseBiome(biomePoint);
	}
}
