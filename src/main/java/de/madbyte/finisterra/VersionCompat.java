package de.madbyte.finisterra;

import de.madbyte.finisterra.compat.LookupBiomeRegistry;

import java.util.List;
import java.util.function.Predicate;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.Registry;
import net.minecraft.core.Vec3i;
import net.minecraft.core.particles.DustColorTransitionOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Leashable;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool;
import net.minecraft.world.level.levelgen.structure.pools.alias.PoolAliasBinding;
import net.minecraft.world.level.levelgen.structure.structures.JigsawStructure;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.phys.Vec3;

//? if >=26.1 {
//? if >26.3
import net.minecraft.commands.CommandPermissionLevels;

import net.minecraft.server.permissions.Permissions;
import net.minecraft.world.level.levelgen.densityfunction.SamplerContext;
//?} else {
/*import de.madbyte.finisterra.legacy.SurfaceProbe;
import de.madbyte.finisterra.mixin.StructurePlacementAccessor;
import de.madbyte.finisterra.legacy.mixin.JigsawStructureAccessor;

import java.util.Objects;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.AABB;
*///?}

/** Small API differences between the Minecraft versions, so that the code using them needs no version blocks. */
public final class VersionCompat {
	/** The biome a source chooses at a quart position. */
	@FunctionalInterface
	public interface BiomeAt {
		Holder<Biome> at(int quartX, int quartY, int quartZ);
	}

	private VersionCompat() {
	}

	public static Predicate<CommandSourceStack> gamemasters() {
		//? if >26.3 {
		return Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS);
		//?} else if >=26.1 {
		/*return Commands.hasPermission(Commands.LEVEL_GAMEMASTERS);
		*///?} else {
		/*return source -> source.hasPermission(Commands.LEVEL_GAMEMASTERS);
		*///?}
	}

	public static boolean isGamemaster(ServerPlayer player) {
		//? if >=26.1 {
		return player.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER);
		//?} else {
		/*return player.hasPermissions(Commands.LEVEL_GAMEMASTERS);
		*///?}
	}

	public static boolean isSingleplayerOwner(MinecraftServer server, ServerPlayer player) {
		//? if >=26.1 {
		return server.isSingleplayerOwner(player.nameAndId());
		//?} else {
		/*return server.isSingleplayerOwner(player.getGameProfile());
		*///?}
	}

	/** The world option "Generate Structures"; vanilla checks it only when a chunk gets its structure starts. */
	public static boolean generatesStructures(MinecraftServer server) {
		//? if >=26.1 {
		return server.getWorldGenSettings().options().generateStructures();
		//?} else {
		/*return server.getWorldData().worldGenOptions().generateStructures();
		*///?}
	}

	public static HoverEvent showText(Component text) {
		//? if >=26.1 {
		return new HoverEvent.ShowText(text);
		//?} else {
		/*return new HoverEvent(HoverEvent.Action.SHOW_TEXT, text);
		*///?}
	}

	/** Puts the command into the chat field, to be sent or edited. */
	public static ClickEvent suggestCommand(String command) {
		//? if >=26.1 {
		return new ClickEvent.SuggestCommand(command);
		//?} else {
		/*return new ClickEvent(ClickEvent.Action.SUGGEST_COMMAND, command);
		*///?}
	}

	/** A climate sampler of the world that caches its density functions, for many lookups outside of chunk generation. */
	public static Climate.Sampler cachingClimateSampler(RandomState state) {
		//? if >=26.1 {
		return state.createClimateSampler(SamplerContext.builder().enableCaches().build());
		//?} else {
		/*return state.sampler();
		*///?}
	}

	/** A random state for noise settings outside of any world, as the island preview needs one. */
	public static RandomState randomState(NoiseGeneratorSettings settings, HolderLookup.Provider registries, long seed) {
		//? if >26.3 {
		return RandomState.createForTesting(registries.lookupOrThrow(Registries.NOISE), seed, settings);
		//?} else if >=26.1 {
		/*return RandomState.create(registries.lookupOrThrow(Registries.NOISE), seed, settings);
		*///?} else {
		/*return RandomState.create(settings, registries.lookupOrThrow(Registries.NOISE), seed);
		*///?}
	}

	/** The biome registry behind a lookup, for mod APIs that ask for it; a view of the lookup where it is no registry. */
	public static Registry<Biome> biomeRegistry(HolderGetter<Biome> biomes) {
		//? if >=26.1 {
		return biomes instanceof Registry<Biome> registry ? registry : new LookupBiomeRegistry(biomes);
		//?} else {
		/*return new LookupBiomeRegistry(biomes);
		*///?}
	}

	/** The climate sampler a structure checks its biome with. */
	public static Climate.Sampler climateSampler(Structure.GenerationContext context) {
		//? if >=26.1 {
		return context.climateSampler();
		//?} else {
		/*return context.randomState().sampler();
		*///?}
	}

	public static BiomeAt biomes(BiomeSource source, Climate.Sampler sampler) {
		//? if >=26.1 {
		return source.createResolver(sampler)::getNoiseBiome;
		//?} else {
		/*return (quartX, quartY, quartZ) -> source.getNoiseBiome(quartX, quartY, quartZ, sampler);
		*///?}
	}

	public static ParticleOptions dust(int fromColor, int toColor, float scale) {
		//? if >=26.1 {
		return new DustColorTransitionOptions(fromColor, toColor, scale);
		//?} else {
		/*return new DustColorTransitionOptions(Vec3.fromRGB24(fromColor).toVector3f(), Vec3.fromRGB24(toColor).toVector3f(), scale);
		*///?}
	}

	/**
	 * Sends still particles to one player, spread around the position by the given deviations. Without {@code farAway},
	 * the server and the client only show them within 32 blocks.
	 */
	public static void sendParticles(ServerLevel level, ServerPlayer player, ParticleOptions particle, boolean farAway, Vec3 position, int count,
			Vec3 spread) {
		//? if >=26.1 {
		level.sendParticles(player, particle, farAway, false, position.x, position.y, position.z, count, spread.x, spread.y, spread.z, 0.0);
		//?} else {
		/*level.sendParticles(player, particle, farAway, position.x, position.y, position.z, count, spread.x, spread.y, spread.z, 0.0);
		*///?}
	}

	public static int chunkX(ChunkPos chunk) {
		//? if >=26.1 {
		return chunk.x();
		//?} else {
		/*return chunk.x;
		*///?}
	}

	public static int chunkZ(ChunkPos chunk) {
		//? if >=26.1 {
		return chunk.z();
		//?} else {
		/*return chunk.z;
		*///?}
	}

	/** Two coordinates packed into one long, as for chunk positions. */
	public static long pack(int x, int z) {
		//? if >=26.1 {
		return ChunkPos.pack(x, z);
		//?} else {
		/*return ChunkPos.asLong(x, z);
		*///?}
	}

	public static Vec3i locateOffset(RandomSpreadStructurePlacement placement) {
		//? if >=26.1 {
		return placement.locateOffset();
		//?} else {
		/*return ((StructurePlacementAccessor) placement).finisterra$locateOffset();
		*///?}
	}

	/** The first free height of a column before the chunk is generated, as the heightmap {@code type} would have it. */
	public static int firstFreeHeight(ChunkGenerator generator, int x, int z, Heightmap.Types type, LevelHeightAccessor height,
			RandomState state) {
		//? if >26.3 {
		return generator.getFirstFreeHeight(x, z, type, height, state);
		//?} else {
		/*return generator.getBaseHeight(x, z, type, height, state);
		*///?}
	}

	public static Holder<StructureTemplatePool> startPool(JigsawStructure structure) {
		//? if >=26.1 {
		return structure.getStartPool();
		//?} else {
		/*return ((JigsawStructureAccessor) (Object) structure).finisterra$startPool();
		*///?}
	}

	public static List<PoolAliasBinding> poolAliases(JigsawStructure structure) {
		//? if >=26.1 {
		return structure.getPoolAliases();
		//?} else {
		/*return ((JigsawStructureAccessor) (Object) structure).finisterra$poolAliases();
		*///?}
	}

	/** The pools that jigsaw blocks link to. */
	//? if >=26.1 {
	public static List<ResourceKey<StructureTemplatePool>> jigsawPools(List<StructureTemplate.JigsawBlockInfo> jigsaws) {
		return jigsaws.stream().map(StructureTemplate.JigsawBlockInfo::pool).toList();
	}
	//?} else {
	/*public static List<ResourceKey<StructureTemplatePool>> jigsawPools(List<StructureTemplate.StructureBlockInfo> jigsaws) {
		return jigsaws.stream()
				.map(info -> ResourceLocation.tryParse(info.nbt().getString("pool")))
				.filter(Objects::nonNull)
				.map(id -> ResourceKey.create(Registries.TEMPLATE_POOL, id))
				.toList();
	}
	*///?}

	/** The height above the terrain or the sea, as {@link #firstFreeHeight} with {@code WORLD_SURFACE_WG}. */
	public static int surfaceHeight(ChunkGenerator generator, int x, int z, LevelHeightAccessor height, RandomState state) {
		//? if >=26.1 {
		return firstFreeHeight(generator, x, z, Heightmap.Types.WORLD_SURFACE_WG, height, state);
		//?} else {
		/*return SurfaceProbe.height(state, x, z, height.getMinBuildHeight(), height.getMaxBuildHeight(), generator.getSeaLevel());
		*///?}
	}

	public static boolean hasTypeTag(Entity entity, TagKey<EntityType<?>> tag) {
		//? if >=26.1 {
		return entity.typeHolder().is(tag);
		//?} else {
		/*return entity.getType().is(tag);
		*///?}
	}

	/** The leashable entities a holder keeps on a leash. */
	public static List<Leashable> leashedTo(Entity holder) {
		//? if >=26.1 {
		return Leashable.leashableLeashedTo(holder);
		//?} else {
		/*AABB area = holder.getBoundingBox().inflate(Leashable.LEASH_TOO_FAR_DIST);
		return holder.level().getEntitiesOfClass(Entity.class, area, entity -> entity instanceof Leashable leashable && leashable.getLeashHolder() == holder)
				.stream().map(Leashable.class::cast).toList();
		*///?}
	}
}
