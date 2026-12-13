package com.erp.overlay;
import com.erp.core.Edge;
import com.erp.core.GraphOverlay;
import com.erp.core.RoadGraph;
import com.erp.core.Scenario;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

public final class ScenarioOverlay implements GraphOverlay{

    private final Set<Integer> closed = new HashSet<>();
    private final Map<Integer, Double> factors = new HashMap<>();

    @Override
    public boolean isClosed(Edge e){
        return closed.contains(e.id());
    }
    @Override
    public double speedFactor(Edge e){
        return factors.getOrDefault(e.id(), 1.0);
    }

    public void close(int edgeId){
        closed.add(edgeId);
    }

    public void open(int edgeId){
        closed.remove(edgeId);
    }
    public void closeStreet(RoadGraph g, Edge e){
        close(e.id());
        Edge back = reverseOf(g, e);
        if (back != null) {
            close(back.id());
        }
    }

    public void openStreet(RoadGraph g, Edge e){
        open(e.id());
        Edge back = reverseOf(g, e);
        if (back != null) {
            open(back.id());
        }
    }

    public void slowDown(int edgeId, double factor){
        if (!(factor>0 && factor<=1)){
            throw new IllegalArgumentException("Speed factor must be greater than 0 and at most 1: "+factor);
        }
        if (factor==1.0) {
            factors.remove(edgeId);
        } else {
            factors.put(edgeId, factor);
        }
    }
    public void clear(){
        closed.clear();
        factors.clear();
    }
    public boolean isEmpty(){
        return closed.isEmpty() && factors.isEmpty();
    }
    public Scenario toScenario(long areaId, String name){
        return new Scenario(0,areaId,name,new HashSet<>(closed),new HashMap<>(factors));
    }
    public void load(Scenario scenario){
        clear();
        for (int id : scenario.closedEdgeIds()){
            close(id);
        }
        scenario.speedFactors().forEach((edgeId,factor) -> slowDown(edgeId,factor));
    }
    public static Edge reverseOf(RoadGraph g, Edge e){
        for (Edge back : g.outgoing(e.to())){
            if (back.to() == e.from()){
                return back;
            }
        }
        return null;
    }
}
