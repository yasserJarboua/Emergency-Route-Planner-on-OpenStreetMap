package com.erp.testsupport;

import com.erp.core.Hospital;
import com.erp.core.Incident;
import com.erp.core.IncidentDao;
import com.erp.core.PoiDao;
import com.erp.core.Scenario;
import com.erp.core.ScenarioDao;
import com.erp.core.Station;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class InMemoryDaos {
    private InMemoryDaos() {
    }

    public static final class Pois implements PoiDao {
        private final Map<Long, List<Station>> stations = new HashMap<>();
        private final Map<Long, List<Hospital>> hospitals = new HashMap<>();

        @Override
        public void saveForArea(long areaId, List<Station> stations, List<Hospital> hospitals) {
            this.stations.put(areaId, List.copyOf(stations));
            this.hospitals.put(areaId, List.copyOf(hospitals));
        }

        @Override
        public List<Station> findStations(long areaId) {
            return stations.getOrDefault(areaId, List.of());
        }

        @Override
        public List<Hospital> findHospitals(long areaId) {
            return hospitals.getOrDefault(areaId, List.of());
        }
    }

    public static final class Incidents implements IncidentDao {
        public record Dispatch(long incidentId, long ambulanceId, long hospitalId, double responseSeconds) {}

        private final Map<Long, Incident> incidents = new java.util.LinkedHashMap<>();
        private final List<Dispatch> dispatches = new ArrayList<>();
        private long lastId = 0;

        @Override
        public long save(Incident incident) {
            long id = ++lastId;
            incidents.put(id, new Incident(id, incident.areaId(), incident.nodeId(), incident.lat(), incident.lon(),
                    incident.address(), incident.district(), incident.reportedAt()));
            return id;
        }

        @Override
        public List<Incident> findByArea(long areaId) {
            return incidents.values().stream().filter(i -> i.areaId() == areaId).toList();
        }

        @Override
        public void recordDispatch(long incidentId, long ambulanceId, long stationId, long hospitalId,
                                   double responseSeconds, double hospitalSeconds, Instant decidedAt) {
            if (!incidents.containsKey(incidentId)) {
                throw new IllegalArgumentException("Unknown incident " + incidentId);
            }
            dispatches.add(new Dispatch(incidentId, ambulanceId, hospitalId, responseSeconds));
        }

        public List<Dispatch> dispatches() {
            return List.copyOf(dispatches);
        }
    }

    public static final class Scenarios implements ScenarioDao {
        private final Map<Long, Scenario> scenarios = new java.util.LinkedHashMap<>();
        private long lastId = 0;

        @Override
        public long save(Scenario scenario) {
            long id = ++lastId;
            scenarios.put(id, new Scenario(id, scenario.areaId(), scenario.name(), scenario.closedEdgeIds(),
                    scenario.speedFactors()));
            return id;
        }

        @Override
        public List<Scenario> findByArea(long areaId) {
            return scenarios.values().stream().filter(s -> s.areaId() == areaId).toList();
        }

        @Override
        public void delete(long scenarioId) {
            scenarios.remove(scenarioId);
        }
    }
}
