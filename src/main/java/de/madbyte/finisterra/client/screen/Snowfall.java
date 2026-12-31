package de.madbyte.finisterra.client.screen;

import java.time.LocalDate;
import java.time.Month;

import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.util.Util;

/** Snow over the island preview on the Christmas days. */
final class Snowfall {
	private static final int FLAKES = 48;
	/** Of the slowest flake, from top to bottom. */
	private static final double FALL_MILLIS = 12_000;
	private static final int COLOR = 0xD0FFFFFF;
	private static final int FIRST_DAY = 24;
	private static final int LAST_DAY = 26;

	private Snowfall() {
	}

	/** Not with lightning flashes or distortion effects turned off, as motion-sensitive players do. */
	static boolean wanted() {
		LocalDate today = LocalDate.now();
		Options options = Minecraft.getInstance().options;
		return today.getMonth() == Month.DECEMBER && today.getDayOfMonth() >= FIRST_DAY && today.getDayOfMonth() <= LAST_DAY
				&& !options.hideLightningFlash().get() && options.screenEffectScale().get() > 0;
	}

	/** Each flake falls and sways on its own track. */
	static void draw(IslandPreview.Painter painter, int x, int y, int size) {
		double seconds = Util.getMillis() / 1000.0;
		int flake = Math.max(2, size / 100);
		int room = size - flake;
		for (int i = 0; i < FLAKES; i++) {
			long hash = mix(i);
			double speed = 1 + unit(hash, 0);
			double phase = unit(hash, 16);
			double fall = (seconds * 1000 / FALL_MILLIS * speed + phase) % 1.0;
			double sway = Math.sin(seconds * speed + phase * 2 * Math.PI) * size / 48.0;
			int flakeX = x + Math.floorMod((int) (unit(hash, 32) * room + sway), room);
			int flakeY = y + (int) (fall * room);
			painter.fill(flakeX, flakeY, flakeX + flake, flakeY + flake, COLOR);
		}
	}

	/** SplitMix64's finalizer, so that the tracks of neighbouring flakes look unrelated. */
	private static long mix(int i) {
		long z = (i + 1) * 0x9E3779B97F4A7C15L;
		z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
		z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
		return z ^ (z >>> 31);
	}

	/** In [0, 1), from 16 bits of the hash. */
	private static double unit(long hash, int shift) {
		return ((hash >>> shift) & 0xFFFF) / 65_536.0;
	}
}
