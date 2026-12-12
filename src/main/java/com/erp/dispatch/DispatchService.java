package com.erp.dispatch;

import com.erp.core.Incident;
import com.erp.core.IncidentDao;

import java.time.Instant;
import java.util.Objects;
import java.util.Optional;

public final class DispatchService {
    public static final long NO_HOSPITAL = 0L;

    private final DispatchEngine engine;
    private final IncidentDao incidents;
    private final SimulatedClock clock;
    private final long areaId;

    public DispatchService(DispatchEngine engine, IncidentDao incidents, SimulatedClock clock, long areaId) {
        this.engine = Objects.requireNonNull(engine);
        this.incidents = Objects.requireNonNull(incidents);
        this.clock = Objects.requireNonNull(clock);
        this.areaId = areaId;
    }

    public Optional<DispatchDecision> report(int nodeId, double lat, double lon, String district) {
        return report(nodeId, lat, lon, "", district);
    }

    public Optional<DispatchDecision> report(int nodeId, double lat, double lon, String address, String district) {
        Instant now = clock.now();
        long id = incidents.save(new Incident(0, areaId, nodeId, lat, lon, address, district, now));
        Incident incident = new Incident(id, areaId, nodeId, lat, lon, address, district, now);
        return engine.dispatch(incident, decision -> incidents.recordDispatch(
                incident.id(), decision.ambulance().id(), decision.ambulance().stationId(),
                decision.hasHospital() ? decision.hospital().id() : NO_HOSPITAL,
                decision.responseSeconds(), decision.hasHospital() ? decision.toHospital().totalSeconds() : 0.0,
                decision.dispatchedAt()));
    }
}
