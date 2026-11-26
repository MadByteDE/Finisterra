package de.madbyte.finisterra.worldgen.density;

import de.madbyte.finisterra.Finisterra;
import de.madbyte.finisterra.worldgen.island.IslandProvider;

import net.minecraft.resources.Identifier;
import net.minecraft.world.level.levelgen.densityfunction.DensityFunction;

//? if >=26.1 {
import com.mojang.serialization.MapCodec;

import net.minecraft.util.Interval;
import net.minecraft.world.level.levelgen.densityfunction.DensitySampler;
import net.minecraft.world.level.levelgen.densityfunction.DfRewriteRule;
//?} else {
/*import de.madbyte.finisterra.legacy.ColumnFunction;
import de.madbyte.finisterra.legacy.SeededVisitor;

import java.util.List;

import net.minecraft.util.KeyDispatchDataCodec;
*///?}

/**
 * Reshapes a climate parameter of the terrain by the island, which gets its coast when the function is compiled with the
 * world seed. Runtime-only, without a codec.
 */
public record IslandFunction(DensityFunction input, IslandProvider island, IslandTransform transform) implements DensityFunction {
	private static final Identifier COAST_RANDOM = Finisterra.id("coast");

	//? if >=26.1 {
	@Override
	public DensitySampler compileSampler(CompileContext context) {
		long coastSeed = context.createRandom(COAST_RANDOM).nextLong();
		return new ColumnSampler(input.compileSampler(context), transform.of(island.forSeed(coastSeed)));
	}

	@Override
	public DensityFunction rewriteChildren(DfRewriteRule rule) {
		DensityFunction rewritten = rule.rewrite(input);
		return rewritten == input ? this : new IslandFunction(rewritten, island, transform);
	}

	@Override
	public Interval range() {
		return Interval.encapsulating(input.range(), Interval.of(transform.min(), transform.max()));
	}

	@Override
	public @Axes int domainAxes() {
		return AXIS_X | AXIS_Z;
	}

	@Override
	public MapCodec<? extends DensityFunction> codec() {
		throw new UnsupportedOperationException("IslandFunction is runtime-only and cannot be serialized");
	}
	//?} else {
	/*@Override
	public DensityFunction mapAll(Visitor visitor) {
		DensityFunction mapped = input.mapAll(visitor);
		if (visitor instanceof SeededVisitor seeded) {
			ColumnTransform columns = seeded.shared(List.of(island, transform), () -> transform.of(island.forSeed(seeded.seed(COAST_RANDOM))));
			return visitor.apply(new ColumnFunction(mapped, columns, minValue(), maxValue()));
		}
		return visitor.apply(new IslandFunction(mapped, island, transform));
	}

	@Override
	public double compute(FunctionContext context) {
		throw new IllegalStateException("IslandFunction is not wired to a world seed");
	}

	@Override
	public void fillArray(double[] values, ContextProvider provider) {
		throw new IllegalStateException("IslandFunction is not wired to a world seed");
	}

	@Override
	public double minValue() {
		return Math.min(input.minValue(), transform.min());
	}

	@Override
	public double maxValue() {
		return Math.max(input.maxValue(), transform.max());
	}

	@Override
	public KeyDispatchDataCodec<? extends DensityFunction> codec() {
		throw new UnsupportedOperationException("IslandFunction is runtime-only and cannot be serialized");
	}
	*///?}

	/** Cheap parts only: vanilla looks up samplers by function for every chunk, and the full hash walks the whole input. */
	@Override
	public int hashCode() {
		return 31 * island.hashCode() + transform.hashCode();
	}
}
