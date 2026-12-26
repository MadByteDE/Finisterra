package de.madbyte.finisterra.compat;

import com.mojang.datafixers.util.Pair;

import de.madbyte.finisterra.platform.Platform;
import de.madbyte.finisterra.worldgen.BiomeRegion;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Supplier;

import net.minecraft.core.Holder;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Climate;

import org.jspecify.annotations.Nullable;

//? if <26.1 {
/*import net.minecraft.world.level.levelgen.SurfaceRules;
*///?}

/**
 * The biomes of biome mods, which only hook into vanilla's multi-noise biome source. Without TerraBlender, Biolith or Lithostitched the
 * island has only the vanilla region; the TerraBlender adapter class is only loaded when TerraBlender is there.
 */
public final class BiomeMods {
	private static final boolean TERRABLENDER = Platform.INSTANCE.isModLoaded("terrablender");
	private static final boolean BIOLITH = Platform.INSTANCE.isModLoaded("biolith");
	private static final boolean LITHOSTITCHED = Platform.INSTANCE.isModLoaded("lithostitched");
	static final Comparator<ResourceKey<Biome>> BY_ID = Comparator.comparing(ResourceKey::toString);
	/** The worldgen registries loaded last; Lithostitched mods add their biomes only with them. */
	private static volatile @Nullable RegistryAccess registries;

	private BiomeMods() {
	}

	/** @param biomeTags the biome ids of every biome tag of these registries, by tag id, see {@link BiomeRuleTags} */
	public static <T extends RegistryAccess> T useRegistries(T loaded, Supplier<Map<String, List<String>>> biomeTags) {
		if (loaded.lookup(Registries.BIOME).isPresent()) {
			registries = loaded;
			BiomeRuleTags.use(biomeTags.get());
		}
		return loaded;
	}

	/** {@link #useRegistries} for registries whose tags are bound on loading (26.x). */
	public static <T extends RegistryAccess> T useRegistries(T loaded) {
		return useRegistries(loaded, () -> BiomeRuleTags.tagsOf(loaded));
	}

	/** The regions of the loaded biome mods, without vanilla's list, which the regions of Biolith and Lithostitched build on. */
	public static List<BiomeRegion> regions(HolderGetter<Biome> biomes, Climate.ParameterList<Holder<Biome>> vanilla, int worldgenVersion) {
		List<BiomeRegion> regions = new ArrayList<>();
		if (TERRABLENDER) {
			regions.addAll(TerraBlenderAdapter.regions(biomes));
		}
		if (BIOLITH) {
			regions.addAll(BiolithAdapter.regions(biomes, vanilla));
		}
		if (LITHOSTITCHED) {
			regions.addAll(LithostitchedAdapter.regions(biomes, vanilla, registries, worldgenVersion));
		}
		return regions;
	}

	/** The replacements of every target as the world's biomes, sorted by id; missing ones are left out. */
	static Map<ResourceKey<Biome>, List<Holder<Biome>>> sortedReplacements(HolderGetter<Biome> biomes,
			Map<ResourceKey<Biome>, List<ResourceKey<Biome>>> replaced) {
		Map<ResourceKey<Biome>, List<Holder<Biome>>> sorted = new TreeMap<>(BY_ID);
		replaced.forEach((target, replacements) -> replacements.stream().sorted(BY_ID)
				.forEach(key -> holder(biomes, key).ifPresent(biome -> sorted.computeIfAbsent(target, ignored -> new ArrayList<>()).add(biome))));
		return sorted;
	}

	/**
	 * Regions for mods that replace vanilla's biomes by their own: region n is vanilla's list without the removed biomes, with
	 * the n-th replacement of every replaced biome and with all placed entries.
	 */
	static List<BiomeRegion> replacementRegions(String idPrefix, Climate.ParameterList<Holder<Biome>> vanilla, Set<ResourceKey<Biome>> removed,
			List<Pair<Climate.ParameterPoint, Holder<Biome>>> placed, Map<ResourceKey<Biome>, List<Holder<Biome>>> replaced) {
		int count = Math.max(placed.isEmpty() ? 0 : 1, replaced.values().stream().mapToInt(List::size).max().orElse(0));
		List<BiomeRegion> regions = new ArrayList<>();
		for (int index = 0; index < count; index++) {
			List<Pair<Climate.ParameterPoint, Holder<Biome>>> entries = new ArrayList<>();
			for (Pair<Climate.ParameterPoint, Holder<Biome>> entry : vanilla.values()) {
				ResourceKey<Biome> key = entry.getSecond().unwrapKey().orElse(null);
				if (removed.contains(key)) {
					continue;
				}
				List<Holder<Biome>> replacements = replaced.get(key);
				entries.add(replacements != null && replacements.size() > index ? Pair.of(entry.getFirst(), replacements.get(index)) : entry);
			}
			entries.addAll(placed);
			regions.add(new BiomeRegion(idPrefix + (index + 1), new Climate.ParameterList<>(entries)));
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

	/** Reads a field of a biome mod that has no API for its requests, with no compile dependency on it. */
	static Object field(Class<?> owner, String name, Object instance) throws ReflectiveOperationException {
		Field field = owner.getDeclaredField(name);
		field.setAccessible(true);
		return field.get(instance);
	}

	static Object component(Object record, String name) throws ReflectiveOperationException {
		Method accessor = record.getClass().getDeclaredMethod(name);
		accessor.setAccessible(true);
		return accessor.invoke(record);
	}

	@SuppressWarnings("unchecked")
	static ResourceKey<Biome> biomeKey(Object key) {
		return (ResourceKey<Biome>) key;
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
