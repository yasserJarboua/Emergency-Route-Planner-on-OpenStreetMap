package com.erp.core;

import java.util.List;

public interface IncidentDao {
    void save(Incident incident);

    List<Incident> findByArea(long areaId);

    
    void recordDispatch(long incidentId, long ambulanceId, long hospitalId, double responseSeconds);
}
