package de.madbyte.finisterra.worldgen.structure;

import com.mojang.datafixers.util.Either;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.structure.pieces.PiecesContainer;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePiecesBuilder;
import net.minecraft.world.level.levelgen.structure.structures.WoodlandMansionStructure;

/**
 * Turns down woodland mansions above steep ground, where vanilla fills everything below with cobblestone, or sunk into a
 * slope, where they cut the hill away; the same for the other structures of their set.
 */
public final class MansionFoundation {
	/** Deepest allowed cobblestone foundation below the mansion's floor. */
	private static final int MAX_DEPTH = 16;
	/** Highest allowed ground above the mansion's floor, about one storey. */
	private static final int MAX_BURIED = 8;
	private static final int SAMPLE_SPACING = 8;

	private MansionFoundation() {
	}

	public static boolean containsMansion(StructureSet set) {
		return set.structures().stream().anyMatch(entry -> entry.structure().value() instanceof WoodlandMansionStructure);
	}

	/** All structures of sets with a woodland mansion: data packs add their own mansions to the set, which get the same limit. */
	public static Set<Structure> mansionSetStructures(List<Holder<StructureSet>> sets) {
		Set<Structure> structures = Collections.newSetFromMap(new IdentityHashMap<>());
		sets.stream()
				.map(Holder::value)
				.filter(MansionFoundation::containsMansion)
				.forEach(set -> set.structures().forEach(entry -> structures.add(entry.structure().value())));
		return structures;
	}

	/** The stub with its pieces already built (so they are not built twice), or empty if the ground does not suit the mansion. */
	public static Optional<Structure.GenerationStub> onFittingGround(Structure.GenerationStub stub, Structure.GenerationContext context) {
		StructurePiecesBuilder builder = stub.getPiecesBuilder();
		if (!fitsGround(builder, context)) {
			return Optional.empty();
		}
		return Optional.of(new Structure.GenerationStub(stub.position(), Either.right(builder)));
	}

	/** Stops at the first sample that does not fit: each one computes a whole noise column. */
	private static boolean fitsGround(StructurePiecesBuilder builder, Structure.GenerationContext context) {
		BoundingBox box = builder.getBoundingBox();
		PiecesContainer pieces = builder.build();
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
		for (int x = box.minX(); x <= box.maxX(); x += SAMPLE_SPACING) {
			for (int z = box.minZ(); z <= box.maxZ(); z += SAMPLE_SPACING) {
				if (!pieces.isInsidePiece(pos.set(x, box.minY(), z))) {
					continue;
				}
				int ground = context.chunkGenerator().getFirstOccupiedHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG, context.heightAccessor(),
						context.randomState());
				if (box.minY() - ground > MAX_DEPTH || ground - box.minY() > MAX_BURIED) {
					return false;
				}
			}
		}
		return true;
	}
}
