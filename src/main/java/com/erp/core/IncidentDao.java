package com.erp.core;

import java.time.Instant;
import java.util.List;

public interface IncidentDao {
    void save(Incident incident);

    List<Incident> findByArea(long areaId);

    void recordDispatch(long incidentId, long ambulanceId, long hospitalId, double responseSeconds);

    default void recordDispatch(long incidentId, long ambulanceId, long stationId, long hospitalId,
                                double responseSeconds, double hospitalSeconds, Instant decidedAt) {
        recordDispatch(incidentId, ambulanceId, hospitalId, responseSeconds);
    }
}
