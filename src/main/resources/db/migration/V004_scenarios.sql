CREATE TABLE scenarios(
                           id      INTEGER PRIMARY KEY AUTOINCREMENT,
                           area_id INTEGER NOT NULL REFERENCES areas(id) ON DELETE CASCADE,
                           name    TEXT    NOT NULL
);

CREATE TABLE scenario_closures(
                                   scenario_id INTEGER NOT NULL REFERENCES scenarios(id) ON DELETE CASCADE,
                                   edge_id     INTEGER NOT NULL,
                                   PRIMARY KEY (scenario_id, edge_id)
);

CREATE TABLE scenario_slowdowns(
                                    scenario_id INTEGER NOT NULL REFERENCES scenarios(id) ON DELETE CASCADE,
                                    edge_id     INTEGER NOT NULL,
                                    factor      REAL    NOT NULL CHECK (factor > 0 AND factor <= 1),
                                    PRIMARY KEY (scenario_id, edge_id)
);
