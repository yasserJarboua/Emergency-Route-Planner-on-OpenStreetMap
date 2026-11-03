package com.erp.core;

// SearchObserver.java (used by the visualiser)
public interface SearchObserver {
    SearchObserver NONE = new SearchObserver() {
    };

    default void nodeVisited(int node, double dist) {
    }

    default void edgeRelaxed(Edge e) {
    }

    default void frontierChanged(int size) {
    }
}
