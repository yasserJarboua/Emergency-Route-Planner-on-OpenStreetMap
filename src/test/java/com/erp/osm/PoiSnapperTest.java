package com.erp.osm;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.erp.core.Hospital;
import com.erp.core.Station;
import com.erp.core.RoadGraph;
import com.erp.testsupport.TestGraphs;
import java.util.List;
import org.junit.jupiter.api.Test;

class PoiSnapperTest {

    @Test
    void stationGetsTheNearestGraphNode() {
        RoadGraph g = TestGraphs.smallGrid();
        // A point very close to node 5, slightly off the street.
        Station raw = new Station(1, "S", g.lat(5) + 0.00005, g.lon(5) - 0.00005, -1);
        Station snapped = PoiSnapper.snapStations(List.of(raw), g).get(0);
        assertEquals(5, snapped.nodeId());
        assertEquals("S", snapped.name());
        assertEquals(raw.lat(), snapped.lat(), 1e-12);        // the station itself does not move
    }

    @Test
    void hospitalGetsTheNearestGraphNode() {
        RoadGraph g = TestGraphs.smallGrid();
        Hospital raw = new Hospital(2, "H", g.lat(8) + 0.01, g.lon(8) + 0.01, -1);   // outside the grid
        assertEquals(8, PoiSnapper.snapHospitals(List.of(raw), g).get(0).nodeId());
    }
}
