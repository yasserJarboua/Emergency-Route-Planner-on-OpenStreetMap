package com.erp.core;

// GraphOverlay.java (closures and slowdowns, never modifies the graph)
public interface GraphOverlay {
    GraphOverlay EMPTY = new GraphOverlay() {
        public boolean isClosed(Edge e) {
            return false;
        }

        public double speedFactor(Edge e) {
            return 1.0;
        }
    };

    boolean isClosed(Edge e);

    double speedFactor(Edge e); // 0.5 = twice as slow
}
