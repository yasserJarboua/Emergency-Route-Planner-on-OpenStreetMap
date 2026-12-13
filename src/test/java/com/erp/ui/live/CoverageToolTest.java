package com.erp.ui.live;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.erp.core.GraphOverlay;
import com.erp.core.RoadGraph;
import com.erp.testsupport.TestGraphs;
import org.junit.jupiter.api.Test;

class CoverageToolTest {
    private final RoadGraph grid = TestGraphs.smallGrid();
    private final CoverageTool coverage = new CoverageTool(grid, GraphOverlay.EMPTY, new int[] {0},
            new CoverageLayer(grid));

    @Test
    void showsTheShareOfTheRoadNetworkReachedInEightMinutes() {
        assertEquals("100 % of the road network is reached within 8 minutes.", coverage.show());
    }

    @Test
    void aSuggestionThatAddsNothingSaysSo() {
        assertEquals("A station at the yellow marker would add 0.0 km of road segments reached within 8 minutes.",
                coverage.suggestStation());
    }
}
