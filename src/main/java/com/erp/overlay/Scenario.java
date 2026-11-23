package com.erp.overlay;

import java.util.Map;
import java.util.Set;

public record Scenario(long id, long areaId, String name, Set<Integer> closedEdgeIds,
                       Map<Integer, Double> speedFactors) {
    public Scenario {
        closedEdgeIds = Set.copyOf(closedEdgeIds);
        speedFactors = Map.copyOf(speedFactors);
    }
}
