package com.erp.api;

import com.erp.core.Area;
import com.erp.core.AreaDao;
import com.erp.core.Hospital;
import com.erp.core.Place;
import com.erp.core.PoiDao;
import com.erp.core.RoadGraph;
import com.erp.core.Station;
import com.erp.osm.GraphBuilder;
import com.erp.osm.OsmData;
import com.erp.osm.OsmParser;
import com.erp.osm.PoiExtractor;
import com.erp.osm.PoiSnapper;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Objects;

public class AreaDownloadService {

    public record LoadedArea(Area area, RoadGraph graph, List<Station> stations,
                             List<Hospital> hospitals, List<Place> places) {}

    private final OverpassClient overpass;
    private final AreaDao areaDao;
    private final PoiDao poiDao;

    public AreaDownloadService(OverpassClient overpass, AreaDao areaDao, PoiDao poiDao) {
        this.overpass = Objects.requireNonNull(overpass);
        this.areaDao = Objects.requireNonNull(areaDao);
        this.poiDao = Objects.requireNonNull(poiDao);
    }

    public LoadedArea download(String name, double minLat, double minLon, double maxLat, double maxLon)
            throws IOException {
        byte[] xml = overpass.downloadArea(minLat, minLon, maxLat, maxLon);
        return store(name, new ByteArrayInputStream(xml), new double[] {minLat, minLon, maxLat, maxLon});
    }

    public LoadedArea importFile(String name, Path osmFile) throws IOException {
        try (InputStream input = Files.newInputStream(osmFile)) {
            return store(name, input, null);
        }
    }

    public LoadedArea load(Area area) throws IOException {
        RoadGraph graph = areaDao.loadGraph(area.id())
                .orElseThrow(() -> new IOException("Area " + area.name() + " is not in the database any more."));
        return new LoadedArea(area, graph, poiDao.findStations(area.id()), poiDao.findHospitals(area.id()),
                poiDao.places(area.id()));
    }

    public List<Area> savedAreas() {
        return areaDao.findAll();
    }

    public void delete(Area area) {
        areaDao.delete(area.id());
    }

    private LoadedArea store(String name, InputStream input, double[] box) throws IOException {
        OsmData data = OsmParser.parse(input);
        RoadGraph graph = GraphBuilder.build(data);
        if (graph.nodeCount() == 0) {
            throw new IOException("No road was found in this area. Choose a larger area.");
        }
        if (box == null) {
            box = boundingBox(graph);
        }
        List<Station> stations = PoiSnapper.snapStations(PoiExtractor.stations(data), graph);
        List<Hospital> hospitals = PoiSnapper.snapHospitals(PoiExtractor.hospitals(data), graph);
        List<Place> places = PoiExtractor.places(data);
        Area area = new Area(0, name, box[0], box[1], box[2], box[3], Instant.now());
        long id = areaDao.save(area, graph);
        try {
            poiDao.saveForArea(id, stations, hospitals);
            poiDao.savePlaces(id, places);
        } catch (RuntimeException failure) {
            try {
                areaDao.delete(id);
            } catch (RuntimeException cleanupFailure) {
                failure.addSuppressed(cleanupFailure);
            }
            throw failure;
        }
        Area saved = new Area(id, name, box[0], box[1], box[2], box[3], area.downloadedAt());
        return new LoadedArea(saved, graph, stations, hospitals, places);
    }

    private static double[] boundingBox(RoadGraph graph) {
        double[] box = {Double.POSITIVE_INFINITY, Double.POSITIVE_INFINITY,
                Double.NEGATIVE_INFINITY, Double.NEGATIVE_INFINITY};
        for (int node = 0; node < graph.nodeCount(); node++) {
            box[0] = Math.min(box[0], graph.lat(node));
            box[1] = Math.min(box[1], graph.lon(node));
            box[2] = Math.max(box[2], graph.lat(node));
            box[3] = Math.max(box[3], graph.lon(node));
        }
        return box;
    }
}
