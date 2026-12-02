package de.madbyte.finisterra.worldgen.structure;

import de.madbyte.finisterra.Finisterra;
import de.madbyte.finisterra.VersionCompat;
import de.madbyte.finisterra.config.RockFrequency;
import de.madbyte.finisterra.mixin.StructurePlacementAccessor;
import de.madbyte.finisterra.worldgen.FiniteBiomeSource;

import java.util.List;

import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;

/** The structure sets of the rocks, which only finite worlds with the setting get, as often as it says. */
public final class RockFormations {
	private static final TagKey<StructureSet> ROCK_FORMATIONS = TagKey.create(Registries.STRUCTURE_SET, Finisterra.id("rock_formations"));

	private RockFormations() {
	}

	/** The sets without the rock formations where the world has none, else with their frequency scaled. */
	public static List<Holder<StructureSet>> adjustedSets(List<Holder<StructureSet>> sets, BiomeSource biomeSource) {
		RockFrequency frequency = biomeSource instanceof FiniteBiomeSource source ? source.settings().rockFormations() : RockFrequency.OFF;
		if (frequency == RockFrequency.NORMAL) {
			return sets;
		}
		return sets.stream()
				.filter(set -> frequency != RockFrequency.OFF || !set.is(ROCK_FORMATIONS))
				.map(set -> set.is(ROCK_FORMATIONS) ? scaled(set, frequency.factor()) : set)
				.toList();
	}

	private static Holder<StructureSet> scaled(Holder<StructureSet> set, float factor) {
		if (!(set.value().placement() instanceof RandomSpreadStructurePlacement placement)) {
			return set;
		}
		StructurePlacementAccessor accessor = (StructurePlacementAccessor) placement;
		RandomSpreadStructurePlacement scaled = new RandomSpreadStructurePlacement(VersionCompat.locateOffset(placement),
				accessor.finisterra$frequencyReductionMethod(), Math.min(1.0F, accessor.finisterra$frequency() * factor), accessor.finisterra$salt(),
				accessor.finisterra$exclusionZone(), placement.spacing(), placement.separation(), placement.spreadType());
		return Holder.direct(new StructureSet(set.value().structures(), scaled));
	}
}
