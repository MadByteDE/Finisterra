package de.madbyte.finisterra.legacy.mixin;

import java.util.List;

import net.minecraft.core.Holder;
import net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool;
import net.minecraft.world.level.levelgen.structure.pools.alias.PoolAliasBinding;
import net.minecraft.world.level.levelgen.structure.structures.JigsawStructure;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Reads the pools of a jigsaw structure, which have no getters on 1.21.1, see {@code VersionCompat.startPool}. */
@Mixin(JigsawStructure.class)
public interface JigsawStructureAccessor {
	@Accessor("startPool")
	Holder<StructureTemplatePool> finisterra$startPool();

	@Accessor("poolAliases")
	List<PoolAliasBinding> finisterra$poolAliases();
}
