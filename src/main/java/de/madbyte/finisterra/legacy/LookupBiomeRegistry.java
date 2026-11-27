package de.madbyte.finisterra.legacy;

import com.mojang.serialization.Lifecycle;

import java.util.Optional;

import net.minecraft.core.Holder;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.MappedRegistry;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.biome.Biome;

import org.jspecify.annotations.Nullable;

/**
 * The biome registry as far as mod APIs ask it whether a biome exists, answered from a lookup: 1.21.1 decodes the world
 * with registration lookups, which are no registries. Otherwise empty.
 */
public final class LookupBiomeRegistry extends MappedRegistry<Biome> {
	private final HolderGetter<Biome> biomes;

	public LookupBiomeRegistry(HolderGetter<Biome> biomes) {
		super(Registries.BIOME, Lifecycle.stable());
		this.biomes = biomes;
	}

	@Override
	public boolean containsKey(ResourceKey<Biome> key) {
		return getHolder(key).isPresent();
	}

	@Override
	public @Nullable Biome get(@Nullable ResourceKey<Biome> key) {
		return key == null ? null : getHolder(key).map(Holder::value).orElse(null);
	}

	/** A registration lookup of a frozen registry throws for missing biomes instead of returning nothing. */
	@Override
	public Optional<Holder.Reference<Biome>> getHolder(ResourceKey<Biome> key) {
		try {
			return biomes.get(key);
		} catch (IllegalStateException e) {
			return Optional.empty();
		}
	}
}
