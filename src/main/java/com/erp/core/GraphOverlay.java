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

    /** Current travel time in seconds; a closed edge cannot be used. */
    default double cost(Edge e) {
        if (isClosed(e)) {
            return Double.POSITIVE_INFINITY;
        }
        return e.seconds() / speedFactor(e);
    }
}
