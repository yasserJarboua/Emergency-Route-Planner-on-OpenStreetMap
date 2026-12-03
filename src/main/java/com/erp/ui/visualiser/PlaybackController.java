package com.erp.ui.visualiser;

public final class PlaybackController{
    private final int total;
    private int position=0;
    private boolean playing=false;
    private int eventsPerTick=20;

    public PlaybackController(int totalEvents) {
        this.total=totalEvents;
    }
    public void play(){
        if (position>=total){
            position=0;
        }
        playing = true;
    }
    public void pause(){
        playing=false;
    }
    public void step(){
        playing = false;
        advance(1);
    }
    public void reset(){
        playing = false;
        position = 0;
    }
    public void tick(){
        if (playing){
            advance(eventsPerTick);
            if (position>=total){
                playing=false;
            }
        }
    }
    public void setEventsPerTick(int eventsPerTick){
        this.eventsPerTick=Math.max(1,eventsPerTick);
    }
    private void advance(int events){
        position=Math.min(total,position+events);
    }
    public int position(){
        return position;
    }
    public int total(){
        return total;
    }
    public boolean isPlaying(){
        return playing;
    }
    public boolean isFinished(){
        return position >= total;
    }
}
