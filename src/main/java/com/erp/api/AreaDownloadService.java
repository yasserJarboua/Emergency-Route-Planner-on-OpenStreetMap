package com.erp.api;
import com.erp.core.Hospital;
import com.erp.core.ApiException;
import com.erp.core.Area;
import com.erp.core.AreaDao;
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

public class AreaDownloadService {
    public record BoundingBox(double south,double west, double north, double east){

    }
    public record AreaData(RoadGraph graph,List<Station> stations, List<Hospital> hospitals){

    }
    public record Result(AreaData data,boolean val){

    }
    public interface OsmSource{
        String download(BoundingBox box);
        class ServerException extends RuntimeException{
            public ServerException(String message){
                super(message);
            }
        }
        class OfflineException extends RuntimeException{
            public OfflineException(String message){
                super(message);
            }
        }
    }
    public interface OsmImporter{
        AreaData importOsm(String val);
    }
    public interface AreaStore{
        boolean isSaved(BoundingBox box);
        AreaData load(BoundingBox box);
        void save(BoundingBox box,AreaData data);
    }

    public static class AreaDownloadException extends RuntimeException{
        public enum Kind{
            OFFLINE, SERVER_ERROR, AREA_EMPTY, UNEXPECTED
        }
        private Kind kind;
        public AreaDownloadException(Kind kind,String message,Throwable tmp){
            super(message,tmp);
            this.kind=kind;
        }
        public Kind kind(){
            return this.kind;
        }
    }
    private OsmSource s;
    private OsmImporter importer;
    private AreaStore store;
    private OverpassClient overpass;
    private AreaDao areaDao;
    private PoiDao poiDao;

    public record LoadedArea(Area area, RoadGraph graph, List<Station> stations,
                             List<Hospital> hospitals, List<Place> places) {}

    public AreaDownloadService(OsmSource s,OsmImporter importer,AreaStore store){
        this.s=s;
        this.importer=importer;
        this.store=store;
    }

    /** The ZIP's persisted-area workflow; the original pluggable constructor remains supported. */
    public AreaDownloadService(OverpassClient overpass, AreaDao areaDao, PoiDao poiDao) {
        this.overpass = java.util.Objects.requireNonNull(overpass);
        this.areaDao = java.util.Objects.requireNonNull(areaDao);
        this.poiDao = java.util.Objects.requireNonNull(poiDao);
    }

    public LoadedArea download(String name, double minLat, double minLon, double maxLat, double maxLon)
            throws IOException {
        requirePersistence();
        byte[] xml = overpass.downloadArea(minLat, minLon, maxLat, maxLon);
        return store(name, new ByteArrayInputStream(xml), new double[] {minLat, minLon, maxLat, maxLon});
    }

    public LoadedArea importFile(String name, Path osmFile) throws IOException {
        requirePersistence();
        try (InputStream input = Files.newInputStream(osmFile)) {
            return store(name, input, null);
        }
    }

    public LoadedArea load(Area area) throws IOException {
        requirePersistence();
        RoadGraph graph = areaDao.loadGraph(area.id())
                .orElseThrow(() -> new IOException("Area " + area.name() + " is not in the database any more."));
        return new LoadedArea(area, graph, poiDao.stations(area.id()), poiDao.hospitals(area.id()),
                poiDao.places(area.id()));
    }

    public List<Area> savedAreas() {
        requirePersistence();
        return areaDao.findAll();
    }

    public void delete(Area area) {
        requirePersistence();
        areaDao.delete(area.id());
    }

    private void requirePersistence() {
        if (areaDao == null) {
            throw new IllegalStateException("Stored-area operations require the AreaDao/PoiDao constructor.");
        }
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

    public Result getArea(BoundingBox box){
        if (areaDao != null) {
            return getPersistedArea(box);
        }
        if(store.isSaved(box)){
            return new Result(store.load(box),true);
        }
        AreaData data;
        try{
            String xml=s.download(box);
            data=importer.importOsm(xml);
        }catch(OsmSource.ServerException e){
            throw new AreaDownloadException(AreaDownloadException.Kind.SERVER_ERROR,"The map server returned an error. Try again later.",e);
        } catch (OsmSource.OfflineException e){
            throw new AreaDownloadException(AreaDownloadException.Kind.OFFLINE, "No connection to the map server.",e);
        } catch (RuntimeException e){
            throw new AreaDownloadException(AreaDownloadException.Kind.UNEXPECTED, "The map data could not be read.",e);
        }
        if (data.graph().nodeCount()==0){
            throw new AreaDownloadException(AreaDownloadException.Kind.AREA_EMPTY, "No roads were found in this area.",null);
        }

        try {
            store.save(box,data);
        } catch (RuntimeException e){
            throw new AreaDownloadException(AreaDownloadException.Kind.UNEXPECTED, "The area could not be saved.", e);
        }
        return new Result(data,false);
    }

    private Result getPersistedArea(BoundingBox box) {
        try {
            for (Area saved : savedAreas()) {
                if (saved.minLat() == box.south() && saved.minLon() == box.west()
                        && saved.maxLat() == box.north() && saved.maxLon() == box.east()) {
                    LoadedArea loaded = load(saved);
                    return new Result(new AreaData(loaded.graph(), loaded.stations(), loaded.hospitals()), true);
                }
            }
            LoadedArea loaded = download("Area", box.south(), box.west(), box.north(), box.east());
            return new Result(new AreaData(loaded.graph(), loaded.stations(), loaded.hospitals()), false);
        } catch (ApiException e) {
            AreaDownloadException.Kind kind = e.statusCode() == 0
                    ? AreaDownloadException.Kind.OFFLINE : AreaDownloadException.Kind.SERVER_ERROR;
            throw new AreaDownloadException(kind, e.getMessage(), e);
        } catch (IOException e) {
            AreaDownloadException.Kind kind = e.getMessage() != null && e.getMessage().contains("No road")
                    ? AreaDownloadException.Kind.AREA_EMPTY : AreaDownloadException.Kind.UNEXPECTED;
            throw new AreaDownloadException(kind, e.getMessage(), e);
        } catch (RuntimeException e) {
            throw new AreaDownloadException(AreaDownloadException.Kind.UNEXPECTED, "The area could not be loaded.", e);
        }
    }
}
