package de.madbyte.finisterra.worldgen.structure;

import java.util.List;

/** Implemented by the structure state of a level (see {@code ChunkGeneratorStructureStateMixin}). */
public interface StructureGuaranteeAccess {
	/** The starts are planned when vanilla prepares its structure positions. */
	void finisterra$guaranteeStructures(StructureGuaranteeContext context);

	/** Empty before planning or without the guarantee. */
	List<StructureGuaranteePlanner.Outcome> finisterra$guaranteeOutcomes();
}
