package com.erp.testsupport;

import com.erp.core.Hospital;
import com.erp.core.Incident;
import com.erp.core.IncidentDao;
import com.erp.core.PoiDao;
import com.erp.core.Station;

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

        @Override
        public void save(Incident incident) {
            incidents.put(incident.id(), incident);
        }

        @Override
        public List<Incident> findByArea(long areaId) {
            return incidents.values().stream().filter(i -> i.areaId() == areaId).toList();
        }

        @Override
        public void recordDispatch(long incidentId, long ambulanceId, long hospitalId, double responseSeconds) {
            if (!incidents.containsKey(incidentId)) {
                throw new IllegalArgumentException("Unknown incident " + incidentId);
            }
            dispatches.add(new Dispatch(incidentId, ambulanceId, hospitalId, responseSeconds));
        }

        public List<Dispatch> dispatches() {
            return List.copyOf(dispatches);
        }
    }
}
