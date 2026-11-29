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
 * A structure set placement with a fixed list of start chunks. It extends the stronghold placement, whose positions
 * vanilla already keeps per level: {@code /locate}, explorer maps, exclusion zones and mods read them from
 * {@link ChunkGeneratorStructureState#getRingPositionsFor}, which returns {@link #starts()} for it. Never serialized; it
 * only replaces a set's placement at runtime.
 */
public final class GuaranteedPlacement extends ConcentricRingsStructurePlacement {
	private final List<ChunkPos> starts;
	private final Set<ChunkPos> startSet;

	/**
	 * @param setId        the structure set, which with the starts makes the salt: caches of ring positions key them by the
	 *                     placement's encoding, and vanilla uses the salt only for frequencies below 1
	 * @param locateOffset of the replaced placement, so that {@code /locate} points to the same block within the chunk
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

	/** A set lookup instead of the list search of the stronghold placement; mineshafts have thousands of starts. */
	@Override
	protected boolean isPlacementChunk(ChunkGeneratorStructureState generatorState, int sourceX, int sourceZ) {
		return startSet.contains(new ChunkPos(sourceX, sourceZ));
	}
}
