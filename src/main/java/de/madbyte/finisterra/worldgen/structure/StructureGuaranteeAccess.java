package de.madbyte.finisterra.worldgen.structure;

/** Implemented by the structure state of a level (see {@code ChunkGeneratorStructureStateMixin}). */
public interface StructureGuaranteeAccess {
	/** Enables the guarantee; the starts are planned when vanilla prepares its structure positions. */
	void finisterra$guaranteeStructures(StructureGuaranteeContext context);
}
