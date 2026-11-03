package com.erp.core;

import java.util.List;

// Route.java
public record Route(List<Edge> edges, double totalSeconds, int visitedNodes) {
}
