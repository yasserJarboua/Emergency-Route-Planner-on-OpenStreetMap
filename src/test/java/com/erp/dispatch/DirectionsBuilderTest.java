package com.erp.dispatch;

import com.erp.core.Edge;
import com.erp.core.RoadGraph;
import com.erp.core.Route;
import com.erp.testsupport.TestGraphs;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class DirectionsBuilderTest {

    @Test
    void saysSoWhenTheRouteIsEmpty() {
        RoadGraph graph = TestGraphs.smallGrid();

        List<DirectionsBuilder.Instruction> steps = new DirectionsBuilder(graph).build(new Route(List.of(), 0, 1));

        assertEquals(List.of("You are already at the destination"), texts(steps));
    }

    @Test
    void namesLeftAndRightTurnsFromTheDirectionOfTravel() {
        // east on Rue A, then north on Rue B (a left turn), then east on Rue C (a right turn)
        TestGraphs.Builder b = new TestGraphs.Builder();
        int start = b.node(0, 0);
        int corner1 = b.node(0, 0.001);
        int corner2 = b.node(0.001, 0.001);
        int end = b.node(0.001, 0.002);
        b.oneWay(start, corner1, 10, "Rue A");
        b.oneWay(corner1, corner2, 10, "Rue B");
        b.oneWay(corner2, end, 10, "Rue C");
        RoadGraph graph = b.build();

        List<DirectionsBuilder.Instruction> steps = new DirectionsBuilder(graph).build(routeThrough(graph, start, 3));

        assertEquals(List.of(
                "Head east on Rue A for 90 m",
                "Turn left onto Rue B for 110 m",
                "Turn right onto Rue C for 90 m",
                "Arrive at destination"), texts(steps));
        assertEquals("Rue B", steps.get(1).streetName());
    }

    @Test
    void mergesConsecutiveEdgesOfTheSameStreet() {
        TestGraphs.Builder b = new TestGraphs.Builder();
        int start = b.node(0, 0);
        int middle = b.node(0, 0.010);
        int end = b.node(0, 0.020);
        b.oneWay(start, middle, 60, "Boulevard Zerktouni");
        b.oneWay(middle, end, 60, "Boulevard Zerktouni");
        RoadGraph graph = b.build();

        List<DirectionsBuilder.Instruction> steps = new DirectionsBuilder(graph).build(routeThrough(graph, start, 2));

        assertEquals(List.of("Head east on Boulevard Zerktouni for 1.9 km", "Arrive at destination"), texts(steps));
        assertEquals(steps.get(0).meters(), graph.outgoing(start).get(0).meters() * 2, 1e-9);
    }

    @Test
    void describesStraightOnUTurnAndUnnamedRoads() {
        TestGraphs.Builder b = new TestGraphs.Builder();
        int start = b.node(0, 0);
        int north = b.node(0.001, 0);
        int further = b.node(0.002, 0);
        b.oneWay(start, north, 10, "Rue A");
        b.oneWay(north, further, 10, "");
        b.oneWay(further, north, 10, "Rue C");
        RoadGraph graph = b.build();

        List<DirectionsBuilder.Instruction> steps = new DirectionsBuilder(graph).build(routeThrough(graph, start, 3));

        assertEquals(List.of(
                "Head north on Rue A for 110 m",
                "Continue onto unnamed road for 110 m",
                "Make a U-turn onto Rue C for 110 m",
                "Arrive at destination"), texts(steps));
    }

    @Test
    void classifiesTurnAngles() {
        assertEquals("Continue", DirectionsBuilder.manoeuvre(350, 5));
        assertEquals("Bear right", DirectionsBuilder.manoeuvre(0, 30));
        assertEquals("Bear left", DirectionsBuilder.manoeuvre(10, 340));
        assertEquals("Turn right", DirectionsBuilder.manoeuvre(270, 0));
        assertEquals("Make a U-turn", DirectionsBuilder.manoeuvre(90, 270));
    }

    /** Follows the first outgoing edge of each node, {@code edges} times. */
    private static Route routeThrough(RoadGraph graph, int start, int edges) {
        List<Edge> path = new ArrayList<>();
        int node = start;
        double seconds = 0;
        for (int i = 0; i < edges; i++) {
            Edge edge = graph.outgoing(node).get(0);
            path.add(edge);
            seconds += edge.seconds();
            node = edge.to();
        }
        return new Route(path, seconds, edges + 1);
    }

    private static List<String> texts(List<DirectionsBuilder.Instruction> steps) {
        return steps.stream().map(DirectionsBuilder.Instruction::text).toList();
    }
}
