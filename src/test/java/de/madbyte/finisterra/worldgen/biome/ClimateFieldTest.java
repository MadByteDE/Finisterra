package de.madbyte.finisterra.worldgen.biome;

import static org.junit.jupiter.api.Assertions.assertTrue;

import de.madbyte.finisterra.config.ClimateLayout;

import java.util.List;
import java.util.Random;
import java.util.stream.IntStream;

import org.junit.jupiter.api.Test;

class ClimateFieldTest {
	/** With cold heights the highest cell favours the coldest level, the lowest one the warmest; the noise cannot swap them. */
	@Test
	void coldHeightsMakeTheHighestCellTheColdest() {
		CellGrid grid = CellGrid.random(8, 128.0, new Random(1));
		List<Integer> cells = IntStream.range(0, grid.cellCount()).boxed().toList();
		double[] heights = cells.stream().mapToDouble(cell -> cell).toArray();
		ClimateField field = ClimateField.of(grid, cells, ClimateLayout.COLD_HEIGHTS, heights, new Random(2));
		int coldest = 0;
		int warmest = TemperatureLevels.COUNT - 1;

		assertTrue(field.cost(cells.size() - 1, coldest) < field.cost(0, coldest));
		assertTrue(field.cost(0, warmest) < field.cost(cells.size() - 1, warmest));
	}
}
