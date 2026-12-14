package de.madbyte.finisterra.worldgen.structure;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.function.Function;

import net.minecraft.util.Util;

/** Runs independent work items on Minecraft's worker threads (one core stays free) and waits for all of them. */
final class Parallel {
	private Parallel() {
	}

	static <T, R> List<R> map(List<T> items, Function<T, R> work) {
		List<CompletableFuture<R>> futures = items.stream()
				.map(item -> CompletableFuture.supplyAsync(() -> work.apply(item), Util.backgroundExecutor()))
				.toList();
		return futures.stream().map(CompletableFuture::join).toList();
	}
}
