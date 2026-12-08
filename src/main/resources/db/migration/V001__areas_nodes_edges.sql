-- A downloaded area and its road graph. A city is downloaded once, then works offline.
CREATE TABLE areas (
    id            INTEGER PRIMARY KEY AUTOINCREMENT,
    name          TEXT    NOT NULL,
    min_lat       REAL    NOT NULL,
    min_lon       REAL    NOT NULL,
    max_lat       REAL    NOT NULL,
    max_lon       REAL    NOT NULL,
    downloaded_at TEXT    NOT NULL          -- ISO-8601, for example 2026-11-16T20:59:00Z
);

CREATE TABLE nodes (
    area_id INTEGER NOT NULL REFERENCES areas(id) ON DELETE CASCADE,
    idx     INTEGER NOT NULL,               -- node number in the graph: 0, 1, 2...
    lat     REAL    NOT NULL,
    lon     REAL    NOT NULL,
    PRIMARY KEY (area_id, idx)
);

CREATE TABLE edges (
    area_id     INTEGER NOT NULL REFERENCES areas(id) ON DELETE CASCADE,
    id          INTEGER NOT NULL,           -- edge number in the graph: 0, 1, 2...
    from_node   INTEGER NOT NULL,
    to_node     INTEGER NOT NULL,
    seconds     REAL    NOT NULL,
    meters      REAL    NOT NULL,
    street_name TEXT    NOT NULL,
    PRIMARY KEY (area_id, id)
);
