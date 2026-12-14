package de.madbyte.finisterra;

import de.madbyte.finisterra.compat.LookupBiomeRegistry;
import de.madbyte.finisterra.worldgen.biome.LayoutProvider;
import de.madbyte.finisterra.worldgen.density.VanillaTerrain;

import java.util.List;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.UnaryOperator;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.Registry;
import net.minecraft.core.Vec3i;
import net.minecraft.core.particles.DustColorTransitionOptions;
import net.minecraft.core.particles.ParticleOptions;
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
import net.minecraft.world.level.levelgen.NoiseRouter;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.densityfunction.DensityFunction;
import net.minecraft.world.level.levelgen.densityfunction.DensityFunctions;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool;
import net.minecraft.world.level.levelgen.structure.pools.alias.PoolAliasBinding;
import net.minecraft.world.level.levelgen.structure.structures.JigsawStructure;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.phys.Vec3;

import org.jspecify.annotations.Nullable;

//? if >=26.1 {
import de.madbyte.finisterra.worldgen.density.CaveAquiferExclusion;
import de.madbyte.finisterra.worldgen.density.ReplacedReference;
//? if >26.3
import net.minecraft.commands.CommandPermissionLevels;

import java.util.LinkedHashMap;
import java.util.Map;

import net.minecraft.server.permissions.Permissions;
import net.minecraft.world.level.levelgen.Aquifer;
import net.minecraft.world.level.levelgen.SpawnTargetPoint;
import net.minecraft.world.level.levelgen.densityfunction.DfRewriteRule;
import net.minecraft.world.level.levelgen.densityfunction.SamplerContext;
import net.minecraft.world.level.levelgen.densityfunction.op.BinaryFunction;
import net.minecraft.world.level.levelgen.densityfunction.op.CacheFunction;
import net.minecraft.world.level.levelgen.densityfunction.op.RangeChoiceFunction;
//?} else {
/*import de.madbyte.finisterra.compat.BiomeMods;
import de.madbyte.finisterra.legacy.ReferenceVisitor;
import de.madbyte.finisterra.legacy.SurfaceProbe;
import de.madbyte.finisterra.legacy.WiredOnce;
import de.madbyte.finisterra.mixin.StructurePlacementAccessor;
import de.madbyte.finisterra.legacy.mixin.JigsawStructureAccessor;
import de.madbyte.finisterra.legacy.mixin.RangeChoiceAccessor;
import de.madbyte.finisterra.legacy.mixin.TwoArgumentAccessor;

import java.util.Objects;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.AABB;
*///?}

/** Small API differences between the Minecraft versions, so that the code using them needs no version blocks. */
public final class VersionCompat {
	//? if <26.1 {
	/*private static final ResourceLocation MIN = ResourceLocation.withDefaultNamespace("min");
	*///?}

	/** Vanilla's {@code range_choice}: {@code whenInRange} where the input lies in [min, max), otherwise {@code whenOutOfRange}. */
	public record RangeChoice(DensityFunction input, float minInclusive, float maxExclusive, DensityFunction whenInRange,
			DensityFunction whenOutOfRange) {
		public DensityFunction create() {
			return DensityFunctions.rangeChoice(input, minInclusive, maxExclusive, whenInRange, whenOutOfRange);
		}
	}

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

	/** The aquifer exclusion with spots of bottom cave biomes kept dry; 1.21.1 decides the exclusion inside its aquifer. */
	public static DensityFunction withDryCaveSpots(DensityFunction exclusion, LayoutProvider layouts, VanillaTerrain terrain) {
		//? if >=26.1 {
		return new CaveAquiferExclusion(exclusion, layouts, terrain);
		//?} else {
		/*return exclusion;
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

	/** Shares one value per position among all users of the function. */
	public static DensityFunction cache(DensityFunction function) {
		//? if >=26.1 {
		return DensityFunctions.cache(function);
		//?} else {
		/*return DensityFunctions.cacheOnce(function);
		*///?}
	}

	/** Shares one value per column among all users of the function. */
	public static DensityFunction cachePerColumn(DensityFunction function) {
		//? if >=26.1 {
		return DensityFunctions.cache(function);
		//?} else {
		/*return DensityFunctions.cache2d(function);
		*///?}
	}

	/**
	 * Replaces registry references in a function and everything it contains. References without a replacement are
	 * followed; a replacement itself is not rewritten further.
	 */
	public static DensityFunction rewriteReferences(DensityFunction function,
			Function<DensityFunctions.HolderHolder, @Nullable DensityFunction> replacement) {
		//? if >=26.1 {
		DfRewriteRule rule = new DfRewriteRule() {
			@Override
			public DensityFunction rewrite(DensityFunction child) {
				DensityFunction replaced = child instanceof DensityFunctions.HolderHolder reference ? replacement.apply(reference) : null;
				return replaced != null ? replaced : child.rewriteChildren(this);
			}
		};
		return rule.rewrite(function);
		//?} else {
		/*return function.mapAll((ReferenceVisitor) replacement::apply);
		*///?}
	}

	/**
	 * A function put where vanilla had a registry reference, which on 26.x hashes as cheaply as one. 1.21.1 copies and
	 * hashes the router for every chunk, at each use of a shared function again; there it is wired once per chunk.
	 */
	public static DensityFunction replacedReference(DensityFunction function) {
		//? if >=26.1 {
		return new ReplacedReference(function);
		//?} else {
		/*return new WiredOnce(function);
		*///?}
	}

	/**
	 * For {@link #rewriteReferences}: keeps a registry reference as it is, but follows the inline holders that 1.21.1 wraps
	 * functions defined in data in.
	 */
	public static @Nullable DensityFunction keepRegistryReference(DensityFunctions.HolderHolder reference) {
		return reference.function().unwrapKey().isPresent() ? reference : null;
	}

	/**
	 * Replaces range choices in a function. Registry references stay as they are, and a replacement is not rewritten
	 * further, so matches must not nest.
	 */
	public static DensityFunction rewriteRangeChoices(DensityFunction function, Function<RangeChoice, @Nullable DensityFunction> replacement) {
		//? if >=26.1 {
		DfRewriteRule rule = new DfRewriteRule() {
			@Override
			public DensityFunction rewrite(DensityFunction child) {
				if (child instanceof DensityFunctions.HolderHolder reference && keepRegistryReference(reference) != null) {
					return child;
				}
				DensityFunction replaced = child instanceof RangeChoiceFunction(DensityFunction input, float min, float max, DensityFunction in,
						DensityFunction out) ? replacement.apply(new RangeChoice(input, min, max, in, out)) : null;
				return replaced != null ? replaced : child.rewriteChildren(this);
			}
		};
		return rule.rewrite(function);
		//?} else {
		/*return function.mapAll(new ReferenceVisitor() {
			@Override
			public @Nullable DensityFunction replace(DensityFunctions.HolderHolder reference) {
				return keepRegistryReference(reference);
			}

			@Override
			public DensityFunction apply(DensityFunction child) {
				if (!(child instanceof RangeChoiceAccessor choice)) {
					return child;
				}
				DensityFunction replaced = replacement.apply(new RangeChoice(choice.finisterra$input(), (float) choice.finisterra$minInclusive(),
						(float) choice.finisterra$maxExclusive(), choice.finisterra$whenInRange(), choice.finisterra$whenOutOfRange()));
				return replaced != null ? replaced : child;
			}
		});
		*///?}
	}

	/** The two arguments of a {@code min}, looking through caches and inline holders; null for any other function. */
	public static @Nullable List<DensityFunction> minArguments(DensityFunction function) {
		DensityFunction unwrapped = withoutWrappers(function);
		//? if >=26.1 {
		return unwrapped instanceof BinaryFunction(BinaryFunction.Type type, DensityFunction left, DensityFunction right) && type == BinaryFunction.Type.MIN
				? List.of(left, right) : null;
		//?} else {
		/*return unwrapped instanceof TwoArgumentAccessor min && MIN.equals(BuiltInRegistries.DENSITY_FUNCTION_TYPE.getKey(unwrapped.codec().codec()))
				? List.of(min.finisterra$argument1(), min.finisterra$argument2()) : null;
		*///?}
	}

	private static DensityFunction withoutWrappers(DensityFunction function) {
		if (function instanceof DensityFunctions.HolderHolder reference && reference.function().unwrapKey().isEmpty()) {
			return withoutWrappers(reference.function().value());
		}
		//? if >=26.1 {
		return function instanceof CacheFunction(DensityFunction input) ? withoutWrappers(input) : function;
		//?} else {
		/*return function instanceof DensityFunctions.MarkerOrMarked marker ? withoutWrappers(marker.wrapped()) : function;
		*///?}
	}

	/**
	 * The settings with every density function rewritten, in the router and wherever else the settings name one; the
	 * router's temperature and vegetation, which vanilla defines inline, also get their own wrappers. On 1.21.1, the surface rule
	 * gets the rules of biome mods.
	 *
	 * @param finalDensity       applied to the final density before the rewrite, for passes that need vanilla's references
	 * @param aquiferExclusion   applied to the aquifer exclusion after the rewrite; 26.x only, 1.21.1 decides it inside its aquifer
	 */
	@SuppressWarnings("deprecation")
	public static NoiseGeneratorSettings withRewrittenFunctions(NoiseGeneratorSettings settings, UnaryOperator<DensityFunction> rewrite,
			UnaryOperator<DensityFunction> temperature, UnaryOperator<DensityFunction> vegetation, UnaryOperator<DensityFunction> finalDensity,
			UnaryOperator<DensityFunction> aquiferExclusion) {
		NoiseRouter router = settings.noiseRouter();
		//? if >=26.1 {
		NoiseRouter rewritten = new NoiseRouter(
				temperature.apply(rewrite.apply(router.temperature())),
				vegetation.apply(rewrite.apply(router.vegetation())),
				rewrite.apply(router.continents()),
				rewrite.apply(router.erosion()),
				rewrite.apply(router.depth()),
				rewrite.apply(router.ridges()),
				rewrite.apply(router.chunkSurfaceLevel()),
				rewrite.apply(finalDensity.apply(router.finalDensity())));
		return new NoiseGeneratorSettings(
				settings.noiseSettings(),
				//? if <=26.3
				/*settings.defaultBlock(),*/
				settings.defaultFluid(),
				rewritten,
				settings.materialRule(),
				rewrite(settings.spawnTarget(), rewrite),
				settings.seaLevel(),
				settings.disableMobGeneration(),
				settings.aquifers().map(aquifers -> rewrite(aquifers, rewrite, aquiferExclusion)),
				settings.useLegacyRandomSource(),
				rewrite(settings.debugFunctions(), router, rewritten, rewrite));
		//?} else {
		/*// The spawn search samples the router's climate, so it sees the rewritten functions without further changes.
		NoiseRouter rewritten = new NoiseRouter(
				rewrite.apply(router.barrierNoise()),
				rewrite.apply(router.fluidLevelFloodednessNoise()),
				rewrite.apply(router.fluidLevelSpreadNoise()),
				rewrite.apply(router.lavaNoise()),
				temperature.apply(rewrite.apply(router.temperature())),
				vegetation.apply(rewrite.apply(router.vegetation())),
				rewrite.apply(router.continents()),
				rewrite.apply(router.erosion()),
				rewrite.apply(router.depth()),
				rewrite.apply(router.ridges()),
				rewrite.apply(router.initialDensityWithoutJaggedness()),
				rewrite.apply(finalDensity.apply(router.finalDensity())),
				rewrite.apply(router.veinToggle()),
				rewrite.apply(router.veinRidged()),
				rewrite.apply(router.veinGap()));
		return new NoiseGeneratorSettings(
				settings.noiseSettings(),
				settings.defaultBlock(),
				settings.defaultFluid(),
				rewritten,
				BiomeMods.surfaceRule(settings.surfaceRule()),
				settings.spawnTarget(),
				settings.seaLevel(),
				settings.disableMobGeneration(),
				settings.aquifersEnabled(),
				settings.oreVeinsEnabled(),
				settings.useLegacyRandomSource());
		*///?}
	}

	//? if >=26.1 {
	private static Aquifer.Config rewrite(Aquifer.Config aquifers, UnaryOperator<DensityFunction> rewrite, UnaryOperator<DensityFunction> exclusion) {
		return new Aquifer.Config(
				rewrite.apply(aquifers.barrierNoise()),
				rewrite.apply(aquifers.fluidLevelFloodednessNoise()),
				rewrite.apply(aquifers.fluidLevelSpreadNoise()),
				rewrite.apply(aquifers.lavaNoise()),
				exclusion.apply(rewrite.apply(aquifers.exclusion())),
				rewrite.apply(aquifers.surfaceLevel()));
	}

	/** The functions F3 shows, as the world sees them: router functions as rewritten there, others rewritten alike. */
	private static NoiseGeneratorSettings.DebugFunctions rewrite(NoiseGeneratorSettings.DebugFunctions debug, NoiseRouter vanilla,
			NoiseRouter rewritten, UnaryOperator<DensityFunction> rewrite) {
		List<DensityFunction> vanillaFunctions = routerFunctions(vanilla);
		List<DensityFunction> rewrittenFunctions = routerFunctions(rewritten);
		return new NoiseGeneratorSettings.DebugFunctions(debug.functions().stream().map(entry -> {
			int index = vanillaFunctions.indexOf(entry.function());
			DensityFunction function = index >= 0 ? rewrittenFunctions.get(index) : rewrite.apply(entry.function());
			return new NoiseGeneratorSettings.DebugFunctionEntry(entry.label(), function);
		}).toList());
	}

	private static List<DensityFunction> routerFunctions(NoiseRouter router) {
		return List.of(router.temperature(), router.vegetation(), router.continents(), router.erosion(), router.depth(), router.ridges(),
				router.chunkSurfaceLevel(), router.finalDensity());
	}

	/**
	 * The spawn search samples the climate functions it names directly, not through the router; without the rewrite it
	 * looks for vanilla land up to 2048 blocks from the origin, often beyond the world edge.
	 */
	private static List<SpawnTargetPoint> rewrite(List<SpawnTargetPoint> spawnTarget, UnaryOperator<DensityFunction> rewrite) {
		return spawnTarget.stream().map(point -> {
			Map<Holder<DensityFunction>, Climate.Parameter> parameters = new LinkedHashMap<>();
			point.parameters().forEach((function, range) -> parameters.put(rewrite(function, rewrite), range));
			return new SpawnTargetPoint(parameters);
		}).toList();
	}

	private static Holder<DensityFunction> rewrite(Holder<DensityFunction> function, UnaryOperator<DensityFunction> rewrite) {
		DensityFunctions.HolderHolder reference = new DensityFunctions.HolderHolder(function);
		DensityFunction rewritten = rewrite.apply(reference);
		return rewritten == reference ? function : Holder.direct(rewritten);
	}
	//?}
}
