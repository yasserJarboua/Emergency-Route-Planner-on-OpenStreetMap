package com.erp.core;

// Edge.java
public record Edge(int id, int from, int to, double seconds,
                   double meters, String streetName) {
}
