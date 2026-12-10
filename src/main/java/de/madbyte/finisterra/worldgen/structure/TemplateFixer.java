package de.madbyte.finisterra.worldgen.structure;

import java.util.Set;

import net.minecraft.util.datafix.DataFixers;
import net.minecraft.util.datafix.fixes.References;

/**
 * Builds the data fixer's rules for structure templates before chunks generate. Built lazily, the first old template
 * waits on them inside the template cache, and its worker thread may run another structure start that reads the same
 * cache meanwhile, which fails the start (details: docs/agents/structures.md).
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
