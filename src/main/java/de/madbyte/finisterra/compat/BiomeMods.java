package de.madbyte.finisterra.compat;

import de.madbyte.finisterra.platform.Platform;
import de.madbyte.finisterra.worldgen.BiomeRegion;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import net.minecraft.core.Holder;
import net.minecraft.core.HolderGetter;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Climate;

//? if <26.1 {
/*import net.minecraft.world.level.levelgen.SurfaceRules;
*///?}

/**
 * The biomes of biome mods, which only hook into vanilla's multi-noise biome source. Without TerraBlender or Biolith the
 * island has only the vanilla region; the TerraBlender adapter class is only loaded when TerraBlender is there.
 */
public final class BiomeMods {
	private static final boolean TERRABLENDER = Platform.INSTANCE.isModLoaded("terrablender");
	private static final boolean BIOLITH = Platform.INSTANCE.isModLoaded("biolith");

	private BiomeMods() {
	}

	/** The regions of the loaded biome mods, without vanilla's list, which Biolith's regions build on. */
	public static List<BiomeRegion> regions(HolderGetter<Biome> biomes, Climate.ParameterList<Holder<Biome>> vanilla) {
		List<BiomeRegion> regions = new ArrayList<>();
		if (TERRABLENDER) {
			regions.addAll(TerraBlenderAdapter.regions(biomes));
		}
		if (BIOLITH) {
			regions.addAll(BiolithAdapter.regions(biomes, vanilla));
		}
		return regions;
	}

	/** Like TerraBlender, which skips biomes missing from the registry; a registration lookup throws for them instead. */
	static Optional<Holder<Biome>> holder(HolderGetter<Biome> biomes, ResourceKey<Biome> key) {
		try {
			return biomes.get(key).map(biome -> biome);
		} catch (IllegalStateException e) {
			return Optional.empty();
		}
	}

	//? if <26.1 {
	/*/^*
	 * The overworld surface rule with the rules of biome mods. TerraBlender 1.21.1 adds them by itself only to multi-noise
	 * worlds; on 26.x it adds them to every overworld.
	 ^/
	public static SurfaceRules.RuleSource surfaceRule(SurfaceRules.RuleSource vanilla) {
		return TERRABLENDER ? TerraBlenderAdapter.surfaceRule(vanilla) : vanilla;
	}
	*///?}

	/** Biomes a region holds where it leaves the choice to vanilla. */
	public static Set<String> placeholders() {
		return TERRABLENDER ? Set.of(TerraBlenderAdapter.placeholder()) : Set.of();
	}
}
