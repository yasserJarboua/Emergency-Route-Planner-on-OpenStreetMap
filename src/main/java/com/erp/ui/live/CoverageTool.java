package com.erp.ui.live;

import com.erp.core.GraphOverlay;
import com.erp.core.RoadGraph;
import com.erp.coverage.ReachableArea;
import com.erp.coverage.StationPlacement;
import java.util.Locale;

public final class CoverageTool {
    private final RoadGraph graph;
    private final GraphOverlay overlay;
    private final int[] stationNodes;
    private final CoverageLayer layer;
    private boolean shown;

    public CoverageTool(RoadGraph graph, GraphOverlay overlay, int[] stationNodes, CoverageLayer layer) {
        this.graph = graph;
        this.overlay = overlay;
        this.stationNodes = stationNodes.clone();
        this.layer = layer;
    }

    public String show() {
        ReachableArea reachable = draw();
        double total = ReachableArea.totalMeters(graph);
        double share = total == 0 ? 0 : 100 * reachable.coveredMeters() / total;
        return String.format(Locale.ROOT, "%.0f %% of the road network is reached within 8 minutes.", share);
    }

    public String suggestStation() {
        StationPlacement.Result best = StationPlacement.best(graph, overlay, stationNodes,
                StationPlacement.gridCandidates(graph, 6, 6), ReachableArea.EIGHT_MINUTES);
        draw();
        layer.showSuggestion(best.node());
        return String.format(Locale.ROOT,
                "A station at the yellow marker would add %.1f km of road segments reached within 8 minutes.",
                best.gainedMeters() / 1000);
    }

    public void refreshIfShown() {
        if (shown) {
            draw();
        }
    }

    private ReachableArea draw() {
        ReachableArea reachable = new ReachableArea(graph, overlay, stationNodes, ReachableArea.EIGHT_MINUTES);
        layer.show(reachable, stationNodes);
        shown = true;
        return reachable;
    }
}
