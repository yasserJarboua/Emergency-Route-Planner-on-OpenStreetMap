package com.erp.api;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.erp.core.Area;
import com.erp.core.AreaDao;
import com.erp.core.HttpFetcher;
import com.erp.core.PoiDao;
import com.erp.testsupport.SyntheticCity;
import com.erp.testsupport.TestGraphs;
import java.net.URI;
import java.time.Instant;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class AreaDownloadServiceInteractionTest {
    private static final URI OVERPASS = URI.create("http://overpass.test/api/interpreter");

    @Mock
    private HttpFetcher http;

    @Mock
    private AreaDao areas;

    @Mock
    private PoiDao pois;

    @Test
    void openingAStoredAreaReadsTheDatabaseAndNeverTheNetwork() throws Exception {
        Area stored = new Area(3, "Maarif", 33.56, -7.66, 33.59, -7.63, Instant.parse("2026-01-01T08:00:00Z"));
        when(areas.loadGraph(3)).thenReturn(Optional.of(TestGraphs.smallGrid()));

        AreaDownloadService.LoadedArea loaded = service().load(stored);

        assertEquals(9, loaded.graph().nodeCount());
        verify(pois).findStations(3);
        verify(pois).findHospitals(3);
        verifyNoInteractions(http);
    }

    @Test
    void whenTheHospitalsAndStationsCannotBeSavedTheNewAreaIsDeletedAgain() throws Exception {
        when(http.postForm(eq(OVERPASS), any(), any())).thenReturn(SyntheticCity.osmXml(10, 1).getBytes(UTF_8));
        when(areas.save(any(), any())).thenReturn(5L);
        doThrow(new IllegalStateException("disk full")).when(pois).saveForArea(eq(5L), anyList(), anyList());

        assertThrows(IllegalStateException.class,
                () -> service().download("Test town", 33.56, -7.66, 33.59, -7.63));

        verify(areas).delete(5L);
        verify(pois, never()).savePlaces(anyLong(), anyList());
    }

    private AreaDownloadService service() {
        return new AreaDownloadService(new OverpassClient(http, OVERPASS), areas, pois);
    }
}
