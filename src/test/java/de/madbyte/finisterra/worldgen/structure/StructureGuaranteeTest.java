package de.madbyte.finisterra.worldgen.structure;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.madbyte.finisterra.worldgen.structure.StructureGuarantee.Candidate;
import de.madbyte.finisterra.worldgen.structure.StructureGuarantee.Spot;

import java.util.List;
import java.util.Random;
import java.util.function.Predicate;

import org.junit.jupiter.api.Test;

class StructureGuaranteeTest {
	private static final List<Candidate> CANDIDATES = List.of(new Candidate(new Spot(0, 0), 1), new Candidate(new Spot(20, 0), 1),
			new Candidate(new Spot(5, 5), 0));

	@Test
	void aWorkingVanillaStartNeedsNoAddition() {
		StructureGuarantee.Result result = plan(List.of(new Spot(10, 10)), List.of(), spot -> true);

		assertEquals(0, result.added());
		assertTrue(result.satisfied());
	}

	/** A failing vanilla attempt stays; the start is added at a candidate outside exclusion zones, though its tier comes first. */
	@Test
	void startsAreAddedOnlyWhereTheStructureGenerates() {
		Spot failing = new Spot(10, 10);
		StructureGuarantee.Result result = plan(List.of(failing), List.of(new Spot(6, 6)), spot -> !spot.equals(failing));

		assertEquals(1, result.added());
		assertEquals(failing, result.starts().get(0));
		assertFalse(result.starts().contains(new Spot(5, 5)));
	}

	private static StructureGuarantee.Result plan(List<Spot> vanilla, List<Spot> exclusions, Predicate<Spot> generates) {
		StructureGuarantee.Request request = new StructureGuarantee.Request(vanilla, CANDIDATES, 1, 4, exclusions, 2, 64);
		return StructureGuarantee.plan(request, spot -> true, generates, new Random(1));
	}
}
