package com.erp.testsupport;
import com.erp.core.Edge;
import com.erp.core.RoadGraph;
import java.util.ArrayList;
import java.util.List;

public final class TestGraphs {
    private TestGraphs(){

    }
    private static final double Lat=33.5900;
    private static final double Lon=-7.6300;
    //For the small grid (3x3), we will consider everything a two-way, and every street= 10s, roughly 100m
    //So the answer for this one is 40 seconds for 0 to 8 seconds.(4edges).
    public static final double Grid_0_8=40.0;
    public static RoadGraph smallGrid(){
        Builder b= new Builder();
        for(int i=0;i<3;i++){
            for(int j=0;j<3;j++){
                b.node(i*0.0009, j*0.0009);
            }
        }
        for(int i=0;i<3;i++){
            for(int j=0;j<3;j++){
                int val=i*3+j;
                if(j<2){
                    b.twoWay(val,val+1,10,"Avenue "+val+"-"+(val+1));
                }
                if(i<2){
                    b.twoWay(val,val+3,10,"Avenue "+val+"-"+(val+3));
                }
            }
        }
        return b.build();
    }
    //For this test, we have a patient and an ambulance that are approximately 100m apart, however the street between them is a one-way.
    // So the Ambulance must take a long path let's say 300 seconds far away. There is another Ambulance which is approximately 500m away.
    // And has a two-way street to the patient which is like 60 seconds.
    // The answers for this test should be: The first Ambulance to the patient = 300s, the second one to the patient = 60s.
    // Meaning that the second ambulance wins.

    public static final int Patient=0;
    public static final int Ambulance_A=1;
    public static final int Ambulance_B=2;
    public static final double A_to_patient_sec=300.0;
    public static final double B_to_patient_sec=60.0;

    public static RoadGraph oneWayTrap(){
        Builder b=new Builder();
        b.node(0.0000, 0.0000);
        b.node(0.0009, 0.0000);
        b.node(0.0000, 0.0054);
        b.node(0.0009, 0.0030);
        b.oneWay(0, 1, 10, "One way");
        b.oneWay(1, 3, 120, "Detour 1");
        b.oneWay(3, 0, 180, "Detour 2");
        b.twoWay(0, 2, 60, "Two way");
        return b.build();
    }

    //For this test, which involves a river.
    //So We take a river, and the only crossing from river bank to the other is a bridge.
    // The Ambulance 1 is roughly 100m from the patient across the river, but must drive to the bridge and back which is like 330 seconds.
    // Ambulance B is on the same bank as the patient which is like 250m away (80 seconds);
    //So Ambulance A to patient is 330s, Ambulance B to patient is 80s, so Ambulance B wins.

    public static final int River_patient=0;
    public static final int Ambulance_A_river=1;
    public static final int Ambulance_B_river=4;
    public static final int River_bridge_1=2;
    public static final int River_bridge_2=3;
    public static final double River_A_to_Patient=330.0;
    public static final double River_B_to_Patient=80.0;

    public static RoadGraph riverWithBridge() {
        Builder b = new Builder();
        b.node(0.0000, 0.0055);
        b.node(0.0000, 0.0045);
        b.node(0.0100, 0.0045);
        b.node(0.0100, 0.0055);
        b.node(0.0000, 0.0083);
        b.twoWay(1, 2, 150, "Two way-0");
        b.twoWay(2, 3, 30, "Two way-1");
        b.twoWay(3, 0, 150, "Two way-2");
        b.twoWay(0, 4, 80, "Two way-3");
        return b.build();
    }

    public static final class Builder {
        private final List<double[]> coords=new ArrayList<>();
        private final List<List<Edge>> out=new ArrayList<>();
        private int nextEdgeId = 0;

        public int node(double latOffset, double lonOffset){
            coords.add(new double[]{Lat+latOffset,Lon+lonOffset});
            out.add(new ArrayList<>());
            return coords.size()-1;
        }
        public void oneWay(int from,int to,double seconds,String name){
            double meters = approxMeters(coords.get(from), coords.get(to));
            out.get(from).add(new Edge(nextEdgeId++, from, to, seconds, meters, name));
        }
        public void twoWay(int a, int b, double seconds, String name){
            oneWay(a, b, seconds, name);
            oneWay(b, a, seconds, name);
        }
        public RoadGraph build(){
            final List<double[]> c=List.copyOf(coords);
            final List<List<Edge>> o=new ArrayList<>();
            for (List<Edge> l : out) o.add(List.copyOf(l));
            return new RoadGraph(){
                public int nodeCount(){
                    return c.size();
                }
                public double lat(int n){
                    return c.get(n)[0];
                }
                public double lon(int n){
                    return c.get(n)[1];
                }
                public List<Edge> outgoing(int n){
                    return o.get(n);
                }
                public int nearestNode(double lat, double lon){
                    int best=0;
                    double bestD=Double.MAX_VALUE;
                    for (int i=0;i<c.size();i++){
                        double d=approxMeters(new double[] {lat, lon},c.get(i));
                        if (d<bestD){
                            bestD=d;best=i;
                        }
                    }
                    return best;
                }
            };
        }
        private static double approxMeters(double[] p,double[] q){
            double dLat=Math.toRadians(q[0]-p[0]);
            double dLon=Math.toRadians(q[1]-p[1])*Math.cos(Math.toRadians((p[0]+q[0])/2));
            return 6_371_000*Math.sqrt(dLat*dLat+dLon*dLon);
        }
    }
}

