package com.erp.core;

import java.util.List;

// Route.java
public record Route(List<Edge> edges, double totalSeconds, int visitedNodes) {
    /** The result to return when the destination cannot be reached. */
    public static Route notFound(int visitedNodes) {
        return new Route(List.of(), Double.POSITIVE_INFINITY, visitedNodes);
    }

    public boolean found() {
        return totalSeconds != Double.POSITIVE_INFINITY;
    }
}
