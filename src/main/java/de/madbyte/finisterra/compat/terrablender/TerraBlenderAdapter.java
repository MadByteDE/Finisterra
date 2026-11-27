package de.madbyte.finisterra.compat.terrablender;

import com.mojang.datafixers.util.Pair;

import de.madbyte.finisterra.Finisterra;
import de.madbyte.finisterra.worldgen.BiomeRegion;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import net.minecraft.core.Holder;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.Registry;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Climate;

import terrablender.api.Region;
import terrablender.api.RegionType;
import terrablender.api.Regions;

//? if <26.1 {
/*import net.minecraft.world.level.levelgen.SurfaceRules;

import terrablender.api.SurfaceRuleManager;
*///?}

/**
 * The overworld regions of TerraBlender mods. TerraBlender picks a region per position with its own noise; on the island
 * the biome cells pick it, so the weights of the regions do not matter, except that a weight of 0 switches one off.
 * Loaded only when TerraBlender is there, see {@link de.madbyte.finisterra.compat.BiomeMods}.
 */
public final class TerraBlenderAdapter {
	/** TerraBlender's copy of vanilla; the island has vanilla's list as its own region 0. */
	private static final Identifier VANILLA_REGION = Identifier.withDefaultNamespace("overworld");

	private TerraBlenderAdapter() {
	}

	public static List<BiomeRegion> regions(HolderGetter<Biome> biomes) {
		// addBiomes asks for the registry; neither TerraBlender's data driven regions nor the known mods use it.
		@SuppressWarnings("unchecked")
		Registry<Biome> registry = biomes instanceof Registry<?> biomeRegistry ? (Registry<Biome>) biomeRegistry : null;
		List<BiomeRegion> regions = new ArrayList<>();
		for (Region region : Regions.get(RegionType.OVERWORLD)) {
			if (region.getName().equals(VANILLA_REGION) || region.getWeight() <= 0) {
				continue;
			}
			List<Pair<Climate.ParameterPoint, Holder<Biome>>> entries = new ArrayList<>();
			try {
				region.addBiomes(registry, entry -> resolve(biomes, entry.getSecond()).ifPresent(biome -> entries.add(Pair.of(entry.getFirst(), biome))));
			} catch (RuntimeException e) {
				Finisterra.LOGGER.warn("Leaving out the TerraBlender region {}: it could not list its biomes", region.getName(), e);
				continue;
			}
			if (!entries.isEmpty()) {
				regions.add(new BiomeRegion(region.getName().toString(), new Climate.ParameterList<>(entries)));
			}
		}
		return regions;
	}

	/** Where a region leaves the choice to vanilla. */
	public static String placeholder() {
		return Region.DEFERRED_PLACEHOLDER.identifier().toString();
	}

	//? if <26.1 {
	/*/^* The overworld surface rule with the rules of TerraBlender mods, picked by the biome's namespace. ^/
	public static SurfaceRules.RuleSource surfaceRule(SurfaceRules.RuleSource vanilla) {
		return SurfaceRuleManager.getNamespacedRules(SurfaceRuleManager.RuleCategory.OVERWORLD, vanilla);
	}
	*///?}

	/** Like TerraBlender, which skips biomes missing from the registry; a registration lookup throws for them instead. */
	private static Optional<Holder<Biome>> resolve(HolderGetter<Biome> biomes, ResourceKey<Biome> key) {
		try {
			return biomes.get(key).map(biome -> biome);
		} catch (IllegalStateException e) {
			return Optional.empty();
		}
	}
}
