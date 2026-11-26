package de.madbyte.finisterra.worldgen.density;

/** Changes density values by a function that only depends on the column; free of Minecraft, so every version shares it. */
public interface ColumnTransform {
	/** The function for all values of a column, computed once per column. */
	ValueFunction column(int blockX, int blockZ);

	default float apply(float value, int blockX, int blockZ) {
		return column(blockX, blockZ).apply(value);
	}

	@FunctionalInterface
	interface ValueFunction {
		ValueFunction IDENTITY = value -> value;

		float apply(float value);
	}
}
