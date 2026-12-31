package de.madbyte.finisterra.worldgen;

import com.google.gson.JsonElement;
import com.mojang.datafixers.util.Pair;
import com.mojang.serialization.JsonOps;

import de.madbyte.finisterra.config.BiomeCatalog;
import de.madbyte.finisterra.config.BiomeClimateGroup;
import de.madbyte.finisterra.config.BiomeKind;
import de.madbyte.finisterra.config.ModBiomeClimate;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Climate;

/** Describes a world's biomes for the settings screen, the profiles and the commands. */
public final class BiomeCatalogs {
	/** Convention tag of Fabric and NeoForge for biomes with snow on the ground. */
	private static final TagKey<Biome> IS_SNOWY = TagKey.create(Registries.BIOME, Identifier.fromNamespaceAndPath("c", "is_snowy"));
	private static final String DOWNFALL = "downfall";
	/** Counts as humid and as dry, see {@link ModBiomeClimate}. */
	private static final float UNKNOWN_DOWNFALL = 0.3F;

	private BiomeCatalogs() {
	}

	/** Caves have no entry at the surface, oceans are tagged as such. */
	public static BiomeCatalog of(BiomeRegions regions) {
		Set<String> linear = regions.linearBiomes();
		Map<String, BiomeKind> kinds = new HashMap<>();
		Set<String> atSurface = new HashSet<>();
		for (Pair<Climate.ParameterPoint, Holder<Biome>> entry : regions.entries().toList()) {
			String biome = BiomeRegions.idOf(entry.getSecond());
			if (BiomeParameters.isAtSurface(entry.getFirst())) {
				atSurface.add(biome);
			}
			BiomeKind kind = linear.contains(biome) ? BiomeKind.LINEAR : entry.getSecond().is(BiomeTags.IS_OCEAN) ? BiomeKind.OCEAN : BiomeKind.SURFACE;
			kinds.put(biome, kind);
		}
		kinds.replaceAll((biome, kind) -> atSurface.contains(biome) ? kind : BiomeKind.CAVE);
		regions.placeholders().forEach(kinds::remove);
		return new BiomeCatalog(regions.biomeIds(), kinds, regions.withoutCells(), modClimates(regions));
	}

	/**
	 * The own climate of the mod biomes at the surface, for grouping them and for the profiles; linear biomes, placeholders
	 * and oceans have none. Mods also put their biomes into vanilla's list, so every region counts.
	 */
	public static Map<String, ModBiomeClimate> modClimates(BiomeRegions regions) {
		Set<String> neutral = new HashSet<>(regions.linearBiomes());
		neutral.addAll(regions.placeholders());
		Map<String, ModBiomeClimate> climates = new HashMap<>();
		regions.entries().filter(entry -> BiomeParameters.isAtSurface(entry.getFirst())).map(Pair::getSecond).forEach(holder -> {
			String biome = BiomeRegions.idOf(holder);
			if (!BiomeClimateGroup.isVanilla(biome) && !neutral.contains(biome) && !holder.is(BiomeTags.IS_OCEAN)) {
				Biome value = holder.value();
				climates.computeIfAbsent(biome, id -> new ModBiomeClimate(value.getBaseTemperature(), downfallOf(value), holder.is(IS_SNOWY)));
			}
		});
		return climates;
	}

	/** Biomes keep their downfall private; their network codec writes it next to the temperature. */
	private static float downfallOf(Biome biome) {
		return Biome.NETWORK_CODEC.encodeStart(JsonOps.INSTANCE, biome).result()
				.filter(JsonElement::isJsonObject)
				.map(json -> json.getAsJsonObject().get(DOWNFALL))
				.filter(JsonElement::isJsonPrimitive)
				.map(JsonElement::getAsFloat)
				.orElse(UNKNOWN_DOWNFALL);
	}
}
