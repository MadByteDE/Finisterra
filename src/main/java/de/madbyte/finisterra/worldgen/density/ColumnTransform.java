package de.madbyte.finisterra.worldgen.density;

/** Changes density values by column; free of Minecraft, so every version shares it. */
public interface ColumnTransform {
	/** Computed once per column. */
	ValueFunction column(int blockX, int blockZ);

	default float apply(float value, int blockX, int blockZ) {
		return column(blockX, blockZ).apply(value);
	}

	@FunctionalInterface
	interface ValueFunction {
		float apply(float value);
	}
}
