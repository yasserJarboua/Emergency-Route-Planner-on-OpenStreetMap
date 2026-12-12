# Sample district

- Source: OpenStreetMap, downloaded through Overpass via overpass-turbo.eu.
- Original recorded download date: 2026-11-03.
- OSM base timestamp in the file: 2026-11-03T13:38:59Z.
- Sample: Casablanca roads with manually added test ambulance stations.
- Coordinate extent of the supplied file (south, west, north, east): `33.5689238, -7.6328830, 33.5900000, -7.6100423`.
- The original download-query bounding box and administrative district name were not recorded. The coordinate extent above is calculated from file contents.

`district.osm` is fixed test data. Regression and city acceptance tests read it locally and do not contact live map services. File imports compute the saved area bounds from the retained road graph.

The file repeats test node ID `-1` with different coordinates and names. Parsing keeps its last occurrence, consistently for both its coordinates and POI tags. The raw fixture is preserved.

Map data © OpenStreetMap contributors, available under the Open Database License (ODbL): https://www.openstreetmap.org/copyright. The manually added station entries are demonstration data.
