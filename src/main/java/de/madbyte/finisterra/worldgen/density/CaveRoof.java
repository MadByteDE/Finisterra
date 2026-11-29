package de.madbyte.finisterra.worldgen.density;

import de.madbyte.finisterra.Finisterra;
import de.madbyte.finisterra.VersionCompat;

import java.util.List;

import net.minecraft.world.level.levelgen.densityfunction.DensityFunction;
import net.minecraft.world.level.levelgen.densityfunction.DensityFunctions;

/**
 * Keeps cheese caves below a roof of solid ground, narrows big cave entrances near the surface and closes entrances high
 * above it. Vanilla opens cheese caves where {@code sloped_cheese} exceeds the surface threshold, in density that grows
 * with depth × factor, so under the island's flat land they reach up close to the surface. Details:
 * docs/agents/island-shape.md.
 */
public final class CaveRoof {
	static final float MIN_ROOF_BLOCKS = 12.0F;
	static final float TAPER_BLOCKS = 24.0F;
	/** {@code NoiseRouterData.SURFACE_DENSITY_THRESHOLD}. */
	private static final float THRESHOLD = 1.5625F;
	/** Where vanilla's top slide ({@code clamp(1.5 - 0.64 × sloped_cheese, 0, 0.5)}) has faded out. */
	private static final float TOP_SLIDE_END = 1.5F / 0.64F;
	/** Lift of the big entrances: full down to {@link #ENTRANCE_LIFT_FULL_BLOCKS} below the base surface, gone at the end. */
	private static final float ENTRANCE_LIFT = 0.25F;
	private static final float ENTRANCE_LIFT_FULL_BLOCKS = 6.0F;
	private static final float ENTRANCE_LIFT_END_BLOCKS = 18.0F;
	/** Blocks above the base surface over which entrances close. */
	private static final float ENTRANCE_CLOSE_START_BLOCKS = 16.0F;
	private static final float ENTRANCE_CLOSE_FULL_BLOCKS = 24.0F;
	private static final float ENTRANCE_CLOSE_LIFT = 1.0F;
	/** Lift of the spaghetti entrances, growing from sea level up. */
	private static final int HIGH_ENTRANCE_START_Y = 63;
	private static final int HIGH_ENTRANCE_FULL_Y = 180;
	private static final float HIGH_ENTRANCE_LIFT = 0.1F;

	private CaveRoof() {
	}

	/**
	 * The final density with the roof and the narrowed entrances; unchanged, with a warning, if it has no vanilla cave
	 * choice. Runs on vanilla's references, before the climate functions are replaced, which resolves them.
	 *
	 * @param depth the router's depth, 0 at the base surface and growing by 1/128 per block downwards
	 */
	public static DensityFunction apply(DensityFunction finalDensity, DensityFunction depth) {
		DensityFunction target = finalDensity;
		while (target instanceof DensityFunctions.HolderHolder reference) {
			target = reference.function().value();
		}
		Entrances entrances = new Entrances(depth);
		DensityFunction roof = roof(depth);
		boolean[] found = new boolean[1];
		DensityFunction rewritten = VersionCompat.rewriteRangeChoices(target, choice -> {
			if (!isCaveChoice(choice)) {
				return null;
			}
			found[0] = true;
			DensityFunction roofed = DensityFunctions.min(choice.input(), roof);
			// In the cave branch sloped_cheese only drives the top slide.
			DensityFunction caves = VersionCompat.rewriteReferences(choice.whenOutOfRange(),
					reference -> DensityKeys.isOneOf(reference, DensityKeys.SLOPED_CHEESE) ? roofed : VersionCompat.keepRegistryReference(reference));
			return new VersionCompat.RangeChoice(roofed, choice.minInclusive(), choice.maxExclusive(), entrances.narrowIn(choice.whenInRange()),
					entrances.narrowIn(caves)).create();
		});
		if (!found[0]) {
			Finisterra.LOGGER.warn("The terrain has no vanilla cave choice; caves keep their vanilla shape near the surface");
			return finalDensity;
		}
		return rewritten;
	}

	/** No cheese caves in the top {@link #MIN_ROOF_BLOCKS} below the base surface, then the full top slide over {@link #TAPER_BLOCKS}. */
	private static DensityFunction roof(DensityFunction depth) {
		float perBlock = (TOP_SLIDE_END - THRESHOLD) / TAPER_BLOCKS;
		return DensityFunctions.add(DensityFunctions.constant(THRESHOLD - perBlock * MIN_ROOF_BLOCKS),
				DensityFunctions.mul(DensityFunctions.constant(128.0F * perBlock), depth));
	}

	private static boolean isCaveChoice(VersionCompat.RangeChoice choice) {
		return choice.maxExclusive() == THRESHOLD && choice.minInclusive() < -1000.0F
				&& choice.input() instanceof DensityFunctions.HolderHolder reference && DensityKeys.isOneOf(reference, DensityKeys.SLOPED_CHEESE);
	}

	/**
	 * Vanilla's entrances are {@code min(big, spaghetti)}. The big ones open as wide pits where their noise is low; lifted
	 * just below the base surface, they open as shafts. Spaghetti entrances get rarer with height, as they cut deep slots
	 * into mountains, and all entrances close high above the base surface, where only overhangs are solid. One instance
	 * replaces every use, so they share one cache.
	 */
	private static final class Entrances {
		private final DensityFunction depth;
		private DensityFunction narrowed;

		Entrances(DensityFunction depth) {
			this.depth = depth;
		}

		DensityFunction narrowIn(DensityFunction branch) {
			return VersionCompat.rewriteReferences(branch, reference -> reference.function().is(DensityKeys.ENTRANCES) ? narrowed(reference)
					: VersionCompat.keepRegistryReference(reference));
		}

		private DensityFunction narrowed(DensityFunctions.HolderHolder reference) {
			if (narrowed == null) {
				List<DensityFunction> min = VersionCompat.minArguments(reference.function().value());
				if (min == null) {
					Finisterra.LOGGER.warn("The cave entrances are no vanilla min; they keep their vanilla shape near the surface");
				}
				narrowed = min == null ? reference : VersionCompat.cache(narrowed(min.get(0), min.get(1)));
			}
			return narrowed;
		}

		/** {@code min(big + lift, spaghetti + high lift) + close} */
		private DensityFunction narrowed(DensityFunction big, DensityFunction spaghetti) {
			DensityFunction highLift = DensityFunctions.yClampedGradient(HIGH_ENTRANCE_START_Y, HIGH_ENTRANCE_FULL_Y, 0.0F, HIGH_ENTRANCE_LIFT);
			DensityFunction lift = DensityFunctions.mul(DensityFunctions.constant(ENTRANCE_LIFT),
					blocksBelowSurfaceShare(ENTRANCE_LIFT_END_BLOCKS, ENTRANCE_LIFT_FULL_BLOCKS));
			DensityFunction close = DensityFunctions.mul(DensityFunctions.constant(ENTRANCE_CLOSE_LIFT),
					blocksBelowSurfaceShare(-ENTRANCE_CLOSE_START_BLOCKS, -ENTRANCE_CLOSE_FULL_BLOCKS));
			return DensityFunctions.add(DensityFunctions.min(DensityFunctions.add(big, lift), DensityFunctions.add(spaghetti, highLift)), close);
		}

		/** 0 at {@code zeroBlocks} below the base surface, 1 at {@code fullBlocks}, linear and clamped; negative blocks lie above it. */
		private DensityFunction blocksBelowSurfaceShare(float zeroBlocks, float fullBlocks) {
			float scale = 1.0F / (fullBlocks - zeroBlocks);
			return DensityFunctions.add(DensityFunctions.constant(-zeroBlocks * scale),
					DensityFunctions.mul(DensityFunctions.constant(128.0F * scale), depth)).clamp(0.0F, 1.0F);
		}
	}
}
