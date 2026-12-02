package de.madbyte.finisterra.worldgen;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.levelgen.Heightmap;

/** The bonus chest of finite worlds, which stands on land. */
public final class BonusChest {
	private BonusChest() {
	}

	/** Vanilla takes the surface of water for ground. The sea floor instead, which is never free, makes it try another column. */
	public static BlockPos onLand(WorldGenLevel level, BlockPos pos) {
		if (!isFinite(level) || level.getFluidState(pos.below()).isEmpty()) {
			return pos;
		}
		return level.getHeightmapPos(Heightmap.Types.OCEAN_FLOOR, pos).below();
	}

	private static boolean isFinite(WorldGenLevel level) {
		return level.getLevel().getChunkSource().getGenerator().getBiomeSource() instanceof FiniteBiomeSource;
	}
}
