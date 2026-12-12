package com.erp.db;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import com.erp.core.Area;
import com.erp.core.RoadGraph;
import com.erp.overlay.Scenario;
import com.erp.overlay.ScenarioOverlay;
import com.erp.testsupport.TestGraphs;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

class JdbcScenarioDaoTest{
    private static long newArea(Database db) {
        return new JdbcAreaDao(db).save(new Area(0, "A", 0, 0, 1, 1, Instant.parse("2026-11-16T08:00:00Z")),
            TestGraphs.smallGrid());
    }
    @Test
    void scenarioComesBackAsSaved(){
        try (Database db=Database.inMemory()){
            long area=newArea(db);
            JdbcScenarioDao dao=new JdbcScenarioDao(db);
            long id=dao.save(new Scenario(0,area,"Works on Row 0", Set.of(0, 1, 7), Map.of(4,0.5,9,0.25)));
            List<Scenario> found=dao.findByArea(area);
            assertEquals(List.of(new Scenario(id, area, "Works on Row 0", Set.of(0, 1, 7), Map.of(4,0.5,9,0.25))),found);
        }
    }
    @Test
    void savingAScenarioNeverModifiesTheDownloadedData(){
        try (Database db=Database.inMemory()){
            JdbcAreaDao areas=new JdbcAreaDao(db);
            long area=newArea(db);
            RoadGraph before=areas.loadGraph(area).orElseThrow();
            ScenarioOverlay overlay=new ScenarioOverlay();
            overlay.closeStreet(before,before.outgoing(0).get(0));
            overlay.slowDown(before.outgoing(5).get(0).id(),0.3);
            new JdbcScenarioDao(db).save(overlay.toScenario(area,"Accident"));
            RoadGraph after=areas.loadGraph(area).orElseThrow();
            assertEquals(before.edgeCount(),after.edgeCount());
            for (int n=0;n<before.nodeCount();n++){
                assertEquals(before.outgoing(n),after.outgoing(n));
            }
        }
    }
    @Test
    void switchingBetweenTwoSavedScenarios(){
        try (Database db=Database.inMemory()){
            long area=newArea(db);
            JdbcScenarioDao dao=new JdbcScenarioDao(db);
            dao.save(new Scenario(0, area, "Morning", Set.of(1), Map.of()));
            dao.save(new Scenario(0, area, "Evening", Set.of(2, 3), Map.of(8, 0.5)));
            List<Scenario> saved=dao.findByArea(area);
            ScenarioOverlay overlay=new ScenarioOverlay();
            overlay.load(saved.get(0));
            assertEquals(Set.of(1), overlay.toScenario(area,"x").closedEdgeIds());
            overlay.load(saved.get(1));
            assertEquals(Set.of(2, 3), overlay.toScenario(area,"x").closedEdgeIds());
            assertEquals(Map.of(8, 0.5), overlay.toScenario(area,"x").speedFactors());
        }
    }
    @Test
    void deleteRemovesTheScenarioAndDeletingTheAreaRemovesItsScenarios(){
        try (Database db=Database.inMemory()){
            long area=newArea(db);
            JdbcScenarioDao dao=new JdbcScenarioDao(db);
            long first=dao.save(new Scenario(0, area, "One", Set.of(1), Map.of()));
            dao.save(new Scenario(0, area, "Two", Set.of(2), Map.of()));
            dao.delete(first);
            assertEquals(1, dao.findByArea(area).size());
            new JdbcAreaDao(db).delete(area);
            assertTrue(dao.findByArea(area).isEmpty());
        }
    }
}
