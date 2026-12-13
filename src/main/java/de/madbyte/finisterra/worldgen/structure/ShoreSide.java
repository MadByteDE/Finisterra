package de.madbyte.finisterra.worldgen.structure;

import de.madbyte.finisterra.VersionCompat;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.Structure;

/**
 * Keeps structures on the side of the waterline their biome stands for, which vanilla takes for granted: an ocean biome lies
 * under water, a land biome above it. Biomes follow the island's coastal profile, while the real waterline can lie elsewhere
 * where vanilla's terrain has its own bays and hills.
 */
public final class ShoreSide {
	private static final TagKey<Biome> IS_SWAMP = TagKey.create(Registries.BIOME, Identifier.fromNamespaceAndPath("c", "is_swamp"));
	/** Starts further below the ground are underground structures (mineshafts, buried ruins), which the waterline does not concern. */
	private static final int MAX_BURIED = 8;

	private ShoreSide() {
	}

	/** Whether the ground at the start lies on the side of the waterline that the biome there stands for. */
	public static boolean fits(Structure.GenerationStub stub, Structure.GenerationContext context) {
		BlockPos start = stub.position();
		ChunkGenerator generator = context.chunkGenerator();
		int ground = generator.getFirstOccupiedHeight(start.getX(), start.getZ(), Heightmap.Types.OCEAN_FLOOR_WG, context.heightAccessor(),
				context.randomState());
		if (start.getY() < ground - MAX_BURIED) {
			return true;
		}
		Holder<Biome> biome = VersionCompat.biomes(context.biomeSource(), VersionCompat.climateSampler(context))
				.at(QuartPos.fromBlock(start.getX()), QuartPos.fromBlock(start.getY()), QuartPos.fromBlock(start.getZ()));
		if (biome.is(BiomeTags.IS_BEACH) || biome.is(BiomeTags.IS_RIVER) || biome.is(IS_SWAMP)) {
			return true;
		}
		boolean underWater = ground < generator.getSeaLevel() - 1;
		return underWater == biome.is(BiomeTags.IS_OCEAN);
	}
}
