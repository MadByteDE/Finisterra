package de.madbyte.finisterra.worldgen.density;

import de.madbyte.finisterra.worldgen.biome.LayoutProvider;

import java.util.List;
import java.util.function.Function;
import java.util.function.UnaryOperator;

import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.NoiseRouter;
import net.minecraft.world.level.levelgen.densityfunction.DensityFunction;
import net.minecraft.world.level.levelgen.densityfunction.DensityFunctions;

import org.jspecify.annotations.Nullable;

//? if >=26.1 {
import java.util.LinkedHashMap;
import java.util.Map;

import net.minecraft.core.Holder;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.levelgen.Aquifer;
import net.minecraft.world.level.levelgen.SpawnTargetPoint;
import net.minecraft.world.level.levelgen.densityfunction.DfRewriteRule;
import net.minecraft.world.level.levelgen.densityfunction.op.BinaryFunction;
import net.minecraft.world.level.levelgen.densityfunction.op.CacheFunction;
import net.minecraft.world.level.levelgen.densityfunction.op.RangeChoiceFunction;
//?} else {
/*import de.madbyte.finisterra.compat.BiomeMods;
import de.madbyte.finisterra.legacy.ReferenceVisitor;
import de.madbyte.finisterra.legacy.WiredOnce;
import de.madbyte.finisterra.legacy.mixin.RangeChoiceAccessor;
import de.madbyte.finisterra.legacy.mixin.TwoArgumentAccessor;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
*///?}

/**
 * Version differences of the density functions, for rewriting vanilla's noise router; small API differences elsewhere go
 * into {@code VersionCompat}.
 */
public final class DensityCompat {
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

	private DensityCompat() {
	}

	/** The aquifer exclusion with spots of bottom cave biomes kept dry; 1.21.1 decides the exclusion inside its aquifer. */
	public static DensityFunction withDryCaveSpots(DensityFunction exclusion, LayoutProvider layouts, VanillaTerrain terrain) {
		//? if >=26.1 {
		return new CaveAquiferExclusion(exclusion, layouts, terrain);
		//?} else {
		/*return exclusion;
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
