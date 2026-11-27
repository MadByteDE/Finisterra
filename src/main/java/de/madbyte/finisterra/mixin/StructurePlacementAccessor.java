package de.madbyte.finisterra.mixin;

import java.util.Optional;

import net.minecraft.world.level.levelgen.structure.placement.AbstractSpreadingStructurePlacement;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Reads a placement's exclusion zone for the structure guarantee (and its locate offset on 1.21.1, see {@code VersionCompat}). */
@Mixin(AbstractSpreadingStructurePlacement.class)
public interface StructurePlacementAccessor {
	@Invoker("exclusionZone")
	Optional<AbstractSpreadingStructurePlacement.ExclusionZone> finisterra$exclusionZone();

	//? if <26.1 {
	/*@Invoker("locateOffset")
	net.minecraft.core.Vec3i finisterra$locateOffset();
	*///?}
}
