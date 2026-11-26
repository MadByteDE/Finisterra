package de.madbyte.finisterra;

import java.util.function.Function;
import java.util.function.UnaryOperator;

import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.NoiseRouter;
import net.minecraft.world.level.levelgen.densityfunction.DensityFunction;
import net.minecraft.world.level.levelgen.densityfunction.DensityFunctions;

import org.jspecify.annotations.Nullable;

//? if >=26.1 {
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import net.minecraft.core.Holder;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.levelgen.Aquifer;
import net.minecraft.world.level.levelgen.SpawnTargetPoint;
import net.minecraft.world.level.levelgen.densityfunction.DfRewriteRule;
//?} else {
/*import de.madbyte.finisterra.legacy.ReferenceVisitor;
*///?}

/** Small API differences between the Minecraft versions, so that the code using them needs no version blocks. */
public final class VersionCompat {
	private VersionCompat() {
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
	 * The settings with every density function rewritten, in the router and wherever else the settings name one; the
	 * router's temperature and vegetation, which vanilla defines inline, also get their own wrappers.
	 */
	@SuppressWarnings("deprecation")
	public static NoiseGeneratorSettings withRewrittenFunctions(NoiseGeneratorSettings settings, UnaryOperator<DensityFunction> rewrite,
			UnaryOperator<DensityFunction> temperature, UnaryOperator<DensityFunction> vegetation) {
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
				rewrite.apply(router.finalDensity()));
		return new NoiseGeneratorSettings(
				settings.noiseSettings(),
				settings.defaultBlock(),
				settings.defaultFluid(),
				rewritten,
				settings.materialRule(),
				rewrite(settings.spawnTarget(), rewrite),
				settings.seaLevel(),
				settings.disableMobGeneration(),
				settings.aquifers().map(aquifers -> rewrite(aquifers, rewrite)),
				settings.useLegacyRandomSource(),
				settings.debugFunctions());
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
				rewrite.apply(router.finalDensity()),
				rewrite.apply(router.veinToggle()),
				rewrite.apply(router.veinRidged()),
				rewrite.apply(router.veinGap()));
		return new NoiseGeneratorSettings(
				settings.noiseSettings(),
				settings.defaultBlock(),
				settings.defaultFluid(),
				rewritten,
				settings.surfaceRule(),
				settings.spawnTarget(),
				settings.seaLevel(),
				settings.disableMobGeneration(),
				settings.aquifersEnabled(),
				settings.oreVeinsEnabled(),
				settings.useLegacyRandomSource());
		*///?}
	}

	//? if >=26.1 {
	private static Aquifer.Config rewrite(Aquifer.Config aquifers, UnaryOperator<DensityFunction> rewrite) {
		return new Aquifer.Config(
				rewrite.apply(aquifers.barrierNoise()),
				rewrite.apply(aquifers.fluidLevelFloodednessNoise()),
				rewrite.apply(aquifers.fluidLevelSpreadNoise()),
				rewrite.apply(aquifers.lavaNoise()),
				rewrite.apply(aquifers.exclusion()),
				rewrite.apply(aquifers.surfaceLevel()));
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
