package de.madbyte.finisterra.worldgen.structure;

import java.util.Set;

import net.minecraft.util.datafix.DataFixers;
import net.minecraft.util.datafix.fixes.References;

/**
 * Builds the data fixer's rules for structure templates before chunks generate: built lazily, a worker thread waiting on them can fail
 * a structure start (docs/agents/structures.md).
 */
public final class TemplateFixer {
	private static volatile boolean prepared;

	private TemplateFixer() {
	}

	public static void prepare() {
		if (!prepared) {
			DataFixers.optimize(Set.of(References.STRUCTURE)).join();
			prepared = true;
		}
	}
}
