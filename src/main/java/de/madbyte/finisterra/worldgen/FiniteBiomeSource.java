package de.madbyte.finisterra.worldgen;

import com.google.common.base.Suppliers;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import de.madbyte.finisterra.Finisterra;
import de.madbyte.finisterra.config.FiniteWorldSettings;
import de.madbyte.finisterra.config.SettingsCodecs;

import java.util.Optional;
import java.util.function.Supplier;
import java.util.stream.Stream;

import net.minecraft.core.Holder;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.biome.MultiNoiseBiomeSource;
import net.minecraft.world.level.biome.MultiNoiseBiomeSourceParameterList;
import net.minecraft.world.level.chunk.ChunkGenerator;
//? if >=26.1
import net.minecraft.world.level.biome.BiomeResolver;

/**
 * Overworld biome source of a finite world. It carries the {@link FiniteWorldSettings}, which makes them part of the
 * saved world, and picks biomes from vanilla's multi-noise parameter list.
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
	// Lazy: the parameter list may not be bound yet while the world preset is decoded.
	private final Supplier<MultiNoiseBiomeSource> vanilla;

	public FiniteBiomeSource(FiniteWorldSettings settings, Holder<MultiNoiseBiomeSourceParameterList> parameters) {
		this.settings = settings;
		this.parameters = parameters;
		this.vanilla = Suppliers.memoize(() -> MultiNoiseBiomeSource.createFromPreset(parameters));
	}

	public static Optional<FiniteWorldSettings> settingsOf(ChunkGenerator generator) {
		return generator.getBiomeSource() instanceof FiniteBiomeSource source ? Optional.of(source.settings) : Optional.empty();
	}

	public FiniteWorldSettings settings() {
		return settings;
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
		return vanilla.get().createResolver(sampler);
	}

	@Override
	public BiomeResolver createResolverForChunk(Climate.Sampler sampler, int minQuartX, int minQuartY, int minQuartZ,
			int quartSizeX, int quartSizeY, int quartSizeZ) {
		return vanilla.get().createResolverForChunk(sampler, minQuartX, minQuartY, minQuartZ, quartSizeX, quartSizeY, quartSizeZ);
	}
	//?} else {
	/*@Override
	public Holder<Biome> getNoiseBiome(int quartX, int quartY, int quartZ, Climate.Sampler sampler) {
		return vanilla.get().getNoiseBiome(quartX, quartY, quartZ, sampler);
	}
	*///?}
}
