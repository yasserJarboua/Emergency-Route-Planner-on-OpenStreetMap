package com.erp.ui.visualiser;
import com.erp.core.Edge;
import com.erp.core.SearchObserver;
import java.util.ArrayList;
import java.util.List;


public final class SearchRecorder implements SearchObserver{
    public record Event(Edge edge, int node, double seconds){
        public boolean isVisit(){
            return edge==null;
        }
    }
    private final List<Event> events=new ArrayList<>();
    private double currentSeconds = 0;
    private double maxSeconds = 0;
    private int visited = 0;

    @Override
    public void nodeVisited(int node, double dist){
        currentSeconds=dist;
        maxSeconds=Math.max(maxSeconds, dist);
        visited++;
        events.add(new Event(null,node,dist));
    }
    @Override
    public void edgeRelaxed(Edge e){
        events.add(new Event(e, e.to(), currentSeconds));
    }

    public List<Event> events(){
        return events;
    }
    public double maxSeconds(){
        return maxSeconds;
    }
    public int visitedNodes(){
        return visited;
    }
    public int visitedUpTo(int position){
        int count=0;
        for (int i=0; i < position && i < events.size(); i++){
            if (events.get(i).isVisit()){
                count++;
            }
        }
        return count;
    }
}
