package de.madbyte.finisterra.worldgen.density;

import de.madbyte.finisterra.Finisterra;
import de.madbyte.finisterra.worldgen.biome.BiomeLayout;
import de.madbyte.finisterra.worldgen.biome.ClimateParameter;
import de.madbyte.finisterra.worldgen.biome.LayoutProvider;

import net.minecraft.resources.Identifier;
import net.minecraft.world.level.levelgen.WorldgenRandom;
import net.minecraft.world.level.levelgen.densityfunction.DensityFunction;

//? if >=26.1 {
import com.mojang.serialization.MapCodec;

import net.minecraft.util.Interval;
import net.minecraft.world.level.levelgen.densityfunction.DensitySampler;
import net.minecraft.world.level.levelgen.densityfunction.DfRewriteRule;
//?} else {
/*import de.madbyte.finisterra.legacy.ColumnFunction;
import de.madbyte.finisterra.legacy.SeededVisitor;
import de.madbyte.finisterra.legacy.WindowFunction;

import java.util.List;

import net.minecraft.util.KeyDispatchDataCodec;
*///?}

/**
 * A climate parameter of the terrain after the biome layout and the island (see {@link ClimateTransform}). The layout is
 * created when the function is compiled with the world seed. Runtime-only, without a codec.
 *
 * @param input   the vanilla function, read at the layout's terrain window
 * @param role    what the function gives, the climate the world sees unless it serves the land rise
 * @param terrain the vanilla climate, which the layout samples when it is created
 */
public record ClimateFunction(DensityFunction input, ClimateParameter parameter, ClimateTransform.Role role, LayoutProvider layouts,
		VanillaTerrain terrain) implements DensityFunction {
	private static final Identifier LAYOUT_RANDOM = Finisterra.id("biome_layout");
	private static final Identifier COAST_RANDOM = Finisterra.id("coast");
	/** Climate boxes reach slightly beyond the usual noise range (e.g. mushroom fields at -1.2). */
	private static final float LIMIT = 1.2F;

	public ClimateFunction(DensityFunction input, ClimateParameter parameter, LayoutProvider layouts, VanillaTerrain terrain) {
		this(input, parameter, ClimateTransform.Role.PROFILE, layouts, terrain);
	}

	/** The coast seed of a world, as its terrain derives it from the world seed, for a preview before the world exists. */
	public static long coastSeed(long worldSeed) {
		return WorldgenRandom.Algorithm.XOROSHIRO.newInstance(worldSeed).forkPositional().fromHashOf(COAST_RANDOM).nextLong();
	}

	//? if >=26.1 {
	@Override
	public DensitySampler compileSampler(CompileContext context) {
		BiomeLayout layout = layout(layouts, terrain, context);
		return new ColumnSampler(WindowSampler.of(input.compileSampler(context), layout.window()), new ClimateTransform(parameter, role, layout));
	}

	@Override
	public DensityFunction rewriteChildren(DfRewriteRule rule) {
		DensityFunction rewritten = rule.rewrite(input);
		return rewritten == input ? this : new ClimateFunction(rewritten, parameter, role, layouts, terrain);
	}

	/** The layout of the world being compiled, the same for every function compiled with its seeds. */
	static BiomeLayout layout(LayoutProvider layouts, VanillaTerrain terrain, CompileContext context) {
		return layouts.layoutFor(context.createRandom(LAYOUT_RANDOM).nextLong(), context.createRandom(COAST_RANDOM).nextLong(),
				() -> terrain.compile(context));
	}

	@Override
	public Interval range() {
		return Interval.encapsulating(input.range(), Interval.of(-LIMIT, LIMIT));
	}

	@Override
	public @Axes int domainAxes() {
		return AXIS_X | AXIS_Z;
	}

	@Override
	public MapCodec<? extends DensityFunction> codec() {
		throw new UnsupportedOperationException("ClimateFunction is runtime-only and cannot be serialized");
	}
	//?} else {
	/*@Override
	public DensityFunction mapAll(Visitor visitor) {
		DensityFunction mapped = input.mapAll(visitor);
		if (visitor instanceof SeededVisitor seeded) {
			BiomeLayout layout = layouts.layoutFor(seeded.seed(LAYOUT_RANDOM), seeded.seed(COAST_RANDOM), () -> terrain.compile(seeded));
			ColumnTransform columns = seeded.shared(List.of(layouts, parameter, role), () -> new ClimateTransform(parameter, role, layout));
			return visitor.apply(new ColumnFunction(WindowFunction.of(mapped, layout.window()), columns, minValue(), maxValue()));
		}
		return visitor.apply(new ClimateFunction(mapped, parameter, role, layouts, terrain));
	}

	@Override
	public double compute(FunctionContext context) {
		throw new IllegalStateException("ClimateFunction is not wired to a world seed");
	}

	@Override
	public void fillArray(double[] values, ContextProvider provider) {
		throw new IllegalStateException("ClimateFunction is not wired to a world seed");
	}

	@Override
	public double minValue() {
		return Math.min(input.minValue(), -LIMIT);
	}

	@Override
	public double maxValue() {
		return Math.max(input.maxValue(), LIMIT);
	}

	@Override
	public KeyDispatchDataCodec<? extends DensityFunction> codec() {
		throw new UnsupportedOperationException("ClimateFunction is runtime-only and cannot be serialized");
	}
	*///?}

	/** Cheap parts only: vanilla looks up samplers by function for every chunk, and the full hash walks the whole input. */
	@Override
	public int hashCode() {
		return 31 * (31 * layouts.hashCode() + parameter.hashCode()) + role.hashCode();
	}
}
