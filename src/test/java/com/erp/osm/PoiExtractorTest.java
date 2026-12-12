package com.erp.osm;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.erp.core.Hospital;
import com.erp.core.Place;
import com.erp.core.Station;
import com.erp.testsupport.SyntheticCity;
import java.io.IOException;
import java.util.List;
import org.junit.jupiter.api.Test;

class PoiExtractorTest {

    private static final String XML = "<osm>"
            + "<node id='1' lat='33.590' lon='-7.620'><tag k='amenity' v='hospital'/><tag k='name' v='CHU'/></node>"
            + "<node id='2' lat='33.591' lon='-7.621'><tag k='emergency' v='ambulance_station'/></node>"
            + "<node id='3' lat='33.592' lon='-7.622'><tag k='amenity' v='pharmacy'/></node>"
            + "<node id='4' lat='33.600' lon='-7.600'/><node id='5' lat='33.602' lon='-7.600'/>"
            + "<node id='6' lat='33.602' lon='-7.602'/><node id='7' lat='33.600' lon='-7.602'/>"
            + "<way id='50'><nd ref='4'/><nd ref='5'/><nd ref='6'/><nd ref='7'/>"
            + "<tag k='amenity' v='hospital'/><tag k='name' v='Clinique'/></way>"
            + "<node id='8' lat='33.59' lon='-7.62'><tag k='place' v='suburb'/><tag k='name' v='Maarif'/></node>"
            + "<node id='9' lat='33.70' lon='-7.50'><tag k='place' v='suburb'/><tag k='name' v='Ain Diab'/></node>"
            + "<node id='10' lat='33.59' lon='-7.62'><tag k='place' v='city'/><tag k='name' v='Casablanca'/></node>"
            + "</osm>";

    @Test
    void findsHospitalsTaggedOnAPointAndOnABuilding() throws IOException {
        List<Hospital> hospitals = PoiExtractor.hospitals(OsmParserTest.parse(XML));
        assertEquals(2, hospitals.size());
        assertEquals("CHU", hospitals.get(0).name());
        assertEquals("Clinique", hospitals.get(1).name());
        // The building is placed at the middle of its four corners.
        assertEquals(33.601, hospitals.get(1).lat(), 1e-9);
        assertEquals(-7.601, hospitals.get(1).lon(), 1e-9);
        assertEquals(-1, hospitals.get(1).nodeId());
    }

    @Test
    void findsAmbulanceStationsAndGivesAnEmptyNameWhenThereIsNone() throws IOException {
        List<Station> stations = PoiExtractor.stations(OsmParserTest.parse(XML));
        assertEquals(1, stations.size());
        assertEquals(2L, stations.get(0).id());
        assertEquals("", stations.get(0).name());
    }

    @Test
    void districtIsTheNearestSuburb() throws IOException {
        List<Place> places = PoiExtractor.places(OsmParserTest.parse(XML));
        assertEquals(2, places.size());                                     // the city is not a district
        assertEquals("Maarif", PoiExtractor.districtOf(places, 33.595, -7.615, "?"));
        assertEquals("Ain Diab", PoiExtractor.districtOf(places, 33.69, -7.51, "?"));
        assertEquals("Whole area", PoiExtractor.districtOf(List.of(), 33.69, -7.51, "Whole area"));
    }

    @Test
    void inventedCityHasItsHospitalsAndStations() throws IOException {
        OsmData data = OsmParserTest.parse(SyntheticCity.osmXml(10, 1));
        assertEquals(3, PoiExtractor.hospitals(data).size());
        assertEquals(3, PoiExtractor.stations(data).size());
        assertTrue(PoiExtractor.places(data).size() == 4);
    }

    @Test
    void repeatedStationIdUsesItsLastValueLikeTheParserAndDatabase() throws IOException {
        OsmData data = OsmParserTest.parse("<osm>"
                + "<node id='-1' lat='33.5' lon='-7.6'><tag k='emergency' v='ambulance_station'/>"
                + "<tag k='name' v='First'/></node>"
                + "<node id='-1' lat='33.6' lon='-7.7'><tag k='emergency' v='ambulance_station'/>"
                + "<tag k='name' v='Updated'/></node></osm>");
        List<Station> stations = PoiExtractor.stations(data);
        assertEquals(1, stations.size());
        assertEquals("Updated", stations.get(0).name());
        assertEquals(data.nodes().get(-1L)[0], stations.get(0).lat());
        assertEquals(data.nodes().get(-1L)[1], stations.get(0).lon());
    }
}
