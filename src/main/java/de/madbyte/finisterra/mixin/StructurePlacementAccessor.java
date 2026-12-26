package de.madbyte.finisterra.mixin;

import java.util.Optional;

import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.levelgen.structure.placement.AbstractSpreadingStructurePlacement;
import net.minecraft.world.level.levelgen.structure.placement.AbstractSpreadingStructurePlacement.FrequencyReductionMethod;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/**
 * Reads a placement's exclusion zone and own chunks for the structure guarantee, its frequency for the rock formations (and its locate offset
 * on 1.21.1, see {@code VersionCompat}).
 */
@Mixin(AbstractSpreadingStructurePlacement.class)
public interface StructurePlacementAccessor {
	@Invoker("exclusionZone")
	Optional<AbstractSpreadingStructurePlacement.ExclusionZone> finisterra$exclusionZone();

	@Invoker("isPlacementChunk")
	boolean finisterra$isPlacementChunk(ChunkGeneratorStructureState state, int chunkX, int chunkZ);

	@Invoker("frequencyReductionMethod")
	FrequencyReductionMethod finisterra$frequencyReductionMethod();

	@Invoker("frequency")
	float finisterra$frequency();

	@Invoker("salt")
	int finisterra$salt();

	//? if <26.1 {
	/*@Invoker("locateOffset")
	net.minecraft.core.Vec3i finisterra$locateOffset();
	*///?}
}
