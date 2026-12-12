package com.erp.dispatch;

import com.erp.core.Edge;
import com.erp.core.RoadGraph;
import com.erp.core.Route;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/**
 * Turns a route into turn-by-turn instructions. Consecutive edges on the same street become one instruction;
 * the turn between two streets is taken from the compass bearings of the last edge and the next edge.
 */
public final class DirectionsBuilder {
    public record Instruction(String text, String streetName, double meters) {}

    static final String UNNAMED = "unnamed road";
    static final String ARRIVE = "Arrive at destination";
    static final String ALREADY_THERE = "You are already at the destination";

    private static final String[] COMPASS =
            {"north", "northeast", "east", "southeast", "south", "southwest", "west", "northwest"};

    private final RoadGraph graph;

    public DirectionsBuilder(RoadGraph graph) {
        this.graph = Objects.requireNonNull(graph);
    }

    public List<Instruction> build(Route route) {
        List<Edge> edges = route.edges();
        if (edges.isEmpty()) {
            return List.of(new Instruction(ALREADY_THERE, "", 0.0));
        }
        List<Instruction> instructions = new ArrayList<>();
        int start = 0;
        while (start < edges.size()) {
            String street = nameOf(edges.get(start));
            int end = start;
            double meters = 0.0;
            while (end < edges.size() && nameOf(edges.get(end)).equals(street)) {
                meters += edges.get(end).meters();
                end++;
            }
            String text;
            if (start == 0) {
                text = "Head " + compass(bearing(edges.get(0))) + " on " + street;
            } else {
                text = manoeuvre(bearing(edges.get(start - 1)), bearing(edges.get(start))) + " onto " + street;
            }
            instructions.add(new Instruction(text + " for " + formatDistance(meters), street, meters));
            start = end;
        }
        instructions.add(new Instruction(ARRIVE, "", 0.0));
        return List.copyOf(instructions);
    }

    static String manoeuvre(double fromBearing, double toBearing) {
        double turn = ((toBearing - fromBearing) % 360.0 + 540.0) % 360.0 - 180.0; // -180..180, + = right
        double size = Math.abs(turn);
        String side = turn > 0 ? "right" : "left";
        if (size < 20.0) {
            return "Continue";
        }
        if (size < 45.0) {
            return "Bear " + side;
        }
        if (size < 150.0) {
            return "Turn " + side;
        }
        return "Make a U-turn";
    }

    static String formatDistance(double meters) {
        if (meters >= 1000.0) {
            return String.format(Locale.ROOT, "%.1f km", meters / 1000.0);
        }
        if (meters >= 10.0) {
            return Math.round(meters / 10.0) * 10 + " m";
        }
        return Math.round(meters) + " m";
    }

    private static String nameOf(Edge edge) {
        String name = edge.streetName();
        return name == null || name.isBlank() ? UNNAMED : name.strip();
    }

    private static String compass(double bearing) {
        return COMPASS[(int) Math.round(bearing / 45.0) % 8];
    }

    /** Initial compass bearing of an edge, in degrees clockwise from north (0..360). */
    private double bearing(Edge edge) {
        double lat1 = Math.toRadians(graph.lat(edge.from()));
        double lat2 = Math.toRadians(graph.lat(edge.to()));
        double dLon = Math.toRadians(graph.lon(edge.to()) - graph.lon(edge.from()));
        double y = Math.sin(dLon) * Math.cos(lat2);
        double x = Math.cos(lat1) * Math.sin(lat2) - Math.sin(lat1) * Math.cos(lat2) * Math.cos(dLon);
        return (Math.toDegrees(Math.atan2(y, x)) + 360.0) % 360.0;
    }
}
