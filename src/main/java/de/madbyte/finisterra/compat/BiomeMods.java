package de.madbyte.finisterra.compat;

import de.madbyte.finisterra.compat.terrablender.TerraBlenderAdapter;
import de.madbyte.finisterra.platform.Platform;
import de.madbyte.finisterra.worldgen.BiomeRegion;

import java.util.List;
import java.util.Set;

import net.minecraft.core.HolderGetter;
import net.minecraft.world.level.biome.Biome;

//? if <26.1 {
/*import net.minecraft.world.level.levelgen.SurfaceRules;
*///?}

/**
 * The biomes of biome mods, which only hook into vanilla's multi-noise biome source. Without TerraBlender the island has
 * only the vanilla region; its adapter class is only loaded when TerraBlender is there.
 */
public final class BiomeMods {
	private static final boolean TERRABLENDER = Platform.INSTANCE.isModLoaded("terrablender");

	private BiomeMods() {
	}

	/** The regions of the loaded biome mods, without vanilla. */
	public static List<BiomeRegion> regions(HolderGetter<Biome> biomes) {
		return TERRABLENDER ? TerraBlenderAdapter.regions(biomes) : List.of();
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
