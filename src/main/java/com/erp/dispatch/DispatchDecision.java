package com.erp.dispatch;

import com.erp.core.Ambulance;
import com.erp.core.Hospital;
import com.erp.core.Incident;
import com.erp.core.Route;

import java.time.Instant;

/**
 * The result of one dispatch. {@code hospital} and {@code toHospital} are {@code null} when no hospital
 * can be reached from the patient (for example because of closures).
 */
public record DispatchDecision(Incident incident, Ambulance ambulance, Route toPatient,
                               Hospital hospital, Route toHospital,
                               Instant dispatchedAt, Instant freeAt) {

    /** Time for the ambulance to reach the patient, in seconds. */
    public double responseSeconds() {
        return toPatient.totalSeconds();
    }

    public boolean hasHospital() {
        return hospital != null;
    }

    /** Driving time ambulance -> patient -> hospital, in seconds (time on scene not included). */
    public double drivingSeconds() {
        return toPatient.totalSeconds() + (hasHospital() ? toHospital.totalSeconds() : 0.0);
    }
}
