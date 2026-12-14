package de.madbyte.finisterra.worldgen.structure;

import de.madbyte.finisterra.VersionCompat;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Set;

import com.google.common.collect.Sets;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderGetter;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.pools.StructurePoolElement;
import net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool;
import net.minecraft.world.level.levelgen.structure.structures.JigsawStructure;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;

/**
 * Loads the templates of jigsaw structures on the worker threads before the guarantee checks them. A check would load
 * them one by one on the server thread, and templates of an older data version go through the data fixer first.
 */
final class TemplatePreloader {
	private TemplatePreloader() {
	}

	/** Walks the pools from the start pools on, one level of jigsaw links at a time. */
	static void preload(Collection<Structure> structures, HolderGetter<StructureTemplatePool> pools, StructureTemplateManager manager) {
		Set<StructureTemplatePool> seen = Sets.newIdentityHashSet();
		List<Holder<StructureTemplatePool>> starts = new ArrayList<>();
		for (Structure structure : structures) {
			if (structure instanceof JigsawStructure jigsaw) {
				starts.add(VersionCompat.startPool(jigsaw));
				VersionCompat.poolAliases(jigsaw).stream().flatMap(alias -> alias.allTargets()).forEach(key -> pools.get(key).ifPresent(starts::add));
			}
		}
		List<Holder<StructureTemplatePool>> level = starts;
		while (!level.isEmpty()) {
			List<StructurePoolElement> elements = new ArrayList<>();
			List<Holder<StructureTemplatePool>> next = new ArrayList<>();
			for (Holder<StructureTemplatePool> pool : level) {
				if (seen.add(pool.value())) {
					pool.value().getShuffledTemplates(RandomSource.create(0L)).stream().distinct().forEach(elements::add);
					next.add(pool.value().getFallback());
				}
			}
			Parallel.map(elements, element -> linkedPools(element, manager)).stream()
					.flatMap(List::stream)
					.distinct()
					.forEach(key -> pools.get(key).ifPresent(next::add));
			level = next;
		}
	}

	/** Loads the element's template and returns the pools its jigsaw blocks link to; best effort, the check loads it anyway. */
	private static List<ResourceKey<StructureTemplatePool>> linkedPools(StructurePoolElement element, StructureTemplateManager manager) {
		try {
			return VersionCompat.jigsawPools(element.getShuffledJigsawBlocks(manager, BlockPos.ZERO, Rotation.NONE, RandomSource.create(0L)));
		} catch (RuntimeException e) {
			return List.of();
		}
	}
}
