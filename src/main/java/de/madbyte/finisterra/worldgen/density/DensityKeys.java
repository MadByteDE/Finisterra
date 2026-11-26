package de.madbyte.finisterra.worldgen.density;

import java.util.Set;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.levelgen.densityfunction.DensityFunction;

/** Keys of vanilla's overworld density functions, normal and large biomes; the names are the same in every Minecraft version. */
public final class DensityKeys {
	public static final Set<ResourceKey<DensityFunction>> CONTINENTS = overworld("continents");
	public static final Set<ResourceKey<DensityFunction>> EROSION = overworld("erosion");
	public static final Set<ResourceKey<DensityFunction>> FACTOR = overworld("factor");
	public static final Set<ResourceKey<DensityFunction>> OFFSET = overworld("offset");
	public static final Set<ResourceKey<DensityFunction>> JAGGEDNESS = overworld("jaggedness");
	/** The same in both variants. */
	public static final ResourceKey<DensityFunction> RIDGES = key("overworld/ridges");

	private DensityKeys() {
	}

	private static Set<ResourceKey<DensityFunction>> overworld(String name) {
		return Set.of(key("overworld/" + name), key("overworld_large_biomes/" + name));
	}

	private static ResourceKey<DensityFunction> key(String path) {
		return ResourceKey.create(Registries.DENSITY_FUNCTION, Identifier.withDefaultNamespace(path));
	}
}
