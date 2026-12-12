package com.erp.core;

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

    double speedFactor(Edge e);

    default double cost(Edge e) {
        if (isClosed(e)) {
            return Double.POSITIVE_INFINITY;
        }
        return e.seconds() / speedFactor(e);
    }
}
