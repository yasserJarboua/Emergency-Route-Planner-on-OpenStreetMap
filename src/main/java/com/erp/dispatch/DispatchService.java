package com.erp.dispatch;

import com.erp.core.Incident;
import com.erp.core.IncidentDao;

import java.util.Objects;
import java.util.Optional;
import java.util.function.LongSupplier;

public final class DispatchService {
    public static final long NO_HOSPITAL = 0L;

    private final DispatchEngine engine;
    private final IncidentDao incidents;
    private final SimulatedClock clock;
    private final long areaId;
    private final LongSupplier incidentIds;

    public DispatchService(DispatchEngine engine, IncidentDao incidents, SimulatedClock clock,
                           long areaId, LongSupplier incidentIds) {
        this.engine = Objects.requireNonNull(engine);
        this.incidents = Objects.requireNonNull(incidents);
        this.clock = Objects.requireNonNull(clock);
        this.areaId = areaId;
        this.incidentIds = Objects.requireNonNull(incidentIds);
    }

    public Optional<DispatchDecision> report(int nodeId, double lat, double lon, String district) {
        return report(nodeId, lat, lon, "", district);
    }

    public Optional<DispatchDecision> report(int nodeId, double lat, double lon, String address, String district) {
        Incident incident = new Incident(incidentIds.getAsLong(), areaId, nodeId, lat, lon, address, district, clock.now());
        incidents.save(incident);
        return engine.dispatch(incident, decision -> incidents.recordDispatch(
                incident.id(), decision.ambulance().id(), decision.ambulance().stationId(),
                decision.hasHospital() ? decision.hospital().id() : NO_HOSPITAL,
                decision.responseSeconds(), decision.hasHospital() ? decision.toHospital().totalSeconds() : 0.0,
                decision.dispatchedAt()));
    }
}
