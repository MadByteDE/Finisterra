package de.madbyte.finisterra.compat;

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
 * The biome registry as far as mod APIs ask it whether a biome exists, answered from a lookup: worlds are decoded and
 * created with registry lookups, which are no registries (on 26.x when a dedicated server creates its world). Otherwise empty.
 */
public final class LookupBiomeRegistry extends MappedRegistry<Biome> {
	private final HolderGetter<Biome> biomes;

	public LookupBiomeRegistry(HolderGetter<Biome> biomes) {
		super(Registries.BIOME, Lifecycle.stable());
		this.biomes = biomes;
	}

	@Override
	public boolean containsKey(ResourceKey<Biome> key) {
		return holder(key).isPresent();
	}

	//? if >=26.1 {
	@Override
	public @Nullable Biome getValue(@Nullable ResourceKey<Biome> key) {
		return key == null ? null : holder(key).map(Holder::value).orElse(null);
	}

	@Override
	public Optional<Holder.Reference<Biome>> get(ResourceKey<Biome> key) {
		return holder(key);
	}
	//?} else {
	/*@Override
	public @Nullable Biome get(@Nullable ResourceKey<Biome> key) {
		return key == null ? null : holder(key).map(Holder::value).orElse(null);
	}

	@Override
	public Optional<Holder.Reference<Biome>> getHolder(ResourceKey<Biome> key) {
		return holder(key);
	}
	*///?}

	/** A registration lookup of a frozen registry throws for missing biomes instead of returning nothing. */
	private Optional<Holder.Reference<Biome>> holder(ResourceKey<Biome> key) {
		try {
			return biomes.get(key);
		} catch (IllegalStateException e) {
			return Optional.empty();
		}
	}
}
