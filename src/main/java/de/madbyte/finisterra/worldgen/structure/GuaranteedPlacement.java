package de.madbyte.finisterra.worldgen.structure;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

import net.minecraft.core.HolderSet;
import net.minecraft.core.Vec3i;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.levelgen.structure.placement.ConcentricRingsStructurePlacement;

/**
 * A placement with a fixed list of start chunks. Extends the stronghold placement, whose positions {@code /locate}, explorer maps,
 * exclusion zones and mods already read from vanilla. Only replaces a set's placement at runtime, never serialized.
 */
public final class GuaranteedPlacement extends ConcentricRingsStructurePlacement {
	private final List<ChunkPos> starts;
	private final Set<ChunkPos> startSet;

	/**
	 * @param setId        makes the salt together with the starts, as caches of ring positions key them by the encoding
	 * @param locateOffset of the replaced placement, so that {@code /locate} points to the same block of the chunk
	 * @param starts       the start chunks
	 */
	public GuaranteedPlacement(String setId, Vec3i locateOffset, List<ChunkPos> starts) {
		super(locateOffset, FrequencyReductionMethod.DEFAULT, 1.0F, Objects.hash(setId, starts) & Integer.MAX_VALUE, Optional.empty(), 0, 0,
				Math.max(1, starts.size()), HolderSet.empty());
		this.starts = List.copyOf(starts);
		this.startSet = Set.copyOf(starts);
	}

	public List<ChunkPos> starts() {
		return starts;
	}

	/** Set lookup instead of a list search, as mineshafts have thousands of starts. */
	@Override
	protected boolean isPlacementChunk(ChunkGeneratorStructureState generatorState, int sourceX, int sourceZ) {
		return startSet.contains(new ChunkPos(sourceX, sourceZ));
	}
}
