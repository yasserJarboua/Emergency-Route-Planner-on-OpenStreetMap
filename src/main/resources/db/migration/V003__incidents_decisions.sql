CREATE TABLE incidents (
    id          INTEGER PRIMARY KEY AUTOINCREMENT,
    area_id     INTEGER NOT NULL REFERENCES areas(id) ON DELETE CASCADE,
    lat         REAL    NOT NULL,
    lon         REAL    NOT NULL,
    node        INTEGER NOT NULL,
    address     TEXT    NOT NULL,
    district    TEXT    NOT NULL,
    reported_at TEXT    NOT NULL            -- simulated clock, ISO-8601 UTC
);

-- One row per ambulance sent. seconds_to_patient is the response time.
CREATE TABLE dispatch_decisions (
    incident_id         INTEGER NOT NULL REFERENCES incidents(id) ON DELETE CASCADE,
    ambulance_id        INTEGER NOT NULL,
    station_id          INTEGER NOT NULL,
    hospital_id         INTEGER NOT NULL,
    seconds_to_patient  REAL    NOT NULL,
    seconds_to_hospital REAL    NOT NULL,
    decided_at          TEXT    NOT NULL
);

CREATE INDEX idx_incidents_area ON incidents(area_id);
CREATE INDEX idx_decisions_incident ON dispatch_decisions(incident_id);
