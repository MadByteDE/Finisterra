package de.madbyte.finisterra.worldgen.structure;

import net.minecraft.core.RegistryAccess;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;

/**
 * What it takes to check whether a structure really generates at a spot, collected when the chunk map of a level is
 * created; the structure state itself does not know the level.
 */
public record StructureGuaranteeContext(RegistryAccess registryAccess, ChunkGenerator chunkGenerator,
		StructureTemplateManager structureTemplateManager, LevelHeightAccessor heightAccessor) {
}
