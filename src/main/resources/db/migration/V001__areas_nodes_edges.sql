CREATE TABLE areas (
    id            INTEGER PRIMARY KEY AUTOINCREMENT,
    name          TEXT    NOT NULL,
    min_lat       REAL    NOT NULL,
    min_lon       REAL    NOT NULL,
    max_lat       REAL    NOT NULL,
    max_lon       REAL    NOT NULL,
    downloaded_at TEXT    NOT NULL
);

CREATE TABLE nodes (
    area_id INTEGER NOT NULL REFERENCES areas(id) ON DELETE CASCADE,
    idx     INTEGER NOT NULL,
    lat     REAL    NOT NULL,
    lon     REAL    NOT NULL,
    PRIMARY KEY (area_id, idx)
);

CREATE TABLE edges (
    area_id     INTEGER NOT NULL REFERENCES areas(id) ON DELETE CASCADE,
    id          INTEGER NOT NULL,
    from_node   INTEGER NOT NULL,
    to_node     INTEGER NOT NULL,
    seconds     REAL    NOT NULL,
    meters      REAL    NOT NULL,
    street_name TEXT    NOT NULL,
    PRIMARY KEY (area_id, id)
);
