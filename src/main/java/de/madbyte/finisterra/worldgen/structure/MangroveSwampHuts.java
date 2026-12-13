package de.madbyte.finisterra.worldgen.structure;

import de.madbyte.finisterra.mixin.StructureAccessor;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.HolderSet;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.structure.structures.SwampHutStructure;

/**
 * Lets swamp huts generate in mangrove swamps too, which vanilla leaves without them; small islands often have mangroves but
 * no swamp. Changes the structures of the world being loaded only, as each world load decodes its own.
 */
public final class MangroveSwampHuts {
	private MangroveSwampHuts() {
	}

	public static void allow(HolderLookup<StructureSet> structureSets, BiomeSource biomeSource) {
		Optional<Holder<Biome>> mangroves = biomeSource.possibleBiomes().stream().filter(biome -> biome.is(Biomes.MANGROVE_SWAMP)).findFirst();
		if (mangroves.isEmpty()) {
			return;
		}
		structureSets.listElements()
				.flatMap(set -> set.value().structures().stream())
				.map(entry -> entry.structure().value())
				.filter(structure -> structure instanceof SwampHutStructure && !structure.biomes().contains(mangroves.get()))
				.forEach(structure -> withBiome(structure, mangroves.get()));
	}

	private static void withBiome(Structure structure, Holder<Biome> biome) {
		List<Holder<Biome>> biomes = new ArrayList<>(structure.biomes().stream().toList());
		biomes.add(biome);
		Structure.StructureSettings settings = new Structure.StructureSettings(HolderSet.direct(biomes), structure.spawnOverrides(),
				structure.step(), structure.terrainAdaptation());
		((StructureAccessor) structure).finisterra$setSettings(settings);
	}
}
