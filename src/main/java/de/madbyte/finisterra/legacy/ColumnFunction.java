package de.madbyte.finisterra.legacy;

import de.madbyte.finisterra.worldgen.density.ColumnTransform;
import de.madbyte.finisterra.worldgen.density.RuntimeFunction;

import net.minecraft.world.level.levelgen.DensityFunction;

/** Applies a {@link ColumnTransform} to the values of another function; 1.21.1's counterpart of {@code ColumnSampler}. */
public record ColumnFunction(DensityFunction input, ColumnTransform transform, double minValue, double maxValue) implements RuntimeFunction {
	@Override
	public double compute(FunctionContext context) {
		return transform.apply((float) input.compute(context), context.blockX(), context.blockZ());
	}

	@Override
	public void fillArray(double[] values, ContextProvider provider) {
		input.fillArray(values, provider);
		ColumnTransform.ValueFunction column = null;
		int columnX = 0;
		int columnZ = 0;
		for (int i = 0; i < values.length; i++) {
			FunctionContext context = provider.forIndex(i);
			if (column == null || context.blockX() != columnX || context.blockZ() != columnZ) {
				columnX = context.blockX();
				columnZ = context.blockZ();
				column = transform.column(columnX, columnZ);
			}
			values[i] = column.apply((float) values[i]);
		}
	}

	@Override
	public DensityFunction mapAll(Visitor visitor) {
		return visitor.apply(new ColumnFunction(input.mapAll(visitor), transform, minValue, maxValue));
	}

	/** Cheap: vanilla keeps functions in hash maps while wiring them, and the full hash walks the whole input. */
	@Override
	public int hashCode() {
		return transform.hashCode();
	}
}
