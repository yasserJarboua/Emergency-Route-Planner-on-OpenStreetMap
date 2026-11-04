package com.erp.api;
import com.erp.core.Hospital;
import com.erp.core.RoadGraph;
import com.erp.core.Station;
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

    public AreaDownloadService(OsmSource s,OsmImporter importer,AreaStore store){
        this.s=s;
        this.importer=importer;
        this.store=store;
    }
    public Result getArea(BoundingBox box){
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
}
