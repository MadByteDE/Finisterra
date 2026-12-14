package de.madbyte.finisterra.legacy;

import de.madbyte.finisterra.worldgen.FiniteBiomeSource;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.material.FluidState;

/**
 * Water sources that the post-processing of a fresh chunk would tick without effect: with water sources on all four sides
 * and below, a source has nowhere to flow. 1.21.1's aquifer marks most of the sea for this, and ticking it all held up the
 * server thread while chunks over the sea loaded; later versions mark far fewer. Only in finite worlds.
 */
public final class EnclosedFluids {
	private static final Direction[] NEIGHBORS = {Direction.DOWN, Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST};

	private EnclosedFluids() {
	}

	public static boolean skipsTick(ServerLevel level, BlockPos pos, FluidState fluid) {
		if (!fluid.isSource() || !fluid.is(FluidTags.WATER) || !(level.getChunkSource().getGenerator().getBiomeSource() instanceof FiniteBiomeSource)) {
			return false;
		}
		BlockPos.MutableBlockPos neighbor = new BlockPos.MutableBlockPos();
		for (Direction direction : NEIGHBORS) {
			FluidState other = level.getFluidState(neighbor.setWithOffset(pos, direction));
			if (!other.isSource() || other.getType() != fluid.getType()) {
				return false;
			}
		}
		return true;
	}
}
