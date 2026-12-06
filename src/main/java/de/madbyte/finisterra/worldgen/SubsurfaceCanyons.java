package de.madbyte.finisterra.worldgen;

import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;

import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.carver.CanyonWorldCarver;
import net.minecraft.world.level.levelgen.heightproviders.HeightProvider;
import net.minecraft.world.level.levelgen.heightproviders.HeightProviderType;

//? if >26.3 {
import net.minecraft.world.level.levelgen.VerticalAnchor;
//?} else {
/*import net.minecraft.world.level.levelgen.WorldGenerationContext;
*///?}
//? if <26.1 {
/*import net.minecraft.world.level.levelgen.carver.CanyonCarverConfiguration;
import net.minecraft.world.level.levelgen.carver.ConfiguredWorldCarver;
*///?}

/**
 * Canyons on the island start low enough to stay below flat land near sea level, where the aquifer would flood them into
 * long water channels. Starts above {@link #MAX_START_Y} are mirrored below it, so there are as many canyons as in vanilla.
 */
public final class SubsurfaceCanyons {
	public static final int MAX_START_Y = 45;

	//? if >=26.1 {
	/** Weak: every world brings its own carvers. */
	private static final Map<CanyonWorldCarver, CanyonWorldCarver> LIMITED = Collections.synchronizedMap(new WeakHashMap<>());
	//?} else {
	/*/^* Weak: every world brings its own carvers. ^/
	private static final Map<ConfiguredWorldCarver<?>, ConfiguredWorldCarver<?>> LIMITED = Collections.synchronizedMap(new WeakHashMap<>());
	*///?}

	private SubsurfaceCanyons() {
	}

	//? if >=26.1 {
	public static CanyonWorldCarver limit(CanyonWorldCarver canyon) {
		return LIMITED.computeIfAbsent(canyon, original -> new CanyonWorldCarver(original.probability(), new MirroredBelow(original.y()),
				original.verticalRotation(), original.shape()));
	}
	//?} else {
	/*/^* Canyons with their start limited; other carvers stay as they are. ^/
	public static ConfiguredWorldCarver<?> limit(ConfiguredWorldCarver<?> carver) {
		if (!(carver.worldCarver() instanceof CanyonWorldCarver canyon) || !(carver.config() instanceof CanyonCarverConfiguration config)) {
			return carver;
		}
		return LIMITED.computeIfAbsent(carver, original -> new ConfiguredWorldCarver<>(canyon, new CanyonCarverConfiguration(config.probability,
				new MirroredBelow(config.y), config.yScale, config.lavaLevel, config.debugSettings, config.replaceable, config.verticalRotation,
				config.shape)));
	}
	*///?}

	/** Mirrors samples above {@link #MAX_START_Y} below it; runtime-only, never encoded. */
	private static final class MirroredBelow extends HeightProvider {
		private final HeightProvider original;

		MirroredBelow(HeightProvider original) {
			this.original = original;
		}

		//? if >26.3 {
		@Override
		public int sample(RandomSource random, VerticalAnchor.Context context) {
			int y = original.sample(random, context);
			return y <= MAX_START_Y ? y : Math.max(2 * MAX_START_Y - y, context.minY());
		}
		//?} else {
		/*@Override
		public int sample(RandomSource random, WorldGenerationContext context) {
			int y = original.sample(random, context);
			return y <= MAX_START_Y ? y : Math.max(2 * MAX_START_Y - y, context.getMinGenY());
		}
		*///?}

		@Override
		public HeightProviderType<?> getType() {
			return original.getType();
		}
	}
}
