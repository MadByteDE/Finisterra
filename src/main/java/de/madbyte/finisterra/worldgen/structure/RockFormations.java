package de.madbyte.finisterra.worldgen.structure;

import de.madbyte.finisterra.Finisterra;
import de.madbyte.finisterra.worldgen.FiniteBiomeSource;

import java.util.List;

import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.levelgen.structure.StructureSet;

/** The structure sets of the rocks in the sea and the arches on land, which only finite worlds with the setting get. */
public final class RockFormations {
	private static final TagKey<StructureSet> ROCK_FORMATIONS = TagKey.create(Registries.STRUCTURE_SET, Finisterra.id("rock_formations"));

	private RockFormations() {
	}

	/** The sets without the rock formations, unless the world has them. */
	public static List<Holder<StructureSet>> allowedSets(List<Holder<StructureSet>> sets, BiomeSource biomeSource) {
		if (biomeSource instanceof FiniteBiomeSource source && source.settings().rockFormations()) {
			return sets;
		}
		return sets.stream().filter(set -> !set.is(ROCK_FORMATIONS)).toList();
	}
}
