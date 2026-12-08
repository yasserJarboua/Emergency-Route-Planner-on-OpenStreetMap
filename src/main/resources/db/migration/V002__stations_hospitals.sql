CREATE TABLE stations (
    area_id INTEGER NOT NULL REFERENCES areas(id) ON DELETE CASCADE,
    osm_id  INTEGER NOT NULL,
    name    TEXT    NOT NULL,
    lat     REAL    NOT NULL,
    lon     REAL    NOT NULL,
    node    INTEGER NOT NULL,               -- nearest graph node
    PRIMARY KEY (area_id, osm_id)
);

CREATE TABLE hospitals (
    area_id INTEGER NOT NULL REFERENCES areas(id) ON DELETE CASCADE,
    osm_id  INTEGER NOT NULL,
    name    TEXT    NOT NULL,
    lat     REAL    NOT NULL,
    lon     REAL    NOT NULL,
    node    INTEGER NOT NULL,
    PRIMARY KEY (area_id, osm_id)
);

-- District names (OSM place=suburb...), used to give each incident a district.
CREATE TABLE places (
    area_id INTEGER NOT NULL REFERENCES areas(id) ON DELETE CASCADE,
    name    TEXT    NOT NULL,
    lat     REAL    NOT NULL,
    lon     REAL    NOT NULL
);
