package de.madbyte.finisterra.mixin;

import net.minecraft.world.level.levelgen.structure.Structure;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Widens the biomes of swamp huts in finite worlds, see {@code MangroveSwampHuts}. */
@Mixin(Structure.class)
public interface StructureAccessor {
	@Accessor("settings")
	@Mutable
	void finisterra$setSettings(Structure.StructureSettings settings);
}
